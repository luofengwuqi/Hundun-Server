<template>
  <main
    class="home"
    :class="{ 'hide-cursor': cursorVisible }"
    @wheel="onWheel"
    @touchstart.passive="onTouchStart"
    @touchend.passive="onTouchEnd"
    @touchcancel.passive="touchStart = null"
  >
    <button
      type="button"
      class="sound"
      :class="{ 'is-on': musicOn }"
      :disabled="musicPending"
      :aria-pressed="musicOn"
      :aria-label="musicOn ? '关闭音乐' : '开启音乐'"
      :title="musicOn ? '关闭音乐' : '开启音乐'"
      @click="toggleMusic"
    >
      <svg v-if="musicOn" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M4 9.5h3.2L12 5.6v12.8L7.2 14.5H4z" stroke="currentColor" stroke-width="1.2" stroke-linejoin="round" />
        <path d="M15.6 9.2a3.8 3.8 0 0 1 0 5.6M18.2 6.6a7.4 7.4 0 0 1 0 10.8" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" />
      </svg>
      <svg v-else viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M4 9.5h3.2L12 5.6v12.8L7.2 14.5H4z" stroke="currentColor" stroke-width="1.2" stroke-linejoin="round" />
        <path d="M15.8 9.6l4.4 4.8M20.2 9.6l-4.4 4.8" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" />
      </svg>
    </button>

    <nav class="index" aria-label="屏幕索引" ref="indexEl">
      <button
        v-for="(item, i) in PAGES"
        :key="item.key"
        type="button"
        class="index__item"
        :class="{ 'is-on': page === i }"
        :aria-current="page === i ? 'true' : undefined"
        @click="jumpTo(i)"
      >
        <span class="index__no mono" aria-hidden="true">{{ String(i + 1).padStart(2, '0') }}</span>
        <span class="index__label">{{ item.label }}</span>
      </button>
      <button
        ref="accountButton"
        type="button"
        class="index__account"
        :class="{ 'is-on': authOpen }"
        :aria-expanded="isAuthenticated ? authOpen : undefined"
        :aria-controls="authOpen ? 'home-account-panel' : undefined"
        :aria-label="isAuthenticated ? `账户：${username}` : '登录'"
        @click="onAccountClick"
      >
        <span class="label">{{ isAuthenticated ? username : '登录' }}</span>
      </button>
      <div v-if="isAuthenticated && authOpen" id="home-account-panel" class="acct-pop" role="group" aria-label="账户信息">
        <p class="acct-pop__name">{{ username }}</p>
        <p class="acct-pop__meta">{{ identitiesText }}</p>
        <p v-if="email" class="acct-pop__meta acct-pop__meta--dim">{{ email }}</p>
        <button type="button" class="acct-pop__quit" :disabled="auth.loggingOut" @click="onQuit">
          {{ auth.loggingOut ? '正在退出…' : '退出登录' }}
        </button>
      </div>
    </nav>

    <div class="deck" :style="{ '--i': page }">
      <!-- 第一屏：一帧静止的画面，滚一下展开到满屏 -->
      <section class="stage" :style="{ '--p': progress }" :inert="page !== 0">
        <figure class="frame">
          <img class="frame__img" :src="snow" width="2000" height="1125" fetchpriority="high" alt="雪原黄昏：一串脚印通向远处的小屋" />
          <h1 class="brand">HUNDUN SERVER</h1>
        </figure>

        <p class="hint" aria-hidden="true"><span class="hint__line"></span>向下滚动</p>

        <div class="greet">
          <h2 class="greet__h">{{ greetingText }}，{{ username }}</h2>
          <p class="greet__p">欢迎来到馄饨Server。</p>
        </div>
      </section>

      <!-- 第二屏：服务。左边是当前账户能进的门，右边是那间屋子 -->
      <section
        class="rest rest--services"
        :class="{ 'has-service-help': hasServiceHelp }"
        :inert="page !== 1"
        aria-labelledby="home-services-heading"
      >
        <span class="ghost ghost--left" aria-hidden="true">02</span>
        <img v-if="visitedPages.has(1)" class="services__art" :src="servicesArt" width="1400" height="787" decoding="async" alt="" aria-hidden="true" />

        <div class="rest__body" data-scroll>
          <hr class="rest__rule" />
          <h2 id="home-services-heading" class="eyebrow">
            可用服务<span v-if="isAuthenticated && services.length" class="eyebrow__n mono">{{ String(services.length).padStart(2, '0') }}</span>
          </h2>

          <template v-if="isAuthenticated">
            <p v-if="servicesLoading" class="rest__note" role="status">正在读取服务清单……</p>

            <div v-else-if="servicesError" class="svc-feedback" role="alert">
              <p class="svc-feedback__text">{{ servicesError }}</p>
              <button type="button" class="paper-action" @click="loadServices">重试</button>
            </div>

            <ul v-else-if="services.length" class="svc" data-scroll tabindex="0" aria-label="可访问的服务">
              <li v-for="item in svcPageList" :key="item.code" class="svc__row">
                <button
                  type="button"
                  class="svc__btn"
                  :class="{ 'is-preparing': item.status === 'preparing' }"
                  :disabled="item.status === 'preparing' || Boolean(entryPendingCode)"
                  :aria-busy="entryPendingCode === item.code ? true : undefined"
                  @click="openService(item.code)"
                >
                  <span class="svc__cat mono" aria-hidden="true">
                    <component :is="serviceIcon(item.icon)" v-if="serviceIcon(item.icon)" />
                    <template v-else>{{ item.category }}</template>
                  </span>
                  <span class="svc__name">{{ item.name }}</span>
                  <span class="svc__desc">{{ item.description }}</span>
                  <span v-if="item.status === 'preparing'" class="svc__action">筹备中</span>
                  <template v-else>
                    <span class="svc__action" aria-hidden="true">{{ item.entryType === 'EXTERNAL' ? '↗' : '→' }}</span>
                    <span class="sr-only">{{ item.entryType === 'EXTERNAL' ? '在新标签页打开' : '站内打开' }}</span>
                  </template>
                </button>
                <RouterLink
                  v-if="item.hasHelp"
                  class="svc__help"
                  :to="{ name: 'service-help', params: { code: item.code } }"
                  :aria-label="`${item.name}的使用帮助`"
                >
                  <span aria-hidden="true">?</span>
                </RouterLink>
              </li>
            </ul>

            <p v-else class="rest__note">还没有开门的房间。</p>

            <p v-if="entryPendingCode" class="svc-feedback__text" role="status">正在核验访问权限……</p>

            <div v-if="entryError" class="svc-feedback" role="alert">
              <p class="svc-feedback__text">{{ entryError }}</p>
              <button v-if="entryRetryCode" type="button" class="paper-action" :disabled="servicesLoading || Boolean(entryPendingCode)" @click="openService(entryRetryCode)">重试入口</button>
            </div>
          </template>

          <div v-else>
            <p class="rest__note">这里要登录才看得见</p>
            <button type="button" class="paper-action" @click="goLogin">去登录</button>
          </div>
        </div>

        <!-- 服务多于 7 个才翻页：条数一多一屏放不下，硬塞会把版式撑破 -->
        <nav v-if="isAuthenticated && !servicesLoading && !servicesError && hasPager" class="pager" aria-label="服务翻页">
          <button
            type="button"
            class="pager__btn pager__btn--prev"
            :disabled="svcPage === 0"
            aria-label="上一页"
            @click="turnSvc(-1)"
          >
            <span class="pager__chev" aria-hidden="true">‹</span>
            <span class="pager__i mono">{{ String(svcPage + 1).padStart(2, '0') }} / {{ String(svcPages).padStart(2, '0') }}</span>
          </button>
          <button
            type="button"
            class="pager__btn pager__btn--next"
            :disabled="svcPage >= svcPages - 1"
            aria-label="下一页"
            @click="turnSvc(1)"
          >
            <span class="pager__chev" aria-hidden="true">›</span>
            <span class="pager__i mono">{{ String(svcPage + 1).padStart(2, '0') }} / {{ String(svcPages).padStart(2, '0') }}</span>
          </button>
        </nav>
      </section>

      <!-- 第三屏：关于作者 -->
      <section class="rest rest--author" :inert="page !== 2" aria-label="关于作者">
        <template v-if="visitedPages.has(2)">
          <div class="screenbg" :style="{ backgroundImage: `url(${aboutArt})` }" aria-hidden="true"></div>
          <span class="ghost" aria-hidden="true">03</span>
          <AboutScreen />
        </template>
      </section>

      <!-- 第四屏：芜柒的碎碎念（公告 / 碎碎念 / 日志） -->
      <section class="rest rest--journal" :inert="page !== 3" aria-label="碎碎念">
        <template v-if="visitedPages.has(3)">
          <div class="screenbg" :style="{ backgroundImage: `url(${journalArt})` }" aria-hidden="true"></div>
          <span class="ghost" aria-hidden="true">04</span>
          <JournalScreen @preview-change="imagePreviewOpen = $event" />
        </template>
      </section>
    </div>

    <!-- 第一屏没展开时不下雪；一展开就飘，一直到最后一屏 -->
    <SnowFall :active="page > 0 || progress > 0.12" />
    <TargetCursor v-model:visible="cursorVisible" :active="page > 0 && !imagePreviewOpen" />

    <audio ref="audioEl" :src="bgm" loop preload="none" hidden></audio>
  </main>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import snow from '@/assets/images/snowfield-dusk.jpg'
