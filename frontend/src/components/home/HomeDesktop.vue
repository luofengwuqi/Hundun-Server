<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import logoUrl from '@/assets/brand/logo.svg'
import SealStamp from '@/components/SealStamp.vue'
import AppButton from '@/components/ui/AppButton.vue'

/**
 * 桌面首页：左 5/12 常驻品牌场，右 7/12 独立滚动服务索引。
 * 只接收 useHomeData 的数据，不自己取数。
 */
const props = defineProps({
  buildLabel: { type: String, default: 'v0.1' },
  displayName: { type: String, default: '' },
  identityCodes: { type: String, default: 'GUEST' },
  identityLabels: { type: Array, default: () => [] },
  identityText: { type: String, default: '' },
  greeting: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  loadError: { type: String, default: '' },
  servicesLoading: { type: Boolean, default: false },
  servicesError: { type: String, default: '' },
  opening: { type: String, default: '' },
  groups: { type: Array, default: () => [] },
  total: { type: Number, default: 0 },
  onlineCount: { type: Number, default: 0 },
  preparingCount: { type: Number, default: 0 },
  footerCount: { type: String, default: '' },
  year: { type: Number, default: new Date().getFullYear() },
  signingOut: { type: Boolean, default: false },
})

const emit = defineEmits(['open', 'retry-me', 'retry-services', 'logout'])

const pane = ref(null)
const ready = ref(false)
const displayTotal = ref(0)
let reduce = false
let io = null
let countRaf = 0
let scrollTicking = false
let moveTicking = false
let revealTimer = 0

const pad = (value) => String(Number(value) || 0).padStart(2, '0')

const pending = computed(() => props.loading || props.servicesLoading)
const numberText = computed(() => (pending.value ? '—' : pad(displayTotal.value)))
const hello = computed(() =>
  props.displayName ? `${props.greeting}，${props.displayName}。` : `${props.greeting}。`,
)

const STATUS = {
  online: { label: '在线', tone: 'online' },
  preparing: { label: '筹备中', tone: 'warn' },
  offline: { label: '未上线', tone: 'offline' },
}

function statusOf(service) {
  return STATUS[String(service?.status || '').toLowerCase()] || {
    label: '状态未知',
    tone: 'offline',
  }
}

function categoryOf(service) {
  return String(service?.category || 'unknown').toLowerCase()
}

function descriptionOf(service) {
  return String(service?.description || '').trim() || '暂无简介'
}

function rowLabel(service) {
  return `打开 ${service.code} ${service.name}：${descriptionOf(service)}（${statusOf(service).label}）`
}

function animateCount(target) {
  cancelAnimationFrame(countRaf)
  if (reduce) {
    displayTotal.value = target
    return
  }
  const from = displayTotal.value
  const start = performance.now()
  const duration = 760
  const tick = (now) => {
    const progress = Math.min(1, (now - start) / duration)
    const eased = 1 - Math.pow(1 - progress, 3)
    displayTotal.value = Math.round(from + (target - from) * eased)
    if (progress < 1) countRaf = requestAnimationFrame(tick)
  }
  countRaf = requestAnimationFrame(tick)
}

function markAllVisible() {
  pane.value?.querySelectorAll('[data-reveal]').forEach((el) => el.classList.add('is-in'))
}

function observeRows() {
  const host = pane.value
  if (!host) return
  const rows = host.querySelectorAll('[data-reveal]')
  if (reduce) {
    rows.forEach((el) => el.classList.add('is-in'))
    return
  }
  if (!io) {
    io = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue
          entry.target.classList.add('is-in')
          io.unobserve(entry.target)
        }
      },
      { root: host, threshold: 0.12, rootMargin: '0px 0px -6% 0px' },
    )
  }
  rows.forEach((el) => {
    if (!el.classList.contains('is-in')) io.observe(el)
  })
  // 兜底：整页截图 / 用户快速滚动时不让内容长期停留在透明态。
  window.clearTimeout(revealTimer)
  revealTimer = window.setTimeout(markAllVisible, 900)
}

