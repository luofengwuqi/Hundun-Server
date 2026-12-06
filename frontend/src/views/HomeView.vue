<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import AmbientField from '@/components/motion/AmbientField.vue'
import TextPressure from '@/components/motion/TextPressure.vue'
import TiltCard from '@/components/motion/TiltCard.vue'
import HandWave from '@/components/HandWave.vue'
import AppButton from '@/components/ui/AppButton.vue'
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

/* 动效状态：滚动收缩、数字滚动、分组标题入场。 */
const scrolled = ref(false)
const reducedMotion = ref(false)
const displayCount = ref(0)
const visibleGroups = reactive({})
const groupSections = ref([])

const gridRef = ref(null)

let countRaf = 0
let scrollRaf = 0
let bentoRaf = 0
let bentoPointer = null
let bentoActive = false
let groupObserver = null
let motionQuery = null

/* 网格光斑：只挂一个 pointermove，按卡片中心距离写 CSS 变量。 */
const BENTO_RADIUS = 240

function smoothstep(value) {
  const x = Math.max(0, Math.min(1, value))
  return x * x * (3 - 2 * x)
}

function paintBento() {
  bentoRaf = 0
  const grid = gridRef.value
  const pointer = bentoPointer
  if (!grid || !pointer || reducedMotion.value) return

  const cards = grid.querySelectorAll('.card')
  if (cards.length === 0) return

  // 先批量读，再批量写，避免同帧内读写交错。
  const reads = []
  for (const card of cards) {
    const rect = card.getBoundingClientRect()
    reads.push({
      card,
      cx: rect.left + rect.width / 2,
      cy: rect.top + rect.height / 2,
      left: rect.left,
      top: rect.top,
    })
  }

  for (const item of reads) {
    const distance = Math.hypot(item.cx - pointer.x, item.cy - pointer.y)
    const lit = 1 - smoothstep(distance / BENTO_RADIUS)
    item.card.style.setProperty('--bento-lit', lit.toFixed(3))
    item.card.style.setProperty('--bento-x', `${(pointer.x - item.left).toFixed(1)}px`)
    item.card.style.setProperty('--bento-y', `${(pointer.y - item.top).toFixed(1)}px`)
  }
}

function onGridPointerMove(event) {
  if (reducedMotion.value || event.pointerType === 'touch' || !gridRef.value) return
  bentoPointer = { x: event.clientX, y: event.clientY }
  if (!bentoActive) {
    bentoActive = true
    gridRef.value.classList.add('is-tracking')
  }
  if (!bentoRaf) bentoRaf = requestAnimationFrame(paintBento)
}

function onGridPointerLeave() {
  bentoPointer = null
  cancelAnimationFrame(bentoRaf)
  bentoRaf = 0
  if (!bentoActive) return
  bentoActive = false
  const grid = gridRef.value
  if (!grid) return
  grid.classList.remove('is-tracking')
  for (const card of grid.querySelectorAll('.card')) {
    card.style.setProperty('--bento-lit', '0')
  }
}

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

const STATUS_LABELS = {
  online: { label: '在线', tone: 'online' },
  preparing: { label: '筹备中', tone: 'idle' },
  offline: { label: '未上线', tone: 'idle' },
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
    const category = categoryOf(service)
    if (!buckets.has(category)) buckets.set(category, [])
    buckets.get(category).push(service)
  }

  const known = CATEGORY_ORDER.filter((key) => buckets.has(key))
  const rest = [...buckets.keys()]
    .filter((key) => !CATEGORY_ORDER.includes(key))
    .sort()

  return [...known, ...rest].map((key) => ({
    key,
    label: categoryLabel(key),
    items: buckets.get(key),
    className: `group--${(key || 'unknown').toLowerCase()}`,
  }))
})

const footerText = computed(() =>
  servicesLoading.value ? '正在取服务清单…' : `共 ${totalServices.value} 个服务 · 按身份显示`,
)