import servicesArt from '@/assets/images/snowfield-services-ink.webp'
import aboutArt from '@/assets/images/snowfield-about-v2.jpg'
import journalArt from '@/assets/images/snowfield-journal-v2.jpg'
import bgm from '@/assets/audio/underverse-trailer.mp4'
import SnowFall from '@/components/SnowFall.vue'
import TargetCursor from '@/components/TargetCursor.vue'
import AboutScreen from '@/views/home/AboutScreen.vue'
import JournalScreen from '@/views/home/JournalScreen.vue'
import { createAdminAppSession } from '@/api/admin'
import { getFileBrowserLaunch, getMagpieLaunch, getServiceEntry, getServices } from '@/api/services'
import { useViewport } from '@/composables/useViewport'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { greeting, identityLabel } from '@/utils/labels'
import { isAdminAppPath } from '@/utils/adminApps'
import { serviceIcon } from '@/utils/serviceEntries'
import '@/styles/home.css'

/*
 * 整屏翻页：不允许自由滚动，一次手势只走一屏。
 * 第一屏的展开/收起也是"一次手势一步"：向下 → 先展开，再向下 → 进第二屏；
 * 向上 → 回第一屏并同时收回画框。
 */
const STEP_MS = 900 // 一次翻屏 / 一次展开的时长，两处共用同一个节奏
const WHEEL_STEP = 24 // 滚轮累计到这个量才算"滚了一下"
const SWIPE_MIN = 40 // 触摸滑动的最小距离
const IDLE_RESET = 180 // 滚轮停顿多久后清空累计

const MUSIC_VOLUME = 0.42 // 循环播放的目标音量
const FADE_MS = 1200 // 淡入时长

const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()
const route = useRoute()
const { isMobile } = useViewport('(max-width: 720px)')

const PAGES = [
  { key: 'home', label: '首页' },
  { key: 'services', label: '服务' },
  { key: 'about', label: '关于' },
  { key: 'journal', label: '碎碎念' },
]
const LAST_PAGE = PAGES.length - 1 // 末屏 = 3，账户项不算屏

const username = computed(() => auth.user?.username ?? '旅人')
const greetingText = computed(() => greeting(new Date()))
const email = computed(() => auth.user?.email || '')
const identitiesText = computed(() => {
  const list = auth.user?.identities || []
  return list.length ? list.map(identityLabel).join(' · ') : '还没有身份'
})
const forwardPath = router.options.history.state.forward
const returningFromHelp = typeof forwardPath === 'string' && router.resolve(forwardPath).name === 'service-help'
const page = ref(route.query.screen === 'services' || returningFromHelp ? 1 : 0)
const visitedPages = ref(new Set([0, page.value]))
const isAuthenticated = computed(() => auth.isAuthenticated)
const authOpen = ref(false) // 导航末项的账户面板
const indexEl = ref(null)
const accountButton = ref(null)
const cursorVisible = ref(false)
const imagePreviewOpen = ref(false)
const services = ref([])
const hasServiceHelp = computed(() => services.value.some((service) => service.hasHelp))
const servicesLoading = ref(false)
const servicesError = ref('')
const entryPendingCode = ref('')
const entryError = ref('')
const entryRetryCode = ref('')
let servicesRequest = null
let servicesLoaded = false
let entryRequest = null
let disposed = false
const progress = ref(0) // 第一屏画框的展开进度