function handleScroll() {
  if (reduce || scrollTicking) return
  scrollTicking = true
  requestAnimationFrame(() => {
    scrollTicking = false
    const host = pane.value
    if (!host) return
    const hostTop = host.getBoundingClientRect().top
    const height = host.clientHeight || 1
    host.querySelectorAll('[data-group]').forEach((group) => {
      const head = group.querySelector('.ghead')
      if (!head) return
      const top = group.getBoundingClientRect().top - hostTop
      const progress = Math.max(0, Math.min(1, top / height))
      head.style.setProperty('--parallax', `${((progress - 0.5) * 64).toFixed(1)}px`)
    })
  })
}

function handleMove(event) {
  if (reduce || moveTicking) return
  const host = pane.value
  if (!host) return
  moveTicking = true
  const { clientX, clientY } = event
  requestAnimationFrame(() => {
    moveTicking = false
    const rect = host.getBoundingClientRect()
    host.style.setProperty('--mx', `${clientX - rect.left}px`)
    host.style.setProperty('--my', `${clientY - rect.top}px`)
    host.style.setProperty('--glow', '1')
  })
}

function handleLeave() {
  pane.value?.style.setProperty('--glow', '0')
}

watch(
  () => props.total,
  (value) => {
    if (!props.servicesLoading) animateCount(value)
  },
)

watch(
  () => props.servicesLoading,
  (value) => {
    if (value) {
      cancelAnimationFrame(countRaf)
      displayTotal.value = 0
    }
  },
)

watch(
  () => props.groups,
  () => nextTick(observeRows),
)

onMounted(() => {
  reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  nextTick(() => {
    ready.value = true
    observeRows()
    handleScroll()
  })
})

onBeforeUnmount(() => {
  cancelAnimationFrame(countRaf)
  window.clearTimeout(revealTimer)
  io?.disconnect()
})
</script>