function categoryOf(service) {
  return String(service?.category || '').toUpperCase()
}

function categoryLabel(category) {
  return CATEGORY_LABELS[category] || category || '其他'
}

function categoryClass(category) {
  const key = String(category || '').toLowerCase()
  return key ? `card--${key}` : 'card--unknown'
}

function statusOf(service) {
  const key = String(service?.status || '').toLowerCase()
  return STATUS_LABELS[key] || { label: '状态未知', tone: 'warn' }
}

function descriptionOf(service) {
  const text = String(service?.description || '').trim()
  return text || '这个服务还没写简介，先进去看看。'
}

function splitChars(text) {
  return Array.from(String(text || ''))
}

/* 卡片入场节奏：第一组 420ms 起，组间 110ms，组内 70ms。 */
function cardDelay(groupIndex, index) {
  return 420 + groupIndex * 110 + index * 70
}

function setupGroupObserver() {
  if (typeof IntersectionObserver === 'undefined') return
  groupObserver = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue
        const key = entry.target.dataset.key
        if (key) visibleGroups[key] = true
        groupObserver.unobserve(entry.target)
      }
    },
    { threshold: 0.35, rootMargin: '0px 0px -8% 0px' },
  )
}

async function observeGroups() {
  await nextTick()
  groupObserver?.disconnect()
  for (const el of groupSections.value) {
    if (!el) continue
    const key = el.dataset.key
    if (!key) continue
    if (reducedMotion.value || !groupObserver) visibleGroups[key] = true
    else groupObserver.observe(el)
  }
}

function animateCount(target) {
  cancelAnimationFrame(countRaf)
  if (reducedMotion.value) {
    displayCount.value = target
    return
  }

  const from = displayCount.value
  const start = performance.now()
  const duration = 600
  const step = (now) => {
    const progress = Math.min(1, (now - start) / duration)
    const eased = 1 - Math.pow(1 - progress, 3)
    displayCount.value = Math.round(from + (target - from) * eased)
    if (progress < 1) countRaf = requestAnimationFrame(step)
  }
  countRaf = requestAnimationFrame(step)
}

function onScroll() {
  if (scrollRaf) return
  scrollRaf = requestAnimationFrame(() => {
    scrollRaf = 0
    scrolled.value = window.scrollY > 40
    if (reducedMotion.value) return

    const viewport = window.innerHeight || 1
    for (const el of groupSections.value) {
      if (!el || !el.isConnected) continue
      const rect = el.getBoundingClientRect()
      const center = rect.top + rect.height / 2
      const ratio = (center - viewport / 2) / viewport
      const shift = Math.max(-6, Math.min(6, ratio * -8))
      el.style.setProperty('--parallax', `${shift.toFixed(2)}px`)
    }
  })
}

function handleMotion(event) {
  reducedMotion.value = event.matches
  if (reducedMotion.value) {
    onGridPointerLeave()
    for (const group of groups.value) visibleGroups[group.key] = true
    for (const el of groupSections.value) el?.style.removeProperty('--parallax')
  } else {
    observeGroups()
    onScroll()
  }
}

watch([servicesLoading, totalServices], ([loadingValue, total]) => {
  if (!loadingValue) animateCount(total)
}, { immediate: true })

watch(groups, observeGroups, { flush: 'post' })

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

/* 点击反馈：两圈印章红外扩涟漪 + 轻微按压回弹，不改变布局。 */
function spawnSeal(card, event) {
  if (reducedMotion.value || !card || !event || event.detail === 0) return

  const rect = card.getBoundingClientRect()
  const x = event.clientX - rect.left
  const y = event.clientY - rect.top

  for (let ring = 0; ring < 2; ring += 1) {
    const node = document.createElement('span')
    node.className = 'seal-ring'
    node.style.left = `${x}px`
    node.style.top = `${y}px`
    node.style.animationDelay = `${ring * 120}ms`
    node.addEventListener('animationend', () => node.remove(), { once: true })
    card.appendChild(node)
  }

  card.animate?.(
    [
      { scale: '1' },
      { scale: '0.982', offset: 0.35 },
      { scale: '1' },
    ],
    { duration: 420, easing: 'cubic-bezier(0.34, 1.56, 0.64, 1)' },
  )
}