/* 第二屏翻页：一屏最多 7 条，超出才出现左右翻页条 */
const SVC_PAGE_SIZE = 7
const svcPage = ref(0)
const svcPages = computed(() => Math.max(1, Math.ceil(services.value.length / SVC_PAGE_SIZE)))
const hasPager = computed(() => !isMobile.value && services.value.length > SVC_PAGE_SIZE)
const svcPageList = computed(() => {
  if (isMobile.value) return services.value
  const start = svcPage.value * SVC_PAGE_SIZE
  return services.value.slice(start, start + SVC_PAGE_SIZE)
})

function turnSvc(delta) {
  const next = Math.min(svcPages.value - 1, Math.max(0, svcPage.value + delta))
  if (next !== svcPage.value) svcPage.value = next
}

let animId = 0
let from = 0
let to = 0
let startedAt = 0
let duration = STEP_MS
let reduced = false
let lockUntil = 0
let wheelAcc = 0
let wheelTimer = 0
let touchStart = null

const audioEl = ref(null)
const musicOn = ref(false)
const musicPending = ref(false)
let fadeId = 0
let musicStarted = false

const easeInOutCubic = (t) => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2)
const locked = () => performance.now() < lockUntil
const lock = () => {
  lockUntil = performance.now() + (reduced ? 0 : STEP_MS)
}

/* ---------- 画框展开：定时补间 ---------- */

function step(now) {
  const t = duration === 0 ? 1 : Math.min(1, (now - startedAt) / duration)
  progress.value = from + (to - from) * easeInOutCubic(t)
  if (t < 1) {
    animId = window.requestAnimationFrame(step)
  } else {
    progress.value = to
    animId = 0
  }
}

function animateTo(value) {
  if (value === to && (animId || progress.value === value)) return
  from = progress.value
  to = value
  startedAt = performance.now()
  duration = reduced ? 0 : STEP_MS
  window.cancelAnimationFrame(animId)
  animId = window.requestAnimationFrame(step)
}

/* ---------- 音乐 ---------- */

function fadeTo(target) {
  const el = audioEl.value
  if (!el) return
  window.cancelAnimationFrame(fadeId)
  const startAt = performance.now()
  const startVol = el.volume
  const tick = (now) => {
    // rAF 的时间戳可能比 startAt 还早一丁点，k 必须夹在 0–1，
    // 否则会算出负音量，赋值抛 IndexSizeError，整段淡入直接死掉
    const k = Math.min(1, Math.max(0, (now - startAt) / FADE_MS))
    el.volume = Math.min(1, Math.max(0, startVol + (target - startVol) * k))
    if (k < 1) fadeId = window.requestAnimationFrame(tick)
  }
  fadeId = window.requestAnimationFrame(tick)
}

// 默认不出声：点按钮才播（有用户手势，不会触发自动播放限制）
async function startMusic() {
  const el = audioEl.value
  if (!el) return
  el.muted = false
  el.volume = 0
  musicPending.value = true
  try {
    await el.play()
    if (disposed) return
    musicOn.value = true
    fadeTo(MUSIC_VOLUME)
  } catch {
    if (!disposed) toast.push('音乐暂时无法播放，可以再次点击重试。', 'error')
    musicOn.value = false
  } finally {
    musicPending.value = false
  }
}

function toggleMusic() {
  const el = audioEl.value
  if (!el || musicPending.value) return
  if (el.paused) {
    // 第一次点：从头放；暂停后再点：接着放
    if (!musicStarted) {
      el.currentTime = 0
      musicStarted = true
    }
    startMusic()
    return
  }
  el.pause()
  musicOn.value = false
}

/* ---------- 翻屏 ---------- */

function goNext() {
  if (locked()) return

  // 第一屏还没展开：这一步用来展开，不翻屏
  if (page.value === 0 && progress.value < 0.999) {
    animateTo(1)
    lock()
    return
  }

  if (page.value < LAST_PAGE) {
    selectPage(page.value + 1)
    lock()
  }
}

// 点索引直接跳：往回跳时顺手把画框收回去，保持一致
function jumpTo(target) {
  if (locked() || target < 0 || target > LAST_PAGE || target === page.value) return
  selectPage(target)
  if (target === 0) animateTo(0)
  lock()
}

function goPrev() {
  if (locked()) return

  if (page.value > 0) {
    selectPage(page.value - 1)
    if (page.value === 0) animateTo(0) // 回第一屏时把画框收回去
    lock()
    return
  }

  if (progress.value > 0.001) {
    animateTo(0)
    lock()
  }
}

function selectPage(target) {
  if (document.activeElement?.closest('.deck, .acct-pop')) {
    void nextTick(() => indexEl.value?.querySelectorAll('.index__item')[target]?.focus({ preventScroll: true }))
  }
  authOpen.value = false
  visitedPages.value.add(target)
  page.value = target
  if (target === 1 && !servicesLoaded && !servicesError.value) void loadServices()
}

/* ---------- 输入 ---------- */

/**
 * 关于与碎碎念两屏的内容高于一屏，屏内单独滚动（IMPLEMENTATION §8.1）。
 * 指针在可滚区域里、且该方向还滚得动时，把手势交还给原生滚动；
 * 滚到边界后继续滚，才当成一次翻屏。
 */
function canScrollInside(target, deltaY) {
  let pane = target?.closest?.('[data-scroll]')
  while (pane) {
    const { scrollTop, scrollHeight, clientHeight } = pane
    if (deltaY > 0 ? scrollTop + clientHeight < scrollHeight - 1 : scrollTop > 0) return true
    pane = pane.parentElement?.closest('[data-scroll]')
  }
  return false
}

function onWheel(event) {
  if (canScrollInside(event.target, event.deltaY)) return
  event.preventDefault()
  if (locked()) return
  wheelAcc += event.deltaY
  window.clearTimeout(wheelTimer)
  wheelTimer = window.setTimeout(() => {
    wheelAcc = 0
  }, IDLE_RESET)

  if (wheelAcc >= WHEEL_STEP) {
    wheelAcc = 0
    goNext()
  } else if (wheelAcc <= -WHEEL_STEP) {
    wheelAcc = 0
    goPrev()
  }
}

function onTouchStart(event) {
  const finger = event.touches[0]
  touchStart = event.touches.length === 1 && finger
    ? { x: finger.clientX, y: finger.clientY, up: canScrollInside(event.target, -1), down: canScrollInside(event.target, 1) }
    : null
}

