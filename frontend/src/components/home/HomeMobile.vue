<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import logoUrl from '@/assets/brand/logo.svg'
import SealStamp from '@/components/SealStamp.vue'
import AppButton from '@/components/ui/AppButton.vue'

/**
 * 手机首页：第一屏只放品牌像素场（100svh），服务从第二屏开始。
 * 与服务索引同数据不同 DOM：整块硬阴影大按钮更适合触屏。
 */
const props = defineProps({
  buildLabel: { type: String, default: 'v0.1' },
  displayName: { type: String, default: '' },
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

const index = ref(null)
const ready = ref(false)
const displayTotal = ref(0)
let reduce = false
let io = null
let countRaf = 0
let scrollTicking = false
let revealTimer = 0

const pad = (value) => String(Number(value) || 0).padStart(2, '0')
const pending = computed(() => props.loading || props.servicesLoading)
const numberText = computed(() => (pending.value ? '--' : pad(displayTotal.value)))
const hello = computed(() =>
  props.displayName ? `${props.greeting}，${props.displayName}` : `${props.greeting}`,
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
  const duration = 700
  const tick = (now) => {
    const progress = Math.min(1, (now - start) / duration)
    const eased = 1 - Math.pow(1 - progress, 3)
    displayTotal.value = Math.round(from + (target - from) * eased)
    if (progress < 1) countRaf = requestAnimationFrame(tick)
  }
  countRaf = requestAnimationFrame(tick)
}

function observeRows() {
  const rows = index.value?.querySelectorAll('[data-reveal]') || []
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
      { threshold: 0.12, rootMargin: '0px 0px -8% 0px' },
    )
  }
  rows.forEach((el) => {
    if (!el.classList.contains('is-in')) io.observe(el)
  })
  // 兜底：整页截图或快速滚动时，确保服务块不会停留在透明态。
  window.clearTimeout(revealTimer)
  revealTimer = window.setTimeout(() => {
    index.value?.querySelectorAll('[data-reveal]').forEach((el) => el.classList.add('is-in'))
  }, 900)
}

function handleScroll() {
  if (reduce || scrollTicking) return
  scrollTicking = true
  requestAnimationFrame(() => {
    scrollTicking = false
    const height = window.innerHeight || 1
    document.querySelectorAll('[data-mgroup]').forEach((group) => {
      const head = group.querySelector('.mgroup__head')
      if (!head) return
      const top = group.getBoundingClientRect().top
      const progress = Math.max(0, Math.min(1, top / height))
      head.style.setProperty('--parallax', `${((progress - 0.5) * 48).toFixed(1)}px`)
    })
  })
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
  window.addEventListener('scroll', handleScroll, { passive: true })
})

onBeforeUnmount(() => {
  cancelAnimationFrame(countRaf)
  window.clearTimeout(revealTimer)
  io?.disconnect()
  window.removeEventListener('scroll', handleScroll)
})
</script>