async function openService(service, event) {
  spawnSeal(event?.currentTarget, event)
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
  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  reducedMotion.value = motionQuery.matches
  motionQuery.addEventListener?.('change', handleMotion)

  setupGroupObserver()
  window.addEventListener('scroll', onScroll, { passive: true })
  onScroll()

  loadMe()
  loadServices()
})

onBeforeUnmount(() => {
  cancelAnimationFrame(countRaf)
  cancelAnimationFrame(scrollRaf)
  cancelAnimationFrame(bentoRaf)
  groupObserver?.disconnect()
  motionQuery?.removeEventListener?.('change', handleMotion)
  window.removeEventListener('scroll', onScroll)
})
</script>

<template>
  <div class="home">
    <AmbientField />
    <header class="home-bar" :class="{ 'home-bar--scrolled': scrolled }">
      <RouterLink class="home-bar__brand" :to="{ name: 'home' }" aria-label="Hundun Server 首页">
        <img :src="logoUrl" alt="Hundun Server" width="80" height="40" />
      </RouterLink>

      <div class="home-bar__right">
        <span class="home-bar__user" :title="displayName">{{ displayName }}</span>
        <span class="home-bar__sep" aria-hidden="true">·</span>
        <AppButton
          class="home-bar__logout"
          variant="text"
          :loading="signingOut"
          @click="handleLogout"
        >
          {{ signingOut ? '正在退出…' : '退出' }}
        </AppButton>
      </div>
    </header>

    <main class="home-main">
      <section class="hero" aria-labelledby="hero-title">
        <p class="hero__kicker">
          <TextPressure
            class="hero__kicker-text"
            text="HUNDUN SERVER"
            :min-font-size="12"
            :radius="150"
            :smoothing="0.16"
          />
        </p>
        <h1 id="hero-title" class="hero__title">
          <TextPressure
            class="hero__title-text"
            :text="`${greeting}，${displayName}。`"
            :min-font-size="38"
            :smoothing="0.13"
          />
        </h1>

        <div class="hero__meta">
          <span class="hero__badge">
            <span class="hero__tag">{{ loading ? '正在确认身份…' : `身份 · ${identityText}` }}</span>
          </span>
          <span class="hero__note">这里只显示你这个身份能看的服务。</span>
        </div>

        <HandWave class="hero__wave" :width="156" />

        <p v-if="loadError" class="hero__alert" role="alert">
          <span>{{ loadError }}</span>
          <button class="hero__retry" type="button" @click="loadMe">重试</button>
        </p>
      </section>

      <section class="catalog" aria-labelledby="catalog-title">
        <header class="catalog__head">
          <div>
            <h2 id="catalog-title" class="catalog__title">你的服务</h2>
            <p class="catalog__sub">按身份归置，各就各位。</p>
          </div>
          <span
            class="catalog__count"
            :aria-label="servicesLoading ? '正在统计服务数量' : `共 ${totalServices} 个服务`"
          >
            {{ servicesLoading ? '…' : `${displayCount} 个` }}
          </span>
        </header>

        <div v-if="servicesLoading" class="catalog__loading">
          <p class="sr-only" role="status">正在取服务清单…</p>
          <div v-for="g in 2" :key="g" class="sk-group" aria-hidden="true">
            <div class="sk-group__head">
              <span class="sk sk--mark" />
              <span class="sk sk--title" />
              <span class="sk sk--pill" />
            </div>
            <div class="cards">
              <div v-for="n in 3" :key="n" class="sk-card">
                <span class="sk sk--code" />
                <span class="sk sk--name" />
                <span class="sk sk--line" />
                <span class="sk sk--line sk--line-short" />
              </div>
            </div>
          </div>
        </div>

        <div v-else-if="servicesError" class="state" role="alert">
          <p class="state__title">服务清单没取到</p>
          <p class="state__copy">{{ servicesError }}</p>
          <AppButton variant="secondary" @click="loadServices">再试一次</AppButton>
        </div>

        <div v-else-if="groups.length === 0" class="state state--empty">
          <svg class="state__art" viewBox="0 0 148 104" fill="none" aria-hidden="true" focusable="false">
            <path class="a-line" d="M10 88c20-4 38-5 62-4 26 1 44 4 66 2" stroke-width="1.5" stroke-linecap="round" />
            <path class="a-frame" d="M38 84V34a4 4 0 0 1 4-4h64a4 4 0 0 1 4 4v50" stroke-width="1.5" stroke-dasharray="4 6" stroke-linecap="round" />
            <path class="a-door" d="M54 84V48h40v36" stroke-width="1.8" stroke-linejoin="round" />
            <circle class="a-dot" cx="86" cy="67" r="2" />
            <path class="a-wave" d="M28 38c5-7 11-9 17-7" stroke-width="1.6" stroke-linecap="round" />
            <path class="a-spark" d="m116 30 3.2 6.8L126 40l-6.8 3.2L116 50l-3.2-6.8L106 40l6.8-3.2L116 30Z" stroke-width="1.2" stroke-linejoin="round" />
          </svg>
          <p class="state__title">这里还没有你能看的服务。</p>
          <p class="state__copy">找管理员要个邀请码，或者过一会儿再来看看。</p>
        </div>

        <div
          v-else
          ref="gridRef"
          class="catalog__groups"
          @pointermove="onGridPointerMove"
          @pointerleave="onGridPointerLeave"
        >
          <section
            v-for="(group, groupIndex) in groups"
            :key="group.key"
            ref="groupSections"
            class="group"
            :class="group.className"
            :data-key="group.key"
            :aria-labelledby="`group-${group.key || 'unknown'}`"
          >
            <header class="group__head">
              <span class="group__mark" aria-hidden="true">{{ group.key || '·' }}</span>
              <h3
                :id="`group-${group.key || 'unknown'}`"
                class="group__title"
                :class="{ 'is-revealed': visibleGroups[group.key] }"
              >
                <span
                  v-for="(char, charIndex) in splitChars(group.label)"
                  :key="charIndex"
                  class="group__char"
                  :style="{ '--ci': charIndex }"
                >{{ char }}</span>
              </h3>
              <span class="group__count">{{ group.items.length }} 个</span>
            </header>

            <div class="cards">
              <TiltCard
                v-for="(service, index) in group.items"
                :key="service.code"
                class="cards__item"
                :delay="cardDelay(groupIndex, index)"
              >
                <button
                  type="button"
                  class="card"
                  :class="categoryClass(service.category)"
                  :disabled="opening === service.code"
                  :aria-busy="opening === service.code ? 'true' : undefined"
                  :aria-label="`打开 ${service.name || service.code}`"
                  @click="openService(service, $event)"
                >
                <span class="card__top">
                  <span class="card__code">{{ service.code }}</span>
                  <span class="card__status" :class="`card__status--${statusOf(service).tone}`">
                    <span class="card__dot" aria-hidden="true" />
                    {{ statusOf(service).label }}
                  </span>
                </span>

                <span class="card__name">{{ service.name || service.code }}</span>
                <span class="card__tag">{{ categoryLabel(categoryOf(service)) }}</span>
                <span class="card__desc">{{ descriptionOf(service) }}</span>

                <span class="card__foot">
                  <span class="card__action">{{ opening === service.code ? '正在打开…' : '打开服务' }}</span>
                  <span class="card__arrow" aria-hidden="true">↗</span>
                </span>
                </button>
              </TiltCard>
            </div>
          </section>
        </div>
      </section>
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
  display: flex;
  flex-direction: column;
  min-height: 100dvh;
  padding: 0 clamp(16px, 5vw, 56px);
}