function onTouchEnd(event) {
  const start = touchStart
  touchStart = null
  const finger = event.changedTouches[0]
  if (!start || !finger) return
  const dy = start.y - finger.clientY
  if (Math.abs(dy) < SWIPE_MIN || Math.abs(dy) <= Math.abs(start.x - finger.clientX)) return
  if (dy > 0 ? start.down : start.up) return
  if (dy > 0) goNext()
  else goPrev()
}

async function loadServices() {
  if (!isAuthenticated.value || servicesLoading.value) return
  const controller = new AbortController()
  const timer = window.setTimeout(() => controller.abort(new DOMException('服务清单读取超时', 'TimeoutError')), 15000)
  const token = auth.token
  servicesRequest = controller
  servicesLoading.value = true
  servicesError.value = ''
  try {
    const data = await getServices({ signal: controller.signal })
    if (controller.signal.aborted || auth.token !== token) return
    if (!Array.isArray(data)) throw new Error('服务清单格式错误')
    services.value = data
    servicesLoaded = true
    servicesError.value = ''
    if (svcPage.value > svcPages.value - 1) svcPage.value = 0
  } catch (error) {
    if (error?.status === 401 || controller !== servicesRequest || auth.token !== token) return
    servicesError.value = error?.message || '服务清单暂时取不到，请重试。'
  } finally {
    window.clearTimeout(timer)
    if (servicesRequest === controller) {
      servicesLoading.value = false
      servicesRequest = null
    }
  }
}

async function openService(code) {
  if (!code || entryPendingCode.value) return
  if (!isAuthenticated.value) {
    goLogin()
    return
  }
  const item = services.value.find((service) => service.code === code)
  if (!item || item.status !== 'online') return

  const controller = new AbortController()
  const operation = { controller, token: auth.token, popup: null }
  entryRequest = operation
  entryPendingCode.value = code
  entryError.value = ''
  entryRetryCode.value = ''
  let timedOut = false
  const timer = window.setTimeout(() => {
    timedOut = true
    controller.abort()
    operation.popup?.close()
  }, 15000)

  try {
    if (item.entryType === 'EXTERNAL') {
      try {
        operation.popup = window.open('about:blank', '_blank')
        if (operation.popup) {
          operation.popup.opener = null
          const popupDocument = operation.popup.document
          popupDocument.title = '正在核验服务入口'
          popupDocument.body.textContent = '正在核验服务入口，请稍候……'
        }
      } catch {
        operation.popup?.close()
        operation.popup = null
      }
    }

    const entry = await getServiceEntry(code, { signal: controller.signal })
    if (controller.signal.aborted || entryRequest !== operation || auth.token !== operation.token) return
    if (entry?.code !== code || !['INTERNAL', 'EXTERNAL'].includes(entry.entryType)) {
      throw new Error('服务入口类型暂时不可用。')
    }
    if (entry.entryType !== item.entryType) {
      entryError.value = '入口类型已更新，请按刷新后的清单重新选择。'
      loadServices()
      return
    }
    const url = entry?.url
    if (typeof url !== 'string' || !url || /[\\\u0000-\u0020]/.test(url)) {
      throw new Error('服务入口地址暂时不可用。')
    }

    if (entry.entryType === 'INTERNAL') {
      if (!url.startsWith('/') || url.startsWith('//') || !router.resolve(url).meta.serviceEntry) {
        throw new Error('服务指向的站内路由暂时不可用。')
      }
      await router.push(url)
      if (url === '/') jumpTo(0)
    } else {
      const destination = new URL(url)
      if (!['http:', 'https:'].includes(destination.protocol) || destination.username || destination.password) {
        throw new Error('服务入口地址暂时不可用。')
      }
      if (isAdminAppPath(destination.href)) {
        await createAdminAppSession()
      }
      const launch = entry.fileBrowserSso
        ? await getFileBrowserLaunch({ signal: controller.signal })
        : entry.magpieSso
          ? await getMagpieLaunch({ signal: controller.signal })
          : null
      if (controller.signal.aborted || entryRequest !== operation || auth.token !== operation.token) return
      let nativeLogin = null
      if ((entry.fileBrowserSso || entry.magpieSso) && typeof window.HundunServiceLogin?.postMessage === 'function') {
        nativeLogin = window.HundunServiceLogin
      } else if (entry.fileBrowserSso && !entry.lanMode && window.location.protocol === 'https:'
        && typeof window.HundunFileBrowser?.postMessage === 'function') {
        nativeLogin = window.HundunFileBrowser
      }
      if (!nativeLogin && (!operation.popup || operation.popup.closed)) {
        throw new Error('新标签页未能打开，请允许本站弹窗后重试。')
      }
      if (entry.fileBrowserSso || entry.magpieSso) {
        const action = new URL(launch?.action)
        if (action.href !== `${destination.origin}/_hundun/sso` ||
            !/^[A-Za-z0-9_-]{43}$/.test(launch?.code ?? '')) {
          throw new Error('服务单点登录入口暂时不可用。')
        }
        if (nativeLogin) {
          nativeLogin.postMessage(JSON.stringify({ service: code, action: action.href, code: launch.code }))
          operation.popup?.close()
        } else {
          const popupDocument = operation.popup.document
          const form = popupDocument.createElement('form')
          form.method = 'POST'
          form.action = action.href
          const codeInput = popupDocument.createElement('input')
          codeInput.type = 'hidden'
          codeInput.name = 'code'
          codeInput.value = launch.code
          form.append(codeInput)
          popupDocument.body.append(form)
          form.submit()
        }
      } else {
        const popupDocument = operation.popup.document
        const link = popupDocument.createElement('a')
        link.href = destination.href
        link.referrerPolicy = 'no-referrer'
        popupDocument.body.append(link)
        link.click()
      }
      operation.popup = null
    }
  } catch (error) {
    operation.popup?.close()
    if (error?.status === 401) return
    if (entryRequest !== operation) return
    if (auth.token !== operation.token) return
    const messages = {
      403: '当前账号已无权访问这项服务。',
      404: '这项服务已下线或不存在。',
    }
    entryError.value = timedOut
      ? '服务入口核验超时，请重试。'
      : messages[error?.status] || error?.message || '服务入口暂时取不到，请重试。'
    if ([403, 404, 409].includes(error?.status)) {
      loadServices()
    } else {
      entryRetryCode.value = code
    }
  } finally {
    window.clearTimeout(timer)
    operation.popup?.close()
    if (entryRequest === operation) {
      entryPendingCode.value = ''
      entryRequest = null
    }
  }
}

