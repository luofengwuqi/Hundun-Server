<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import SiteMasthead from '@/components/home/SiteMasthead.vue'
import IndexHero from '@/components/home/IndexHero.vue'
import ServiceIndex from '@/components/home/ServiceIndex.vue'
import SealStamp from '@/components/SealStamp.vue'
import { buildLabel } from '@/config'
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
let redirecting = false

const services = ref([])
const servicesLoading = ref(true)
const servicesError = ref('')
const opening = ref('')

const IDENTITY_LABELS = {
  ADMIN: '管理员',
  FRIEND: '朋友',
  ENGINEER: '工程师',
  GUEST: '访客',
}

/* 分组顺序按 DESIGN.md §6.2：O → S → F → A。 */
const CATEGORY_ORDER = ['O', 'S', 'F', 'A']
const CATEGORY_META = {
  A: { label: '管理', en: 'ADMIN' },
  S: { label: '服务器', en: 'SERVER' },
  O: { label: '开放', en: 'OPEN' },
  F: { label: '朋友', en: 'FRIEND' },
}

const displayName = computed(() => auth.user?.username || '')

const identityLabels = computed(() => {
  const list = auth.user?.identities
  if (!Array.isArray(list) || list.length === 0) return ['访客']
  return list.map((item) => IDENTITY_LABELS[item] || item)
})

const identityText = computed(() => identityLabels.value.join(' / '))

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

  return [...known, ...rest].map((key) => {
    const meta = CATEGORY_META[key] || { label: key || '其他', en: 'OTHER' }
    return {
      key,
      label: meta.label,
      en: meta.en,
      items: buckets.get(key),
    }
  })
})

const categoryCounts = computed(() =>
  groups.value.map((group) => ({
    key: group.key,
    label: group.label,
    count: group.items.length,
  })),
)

const footerCount = computed(() => {
  if (servicesLoading.value) return '正在取服务清单…'
  if (servicesError.value) return '服务清单未取到'
  return `共 ${totalServices.value} 个服务 · 按身份显示`
})

const year = new Date().getFullYear()

function handleUnauthorized() {
  if (redirecting) return
  redirecting = true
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

async function openService(service) {
  if (opening.value) return
  opening.value = service.code
  try {
    const entry = await getServiceEntry(service.code)
    if (!entry?.url) {
      toast.push('这个服务还没配好入口，晚点再来。', 'error')
      return
    }

    // D013：以 / 开头走站内路由，其余新标签打开。
    const isInternal = entry.url.startsWith('/') && !entry.url.startsWith('//')
    if (isInternal) {
      const resolved = router.resolve(entry.url)
      if (!resolved.name) {
        toast.push('这个站内页面还在建设中。', 'info')
        return
      }
      router.push(entry.url)
      return
    }

    if (!/^https?:\/\//i.test(entry.url)) {
      toast.push('这个服务的入口格式不对，请联系管理员。', 'error')
      return
    }

    const opened = window.open(entry.url, '_blank')
    if (opened) {
      // 保留新标签，但切断 opener，避免目标页反向操作本页。
      opened.opener = null
    } else {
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
  loadMe()
  loadServices()
})
</script>

<template>
  <div class="home">
    <SiteMasthead
      :display-name="displayName"
      :identities="identityLabels"
      :loading="loading"
      :signing-out="signingOut"
      @logout="handleLogout"
    />

    <main class="home__main">
      <IndexHero
        :greeting="greeting"
        :display-name="displayName"
        :identity-text="identityText"
        :loading="loading"
        :services-loading="servicesLoading"
        :load-error="loadError"
        :services-error="servicesError"
        :service-count="totalServices"
        :online-count="onlineCount"
        :preparing-count="preparingCount"
        :category-counts="categoryCounts"
        :build-label="buildLabel"
        @retry="loadMe"
      />

      <ServiceIndex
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
      <p class="home-foot__count">{{ footerCount }}</p>
      <p class="home-foot__mid">HUNDUN SERVER · SELF-HOSTED · {{ buildLabel }}</p>
      <div class="home-foot__stamp">
        <SealStamp />
        <span class="home-foot__stamp-text">馄饨制造 · {{ year }}</span>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.home {
  min-height: 100dvh;
  border-top: 4px solid var(--c-primary);
}

.home__main {
  width: min(var(--w-page), calc(100% - clamp(32px, 7vw, 112px)));
  margin: 0 auto;
  padding-bottom: clamp(48px, 7vw, 88px);
}

.home-foot {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  gap: 16px;
  align-items: center;
  width: min(var(--w-page), calc(100% - clamp(32px, 7vw, 112px)));
  margin: 0 auto;
  padding: 20px 0 36px;
  border-top: 1px solid var(--c-line);
}

.home-foot__count {
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  letter-spacing: 0.02em;
}

.home-foot__mid {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.16em;
  text-align: center;
}

.home-foot__stamp {
  display: flex;
  align-items: center;
  gap: 10px;
  justify-self: end;
}

.home-foot__stamp-text {
  color: var(--c-ink-3);
  font-size: 11px;
  letter-spacing: 0.08em;
  white-space: nowrap;
}

@media (max-width: 720px) {
  .home {
    border-top-width: 3px;
  }

  .home__main {
    width: calc(100% - 28px);
  }

  .home-foot {
    grid-template-columns: 1fr;
    justify-items: start;
    gap: 10px;
    width: calc(100% - 28px);
    padding: 18px 0 30px;
  }

  .home-foot__mid {
    text-align: left;
  }

  .home-foot__stamp {
    justify-self: start;
    margin-top: 2px;
  }
}
</style>