<template>
  <div class="desk">
    <a class="skip" href="#desktop-index">跳到服务列表</a>

    <aside class="brand" aria-labelledby="desk-title">
      <header class="brand__top">
        <RouterLink class="brand__mark" :to="{ name: 'home' }" aria-label="Hundun Server 首页">
          <img class="brand__logo" :src="logoUrl" alt="" width="56" height="28" />
          <span class="brand__wordmark">HUNDUN<br />SERVER</span>
        </RouterLink>

        <div class="brand__user">
          <span v-if="loading" class="chip chip--muted">核对身份…</span>
          <template v-else>
            <span v-for="identity in identityLabels" :key="identity" class="chip">
              {{ identity }}
            </span>
          </template>
          <span class="brand__name" :title="displayName">
            {{ loading && !displayName ? '…' : displayName || '访客' }}
          </span>
          <span class="brand__divider" aria-hidden="true" />
          <button
            type="button"
            class="brand__logout"
            :disabled="signingOut"
            @click="emit('logout')"
          >
            {{ signingOut ? '退出中…' : '退出' }}
          </button>
        </div>
      </header>

      <div class="brand__core">
        <p class="brand__eyebrow"><span class="brand__spark" aria-hidden="true" /> SELF-HOSTED / SERVICE DIRECTORY</p>

        <p class="brand__hello">{{ hello }}</p>

        <h1 id="desk-title" class="brand__title">
          <span class="brand__cn">馄饨</span>
          <span class="brand__en">SERVER</span>
        </h1>

        <div class="brand__count">
          <span class="brand__num" aria-hidden="true">{{ numberText }}</span>
          <span class="brand__num-label">
            个入口
            <em>ENTRIES</em>
          </span>
          <span class="sr-only">当前可见 {{ total }} 个服务入口</span>
        </div>

        <p class="brand__meta">
          {{ identityCodes }} · {{ pad(onlineCount) }} ONLINE · {{ pad(preparingCount) }} SOON
        </p>

        <p class="brand__lede">按你的身份开门。没有授权的服务，不在这份目录里。</p>

        <div v-if="groups.length" class="brand__cats" aria-label="分类计数">
          <span
            v-for="group in groups"
            :key="group.key"
            class="bcat"
            :class="`bcat--${String(group.key || 'x').toLowerCase()}`"
          >
            <b>{{ group.key }}</b>
            <span>{{ group.label }}</span>
            <i>{{ pad(group.items.length) }}</i>
          </span>
        </div>

        <p v-if="loadError" class="brand__alert" role="alert">
          <span>{{ loadError }}</span>
          <button type="button" class="brand__retry" @click="emit('retry-me')">重试</button>
        </p>
      </div>

      <footer class="brand__foot">
        <div class="brand__seal">
          <SealStamp />
          <span class="brand__seal-text">馄饨制造<br />{{ year }}</span>
        </div>
        <p class="brand__build">{{ buildLabel }} · 身份实时校验</p>
      </footer>
    </aside>

    <main
      id="desktop-index"
      ref="pane"
      class="pane"
      :data-ready="ready ? 'true' : null"
      tabindex="-1"
      @scroll.passive="handleScroll"
      @mousemove.passive="handleMove"
      @mouseleave="handleLeave"
    >
      <div class="pane__glow" aria-hidden="true" />

      <div class="pane__inner">
        <header class="pane__head">
          <div>
            <p class="pane__kicker">SERVICE INDEX</p>
            <h2 class="pane__title">服务索引</h2>
          </div>
          <p class="pane__hint">
            <span>{{ servicesLoading ? '正在取服务清单…' : servicesError ? '清单未取到' : `共 ${pad(total)} 个` }}</span>
            <span v-if="!servicesError && !servicesLoading && total > 0" class="pane__hint-extra">
              / 点击整行打开
            </span>
          </p>
        </header>

        <div v-if="servicesLoading" class="skeleton" aria-hidden="true">
          <p class="sr-only" role="status">正在取服务清单…</p>
          <div v-for="group in 2" :key="group" class="sk-group">
            <div class="sk-head">
              <span class="sk sk--letter" />
              <span class="sk sk--title" />
              <span class="sk sk--count" />
            </div>
            <div v-for="row in 3" :key="row" class="sk-row">
              <span class="sk sk--code" />
              <span class="sk sk--name" />
              <span class="sk sk--status" />
            </div>
          </div>
        </div>

        <div v-else-if="servicesError" class="state" role="alert">
          <p class="state__title">服务清单没取到</p>
          <p class="state__copy">{{ servicesError }}</p>
          <AppButton variant="secondary" @click="emit('retry-services')">再试一次</AppButton>
        </div>

        <div v-else-if="groups.length === 0" class="state state--empty">
          <svg class="state__art" viewBox="0 0 148 104" fill="none" aria-hidden="true" focusable="false">
            <path class="a-line" d="M10 88c20-4 38-5 62-4 26 1 44 4 66 2" stroke-width="1.5" stroke-linecap="round" />
            <path class="a-frame" d="M38 84V34a4 4 0 0 1 4-4h64a4 4 0 0 1 4 4v50" stroke-width="1.5" stroke-dasharray="4 6" stroke-linecap="round" />
            <path class="a-door" d="M54 84V48h40v36" stroke-width="1.8" stroke-linejoin="round" />
            <circle class="a-dot" cx="86" cy="67" r="2" />
            <path class="a-wave" d="M28 38c5-7 11-9 17-7" stroke-width="1.6" stroke-linecap="round" />
          </svg>
          <p class="state__title">这里还没有你能看的服务。</p>
          <p class="state__copy">找管理员给你开通，或者过一会儿再来看看。</p>
        </div>

        <div v-else class="groups">
          <section
            v-for="(group, groupIndex) in groups"
            :key="group.key"
            class="group"
            data-group
            :aria-labelledby="`desk-group-${group.key || 'unknown'}`"
          >
            <header class="ghead">
              <span class="gletter" aria-hidden="true">{{ group.key || '·' }}</span>
              <h3 :id="`desk-group-${group.key || 'unknown'}`" class="gtitle">
                {{ group.label }}
                <span class="gtitle__en">{{ group.en }}</span>
              </h3>
              <span class="gcount">{{ pad(group.items.length) }}<i>个</i></span>
            </header>

            <ul class="slabs">
              <li
                v-for="(service, index) in group.items"
                :key="service.code"
                class="slab"
                :class="`slab--${categoryOf(service)}`"
                :style="{ '--i': Math.min(index, 9) }"
                data-reveal
              >
                <button
                  type="button"
                  class="slab__btn"
                  :disabled="opening === service.code"
                  :aria-busy="opening === service.code || undefined"
                  :aria-label="rowLabel(service)"
                  @click="emit('open', service)"
                >
                  <span class="slab__scan" aria-hidden="true" />
                  <span class="slab__code">{{ service.code }}</span>
                  <span class="slab__main">
                    <span class="slab__name">{{ service.name }}</span>
                    <span class="slab__desc">{{ descriptionOf(service) }}</span>
                  </span>
                  <span class="slab__status" :class="`slab__status--${statusOf(service).tone}`">
                    <i aria-hidden="true" />
                    {{ statusOf(service).label }}
                  </span>
                  <span class="slab__go">
                    {{ opening === service.code ? '打开中…' : '打开' }}
                    <b aria-hidden="true">↗</b>
                  </span>
                </button>
              </li>
            </ul>

            <div v-if="groupIndex < groups.length - 1" class="marquee" aria-hidden="true">
              <div class="marquee__track">
                <span v-for="n in 4" :key="n">SERVICE INDEX — 按身份生成 — 实时校验 —&nbsp;</span>
              </div>
            </div>
          </section>
        </div>

        <footer class="pane__foot">
          <p>{{ footerCount }}</p>
          <p class="pane__foot-mid">HUNDUN SERVER · SELF-HOSTED · {{ buildLabel }}</p>
        </footer>
      </div>
    </main>
  </div>