function cancelServiceRequests() {
  servicesRequest?.abort()
  servicesRequest = null
  servicesLoading.value = false
  entryRequest?.controller.abort()
  entryRequest?.popup?.close()
  entryRequest = null
  entryPendingCode.value = ''
}

function goLogin() {
  router.push({ name: 'login', query: { redirect: '/' } })
}

function onAccountClick() {
  if (!isAuthenticated.value) {
    authOpen.value = false
    goLogin()
    return
  }
  authOpen.value = !authOpen.value
}

async function onQuit() {
  if (auth.loggingOut) return
  await auth.logout()
  authOpen.value = false
  router.replace({ name: 'login' })
}

function onGlobalPointerDown(event) {
  if (authOpen.value && !indexEl.value?.contains(event.target)) authOpen.value = false
}

function onKey(event) {
  if (imagePreviewOpen.value || event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey) return
  if (event.key === 'Escape') {
    if (authOpen.value) {
      authOpen.value = false
      accountButton.value?.focus()
    }
    return
  }
  if (['ArrowDown', 'ArrowUp', 'PageDown', 'PageUp', ' '].includes(event.key)
    && event.target?.closest?.('button, a, input, textarea, select, [contenteditable="true"]')) return
  if (['ArrowDown', 'PageDown', ' '].includes(event.key) && canScrollInside(event.target, 1)) return
  if (['ArrowUp', 'PageUp'].includes(event.key) && canScrollInside(event.target, -1)) return
  // 面板打开时不让方向键翻屏，避免焦点跑到面板里的按钮上还触发翻页
  if (authOpen.value && ['ArrowDown', 'ArrowUp', 'PageDown', 'PageUp', ' '].includes(event.key)) return
  if (event.key === 'ArrowDown' || event.key === 'PageDown' || event.key === ' ') {
    event.preventDefault()
    goNext()
  } else if (event.key === 'ArrowUp' || event.key === 'PageUp') {
    event.preventDefault()
    goPrev()
  } else if (event.key === 'm' || event.key === 'M') {
    toggleMusic()
  }
}

watch(() => auth.token, () => {
  cancelServiceRequests()
  servicesLoaded = false
  services.value = []
  servicesError.value = ''
  entryError.value = ''
  entryRetryCode.value = ''
  svcPage.value = 0
  if (isAuthenticated.value && visitedPages.value.has(1)) loadServices()
})

watch(page, (current) => {
  if (current === 1) loadServices()
}, { immediate: true })

watch(() => route.name === 'home' && route.query.screen === 'services', (showServices) => {
  if (showServices && page.value !== 1) selectPage(1)
})

onMounted(() => {
  reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  window.addEventListener('keydown', onKey)
  window.addEventListener('pointerdown', onGlobalPointerDown)
  // 整屏翻页不该有原生滚动条：把页面顶回原点，防止刷新后带着旧偏移
  window.scrollTo(0, 0)
  if (auth.token && !auth.user) {
    void auth.ensureUser().catch(() => {})
  }
})

onBeforeUnmount(() => {
  disposed = true
  cancelServiceRequests()
  window.removeEventListener('keydown', onKey)
  window.removeEventListener('pointerdown', onGlobalPointerDown)
  window.clearTimeout(wheelTimer)
  window.cancelAnimationFrame(animId)
  window.cancelAnimationFrame(fadeId)
  audioEl.value?.pause()
})
</script>

<style scoped>
/* 空、孤独：只用一张画面、一根细线、一句话撑起两屏 */
.home {
  --paper: #fbf2df;
  --ink: #3e2e22;
  --ink-soft: rgba(62, 46, 34, 0.67);
  --line: rgba(62, 46, 34, 0.16);
  --index-inset-right: max(clamp(20px, 5vw, 72px), var(--safe-right));
  --index-account-max: 130px;
  --w0: 42vw;
  --h0: 58vh;
  --z0: 1.35;

  position: relative;
  height: 100vh;
  height: 100svh;
  overflow: hidden;
  background: var(--paper);
  color: var(--ink);
  font-family: var(--font-serif);
  overscroll-behavior: none;
  /* 禁止纵向拖动翻页交给浏览器，但保留双指缩放；屏内滚动区自己写 pan-y */
  touch-action: pan-y pinch-zoom;
}

/* 两屏叠成一列，靠 translate 整屏推进；一屏一停，没有中间态 */
.deck {
  height: 100%;
  transform: translateY(calc(var(--i, 0) * -100%));
  transition: transform 900ms cubic-bezier(0.65, 0, 0.35, 1);
}

@media (hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference) {
  .home.hide-cursor,
  .home.hide-cursor * {
    cursor: none;
  }
}

/* ---------- 第一屏 ---------- */

.stage {
  position: relative;
  height: 100%;
  display: grid;
  place-items: center;
  overflow: hidden;
  overflow: clip;
}

.frame {
  position: relative;
  margin: 0;
  width: calc(var(--w0) + (100vw - var(--w0)) * var(--p));
  height: calc(var(--h0) + (100vh - var(--h0)) * var(--p));
  height: calc(var(--h0) + (100svh - var(--h0)) * var(--p));
  border-radius: calc(26px * (1 - var(--p)));
  overflow: hidden;
  background: var(--paper);
  box-shadow: 0 30px 90px -50px rgba(62, 46, 34, calc(0.5 * (1 - var(--p))));
  will-change: width, height, border-radius;
}

.frame__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 63% 46%;
  transform: scale(calc(var(--z0) - (var(--z0) - 1) * var(--p)));
  transform-origin: 63% 46%;
  will-change: transform;
}

/* 展开到满屏后压一层米色，让左下角的问候读得清 */
.frame::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: linear-gradient(
    to top,
    rgba(251, 242, 223, 0.92) 0%,
    rgba(251, 242, 223, 0.3) 34%,
    rgba(251, 242, 223, 0) 62%
  );
  opacity: calc(var(--p) * 0.95);
}