<template>
  <div class="mobile">
    <a class="skip" href="#services">跳到服务列表</a>

    <section class="hero" aria-labelledby="mobile-title">
      <div class="hero__pixels" aria-hidden="true">
        <span class="hero__blip hero__blip--a" />
        <span class="hero__blip hero__blip--b" />
        <span class="hero__blip hero__blip--c" />
      </div>

      <header class="hero__bar">
        <RouterLink class="hero__brand" :to="{ name: 'home' }" aria-label="Hundun Server 首页">
          <img class="hero__logo" :src="logoUrl" alt="" width="48" height="24" />
          <span class="hero__brand-text">HUNDUN SERVER</span>
        </RouterLink>

        <div class="hero__user">
          <span class="hero__name" :title="displayName">
            {{ loading && !displayName ? '…' : displayName || '访客' }}
          </span>
          <button
            type="button"
            class="hero__logout"
            :disabled="signingOut"
            @click="emit('logout')"
          >
            {{ signingOut ? '退出中…' : '退出' }}
          </button>
        </div>
      </header>

      <div class="hero__stage">
        <div class="scoreboard" aria-hidden="true">
          <span class="scoreboard__p1">1P</span>
          <span class="scoreboard__tag">HUNDUN</span>
          <span class="scoreboard__players">ENTRIES {{ numberText }}</span>
        </div>

        <div class="rack" aria-hidden="true">
          <div class="rack__top">
            <span class="rack__label">SRV-01</span>
            <span class="rack__lights">
              <i /><i /><i />
            </span>
          </div>
          <div class="rack__unit">
            <span class="rack__slot" />
            <span class="rack__slot" />
            <span class="rack__slot rack__slot--short" />
            <span class="rack__led rack__led--red" />
          </div>
          <div class="rack__unit">
            <span class="rack__slot" />
            <span class="rack__slot rack__slot--short" />
            <span class="rack__slot" />
            <span class="rack__led" />
          </div>
          <div class="rack__unit rack__unit--last">
            <span class="rack__slot" />
            <span class="rack__slot" />
            <span class="rack__slot rack__slot--short" />
            <span class="rack__led" />
          </div>
        </div>

        <p class="hero__kicker"><span aria-hidden="true">▞</span> SELF-HOSTED / SERVICE DIRECTORY</p>

        <h1 id="mobile-title" class="hero__title">
          <span class="hero__cn">馄饨</span>
          <span class="hero__en">SERVER</span>
        </h1>

        <p class="hero__hello">{{ hello }}。</p>
        <p class="hero__lede">按身份开门的服务器目录。</p>

        <p v-if="loadError" class="hero__alert" role="alert">
          <span>{{ loadError }}</span>
          <button type="button" class="hero__retry" @click="emit('retry-me')">重试</button>
        </p>
      </div>

      <a class="hero__scroll" href="#services">
        <span class="hero__scroll-text">向下翻 · 进入服务</span>
        <span class="hero__scroll-rule" aria-hidden="true" />
        <span class="hero__cursor" aria-hidden="true" />
        <span class="hero__arrow" aria-hidden="true">↓</span>
      </a>
    </section>

    <section
      id="services"
      ref="index"
      class="index"
      :data-ready="ready ? 'true' : null"
      aria-labelledby="mobile-index-title"
    >
      <header class="index__head">
        <p class="index__kicker">SERVICE INDEX</p>
        <div class="index__row">
          <h2 id="mobile-index-title" class="index__title">服务目录</h2>
          <span class="index__count">{{ servicesLoading ? '…' : pad(total) }}</span>
        </div>
        <p class="index__hint">
          {{ identityText || '访客' }} · 按身份显示 · 点击整块打开
        </p>
      </header>

      <div v-if="servicesLoading" class="sk" aria-hidden="true">
        <p class="sr-only" role="status">正在取服务清单…</p>
        <div v-for="group in 2" :key="group" class="sk-group">
          <div class="sk-head">
            <span class="sk-bar sk-bar--letter" />
            <span class="sk-bar sk-bar--title" />
          </div>
          <div v-for="row in 2" :key="row" class="sk-tile">
            <span class="sk-bar sk-bar--code" />
            <span class="sk-bar sk-bar--name" />
            <span class="sk-bar sk-bar--desc" />
          </div>
        </div>
      </div>

      <div v-else-if="servicesError" class="state" role="alert">
        <p class="state__title">服务清单没取到</p>
        <p class="state__copy">{{ servicesError }}</p>
        <AppButton variant="secondary" @click="emit('retry-services')">再试一次</AppButton>
      </div>

      <div v-else-if="groups.length === 0" class="state state--empty">
        <p class="state__title">这里还没有你能看的服务。</p>
        <p class="state__copy">找管理员给你开通，或者过一会儿再来看看。</p>
      </div>

      <div v-else class="mgroups">
        <section
          v-for="(group, groupIndex) in groups"
          :key="group.key"
          class="mgroup"
          data-mgroup
          :aria-labelledby="`mobile-group-${group.key || 'unknown'}`"
        >
          <header class="mgroup__head">
            <span class="mgroup__letter" aria-hidden="true">{{ group.key || '·' }}</span>
            <h3 :id="`mobile-group-${group.key || 'unknown'}`" class="mgroup__title">
              {{ group.label }}
              <span class="mgroup__en">{{ group.en }}</span>
            </h3>
            <span class="mgroup__count">{{ pad(group.items.length) }}</span>
          </header>

          <ul class="tiles">
            <li
              v-for="(service, itemIndex) in group.items"
              :key="service.code"
              class="tile"
              :class="`tile--${categoryOf(service)}`"
              :style="{ '--i': Math.min(itemIndex, 9) }"
              data-reveal
            >
              <button
                type="button"
                class="tile__btn"
                :disabled="opening === service.code"
                :aria-busy="opening === service.code || undefined"
                :aria-label="rowLabel(service)"
                @click="emit('open', service)"
              >
                <span class="tile__scan" aria-hidden="true" />
                <span class="tile__top">
                  <span class="tile__code">{{ service.code }}</span>
                  <span class="tile__status" :class="`tile__status--${statusOf(service).tone}`">
                    <i aria-hidden="true" />
                    {{ statusOf(service).label }}
                  </span>
                </span>
                <span class="tile__name">{{ service.name }}</span>
                <span class="tile__desc">{{ descriptionOf(service) }}</span>
                <span class="tile__go">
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

      <footer class="index__foot">
        <div class="index__foot-row">
          <SealStamp />
          <p class="index__foot-copy">{{ footerCount }}<br />馄饨制造 · {{ year }}</p>
        </div>
        <p class="index__foot-mid">HUNDUN SERVER · SELF-HOSTED · {{ buildLabel }}</p>
      </footer>
    </section>
  </div>