</template>

<style scoped>
/* ---------- 骨架 ---------- */
.desk {
  display: grid;
  grid-template-columns: minmax(0, 5fr) minmax(0, 7fr);
  height: 100dvh;
  overflow: hidden;
  background: var(--c-bg);
}

.skip {
  position: absolute;
  top: 8px;
  left: 8px;
  z-index: 100;
  padding: 8px 12px;
  border: 2px solid var(--c-ink);
  background: var(--c-card);
  color: var(--c-ink);
  font-size: var(--fs-micro);
  transform: translateY(-160%);
}

.skip:focus {
  transform: none;
}

/* ---------- 左栏：5/12 常驻品牌 ---------- */
.brand {
  position: sticky;
  top: 0;
  z-index: 5;
  display: flex;
  flex-direction: column;
  height: 100dvh;
  min-width: 0;
  padding: clamp(22px, 2.4vw, 36px) clamp(24px, 3.2vw, 48px) clamp(20px, 2.2vw, 32px);
  border-right: 2px solid var(--c-ink);
  background-color: var(--c-card);
  background-image: var(--texture-grain), var(--texture-paper);
  box-shadow: 7px 0 0 var(--c-primary);
}

.brand__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.brand__mark {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: var(--c-ink);
}

.brand__logo {
  display: block;
  width: auto;
  height: 30px;
}

.brand__wordmark {
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.18em;
  line-height: 1.35;
}