.brand {
  position: absolute;
  inset: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  align-content: center;
  padding-inline: clamp(8px, 3vw, 24px);
  margin: 0;
  font-size: clamp(24px, 1.9vw, 30px);
  font-weight: 300;
  line-height: 1.35;
  letter-spacing: 0.52em;
  text-align: center;
  text-transform: uppercase;
  color: rgba(62, 46, 34, 0.82);
  opacity: calc(1 - var(--p) * 2.4);
}

.hint {
  position: absolute;
  bottom: clamp(24px, 6vh, 56px);
  left: 50%;
  transform: translateX(-50%);
  display: grid;
  justify-items: center;
  gap: 10px;
  margin: 0;
  font-size: 11px;
  letter-spacing: 0.42em;
  text-indent: 0.42em;
  color: rgba(62, 46, 34, 0.64);
  opacity: calc(1 - var(--p) * 4);
}

.hint__line {
  width: 1px;
  height: 28px;
  background: linear-gradient(to bottom, rgba(62, 46, 34, 0), rgba(62, 46, 34, 0.32));
}

.greet {
  position: absolute;
  left: clamp(20px, 8vw, 128px);
  bottom: clamp(64px, 15vh, 150px);
  display: grid;
  gap: 14px;
  max-width: min(560px, 72vw);
  opacity: calc((var(--p) - 0.62) / 0.28);
  transform: translateY(calc(18px * (1 - var(--p))));
}

.greet__h {
  margin: 0;
  font-size: clamp(26px, 3.4vw, 46px);
  font-weight: 300;
  letter-spacing: 0.06em;
  line-height: 1.3;
}

.greet__p {
  margin: 0;
  font-size: clamp(13px, 1.05vw, 15px);
  font-weight: 300;
  letter-spacing: 0.16em;
  color: rgba(62, 46, 34, 0.62);
}

/* ---------- 第二屏起：通用版式 ---------- */

.rest {
  position: relative;
  height: 100%;
  /* 大号数字会溢出下缘，裁在本屏内，别渗到下一屏 */
  overflow: hidden;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: max(18vh, var(--safe-top)) max(clamp(20px, 8vw, 128px), var(--safe-right))
    max(clamp(24px, 6vh, 56px), var(--safe-bottom)) max(clamp(20px, 8vw, 128px), var(--safe-left));
}

/* 巨大的屏幕号，压到几乎看不见，只负责撑住版面重量。
   整块留在屏内，不裁边——之前 bottom 取负值会被切掉一截。 */
.ghost {
  position: absolute;
  left: 4vw;
  bottom: 4vh;
  z-index: 0;
  font-size: clamp(110px, 17vw, 250px);
  line-height: 1;
  letter-spacing: -0.03em;
  color: rgba(62, 46, 34, 0.05);
  pointer-events: none;
  user-select: none;
}

/* 第二屏左下角那块空地方有限，单独收一号，避免压住列表末行 */
.ghost--left {
  left: 3vw;
  bottom: 2vh;
  font-size: clamp(92px, 11.5vw, 168px);
}

/* 关于屏右侧是空的，把数字挪过去，别压住文字 */
.rest--about .ghost {
  left: auto;
  right: 4vw;
  bottom: 12vh;
}

/* 关于、碎碎念两屏：内容自己带内边距与滚动，section 只负责给满高度 */
.rest--author,
.rest--journal {
  padding-block: 0 var(--safe-bottom);
  justify-content: stretch;
}

/* 关于、碎碎念两屏的底图：压成淡墨，正片叠底融进纸色，不抢正文 */
.screenbg {
  position: absolute;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  background-position: center;
  background-size: cover;
  background-repeat: no-repeat;
  /* 暂时用原图：正片叠底把图自带纸色融进底，等手改的图换上来再调 */
  opacity: 0.34;
  mix-blend-mode: multiply;
  /* 压低对比度：线条从墨黑变铅笔灰。brightness 1.4 是把底图提亮回纸色，
     否则 multiply 正片叠底会把整屏压灰（实测 236,227,209 vs 纸色 251,242,223） */
  filter: saturate(0.8) contrast(0.5) brightness(1.4);
}

/* 关于屏两栏都是字，底图只当纸纹，压到最淡 */
.rest--author .screenbg {
  opacity: 0.26;
}

/* 碎碎念屏：左侧正文区压纸色，右侧留给书桌线稿，避免线稿穿过正文 */
.rest--journal::after {
  content: '';
  position: absolute;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  background:
    linear-gradient(
      90deg,
      rgba(251, 242, 223, 0.96) 0%,
      rgba(251, 242, 223, 0.94) 60%,
      rgba(251, 242, 223, 0.86) 72%,
      rgba(251, 242, 223, 0.45) 84%,
      rgba(251, 242, 223, 0) 95%
    ),
    linear-gradient(180deg, rgba(251, 242, 223, 0.3) 0%, transparent 24%);
}

/* 关于、碎碎念两屏内容长，大号数字会压住正文，单独收小并挪到右下角外缘 */
.rest--author .ghost,
.rest--journal .ghost {
  right: 2vw;
  bottom: 14vh;
  font-size: clamp(72px, 9vw, 132px);
  z-index: 0;
}

.rest__body {
  position: relative;
  z-index: 1;
  display: grid;
  gap: clamp(18px, 2.6vh, 32px);
  justify-items: start;
}

.eyebrow {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin: 0;
  font-size: 11px;
  font-weight: 400;
  letter-spacing: 0.28em;
  color: rgba(62, 46, 34, 0.62);
}

.eyebrow__n {
  font-size: 10px;
  letter-spacing: 0.06em;
  opacity: 0.9;
}

.rest__rule {
  width: clamp(60px, 9vw, 120px);
  height: 1px;
  margin: 0;
  border: 0;
  background: var(--line);
}

.rest__note--dim {
  color: rgba(62, 46, 34, 0.6);
}

.rest__note {
  margin: 0;
  font-size: 16px;
  font-weight: 300;
  letter-spacing: 0.2em;
  color: rgba(62, 46, 34, 0.58);
}

/* ---------- 第二屏：服务 ---------- */

.services__art {
  position: absolute;
  right: 2%;
  bottom: 0;
  width: 54%;
  aspect-ratio: 16 / 9;
  height: auto;
  object-fit: contain;
  object-position: 100% 100%;
  opacity: 1;
  pointer-events: none;
  /* 图已在预处理时去掉纸色，只剩墨线，直接叠在纸底上，没有矩形边界 */
}

