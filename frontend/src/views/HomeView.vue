<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AmbientField from '@/components/motion/AmbientField.vue'
import AppButton from '@/components/ui/AppButton.vue'
import HeroStage from '@/components/home/HeroStage.vue'
import BentoGrid from '@/components/home/BentoGrid.vue'
import StatsStrip from '@/components/home/StatsStrip.vue'
import SealStamp from '@/components/SealStamp.vue'
import { buildLabel } from '@/config'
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

const onlineCount = computed(
  () => services.value.filter((service) => String(service?.status).toLowerCase() === 'online').length,
)

const preparingCount = computed(
  () => services.value.filter((service) => String(service?.status).toLowerCase() === 'preparing').length,
)

const identityCount = computed(() =>
  Array.isArray(auth.user?.identities) ? auth.user.identities.length : 0,
)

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

const MARQUEE_BRANDS = ['HUNDUN SERVER', '自托管服务目录', '按身份显示', '开源自托管']
const MARQUEE_FALLBACK = [
  '大肥鱼',
  'HUNDUN SERVER',
  '文件存档',
  '自托管服务目录',
  'Uptime Kuma',
  '按身份显示',
  '混沌服务器',
  'SELF-HOSTED',
]
const MARQUEE_IDENTITIES = ['管理员', '服务器', '朋友', '开放', '访客']

/** 服务名与品牌词交替，至少 8 条一轮，避免读起来只有两个名字在循环。 */
const marqueeItems = computed(() => {
  const names = [
    ...new Set(
      services.value
        .map((service) => service?.name || service?.code)
        .filter(Boolean),
    ),
  ]
  if (names.length === 0) return MARQUEE_FALLBACK

  const rounds = Math.max(names.length, MARQUEE_BRANDS.length, 4)
  const merged = []
  for (let i = 0; i < rounds; i += 1) {
    merged.push(names[i % names.length])
    merged.push(MARQUEE_BRANDS[i % MARQUEE_BRANDS.length])
  }

  const items = [...new Set(merged)]
  for (const word of MARQUEE_FALLBACK) {
    if (items.length >= 8) break
    if (!items.includes(word)) items.push(word)
  }
  return items
})

const marqueeSubItems = MARQUEE_IDENTITIES

const footerText = `HUNDUN SERVER · SELF-HOSTED · ${buildLabel} · 按身份显示 · 2026`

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
    <div class="home__halftone" aria-hidden="true" />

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
        :marquee-sub-items="marqueeSubItems"
        :service-count="totalServices"
        :online-count="onlineCount"
        :build-label="buildLabel"
        @retry="loadMe"
      />

      <StatsStrip
        :visible="totalServices"
        :online="onlineCount"
        :preparing="preparingCount"
        :identities="identityCount"
        :loading="loading || servicesLoading"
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
      <p class="home-foot__text">{{ footerText }}</p>
      <SealStamp class="home-foot__seal" />
    </footer>
  </div>
</template>

<style scoped>
.home {
  position: relative;
  z-index: 1;
  min-height: 100dvh;
}

/* 印刷质感：红色网点 + 极淡斜向红条，压在内容下方。 */
.home__halftone {
  position: fixed;
  inset: 0;
  z-index: 0;
  background-image: radial-gradient(
    circle,
    rgba(195, 39, 43, 0.05) 0.8px,
    transparent 0.8px
  );
  background-size: 6px 6px;
  pointer-events: none;
}

.home__halftone::after {
  content: "";
  position: absolute;
  inset: 0;
  background: repeating-linear-gradient(
    3deg,
    rgba(195, 39, 43, 0.03) 0,
    rgba(195, 39, 43, 0.03) 1px,
    transparent 1px,
    transparent 14px
  );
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
  z-index: 2;
}

/* 服务面板：统计条之后入场，留一点呼吸不压住统计带。 */
.panel {
  position: relative;
  z-index: 3;
  width: min(1240px, calc(100% - clamp(20px, 5vw, 88px)));
  margin: clamp(20px, 3vw, 44px) auto 0;
}

.home-foot {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  width: min(1240px, calc(100% - 40px));
  margin: 0 auto;
  padding: 22px 0 40px;
  border-top: 1px solid var(--c-line);
}

.home-foot__text {
  padding: 0 56px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 12px;
  letter-spacing: 0.2em;
  line-height: 1.8;
  text-align: center;
  text-transform: uppercase;
}

.home-foot__seal {
  position: absolute;
  top: 18px;
  right: 0;
  transform: scale(0.82) rotate(-6deg);
  transform-origin: 100% 0;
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
    margin-top: 16px;
  }

  .home-foot {
    padding: 18px 0 30px;
  }

  .home-foot__text {
    padding: 0;
    font-size: 10px;
    letter-spacing: 0.12em;
    line-height: 1.9;
  }

  .home-foot__seal {
    display: none;
  }
}
</style>