.brand__user {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.chip {
  padding: 1px 8px;
  border: 1.5px solid var(--c-primary);
  border-radius: var(--r-pill);
  background: var(--c-primary-soft);
  color: var(--c-primary-deep);
  font-size: 10px;
  letter-spacing: 0.05em;
  line-height: 1.6;
  white-space: nowrap;
}

.chip--muted {
  border-color: var(--c-line);
  background: transparent;
  color: var(--c-ink-3);
}

.brand__name {
  overflow: hidden;
  max-width: 12ch;
  color: var(--c-ink);
  font-size: var(--fs-micro);
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.brand__divider {
  width: 1px;
  height: 13px;
  background: var(--c-line);
}

.brand__logout {
  min-height: 34px;
  padding: 0 2px;
  border: 0;
  background: none;
  color: var(--c-ink-2);
  font-size: 12px;
  letter-spacing: 0.04em;
}

.brand__logout:hover:not(:disabled) {
  color: var(--c-primary);
}

.brand__logout:disabled {
  cursor: progress;
  opacity: 0.6;
}

.brand__core {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  min-height: 0;
  padding: clamp(18px, 3vh, 34px) 0;
}

.brand__eyebrow {
  display: flex;
  align-items: center;
  gap: 9px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.18em;
  line-height: 1.4;
}

.brand__spark {
  flex: none;
  width: 8px;
  height: 8px;
  background: var(--c-primary);
  box-shadow: 2px 2px 0 var(--c-ink);
  transform: rotate(45deg);
}

.brand__hello {
  margin-top: clamp(12px, 2vh, 20px);
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  font-weight: 500;
  letter-spacing: 0.01em;
  line-height: 1.4;
}

.brand__title {
  margin-top: 8px;
  font-weight: 900;
  letter-spacing: -0.06em;
  line-height: 0.84;
}

.brand__cn {
  display: block;
  color: var(--c-ink);
  font-size: clamp(52px, 5vw, 82px);
}

.brand__en {
  display: block;
  width: fit-content;
  color: var(--c-primary);
  font-size: clamp(42px, 4.2vw, 68px);
  letter-spacing: -0.055em;
  text-shadow: 3px 3px 0 var(--c-ink);
}

.brand__count {
  display: flex;
  align-items: flex-end;
  gap: 16px;
  margin-top: clamp(20px, 3.4vh, 38px);
  padding-top: clamp(14px, 2vh, 20px);
  border-top: 2px solid var(--c-ink);
}

.brand__num {
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: clamp(82px, 8.6vw, 138px);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.09em;
  line-height: 0.72;
}

.brand__num-label {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding-bottom: 4px;
  color: var(--c-ink);
  font-size: var(--fs-small);
  font-weight: 700;
  line-height: 1.2;
}

.brand__num-label em {
  color: var(--c-primary);
  font-family: var(--font-mono);
  font-size: 10px;
  font-style: normal;
  font-weight: 400;
  letter-spacing: 0.2em;
}

.brand__meta {
  margin-top: clamp(14px, 2vh, 20px);
  padding: 7px 10px;
  border: 1.5px solid var(--c-ink);
  background: var(--c-ink);
  color: var(--c-bg);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.14em;
  line-height: 1.5;
  white-space: nowrap;
}

.brand__lede {
  max-width: 26em;
  margin-top: 16px;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  line-height: 1.75;
}

.brand__cats {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-top: 18px;
}

.bcat {
  --cat-line: var(--c-line);
  --cat-ink: var(--c-ink-2);
  --cat-bg: var(--c-bg);

  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  padding: 4px 8px 5px;
  border: 2px solid var(--c-ink);
  background: var(--cat-bg);
  box-shadow: 3px 3px 0 var(--c-ink);
  color: var(--cat-ink);
  line-height: 1;
}

.bcat--a {
  --cat-ink: var(--c-a-ink);
  --cat-bg: var(--c-a-bg);
}

.bcat--s {
  --cat-ink: var(--c-s-ink);
  --cat-bg: var(--c-s-bg);
}

.bcat--o {
  --cat-ink: var(--c-o-ink);
  --cat-bg: var(--c-o-bg);
}

.bcat--f {
  --cat-ink: var(--c-f-ink);
  --cat-bg: var(--c-f-bg);
}

.bcat b {
  font-family: var(--font-mono);
  font-size: 13px;
  font-weight: 700;
}

.bcat span {
  font-size: 11px;
  font-weight: 600;
}

.bcat i {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 10px;
  font-style: normal;
}

.brand__alert {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  padding: 8px 10px;
  border: 2px solid var(--c-error);
  background: var(--c-primary-soft);
  color: var(--c-error);
  font-size: var(--fs-micro);
  line-height: 1.5;
}

.brand__retry {
  padding: 0;
  border: 0;
  background: none;
  color: var(--c-error);
  font-size: inherit;
  text-decoration: underline;
  text-underline-offset: 3px;
}

.brand__foot {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--c-line);
}

.brand__seal {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand__seal-text {
  color: var(--c-ink-3);
  font-size: 10px;
  letter-spacing: 0.08em;
  line-height: 1.5;
}

.brand__build {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.1em;
  text-align: right;
}

/* ---------- 右栏：7/12 独立滚动 ---------- */
.pane {
  position: relative;
  min-width: 0;
  height: 100dvh;
  overflow-y: auto;
  overflow-x: hidden;
  background: var(--c-bg);
  scrollbar-color: var(--c-ink-3) var(--c-bg);
  scrollbar-width: thin;
}

.pane:focus-visible {
  outline: none;
}

.pane__glow {
  position: sticky;
  top: 0;
  z-index: 0;
  height: 100vh;
  margin-bottom: -100vh;
  background: radial-gradient(
    260px circle at var(--mx, 55%) var(--my, 35%),
    rgba(195, 39, 43, 0.1),
    transparent 68%
  );
  opacity: var(--glow, 0);
  pointer-events: none;
  transition: opacity 0.24s var(--ease-out);
}

.pane__inner {
  position: relative;
  z-index: 1;
  padding: clamp(24px, 2.6vw, 40px) clamp(26px, 3.4vw, 56px) 0 clamp(26px, 3vw, 48px);
}

.pane__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding-bottom: 14px;
  border-bottom: 3px solid var(--c-ink);
}

.pane__kicker {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.26em;
  line-height: 1;
}

.pane__title {
  margin-top: 9px;
  color: var(--c-ink);
  font-size: clamp(26px, 2.6vw, 36px);
  font-weight: 900;
  letter-spacing: -0.03em;
  line-height: 1;
}

.pane__hint {
  flex: none;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.1em;
  line-height: 1.6;
  text-align: right;
}

.pane__hint-extra {
  color: var(--c-ink-3);
}

/* ---------- 分组 ---------- */
.groups {
  padding-top: 6px;
}

.group {
  position: relative;
}

.ghead {
  --parallax: 0px;
  position: sticky;
  top: 0;
  z-index: 6;
  display: grid;
  grid-template-columns: 68px minmax(0, 1fr) auto;
  gap: 14px;
  align-items: center;
  padding: 12px 0 10px;
  border-bottom: 2px solid var(--c-ink);
  background: var(--c-bg);
}

.gletter {
  display: block;
  color: transparent;
  font-size: 54px;
  font-weight: 900;
  letter-spacing: -0.06em;
  line-height: 0.8;
  -webkit-text-stroke: 2px var(--c-ink);
  opacity: 0.26;
  transform: translateY(var(--parallax));
  transition: transform 0.08s linear;
}

.gtitle {
  display: flex;
  align-items: baseline;
  gap: 10px;
  color: var(--c-ink);
  font-size: 20px;
  font-weight: 800;
  letter-spacing: 0.01em;
  line-height: 1.1;
}

.gtitle__en {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 400;
  letter-spacing: 0.2em;
}

.gcount {
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 15px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.04em;
}

.gcount i {
  margin-left: 4px;
  color: var(--c-ink-3);
  font-family: var(--font-sans);
  font-size: 10px;
  font-style: normal;
  font-weight: 400;
}

.slabs {
  margin: 0;
  padding: 16px 0 4px;
}

/* ---------- 服务块 ---------- */
.slab {
  --cat-line: var(--c-line);
  --cat-ink: var(--c-ink-2);
  --cat-bg: var(--c-bg);

  list-style: none;
}

.slab + .slab {
  margin-top: 10px;
}

.slab--a {
  --cat-line: var(--c-a-line);
  --cat-ink: var(--c-a-ink);
  --cat-bg: var(--c-a-bg);
}

.slab--s {
  --cat-line: var(--c-s-line);
  --cat-ink: var(--c-s-ink);
  --cat-bg: var(--c-s-bg);
}

.slab--o {
  --cat-line: var(--c-o-line);
  --cat-ink: var(--c-o-ink);
  --cat-bg: var(--c-o-bg);
}

.slab--f {
  --cat-line: var(--c-f-line);
  --cat-ink: var(--c-f-ink);
  --cat-bg: var(--c-f-bg);
}

.slab__btn {
  position: relative;
  display: grid;
  grid-template-columns: 58px minmax(0, 1fr) auto 74px;
  gap: 14px;
  align-items: center;
  width: 100%;
  min-height: 66px;
  padding: 12px 16px 12px 14px;
  overflow: hidden;
  border: 2px solid var(--c-ink);
  border-radius: 0;
  background: var(--c-card);
  box-shadow: 5px 5px 0 var(--c-ink);
  color: var(--c-ink);
  font: inherit;
  text-align: left;
  transition:
    transform 0.18s var(--ease-out),
    box-shadow 0.18s var(--ease-out);
}

.pane[data-ready="true"] .slab[data-reveal] {
  opacity: 0;
  transform: translateY(18px);
}

.pane[data-ready="true"] .slab[data-reveal].is-in {
  opacity: 1;
  transform: none;
  transition:
    opacity 0.52s var(--ease-out) calc(var(--i, 0) * 72ms),
    transform 0.52s var(--ease-out) calc(var(--i, 0) * 72ms);
}

.slab__scan {
  position: absolute;
  inset: 0;
  z-index: 0;
  background: var(--c-primary);
  transform: scaleX(0);
  transform-origin: left center;
  transition: transform 0.22s var(--ease-out);
}

.slab__code,
.slab__main,
.slab__status,
.slab__go {
  position: relative;
  z-index: 1;
}

.slab__code {
  justify-self: start;
  padding: 3px 7px;
  border: 2px solid var(--cat-line);
  background: var(--cat-bg);
  color: var(--cat-ink);
  font-family: var(--font-sans);
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 0.02em;
  line-height: 1.4;
  text-align: center;
  transition:
    background-color 0.2s var(--ease-out),
    border-color 0.2s var(--ease-out),
    color 0.2s var(--ease-out);
}

.slab__main {
  min-width: 0;
}

.slab__name {
  display: block;
  overflow: hidden;
  color: var(--c-ink);
  font-size: 19px;
  font-weight: 700;
  letter-spacing: 0.005em;
  line-height: 1.35;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color 0.2s var(--ease-out);
}

.slab__desc {
  display: block;
  overflow: hidden;
  margin-top: 2px;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color 0.2s var(--ease-out);
}

.slab__status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--c-ink-2);
  font-size: 11px;
  letter-spacing: 0.03em;
  white-space: nowrap;
  transition: color 0.2s var(--ease-out);
}