.rest--services {
  --service-list-width: min(46vw, 700px);
  --service-inset: max(clamp(20px, 8vw, 128px), var(--safe-left));
  --pager-width: clamp(var(--touch-target), 6.2vw, 72px);
  --pager-gap: clamp(6px, 0.9vw, 14px);
}

.rest--services.has-service-help {
  --service-list-width: calc(min(46vw, 700px) + var(--touch-target) + var(--sp-2));
}

.rest--services .rest__body {
  min-width: 0;
  min-height: 0;
  max-width: var(--service-list-width);
  overflow-y: auto;
  overscroll-behavior-y: contain;
}

.svc {
  width: 100%;
  max-height: 56vh;
  max-height: 56dvh;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  overscroll-behavior-y: contain;
  scrollbar-width: thin;
  scrollbar-color: var(--line) transparent;
  list-style: none;
}

.svc-feedback {
  display: grid;
  justify-items: start;
  gap: 12px;
}

.svc-feedback__text {
  margin: 0;
  font-size: 13px;
  letter-spacing: 0.08em;
  line-height: 1.8;
  color: var(--ink-soft);
  overflow-wrap: anywhere;
}

.svc__btn:disabled {
  cursor: default;
}

.svc__btn.is-preparing {
  opacity: 0.42;
  cursor: default;
}

.svc__row {
  border-top: 1px solid var(--line);
}

.svc__row:last-child {
  border-bottom: 1px solid var(--line);
}

.has-service-help .svc__row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) var(--touch-target);
  align-items: center;
  gap: var(--sp-2);
}

.svc__help {
  display: grid;
  width: var(--touch-target);
  min-height: var(--touch-target);
  place-items: center;
  color: var(--ink);
  text-decoration: none;
}

.svc__help span {
  display: grid;
  width: 27px;
  height: 27px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: 50%;
  font-size: 15px;
  line-height: 1;
  transition: background-color var(--dur-fast) ease, border-color var(--dur-fast) ease;
}

.svc__help:is(:hover, :focus-visible, :active) span {
  border-color: currentColor;
  background-color: rgba(62, 46, 34, 0.06);
}

.svc__help:focus-visible {
  border-radius: 50%;
  outline-offset: -3px;
}

.svc__btn {
  display: grid;
  grid-template-columns: 22px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: clamp(8px, 1.2vw, 18px);
  width: 100%;
  min-height: var(--touch-target);
  padding: clamp(9px, 2.1dvh, 20px) 2px;
  border: 0;
  background: none;
  font: inherit;
  color: inherit;
  text-align: left;
  transition:
    padding-left 260ms cubic-bezier(0.65, 0, 0.35, 1),
    color 200ms ease;
}

.svc__btn:hover:not(:disabled),
.svc__btn:focus-visible {
  padding-left: 10px;
}

.svc__cat {
  display: grid;
  place-items: center;
  font-size: 11px;
  letter-spacing: 0.06em;
  color: rgba(62, 46, 34, 0.62);
}

.svc__cat svg {
  width: 15px;
  height: 15px;
}

.svc__action {
  font-size: 13px;
  color: var(--ink-soft);
}