.home-bar {
  position: sticky;
  top: 0;
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  padding: 20px 0 16px;
  border: 1px solid transparent;
  border-bottom: 1px dashed var(--c-line);
  border-radius: 0;
  transition:
    padding 0.28s var(--ease-out),
    top 0.28s var(--ease-out),
    border-color 0.28s var(--ease-out),
    border-radius 0.28s var(--ease-out),
    background-color 0.28s var(--ease-out),
    box-shadow 0.28s var(--ease-out),
    backdrop-filter 0.28s var(--ease-out);
  animation: rise 0.5s var(--ease-out) both;
}

.home-bar--scrolled {
  top: 8px;
  padding: 10px 16px;
  border-color: var(--c-line);
  border-bottom-style: solid;
  border-radius: var(--r-card);
  background-color: var(--c-bg);
  background-color: color-mix(in srgb, var(--c-bg) 80%, transparent);
  box-shadow: var(--shadow-card);
  backdrop-filter: blur(14px) saturate(1.05);
  -webkit-backdrop-filter: blur(14px) saturate(1.05);
}

.home-bar__brand {
  display: block;
  line-height: 0;
}

.home-bar__brand img {
  display: block;
  width: auto;
  height: 40px;
  transition: height 0.28s var(--ease-out);
}

.home-bar--scrolled .home-bar__brand img {
  height: 32px;
}