.slab__status i {
  width: 7px;
  height: 7px;
  border: 1px solid var(--c-ink);
  background: var(--c-ink-3);
}

.slab__status--online i {
  background: var(--c-success);
}

.slab__status--warn i {
  background: var(--c-warn);
}

.slab__go {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  justify-self: end;
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.1em;
  white-space: nowrap;
  transition: color 0.2s var(--ease-out);
}

.slab__go b {
  font-size: 15px;
  font-weight: 400;
  line-height: 1;
  transition: transform 0.2s var(--ease-out);
}

.slab__btn:disabled {
  cursor: progress;
  opacity: 0.62;
}

.slab__btn:focus-visible {
  outline: 3px solid var(--c-primary);
  outline-offset: 3px;
}

@media (hover: hover) {
  .slab__btn:hover {
    transform: translate(2px, 2px);
    box-shadow: 3px 3px 0 var(--c-ink);
  }

  .slab__btn:hover .slab__scan {
    transform: scaleX(1);
  }

  .slab__btn:hover .slab__name,
  .slab__btn:hover .slab__desc,
  .slab__btn:hover .slab__status,
  .slab__btn:hover .slab__go {
    color: var(--c-card);
  }

  .slab__btn:hover .slab__code {
    border-color: var(--c-card);
    background: transparent;
    color: var(--c-card);
  }

  .slab__btn:hover .slab__status i {
    border-color: var(--c-card);
    animation: dot-pulse 0.9s var(--ease-out) infinite;
  }

  .slab__btn:hover .slab__go b {
    transform: translate(3px, -3px);
  }
}