.svc__name {
  font-size: 19px;
  letter-spacing: 0.05em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.svc__desc {
  max-width: min(26ch, 18vw);
  font-size: 13px;
  letter-spacing: 0.06em;
  color: rgba(62, 46, 34, 0.64);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ---------- 第二屏：翻页条 ---------- */

.pager__btn {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  z-index: 3;
  display: grid;
  place-items: center;
  align-content: center;
  gap: 16px;
  width: var(--pager-width);
  height: clamp(200px, 36dvh, 300px);
  padding: 0;
  border: 1px solid var(--line);
  background: rgba(251, 242, 223, 0.5);
  color: var(--ink-soft);
  transition:
    color 240ms ease,
    border-color 240ms ease,
    background-color 240ms ease;
}

.pager__btn--prev {
  left: max(6px, calc(var(--service-inset) - var(--pager-width) - var(--pager-gap)));
}

.pager__btn--next {
  left: calc(var(--service-inset) + var(--service-list-width) + var(--pager-gap));
}

.pager__chev {
  font-size: 28px;
  line-height: 1;
  transform: translateY(-1px);
}

.pager__i {
  font-size: 12px;
  letter-spacing: 0.14em;
  writing-mode: vertical-rl;
}

.pager__btn:hover:not(:disabled),
.pager__btn:focus-visible:not(:disabled) {
  color: rgba(62, 46, 34, 0.88);
  border-color: rgba(62, 46, 34, 0.3);
  background: rgba(251, 242, 223, 0.6);
}

.pager__btn:disabled {
  opacity: 0.4;
  cursor: default;
}

/* 右上角圆形声音按钮：默认关闭，点一下开始播 */
.sound {
  position: fixed;
  top: calc(var(--safe-top) + clamp(16px, 2.6vw, 30px));
  right: max(var(--safe-right), clamp(16px, 2.6vw, 30px));
  z-index: 6;
  display: grid;
  place-items: center;
  width: var(--touch-target);
  height: var(--touch-target);
  padding: 0;
  border: 1px solid rgba(62, 46, 34, 0.16);
  border-radius: 50%;
  background: rgba(251, 242, 223, 0.5);
  color: rgba(62, 46, 34, 0.64);
  backdrop-filter: blur(3px);
  transition:
    color 200ms ease,
    border-color 200ms ease,
    background-color 200ms ease;
}

.sound:hover:not(:disabled),
.sound:focus-visible {
  color: rgba(62, 46, 34, 0.82);
  border-color: rgba(62, 46, 34, 0.3);
  background: rgba(251, 242, 223, 0.72);
}

.sound.is-on {
  color: rgba(62, 46, 34, 0.86);
  border-color: rgba(62, 46, 34, 0.26);
}

.sound svg {
  width: 18px;
  height: 18px;
}

.sound:active:not(:disabled) {
  transform: scale(0.96);
}

.sound:disabled {
  opacity: 0.6;
}

/* 屏索引：右侧竖排，当前项实、其余虚 */
.index {
  position: absolute;
  top: calc(var(--safe-top) + clamp(92px, 11vh, 118px));
  right: var(--index-inset-right);
  bottom: auto;
  z-index: 3;
  display: grid;
  gap: 16px;
  justify-items: start;
}

.index__item {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 2px 0;
  border: 0;
  background: none;
  font: inherit;
  font-size: 13px;
  letter-spacing: 0.18em;
  color: var(--ink-soft);
  transition: color 220ms ease;
}

.index__item:hover,
.index__item:focus-visible,
.index__item.is-on {
  color: rgba(62, 46, 34, 0.88);
}

.index__no {
  font-size: 9px;
  letter-spacing: 0.08em;
  opacity: 0.7;
}

/* 末项不是页面：用一条与「04 碎碎念」等宽的上边框隔开，名字在线下方居中 */
.index__account {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  justify-self: stretch;
  min-width: 0;
  max-width: var(--index-account-max);
  margin-top: 2px;
  padding: 8px 0;
  border: 0;
  border-top: 1px solid var(--line);
  background: none;
  font: inherit;
  font-size: 11px;
  letter-spacing: 0.12em;
  color: var(--ink-soft);
  transition: color 200ms ease;
}

.index__account:hover,
.index__account:focus-visible,
.index__account.is-on {
  color: rgba(62, 46, 34, 0.88);
}

.index__account .label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 账户面板贴着索引，不遮着页面项；层级压过音乐按钮 */
.acct-pop {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  z-index: 7;
  display: grid;
  gap: 8px;
  width: max-content;
  min-width: 190px;
  max-width: min(72vw, 260px);
  max-height: min(48vh, 260px);
  max-height: min(48svh, 260px);
  overflow: auto;
  padding: 16px 18px;
  border: 1px solid rgba(62, 46, 34, 0.16);
  border-radius: 3px;
  background: rgba(251, 242, 223, 0.96);
  box-shadow: 0 16px 40px -24px rgba(62, 46, 34, 0.45);
  backdrop-filter: blur(4px);
}

.acct-pop__name {
  margin: 0;
  font-size: 15px;
  letter-spacing: 0.1em;
  color: var(--ink);
  overflow-wrap: anywhere;
}

.acct-pop__meta {
  margin: 0;
  font-size: 11px;
  letter-spacing: 0.08em;
  color: rgba(62, 46, 34, 0.55);
  overflow-wrap: anywhere;
}

.acct-pop__meta--dim {
  color: rgba(62, 46, 34, 0.62);
}

.acct-pop__quit {
  justify-self: start;
  min-width: var(--touch-target);
  min-height: var(--touch-target);
  margin-top: 4px;
  padding: 5px 0;
  border: 0;
  border-bottom: 1px solid rgba(62, 46, 34, 0.24);
  background: none;
  font: inherit;
  font-size: 11px;
  letter-spacing: 0.18em;
  color: rgba(62, 46, 34, 0.62);
}

.acct-pop__quit:hover:not(:disabled),
.acct-pop__quit:focus-visible {
  color: var(--ink);
  border-bottom-color: var(--ink);
}

@media (max-width: 899px), (pointer: coarse) {
  .index__item,
  .index__account,
  .pager__btn {
    min-width: var(--touch-target);
    min-height: var(--touch-target);
  }
}

@media (min-width: 721px) and (max-width: 850px) {
  .brand {
    letter-spacing: 0.3em;
  }
}

@media (min-width: 721px) and (max-width: 900px) {
  .rest--author {
    padding-right: max(154px, var(--safe-right));
  }
}

@media (min-width: 721px) {
  .rest--journal {
    padding-inline-end: calc(var(--index-inset-right) + var(--index-account-max) + var(--sp-3));
  }
}

/* ---------- 窄屏：画框更宽更矮，文字缩一档 ---------- */

@media (max-width: 720px) {
  .home {
    --w0: 78vw;
    --h0: 46vh;
    --z0: 1.12;
  }

  .frame {
    border-radius: calc(18px * (1 - var(--p)));
  }

  /* 竖屏裁得更狠：把取景中心右移，保证小屋始终在画面里 */
  .frame__img {
    object-position: 72% 46%;
    transform-origin: 72% 46%;
  }

  .brand {
    inset: 42% 0 auto;
    padding-inline: calc(4.5% + 0.52em) 4.5%;
    font-size: clamp(8px, calc(var(--w0) * 0.056), 30px);
    transform: translateY(-50%);
  }

  .greet {
    left: 24px;
    bottom: 16vh;
  }

  .rest--services {
    padding-top: max(14vh, calc(128px + var(--safe-top)));
    padding-top: max(14svh, calc(128px + var(--safe-top)));
  }

  .rest--author,
  .rest--journal {
    padding-top: calc(124px + var(--safe-top));
  }

  .rest--journal::after {
    background: linear-gradient(
      180deg,
      rgba(251, 242, 223, 0.96) 0%,
      rgba(251, 242, 223, 0.92) 60%,
      rgba(251, 242, 223, 0.86) 100%
    );
  }

  .services__art {
    right: 0;
    bottom: 4vh;
    width: 100%;
    aspect-ratio: 16 / 9;
    height: auto;
    object-position: 100% 100%;
  }

  .rest--services .rest__body {
    flex: 1 1 auto;
    max-width: 100%;
    width: 100%;
  }

  .svc {
    max-height: none;
    overflow-y: visible;
    overscroll-behavior-y: auto;
  }

  .svc__desc {
    display: none;
  }

  /* 手机端不设服务翻页（用户 2026-12-14 明确要求），整组隐藏 */
  .pager {
    display: none;
  }

  .ghost {
    display: none;
  }

  .svc__btn {
    grid-template-columns: 18px minmax(0, 1fr) auto;
    gap: 14px;
    padding: 13px 2px;
  }

  .svc__name {
    font-size: 16px;
  }

  /* 手机上横排一行，只留名字，避免压到内容 */
  .index {
    top: calc(68px + var(--safe-top));
    right: max(16px, var(--safe-right));
    left: max(16px, var(--safe-left));
    display: flex;
    flex-direction: row;
    align-items: center;
    justify-content: flex-end;
    gap: clamp(4px, 2vw, 12px);
  }

  .index__item {
    justify-content: center;
    font-size: 11px;
    letter-spacing: 0.16em;
  }

  .index__no {
    display: none;
  }

  /* 手机上横排，上边框和留白都收掉，靠索引间距分隔 */
  .index__account {
    margin-top: 0;
    padding: 0;
    max-width: min(28vw, var(--index-account-max));
    border-top: 0;
    font-size: 10px;
  }

  .acct-pop {
    right: 0;
    min-width: 164px;
    max-width: 100%;
    padding: 14px 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .deck {
    transition-duration: 1ms;
  }

  .frame,
  .frame__img {
    will-change: auto;
  }
}
</style>