.home-bar__right {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.home-bar__user {
  overflow: hidden;
  max-width: 42vw;
  color: var(--c-ink);
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.home-bar__sep {
  color: var(--c-ink-3);
}

.home-bar__logout {
  font-size: var(--fs-small);
}

.home-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: clamp(28px, 4vw, 44px);
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  padding: clamp(32px, 6vw, 64px) 0 48px;
}

.hero {
  padding-left: 22px;
}

.hero__kicker {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: var(--fs-label);
  letter-spacing: 0.24em;
  text-transform: uppercase;
  animation: rise 0.5s 0.06s var(--ease-out) both;
}

.hero__kicker::before {
  content: "";
  flex: none;
  width: 24px;
  height: 1px;
  background: var(--c-primary);
}

.hero__kicker-text {
  letter-spacing: 0.18em;
}

.hero__title {
  max-width: 100%;
  margin-top: 12px;
  color: var(--c-ink);
  font-family: var(--font-hand);
  font-size: clamp(38px, 7vw, 66px);
  font-weight: 400;
  line-height: 1.16;
  letter-spacing: 0.01em;
  animation: rise 0.7s 0.14s var(--ease-out) both;
}

.hero__title-text {
  max-width: 100%;
}

.hero__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 14px;
  margin-top: 14px;
  animation: rise 0.58s 0.26s var(--ease-out) both;
}

.hero__badge {
  display: inline-flex;
  animation: badge-drop 0.74s 0.32s var(--ease-spring) both;
}

.hero__tag {
  display: inline-flex;
  align-items: center;
  padding: 4px 12px;
  border: 1px solid rgba(195, 39, 43, 0.22);
  border-radius: var(--r-pill);
  background: var(--c-primary-soft);
  color: var(--c-primary-deep);
  font-size: var(--fs-micro);
  letter-spacing: 0.02em;
  white-space: nowrap;
  transition: transform 0.2s var(--ease-out);
}

@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .hero__tag:hover {
    animation: badge-breathe 2.8s ease-in-out infinite;
  }
}