</template>

<style scoped>
/* ---------- 手机壳 ---------- */
.mobile {
  min-height: 100svh;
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
  font-size: 12px;
  transform: translateY(-180%);
}

.skip:focus {
  transform: none;
}

/* ---------- 第一屏：100svh 品牌像素场 ---------- */
.hero {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 100svh;
  overflow: hidden;
  border-bottom: 3px solid var(--c-ink);
  background-color: var(--c-bg);
  background-image:
    linear-gradient(to right, rgba(43, 38, 34, 0.055) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(43, 38, 34, 0.055) 1px, transparent 1px);
  background-size: 16px 16px;
}

/* 扫描线 + 底部红色压边 */
.hero::after {
  content: "";
  position: absolute;
  inset: 0;
  background: repeating-linear-gradient(
    to bottom,
    transparent 0,
    transparent 3px,
    rgba(43, 38, 34, 0.028) 3px,
    rgba(43, 38, 34, 0.028) 4px
  );
  pointer-events: none;
}

.hero__pixels {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.hero__blip {
  position: absolute;
  display: block;
  border: 2px solid var(--c-ink);
  background: var(--c-primary);
  box-shadow: 3px 3px 0 var(--c-ink);
}

.hero__blip--a {
  top: 17%;
  right: 9%;
  width: 18px;
  height: 18px;
}

.hero__blip--b {
  top: 23%;
  right: 17%;
  width: 9px;
  height: 9px;
  background: var(--c-ink);
}

.hero__blip--c {
  bottom: 9%;
  left: 5%;
  width: 10px;
  height: 10px;
  background: var(--c-o-line);
}

.hero__bar {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px 0;
}

.hero__brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--c-ink);
}

.hero__logo {
  display: block;
  width: auto;
  height: 25px;
}