@keyframes dot-pulse {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgba(255, 248, 232, 0.65);
  }
  60% {
    box-shadow: 0 0 0 5px rgba(255, 248, 232, 0);
  }
}

/* ---------- 红色 marquee ---------- */
.marquee {
  position: relative;
  height: 24px;
  margin: 20px 0 6px;
  overflow: hidden;
  border-top: 2px solid var(--c-ink);
  border-bottom: 2px solid var(--c-ink);
  background: var(--c-primary);
}

.marquee__track {
  display: flex;
  width: max-content;
  align-items: center;
  height: 100%;
  color: var(--c-bg);
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.22em;
  white-space: nowrap;
  animation: marquee 30s linear infinite;
}

.marquee__track span {
  padding-right: 12px;
}

@keyframes marquee {
  to {
    transform: translateX(-50%);
  }
}

/* ---------- 骨架 ---------- */
.skeleton {
  padding-top: 18px;
}

.sk-group + .sk-group {
  margin-top: 40px;
}

.sk-head {
  display: grid;
  grid-template-columns: 62px 130px 40px;
  gap: 16px;
  align-items: center;
  padding: 6px 0 12px;
  border-bottom: 2px solid var(--c-ink);
}

.sk-row {
  display: grid;
  grid-template-columns: 58px minmax(0, 1fr) 54px;
  gap: 14px;
  align-items: center;
  min-height: 66px;
  margin-top: 10px;
  padding: 12px 16px;
  border: 2px solid var(--c-line);
  background: var(--c-card);
}