.hero__note {
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.hero__wave {
  width: 156px;
  max-width: 100%;
  margin: 14px 0 0 2px;
  animation: rise 0.5s 0.38s var(--ease-out) both;
}

.hero__alert {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  max-width: 560px;
  margin-top: 18px;
  padding: 10px 12px;
  border: 1px solid rgba(161, 29, 32, 0.28);
  border-radius: var(--r-input);
  background: var(--c-primary-soft);
  color: var(--c-error);
  font-size: var(--fs-small);
  line-height: 1.5;
}

.hero__retry {
  padding: 0;
  border: 0;
  background: none;
  color: var(--c-error);
  font-size: var(--fs-small);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.catalog {
  padding: clamp(20px, 3vw, 30px);
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background-color: var(--c-card);
  background-image: var(--texture-grain);
  box-shadow: var(--shadow-card);
  animation: rise 0.7s 0.34s var(--ease-out) both;
}

.catalog__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.catalog__title {
  color: var(--c-ink);
  font-size: 20px;
  font-weight: 500;
  letter-spacing: 0.01em;
}

.catalog__sub {
  margin-top: 2px;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.catalog__count {
  flex: none;
  padding: 4px 12px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  background: var(--c-bg);
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: var(--fs-label);
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.catalog__groups,
.catalog__loading {
  display: flex;
  flex-direction: column;
  gap: 26px;
  margin-top: 24px;
}

.group + .group,
.sk-group + .sk-group {
  padding-top: 24px;
  border-top: 1px dashed var(--c-line);
}

.group__head,
.sk-group__head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 14px;
}

.group__head {
  transform: translate3d(0, var(--parallax, 0px), 0);
}

.group__mark {
  display: inline-grid;
  flex: none;
  place-items: center;
  width: 22px;
  height: 22px;
  border: 1px solid var(--c-line);
  border-radius: 5px;
  background: var(--c-bg);
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 1;
  transform: translateY(1px) rotate(-3deg);
}

.group--a .group__mark {
  border-color: var(--c-a-line);
  background: var(--c-a-bg);
  color: var(--c-a-ink);
}

.group--s .group__mark {
  border-color: var(--c-s-line);
  background: var(--c-s-bg);
  color: var(--c-s-ink);
}

.group--o .group__mark {
  border-color: var(--c-o-line);
  background: var(--c-o-bg);
  color: var(--c-o-ink);
}

.group--f .group__mark {
  border-color: var(--c-f-line);
  background: var(--c-f-bg);
  color: var(--c-f-ink);
}

.group__title {
  color: var(--c-ink);
  font-size: 18px;
  font-weight: 500;
  letter-spacing: 0.02em;
}

.group__char {
  display: inline-block;
  opacity: 0;
  translate: 0 0.45em;
  filter: blur(6px);
}

.group__title.is-revealed .group__char {
  animation: char-reveal 0.52s var(--ease-out) both;
  animation-delay: calc(var(--ci, 0) * 42ms + 60ms);
}

.group__count {
  margin-left: auto;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: var(--fs-label);
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.cards__item {
  min-width: 0;
}

.card {
  --cat-line: var(--c-line);
  --cat-ink: var(--c-ink-2);
  --cat-bg: var(--c-bg);

  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  width: 100%;
  height: 100%;
  min-height: 178px;
  padding: 14px 16px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background-color: var(--c-card);
  background-image: var(--texture-grain);
  color: var(--c-ink);
  font: inherit;
  text-align: left;
  box-shadow: var(--shadow-card);
  isolation: isolate;
  transition:
    transform 0.18s var(--ease-out),
    translate 0.22s var(--ease-out),
    opacity 0.24s var(--ease-out),
    box-shadow 0.18s var(--ease-out),
    border-color 0.18s var(--ease-out);
}

/* MagicBento：网格作为一张底板，靠近光标的卡片点亮、轻微上浮，远处压到 92%。 */
.catalog__groups.is-tracking .card {
  opacity: calc(0.92 + var(--bento-lit, 0) * 0.08);
  translate: 0 calc(var(--bento-lit, 0) * -2px);
}

.card::after {
  content: "";
  position: absolute;
  inset: -1px;
  z-index: -1;
  border-radius: inherit;
  background: radial-gradient(
    220px circle at var(--bento-x, 50%) var(--bento-y, 50%),
    color-mix(in srgb, var(--c-primary) 14%, transparent),
    transparent 70%
  );
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-primary) 42%, transparent);
  opacity: calc(var(--bento-lit, 0) * 0.9);
  pointer-events: none;
  transition: opacity 0.18s var(--ease-out);
}

.card::before {
  content: "";
  position: absolute;
  top: 20px;
  bottom: 20px;
  left: -1px;
  width: 3px;
  border-radius: var(--r-pill);
  background: var(--cat-line);
  opacity: 0;
  transition: opacity 0.18s var(--ease-out);
}

.card--a {
  --cat-line: var(--c-a-line);
  --cat-ink: var(--c-a-ink);
  --cat-bg: var(--c-a-bg);
}

.card--s {
  --cat-line: var(--c-s-line);
  --cat-ink: var(--c-s-ink);
  --cat-bg: var(--c-s-bg);
}

.card--o {
  --cat-line: var(--c-o-line);
  --cat-ink: var(--c-o-ink);
  --cat-bg: var(--c-o-bg);
}

.card--f {
  --cat-line: var(--c-f-line);
  --cat-ink: var(--c-f-ink);
  --cat-bg: var(--c-f-bg);
}

.card:disabled {
  cursor: progress;
  opacity: 0.7;
}

.card:focus-visible {
  outline: 2px solid var(--c-primary);
  outline-offset: 3px;
  box-shadow: var(--shadow-card-hover);
}

@media (hover: hover) {
  .card:hover:not(:disabled) {
    border-color: var(--cat-line);
    box-shadow: var(--shadow-card-hover);
  }

  .card:hover:not(:disabled)::before {
    opacity: 0.75;
  }

  .card:hover:not(:disabled) .card__action {
    color: var(--c-ink-2);
  }

  .card:hover:not(:disabled) .card__arrow {
    transform: translate(2px, -2px);
  }
}

.card:active:not(:disabled) {
  transform: translateY(-1px);
}

.card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
}

.card__code {
  padding: 2px 7px;
  border: 1px solid var(--cat-line);
  border-radius: 5px;
  background: var(--cat-bg);
  color: var(--cat-ink);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.08em;
  line-height: 1.5;
}

.card__status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--c-ink-2);
  font-size: var(--fs-label);
  white-space: nowrap;
}