.hero__brand-text {
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.hero__user {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.hero__name {
  overflow: hidden;
  max-width: 26vw;
  color: var(--c-ink);
  font-size: 12px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.hero__logout {
  min-height: 32px;
  padding: 0 2px;
  border: 0;
  background: none;
  color: var(--c-ink-2);
  font-size: 12px;
}

.hero__logout:disabled {
  cursor: progress;
  opacity: 0.6;
}

.hero__stage {
  position: relative;
  z-index: 2;
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  padding: 10px 20px 6px;
}

/* 街机计分板 */
.scoreboard {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 7px 9px;
  border: 3px solid var(--c-ink);
  background: var(--c-ink);
  box-shadow: 4px 4px 0 var(--c-primary);
  color: var(--c-bg);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.12em;
  line-height: 1;
}

.scoreboard__p1 {
  color: var(--c-bg);
  font-weight: 700;
}

.scoreboard__tag {
  flex: 1;
  color: var(--c-bg);
}

.scoreboard__players {
  color: var(--c-bg);
  font-variant-numeric: tabular-nums;
}

/* 像素服务器机架 */
.rack {
  width: min(62vw, 232px);
  margin: clamp(16px, 4vh, 34px) auto clamp(14px, 3vh, 26px);
  border: 3px solid var(--c-ink);
  background: var(--c-ink);
  box-shadow: 6px 6px 0 var(--c-primary);
}

.rack__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 9px;
  border-bottom: 3px solid var(--c-ink);
  background: var(--c-card);
}

.rack__label {
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.rack__lights {
  display: inline-flex;
  gap: 4px;
}

.rack__lights i {
  width: 7px;
  height: 7px;
  border: 1.5px solid var(--c-ink);
  background: var(--c-success);
}

.rack__lights i:nth-child(2) {
  background: var(--c-primary);
}

.rack__lights i:nth-child(3) {
  background: var(--c-warn);
}

.rack__unit {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 8px 9px;
  border-bottom: 2px solid var(--c-card);
}

.rack__unit--last {
  border-bottom: 0;
}

.rack__slot {
  width: 26px;
  height: 8px;
  background: var(--c-card);
  opacity: 0.82;
}

.rack__slot--short {
  width: 14px;
}

.rack__led {
  width: 8px;
  height: 8px;
  margin-left: auto;
  border: 1.5px solid var(--c-bg);
  background: var(--c-success);
}

.rack__led--red {
  background: var(--c-primary);
  animation: ledger 1.7s steps(2, end) infinite;
}

@keyframes ledger {
  50% {
    opacity: 0.25;
  }
}

.hero__kicker {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.18em;
  line-height: 1.4;
}

.hero__kicker span {
  color: var(--c-primary);
  font-size: 13px;
}

.hero__title {
  margin-top: 8px;
  font-weight: 900;
  letter-spacing: -0.06em;
  line-height: 0.82;
}

.hero__cn {
  display: block;
  color: var(--c-ink);
  font-size: clamp(64px, 21vw, 94px);
}

.hero__en {
  display: block;
  width: fit-content;
  color: var(--c-primary);
  font-size: clamp(46px, 15.4vw, 70px);
  letter-spacing: -0.055em;
  text-shadow: 3px 3px 0 var(--c-ink);
}

.hero__hello {
  margin-top: 16px;
  color: var(--c-ink);
  font-size: 14px;
  font-weight: 700;
  line-height: 1.4;
  overflow-wrap: anywhere;
}

.hero__lede {
  margin-top: 4px;
  color: var(--c-ink-2);
  font-size: 13px;
  line-height: 1.6;
}

.hero__alert {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 12px;
  padding: 8px 10px;
  border: 2px solid var(--c-error);
  background: var(--c-primary-soft);
  color: var(--c-error);
  font-size: 12px;
  line-height: 1.5;
}

.hero__retry {
  padding: 0;
  border: 0;
  background: none;
  color: var(--c-error);
  font-size: inherit;
  text-decoration: underline;
  text-underline-offset: 3px;
}

.hero__scroll {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin: 0 16px;
  padding: 12px 2px max(14px, env(safe-area-inset-bottom));
  border-top: 2px solid var(--c-ink);
  color: var(--c-ink);
}

.hero__scroll-text {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.14em;
}

.hero__scroll-rule {
  flex: 1;
  height: 2px;
  background: var(--c-line);
}

.hero__cursor {
  flex: none;
  width: 7px;
  height: 12px;
  margin-left: 2px;
  background: var(--c-primary);
  animation: blink 1.1s steps(2, end) infinite;
}

.hero__arrow {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 2px solid var(--c-ink);
  background: var(--c-card);
  box-shadow: 2px 2px 0 var(--c-ink);
  font-size: 14px;
  line-height: 1;
  animation: nudge 1.6s var(--ease-out) infinite;
}

@keyframes blink {
  50% {
    opacity: 0;
  }
}

@keyframes nudge {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(3px);
  }
}

/* ---------- 第二屏起：服务目录 ---------- */
.index {
  padding: 26px 16px 0;
  scroll-margin-top: 0;
}

.index__head {
  padding-bottom: 12px;
  border-bottom: 3px solid var(--c-ink);
}

.index__kicker {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.24em;
  line-height: 1;
}

.index__row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
}

.index__title {
  color: var(--c-ink);
  font-size: 30px;
  font-weight: 900;
  letter-spacing: -0.03em;
  line-height: 1;
}

.index__count {
  color: var(--c-primary);
  font-family: var(--font-mono);
  font-size: 30px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.06em;
  line-height: 0.9;
}

.index__hint {
  margin-top: 7px;
  color: var(--c-ink-2);
  font-size: 11px;
  letter-spacing: 0.02em;
  line-height: 1.5;
}

.mgroup {
  position: relative;
  padding-top: 8px;
}

.mgroup__head {
  --parallax: 0px;
  position: sticky;
  top: 0;
  z-index: 6;
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr) auto;
  gap: 10px;
  align-items: center;
  padding: 9px 0 8px;
  border-bottom: 2px solid var(--c-ink);
  background: var(--c-bg);
}