.sk {
  display: block;
  background: color-mix(in srgb, var(--c-line) 68%, var(--c-card));
  animation: sk-pulse 1.5s ease-in-out infinite;
}

.sk--letter {
  width: 42px;
  height: 34px;
}

.sk--title {
  width: 92px;
  height: 16px;
}

.sk--count {
  width: 32px;
  height: 12px;
}

.sk--code {
  width: 44px;
  height: 24px;
}

.sk--name {
  width: 58%;
  height: 15px;
}

.sk--status {
  width: 46px;
  height: 10px;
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

/* ---------- 错误 / 空态 ---------- */
.state {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  margin-top: 34px;
  padding: 26px 24px;
  border: 2px solid var(--c-ink);
  background: var(--c-card);
  box-shadow: 5px 5px 0 var(--c-ink);
}

.state--empty {
  align-items: center;
  padding: 44px 24px;
  text-align: center;
}

.state__art {
  width: 148px;
  max-width: 58%;
  height: auto;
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

.state__title {
  color: var(--c-ink);
  font-size: var(--fs-body);
  font-weight: 700;
}

.state__copy {
  max-width: 42ch;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.7;
}

/* ---------- 页脚 ---------- */
.pane__foot {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 16px;
  align-items: center;
  margin-top: 34px;
  padding: 18px 0 30px;
  border-top: 1px solid var(--c-line);
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.1em;
}

.pane__foot-mid {
  color: var(--c-ink-3);
  text-align: right;
}

/* ---------- 窄桌面 ---------- */
@media (max-width: 1180px) {
  .pane__inner {
    padding-right: 30px;
    padding-left: 30px;
  }

  .slab__btn {
    grid-template-columns: 54px minmax(0, 1fr) auto;
    grid-template-areas:
      "code main status"
      "code main go";
    row-gap: 4px;
  }

  .slab__code {
    grid-area: code;
    align-self: center;
  }

  .slab__main {
    grid-area: main;
  }

  .slab__status {
    grid-area: status;
    justify-self: end;
  }

  .slab__go {
    grid-area: go;
  }
}

/* 900–980px 的窄桌面：先收顶栏，避免身份胶囊把退出挤成竖排 */
@media (max-width: 980px) {
  .brand__wordmark {
    display: none;
  }

  .brand__user .chip {
    display: none;
  }

  .brand__name {
    max-width: 9ch;
  }

  .brand__user {
    gap: 6px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .gletter {
    transform: none;
    transition: none;
  }

  .pane__glow {
    display: none;
  }

  .marquee__track {
    animation: none;
  }

  .pane[data-ready="true"] .slab[data-reveal] {
    opacity: 1;
    transform: none;
    transition: none;
  }
}
</style>