.card__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.card__status--online {
  color: var(--c-success);
}

.card__status--idle {
  color: var(--c-ink-2);
}

.card__status--warn {
  color: var(--c-warn);
}

.card__name {
  display: block;
  margin-top: 12px;
  color: var(--c-ink);
  font-size: 20px;
  font-weight: 500;
  line-height: 1.35;
  letter-spacing: 0.01em;
  overflow-wrap: anywhere;
}

.card__tag {
  display: inline-block;
  margin-top: 8px;
  padding: 1px 9px;
  border: 1px solid var(--cat-line);
  border-radius: var(--r-pill);
  background: var(--cat-bg);
  color: var(--cat-ink);
  font-size: var(--fs-label);
  line-height: 1.6;
}

.card__desc {
  display: -webkit-box;
  margin-top: 8px;
  overflow: hidden;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

/* 印章涟漪：从点击点向外扩两圈，动画结束自动移除，不参与布局。 */
.seal-ring {
  position: absolute;
  z-index: -1;
  width: 14px;
  height: 14px;
  margin: -7px 0 0 -7px;
  border: 1.5px solid var(--c-primary);
  border-radius: 50%;
  opacity: 0;
  pointer-events: none;
  animation: seal-spread 600ms var(--ease-out) forwards;
}

.card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  margin-top: auto;
  padding-top: 14px;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  letter-spacing: 0.02em;
}