.mgroup__letter {
  display: block;
  color: transparent;
  font-size: 38px;
  font-weight: 900;
  letter-spacing: -0.06em;
  line-height: 0.8;
  -webkit-text-stroke: 2px var(--c-ink);
  opacity: 0.26;
  transform: translateY(var(--parallax));
}

.mgroup__title {
  display: flex;
  align-items: baseline;
  gap: 8px;
  color: var(--c-ink);
  font-size: 19px;
  font-weight: 800;
  line-height: 1.1;
}

.mgroup__en {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 400;
  letter-spacing: 0.16em;
}

.mgroup__count {
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 14px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.tiles {
  margin: 0;
  padding: 14px 0 6px;
}

.tile {
  --cat-line: var(--c-line);
  --cat-ink: var(--c-ink-2);
  --cat-bg: var(--c-bg);

  list-style: none;
}

.tile + .tile {
  margin-top: 14px;
}

.tile--a {
  --cat-line: var(--c-a-line);
  --cat-ink: var(--c-a-ink);
  --cat-bg: var(--c-a-bg);
}

.tile--s {
  --cat-line: var(--c-s-line);
  --cat-ink: var(--c-s-ink);
  --cat-bg: var(--c-s-bg);
}

.tile--o {
  --cat-line: var(--c-o-line);
  --cat-ink: var(--c-o-ink);
  --cat-bg: var(--c-o-bg);
}

.tile--f {
  --cat-line: var(--c-f-line);
  --cat-ink: var(--c-f-ink);
  --cat-bg: var(--c-f-bg);
}

.tile__btn {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  width: 100%;
  padding: 14px 15px 12px;
  overflow: hidden;
  border: 3px solid var(--c-ink);
  border-radius: 0;
  background: var(--c-card);
  box-shadow: 6px 6px 0 var(--c-ink);
  color: var(--c-ink);
  font: inherit;
  text-align: left;
  transition:
    transform 0.16s var(--ease-out),
    box-shadow 0.16s var(--ease-out);
}

.index[data-ready="true"] .tile[data-reveal] {
  opacity: 0;
  transform: translateY(20px);
}

.index[data-ready="true"] .tile[data-reveal].is-in {
  opacity: 1;
  transform: none;
  transition:
    opacity 0.5s var(--ease-out) calc(var(--i, 0) * 70ms),
    transform 0.5s var(--ease-out) calc(var(--i, 0) * 70ms);
}

.tile__scan {
  position: absolute;
  inset: 0;
  z-index: 0;
  background: var(--c-primary);
  transform: scaleX(0);
  transform-origin: left center;
  transition: transform 0.22s var(--ease-out);
}

.tile__top,
.tile__name,
.tile__desc,
.tile__go {
  position: relative;
  z-index: 1;
}

.tile__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.tile__code {
  padding: 2px 7px;
  border: 2px solid var(--cat-line);
  background: var(--cat-bg);
  color: var(--cat-ink);
  font-family: var(--font-sans);
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.02em;
  line-height: 1.4;
}

.tile__status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--c-ink-2);
  font-size: 11px;
  white-space: nowrap;
}

.tile__status i {
  width: 7px;
  height: 7px;
  border: 1px solid var(--c-ink);
  background: var(--c-ink-3);
}

.tile__status--online i {
  background: var(--c-success);
}

.tile__status--warn i {
  background: var(--c-warn);
}

.tile__name {
  display: block;
  margin-top: 10px;
  color: var(--c-ink);
  font-size: 24px;
  font-weight: 900;
  letter-spacing: -0.02em;
  line-height: 1.15;
}

.tile__desc {
  display: block;
  margin-top: 3px;
  color: var(--c-ink-2);
  font-size: 12px;
  line-height: 1.55;
}

