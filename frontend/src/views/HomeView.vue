<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AmbientField from '@/components/motion/AmbientField.vue'
import AppButton from '@/components/ui/AppButton.vue'
import HeroStage from '@/components/home/HeroStage.vue'
import BentoGrid from '@/components/home/BentoGrid.vue'
import logoUrl from '@/assets/brand/logo.svg'
import { logout as logoutRequest } from '@/api/auth'
import { getServiceEntry, getServices } from '@/api/services'
import { ApiError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

const loading = ref(true)
const loadError = ref('')
const signingOut = ref(false)

const services = ref([])
const servicesLoading = ref(true)
const servicesError = ref('')
const opening = ref('')

const scrolled = ref(false)
let scrollRaf = 0

const IDENTITY_LABELS = {
  ADMIN: '管理员',
  FRIEND: '朋友',
  ENGINEER: '工程师',
  GUEST: '访客',
}

/* 分组顺序按 DESIGN.md §6.2：O → S → F → A。 */
const CATEGORY_ORDER = ['O', 'S', 'F', 'A']
const CATEGORY_LABELS = {
  A: '管理',
  S: '服务器',
  O: '开放',
  F: '朋友',
}

const displayName = computed(() => auth.user?.username || '朋友')

const identityText = computed(() => {
  const list = auth.user?.identities
  if (!Array.isArray(list) || list.length === 0) return '访客'
  return list.map((item) => IDENTITY_LABELS[item] || item).join(' / ')
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const totalServices = computed(() => services.value.length)

const groups = computed(() => {
  const buckets = new Map()
  for (const service of services.value) {
    const category = String(service?.category || '').toUpperCase()
    if (!buckets.has(category)) buckets.set(category, [])
    buckets.get(category).push(service)
  }

  const known = CATEGORY_ORDER.filter((key) => buckets.has(key))
  const rest = [...buckets.keys()]
    .filter((key) => !CATEGORY_ORDER.includes(key))
    .sort()

  return [...known, ...rest].map((key) => ({
    key,
    label: CATEGORY_LABELS[key] || key || '其他',
    items: buckets.get(key),
    className: `group--${(key || 'unknown').toLowerCase()}`,
  }))
})

const marqueeItems = computed(() => {
  const names = services.value
    .map((service) => service?.name || service?.code)
    .filter(Boolean)
  return names.length
    ? [...new Set(names)]
    : ['混沌服务器', 'HUNDUN SERVER', '自托管服务目录', '按身份显示']
})

const footerText = computed(() =>
  servicesLoading.value ? '正在取服务清单…' : `共 ${totalServices.value} 个服务 · 按身份显示`,
)

function onScroll() {
  if (scrollRaf) return
  scrollRaf = requestAnimationFrame(() => {
    scrollRaf = 0
    scrolled.value = window.scrollY > 48
  })
}

function handleUnauthorized() {
  auth.logout()
  toast.push('登录状态已失效，请重新登录。', 'error')
  router.replace({ name: 'login', query: { redirect: '/home' } })
}

async function loadMe() {
  loading.value = true
  loadError.value = ''
  try {
    await auth.fetchMe()
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      handleUnauthorized()
      return
    }
    loadError.value = error?.message || '没能取到你的信息，稍后再试。'
  } finally {
    loading.value = false
  }
}

async function loadServices() {
  servicesLoading.value = true
  servicesError.value = ''
  try {
    const list = await getServices()
    services.value = Array.isArray(list) ? list : []
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      handleUnauthorized()
      return
    }
    services.value = []
    servicesError.value = error?.network
      ? '连不上服务器，服务清单没取到。'
      : error?.message || '没能取到服务清单，稍后再试。'
  } finally {
    servicesLoading.value = false
  }
}

async function openService(service, event) {
  if (opening.value) return
  opening.value = service.code
  try {
    const entry = await getServiceEntry(service.code)
    if (!entry?.url) {
      toast.push('这个服务还没配好入口，晚点再来。', 'error')
      return
    }
    const opened = window.open(entry.url, '_blank', 'noopener')
    if (!opened) {
      toast.push('浏览器拦下了新标签，允许弹窗后再试一次。', 'info')
    }
  } catch (error) {
    if (error instanceof ApiError) {
      if (error.status === 401) {
        handleUnauthorized()
        return
      }
      if (error.status === 403) {
        toast.push('这个服务你还没有开通。', 'error')
        return
      }
      if (error.status === 404) {
        toast.push('服务不存在或已下线。', 'error')
        return
      }
      if (error.network) {
        toast.push('网络不太顺，稍后再试一次。', 'error')
        return
      }
    }
    toast.push(error?.message || '没能打开这个服务，稍后再试。', 'error')
  } finally {
    opening.value = ''
  }
}

async function handleLogout() {
  if (signingOut.value) return
  signingOut.value = true
  try {
    await logoutRequest()
  } catch {
    // 服务端会话清理失败也照常退出本机，不把用户困在页面上。
  } finally {
    auth.logout()
    toast.push('已退出登录。', 'info')
    signingOut.value = false
    router.replace({ name: 'login' })
  }
}

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  onScroll()
  loadMe()
  loadServices()
})

onBeforeUnmount(() => {
  cancelAnimationFrame(scrollRaf)
  window.removeEventListener('scroll', onScroll)
})
</script>