.card__action {
  transition: color 0.18s var(--ease-out);
}

.card__arrow {
  color: var(--cat-ink);
  font-size: 16px;
  line-height: 1;
  transition: transform 0.18s var(--ease-out);
}

.sk {
  display: block;
  border-radius: var(--r-pill);
  background: var(--c-line);
  animation: sk-pulse 1.4s ease-in-out infinite;
}

.sk--mark {
  flex: none;
  width: 22px;
  height: 22px;
  border-radius: 5px;
}

.sk--title {
  width: 64px;
  height: 14px;
}

.sk--pill {
  width: 38px;
  height: 14px;
  margin-left: auto;
}

.sk-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 178px;
  padding: 16px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background: var(--c-bg);
}

.sk--code {
  width: 34px;
  height: 18px;
  border-radius: 5px;
}

.sk--name {
  width: 60%;
  height: 18px;
  margin-top: 6px;
}

.sk--line {
  width: 100%;
  height: 10px;
}

.sk--line-short {
  width: 64%;
}

.state {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  margin-top: 24px;
  padding: 28px 24px;
  border: 1px dashed var(--c-line);
  border-radius: var(--r-card);
  background: var(--c-bg);
}

.state--empty {
  align-items: center;
  padding: 36px 24px;
  text-align: center;
}

.state__art {
  width: 148px;
  max-width: 58%;
  height: auto;
  margin-bottom: 2px;
}

.state__art .a-line {
  stroke: var(--c-line);
}

.state__art .a-frame {
  stroke: var(--c-ink-3);
}

.state__art .a-door {
  stroke: var(--c-ink-2);
}

.state__art .a-dot {
  fill: var(--c-primary);
}

.state__art .a-wave {
  stroke: var(--c-primary);
}

.state__art .a-spark {
  stroke: var(--c-ink-3);
}

.state__title {
  color: var(--c-ink);
  font-size: var(--fs-body);
  font-weight: 500;
  line-height: 1.5;
}

.state__copy {
  max-width: 42ch;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.7;
}

.state .btn {
  margin-top: 6px;
}

.home-foot {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  padding: 18px 0 28px;
  border-top: 1px dashed var(--c-line);
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
}

.home-foot__rule {
  width: 18px;
  height: 1px;
  background: var(--c-primary);
  opacity: 0.6;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  margin: -1px;
  padding: 0;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

@keyframes char-reveal {
  from {
    opacity: 0;
    translate: 0 0.45em;
    filter: blur(6px);
  }
  to {
    opacity: 1;
    translate: 0 0;
    filter: blur(0);
  }
}

@keyframes seal-spread {
  0% {
    transform: scale(0.4);
    opacity: 0.5;
  }
  60% {
    opacity: 0.24;
  }
  100% {
    transform: scale(16);
    opacity: 0;
  }
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes card-in {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes sk-pulse {
  0%,
  100% {
    opacity: 0.55;
  }
  50% {
    opacity: 1;
  }
}

@media (max-width: 1023px) {
  .cards {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 639px) {
  .home-bar {
    padding: 14px 0 12px;
  }

  .home-bar__brand img {
    height: 34px;
  }

  .home-main {
    padding-top: 30px;
  }

  .hero {
    padding-left: 16px;
  }

  .hero__title {
    font-size: 26px;
  }

  .catalog {
    padding: 18px 16px;
  }

  .catalog__head {
    flex-direction: column;
    gap: 10px;
  }

  .catalog__groups,
  .catalog__loading {
    gap: 22px;
    margin-top: 20px;
  }

  .group + .group,
  .sk-group + .sk-group {
    padding-top: 20px;
  }

  .cards {
    grid-template-columns: minmax(0, 1fr);
  }

  .card,
  .sk-card {
    min-height: 0;
  }

  .state--empty {
    padding: 30px 18px;
  }
}
</style>