.tile__go {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 11px;
  padding-top: 9px;
  border-top: 2px dashed var(--c-ink);
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.tile__go b {
  font-size: 17px;
  font-weight: 400;
  line-height: 1;
}

.tile__btn:disabled {
  cursor: progress;
  opacity: 0.62;
}

.tile__btn:focus-visible {
  outline: 3px solid var(--c-primary);
  outline-offset: 3px;
}

.tile__btn:active:not(:disabled) {
  transform: translate(3px, 3px);
  box-shadow: 3px 3px 0 var(--c-ink);
}

.tile__btn:active:not(:disabled) .tile__scan {
  transform: scaleX(1);
}

.tile__btn:active:not(:disabled) .tile__name,
.tile__btn:active:not(:disabled) .tile__desc,
.tile__btn:active:not(:disabled) .tile__status,
.tile__btn:active:not(:disabled) .tile__go {
  color: var(--c-card);
}

.tile__btn:active:not(:disabled) .tile__top * {
  border-color: var(--c-card);
  color: var(--c-card);
}

@media (hover: hover) {
  .tile__btn:hover {
    transform: translate(2px, 2px);
    box-shadow: 4px 4px 0 var(--c-ink);
  }

  .tile__btn:hover .tile__scan {
    transform: scaleX(1);
  }

  .tile__btn:hover .tile__name,
  .tile__btn:hover .tile__desc,
  .tile__btn:hover .tile__status,
  .tile__btn:hover .tile__go {
    color: var(--c-card);
  }

  .tile__btn:hover .tile__code {
    border-color: var(--c-card);
    background: transparent;
    color: var(--c-card);
  }

  .tile__btn:hover .tile__status i {
    border-color: var(--c-card);
    animation: dot 0.9s var(--ease-out) infinite;
  }
}

@keyframes dot {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgba(255, 248, 232, 0.6);
  }
  60% {
    box-shadow: 0 0 0 5px rgba(255, 248, 232, 0);
  }
}

/* 红色 marquee 分隔 */
.marquee {
  height: 22px;
  margin: 18px 0 4px;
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
  font-size: 8px;
  letter-spacing: 0.2em;
  white-space: nowrap;
  animation: marquee 30s linear infinite;
}

.marquee__track span {
  padding-right: 10px;
}

@keyframes marquee {
  to {
    transform: translateX(-50%);
  }
}

/* 骨架 */
.sk {
  padding-top: 16px;
}

.sk-group + .sk-group {
  margin-top: 30px;
}

.sk-head {
  display: flex;
  gap: 10px;
  align-items: center;
  padding-bottom: 10px;
  border-bottom: 2px solid var(--c-line);
}

.sk-tile {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 12px;
  padding: 14px;
  border: 2px solid var(--c-line);
  background: var(--c-card);
}

.sk-bar {
  display: block;
  background: color-mix(in srgb, var(--c-line) 68%, var(--c-card));
  animation: pulse 1.5s ease-in-out infinite;
}

.sk-bar--letter {
  width: 34px;
  height: 28px;
}

.sk-bar--title {
  width: 84px;
  height: 16px;
}

.sk-bar--code {
  width: 42px;
  height: 20px;
}

.sk-bar--name {
  width: 56%;
  height: 20px;
}

.sk-bar--desc {
  width: 84%;
  height: 11px;
}

@keyframes pulse {
  0%,
  100% {
    opacity: 0.55;
  }
  50% {
    opacity: 1;
  }
}

/* 错误 / 空态 */
.state {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 9px;
  margin-top: 20px;
  padding: 20px 18px;
  border: 3px solid var(--c-ink);
  background: var(--c-card);
  box-shadow: 5px 5px 0 var(--c-ink);
}

.state--empty {
  align-items: center;
  padding: 34px 18px;
  text-align: center;
}

.state__title {
  color: var(--c-ink);
  font-size: var(--fs-body);
  font-weight: 800;
}

.state__copy {
  color: var(--c-ink-2);
  font-size: 13px;
  line-height: 1.7;
}

/* 页脚 */
.index__foot {
  margin-top: 34px;
  padding: 18px 0 max(26px, env(safe-area-inset-bottom));
  border-top: 1px solid var(--c-line);
}

.index__foot-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.index__foot-copy {
  color: var(--c-ink-2);
  font-size: 12px;
  line-height: 1.6;
}

.index__foot-mid {
  margin-top: 14px;
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.14em;
}

@media (prefers-reduced-motion: reduce) {
  .hero__cursor,
  .hero__arrow,
  .rack__led--red {
    animation: none;
  }

  .mgroup__letter {
    transform: none;
  }

  .marquee__track {
    animation: none;
  }

  .index[data-ready="true"] .tile[data-reveal] {
    opacity: 1;
    transform: none;
    transition: none;
  }
}
</style>