<template>
  <div class="home">
    <AmbientField />

    <header class="site-bar" :class="{ 'site-bar--scrolled': scrolled }">
      <div class="site-bar__inner">
        <RouterLink class="site-bar__brand" :to="{ name: 'home' }" aria-label="Hundun Server 首页">
          <img :src="logoUrl" alt="Hundun Server" width="80" height="40" />
        </RouterLink>

        <p class="site-bar__mid" aria-hidden="true">SELF-HOSTED · 服务路由</p>

        <div class="site-bar__right">
          <span class="site-bar__user" :title="displayName">{{ displayName }}</span>
          <span class="site-bar__sep" aria-hidden="true">·</span>
          <AppButton
            class="site-bar__logout"
            variant="text"
            :loading="signingOut"
            @click="handleLogout"
          >
            {{ signingOut ? '正在退出…' : '退出' }}
          </AppButton>
        </div>
      </div>
    </header>

    <main class="home-main">
      <HeroStage
        :greeting="greeting"
        :display-name="displayName"
        :identity-text="identityText"
        :loading="loading"
        :load-error="loadError"
        :marquee-items="marqueeItems"
        @retry="loadMe"
      />

      <BentoGrid
        class="panel"
        :groups="groups"
        :loading="servicesLoading"
        :error="servicesError"
        :opening="opening"
        :total="totalServices"
        @open="openService"
        @retry="loadServices"
      />
    </main>

    <footer class="home-foot">
      <span class="home-foot__rule" aria-hidden="true" />
      {{ footerText }}
    </footer>
  </div>
</template>

<style scoped>
.home {
  position: relative;
  z-index: 1;
  min-height: 100dvh;
}

.site-bar {
  position: fixed;
  top: 0;
  right: 0;
  left: 0;
  z-index: 50;
  padding: 18px clamp(16px, 5vw, 64px);
  transition: padding 0.3s var(--ease-out);
  animation: bar-in 0.6s 0.1s var(--ease-out) both;
}

.site-bar__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  width: 100%;
  max-width: 1240px;
  margin: 0 auto;
  padding: 8px 0;
  border: 1px solid transparent;
  border-radius: var(--r-pill);
  transition:
    padding 0.3s var(--ease-out),
    border-color 0.3s var(--ease-out),
    background-color 0.3s var(--ease-out),
    box-shadow 0.3s var(--ease-out),
    backdrop-filter 0.3s var(--ease-out);
}

.site-bar--scrolled {
  padding-top: 10px;
  padding-bottom: 10px;
}

.site-bar--scrolled .site-bar__inner {
  padding: 8px 18px;
  border-color: var(--c-line);
  background-color: var(--c-bg);
  background-color: color-mix(in srgb, var(--c-bg) 82%, transparent);
  box-shadow: var(--shadow-card);
  backdrop-filter: blur(14px) saturate(1.05);
  -webkit-backdrop-filter: blur(14px) saturate(1.05);
}

.site-bar__brand {
  display: block;
  flex: none;
  line-height: 0;
}

.site-bar__brand img {
  display: block;
  width: auto;
  height: 38px;
  transition: height 0.3s var(--ease-out);
}

.site-bar--scrolled .site-bar__brand img {
  height: 30px;
}

.site-bar__mid {
  flex: 1;
  overflow: hidden;
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.3em;
  line-height: 1;
  text-align: center;
  text-transform: uppercase;
  white-space: nowrap;
}

.site-bar__right {
  display: flex;
  flex: none;
  align-items: center;
  gap: 8px;
  min-width: 0;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.site-bar__user {
  overflow: hidden;
  max-width: 36vw;
  color: var(--c-ink);
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.site-bar__sep {
  color: var(--c-ink-3);
}

.site-bar__logout {
  font-size: var(--fs-small);
}

.home-main {
  position: relative;
}

/* 服务面板：负 margin 从首屏下方掀起来，压在 sticky Hero 上。 */
.panel {
  position: relative;
  z-index: 3;
  width: min(1240px, calc(100% - clamp(20px, 5vw, 88px)));
  margin: calc(-1 * clamp(44px, 8vh, 108px)) auto 0;
}

.home-foot {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: min(1240px, calc(100% - 40px));
  margin: 0 auto;
  padding: 30px 0 38px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: var(--fs-label);
  letter-spacing: 0.08em;
}

.home-foot__rule {
  width: 22px;
  height: 1px;
  background: var(--c-primary);
  opacity: 0.6;
}

@keyframes bar-in {
  from {
    opacity: 0;
    transform: translateY(-10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 900px) {
  .site-bar__mid {
    display: none;
  }
}

@media (max-width: 720px) {
  .site-bar {
    padding: 12px 14px;
  }

  .site-bar__brand img {
    height: 32px;
  }

  .site-bar--scrolled .site-bar__brand img {
    height: 26px;
  }

  .site-bar--scrolled .site-bar__inner {
    padding: 6px 14px;
  }

  .site-bar__user {
    max-width: 28vw;
  }

  .panel {
    width: calc(100% - 24px);
    margin-top: -36px;
  }

  .home-foot {
    padding-bottom: 30px;
    font-size: 11px;
  }
}
</style>
