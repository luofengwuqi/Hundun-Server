<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import TiltCard from '@/components/motion/TiltCard.vue'
import AppButton from '@/components/ui/AppButton.vue'
import SectionNumber from './SectionNumber.vue'

/**
 * 服务区：非对称 bento。每组第一张卡占两列并放大编号/简述/状态，
 * 其余单列；网格光标光斑、3D 倾斜与点击反馈继续复用 motion 组件。
 */
const props = defineProps({
  groups: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  opening: { type: String, default: '' },
  total: { type: Number, default: 0 },
})

const emit = defineEmits(['open', 'retry'])

const rootRef = ref(null)
const displayCount = ref(0)
const reduced = ref(false)

let countRaf = 0
let bentoRaf = 0
let bentoPointer = null
let bentoActive = false
let motionQuery = null

const BENTO_RADIUS = 260

const CATEGORY_LABELS = {
  A: '管理',
  S: '服务器',
  O: '开放',
  F: '朋友',
}

const STATUS_LABELS = {
  online: { label: '在线', tone: 'online' },
  preparing: { label: '筹备中', tone: 'warn' },
  offline: { label: '未上线', tone: 'idle' },
}

function smoothstep(value) {
  const x = Math.max(0, Math.min(1, value))
  return x * x * (3 - 2 * x)
}

function pad(value) {
  return String(value).padStart(2, '0')
}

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

/** 固定正负交替的轻微旋转，不用随机数，保证每次渲染一致。 */
function rotationFor(index) {
  return index % 2 === 0 ? '-0.8deg' : '0.8deg'
}

function cardDelay(groupIndex, index) {
  return 260 + groupIndex * 90 + index * 70
}

function paintBento() {
  bentoRaf = 0
  const root = rootRef.value
  const pointer = bentoPointer
  if (!root || !pointer || reduced.value) return

  const cards = root.querySelectorAll('.card')
  if (cards.length === 0) return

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

function onPointerMove(event) {
  if (reduced.value || event.pointerType === 'touch' || !rootRef.value) return
  bentoPointer = { x: event.clientX, y: event.clientY }
  if (!bentoActive) {
    bentoActive = true
    rootRef.value.classList.add('is-tracking')
  }
  if (!bentoRaf) bentoRaf = requestAnimationFrame(paintBento)
}

function onPointerLeave() {
  bentoPointer = null
  cancelAnimationFrame(bentoRaf)
  bentoRaf = 0
  if (!bentoActive) return
  bentoActive = false
  const root = rootRef.value
  if (!root) return
  root.classList.remove('is-tracking')
  for (const card of root.querySelectorAll('.card')) {
    card.style.setProperty('--bento-lit', '0')
  }
}

/** 点击反馈：两圈印章红外扩涟漪，动画结束自动移除，不改变布局。 */
function spawnSeal(card, event) {
  if (reduced.value || !card || !event || event.detail === 0) return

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
}

function handleCardClick(service, event) {
  spawnSeal(event?.currentTarget, event)
  emit('open', service, event)
}

function animateCount(target) {
  cancelAnimationFrame(countRaf)
  if (reduced.value) {
    displayCount.value = target
    return
  }

  const from = displayCount.value
  const start = performance.now()
  const duration = 700
  const step = (now) => {
    const progress = Math.min(1, (now - start) / duration)
    const eased = 1 - Math.pow(1 - progress, 3)
    displayCount.value = Math.round(from + (target - from) * eased)
    if (progress < 1) countRaf = requestAnimationFrame(step)
  }
  countRaf = requestAnimationFrame(step)
}

function handleMotion(event) {
  reduced.value = event.matches
  if (reduced.value) {
    onPointerLeave()
    animateCount(props.total)
  } else {
    animateCount(props.total)
  }
}

watch(
  () => props.total,
  (total) => {
    if (!props.loading) animateCount(total)
  },
  { immediate: true },
)

onMounted(() => {
  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  reduced.value = motionQuery.matches
  motionQuery.addEventListener?.('change', handleMotion)
  nextTick(() => {
    if (reduced.value) displayCount.value = props.total
  })
})

onBeforeUnmount(() => {
  cancelAnimationFrame(countRaf)
  cancelAnimationFrame(bentoRaf)
  motionQuery?.removeEventListener?.('change', handleMotion)
})
</script>

<template>
  <section
    ref="rootRef"
    class="bento"
    aria-labelledby="catalog-title"
    @pointermove="onPointerMove"
    @pointerleave="onPointerLeave"
  >
    <header class="bento__head">
      <div class="bento__heading">
        <p class="bento__kicker">YOUR SERVICES / 按身份归置</p>
        <h2 id="catalog-title" class="bento__title">你的服务</h2>
      </div>
      <div
        class="bento__tally"
        :aria-label="loading ? '正在统计服务数量' : `共 ${total} 个服务`"
      >
        <span class="bento__count">{{ loading ? '…' : displayCount }}</span>
        <span class="bento__unit">个服务</span>
      </div>
    </header>

    <p class="bento__note">
      <span class="bento__note-rule" aria-hidden="true" />
      {{ loading ? '正在取服务清单…' : `共 ${total} 个服务 · 按身份显示` }}
    </p>

    <div v-if="loading" class="bento__loading" aria-hidden="true">
      <p class="sr-only" role="status">正在取服务清单…</p>
      <div v-for="g in 2" :key="g" class="sk-group">
        <div class="sk-group__head">
          <span class="sk sk--ghost" />
          <span class="sk sk--title" />
          <span class="sk sk--line" />
        </div>
        <div class="sk-cards">
          <div v-for="n in 3" :key="n" class="sk-card" :class="{ 'sk-card--wide': n === 1 }">
            <span class="sk sk--meta" />
            <span class="sk sk--name" />
            <span class="sk sk--copy" />
          </div>
        </div>
      </div>
    </div>

    <div v-else-if="error" class="state" role="alert">
      <p class="state__title">服务清单没取到</p>
      <p class="state__copy">{{ error }}</p>
      <AppButton variant="secondary" @click="emit('retry')">再试一次</AppButton>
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

    <div v-else class="bento__groups">
      <section
        v-for="(group, groupIndex) in groups"
        :key="group.key"
        class="bento__group"
        :class="group.className"
        :aria-labelledby="`group-${group.key || 'unknown'}`"
      >
        <SectionNumber
          :number="pad(groupIndex + 1)"
          :label="group.label"
          :count="group.items.length"
          :heading-id="`group-${group.key || 'unknown'}`"
        />

        <div class="bento__cards">
          <TiltCard
            v-for="(service, index) in group.items"
            :key="service.code"
            class="bento__cell"
            :class="{ 'bento__cell--featured': index === 0 }"
            :delay="cardDelay(groupIndex, index)"
            :max-tilt="index === 0 ? 6 : 4.5"
            :magnetic="index === 0 ? 4 : 2"
          >
            <div class="paper" :style="{ '--rot': rotationFor(index) }">
              <button
                type="button"
                class="card"
                :class="[categoryClass(service.category), { 'card--featured': index === 0 }]"
                :disabled="opening === service.code"
                :aria-busy="opening === service.code ? 'true' : undefined"
                :aria-label="`打开 ${service.name || service.code}`"
                @click="handleCardClick(service, $event)"
              >
                <span class="card__body">
                  <span class="card__top">
                    <span class="card__ordinal">{{ pad(index + 1) }}</span>
                    <span class="card__status" :class="`card__status--${statusOf(service).tone}`">
                      <span class="card__dot" aria-hidden="true" />
                      {{ statusOf(service).label }}
                    </span>
                  </span>

                  <span class="card__name">{{ service.name || service.code }}</span>

                  <span class="card__meta">
                    <span class="card__tag">{{ categoryLabel(categoryOf(service)) }}</span>
                    <span class="card__code">{{ service.code }}</span>
                  </span>

                  <span class="card__desc">{{ descriptionOf(service) }}</span>

                  <span v-if="index !== 0" class="card__foot">
                    <span class="card__action">{{ opening === service.code ? '正在打开…' : '打开服务' }}</span>
                    <span class="card__arrow" aria-hidden="true">↗</span>
                  </span>
                </span>

                <span v-if="index === 0" class="card__rail" aria-hidden="true">
                  <span class="card__cta">
                    {{ opening === service.code ? '正在打开…' : '打开服务' }}
                    <span class="card__arrow">↗</span>
                  </span>
                  <span class="card__watermark card__watermark--number">{{ pad(index + 1) }}</span>
                </span>

                <span
                  v-else
                  class="card__watermark card__watermark--letter"
                  aria-hidden="true"
                >{{ categoryOf(service) }}</span>
              </button>
            </div>
          </TiltCard>
        </div>
      </section>
    </div>
  </section>
</template>

<style scoped>
.bento {
  position: relative;
  padding: clamp(26px, 4.6vw, 72px);
  border: 1px solid var(--c-line);
  border-radius: 28px;
  background-color: var(--c-bg);
  background-image: var(--texture-grain), var(--texture-paper);
  box-shadow: 0 30px 80px rgba(43, 38, 34, 0.12);
}

.bento__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding-bottom: clamp(16px, 2.4vw, 26px);
  border-bottom: 1px solid var(--c-line);
}

.bento__kicker {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.3em;
  line-height: 1.4;
  text-transform: uppercase;
}

.bento__title {
  margin-top: 10px;
  color: var(--c-ink);
  font-size: clamp(34px, 4.6vw, 58px);
  font-weight: 900;
  letter-spacing: -0.025em;
  line-height: 0.95;
}

.bento__tally {
  display: flex;
  flex: none;
  align-items: baseline;
  gap: 8px;
  white-space: nowrap;
}

.bento__count {
  color: var(--c-primary);
  font-family: var(--font-mono);
  font-size: clamp(46px, 7vw, 86px);
  font-weight: 700;
  letter-spacing: -0.06em;
  line-height: 0.78;
}

.bento__unit {
  color: var(--c-ink-2);
  font-size: var(--fs-label);
  letter-spacing: 0.12em;
}

.bento__note {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 16px;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.bento__note-rule {
  flex: none;
  width: clamp(64px, 16vw, 180px);
  height: 1px;
  background: var(--c-primary);
  transform: scaleX(0);
  transform-origin: left center;
  animation: note-rule-in 1.1s 0.3s var(--ease-out) both;
}

.bento__groups {
  display: flex;
  flex-direction: column;
  gap: 56px;
  margin-top: clamp(32px, 5vw, 54px);
}

.bento__group {
  position: relative;
}

.bento__cards {
  display: grid;
  align-items: stretch;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(12px, 1.6vw, 20px);
}

.bento__cell {
  min-width: 0;
}

/* TiltCard 根节点自带 height:100%，在内容决定的行高下会挡住拉伸；
   改回 auto，由 grid 的 stretch 把同行卡片统一到行高。 */
.bento__cards > .bento__cell {
  height: auto;
}

.bento__cell--featured {
  grid-column: span 2;
}

.paper {
  height: 100%;
  border-radius: var(--r-card);
  transform: rotate(var(--rot, 0deg));
  transform-origin: 50% 82%;
  transition: transform 0.34s var(--ease-out);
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
  min-height: 218px;
  padding: clamp(18px, 2vw, 26px);
  overflow: hidden;
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background-color: var(--c-card);
  background-image: var(--texture-grain);
  color: var(--c-ink);
  font: inherit;
  text-align: left;
  box-shadow:
    0 1px 0 rgba(43, 38, 34, 0.03),
    0 6px 18px rgba(43, 38, 34, 0.05),
    0 28px 60px -28px rgba(43, 38, 34, 0.16);
  isolation: isolate;
  transition:
    border-color 0.25s var(--ease-out),
    box-shadow 0.25s var(--ease-out);
}

.card--featured {
  min-height: clamp(280px, 24vw, 340px);
  padding: clamp(22px, 2.6vw, 34px);
}

/* 顶部 2px 红细线 */
.card::before {
  content: "";
  position: absolute;
  inset: 0 0 auto 0;
  z-index: 2;
  height: 2px;
  background: var(--c-primary);
  opacity: 0.35;
}

/* 光标光斑 + 内描边 */
.card::after {
  content: "";
  position: absolute;
  inset: -1px;
  z-index: 0;
  border-radius: inherit;
  background: radial-gradient(
    240px circle at var(--bento-x, 50%) var(--bento-y, 50%),
    color-mix(in srgb, var(--c-primary) 13%, transparent),
    transparent 70%
  );
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-primary) 38%, transparent);
  opacity: calc(var(--bento-lit, 0) * 0.9);
  pointer-events: none;
  transition: opacity 0.18s var(--ease-out);
}

.bento.is-tracking .card {
  opacity: calc(0.93 + var(--bento-lit, 0) * 0.07);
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
  opacity: 0.72;
}

.card:focus-visible {
  outline: 2px solid var(--c-primary);
  outline-offset: 4px;
  box-shadow:
    0 0 0 4px var(--c-bg),
    0 8px 24px rgba(43, 38, 34, 0.1);
}

.card > * {
  position: relative;
  z-index: 1;
}

/* 印章涟漪：从点击点向外扩两圈，动画结束自动移除。 */
.seal-ring {
  position: absolute;
  z-index: 0;
  width: 14px;
  height: 14px;
  margin: -7px 0 0 -7px;
  border: 1.5px solid var(--c-primary);
  border-radius: 50%;
  opacity: 0;
  pointer-events: none;
  animation: seal-spread 620ms var(--ease-out) forwards;
}

.card__watermark {
  position: absolute;
  right: 4px;
  bottom: -0.28em;
  z-index: 0;
  color: var(--c-ink);
  font-family: var(--font-sans);
  font-size: 120px;
  font-weight: 900;
  letter-spacing: -0.06em;
  line-height: 1;
  opacity: 0.06;
  pointer-events: none;
  user-select: none;
}

.card--featured .card__watermark {
  color: var(--c-primary);
  font-size: clamp(120px, 13vw, 168px);
  opacity: 0.07;
}

.card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
}

.card__ordinal {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 12px;
  letter-spacing: 0.14em;
  line-height: 1;
}

.card--featured .card__ordinal {
  color: var(--c-primary);
  font-size: 15px;
}

.card__status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--c-ink-2);
  font-size: var(--fs-label);
  letter-spacing: 0.02em;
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
  margin-top: clamp(16px, 2vh, 24px);
  color: var(--c-ink);
  font-size: clamp(21px, 1.9vw, 26px);
  font-weight: 600;
  letter-spacing: 0.005em;
  line-height: 1.28;
  overflow-wrap: anywhere;
}

.card--featured .card__name {
  margin-top: clamp(20px, 3vh, 34px);
  font-size: clamp(30px, 3.2vw, 46px);
  font-weight: 700;
  letter-spacing: -0.015em;
  line-height: 1.12;
}

.card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
}

.card__tag {
  display: inline-block;
  padding: 1px 9px;
  border: 1px solid var(--cat-line);
  border-radius: var(--r-pill);
  background: var(--cat-bg);
  color: var(--cat-ink);
  font-size: var(--fs-label);
  line-height: 1.6;
}

.card__code {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.1em;
  line-height: 1.6;
}

.card__desc {
  display: -webkit-box;
  max-width: 46ch;
  margin-top: 10px;
  overflow: hidden;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.card--featured .card__desc {
  margin-top: 14px;
  font-size: var(--fs-body);
  line-height: 1.7;
  -webkit-line-clamp: 3;
}

.card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  margin-top: auto;
  padding-top: clamp(18px, 3vh, 30px);
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  letter-spacing: 0.04em;
}

.card__action {
  transition: color 0.2s var(--ease-out);
}

.card__arrow {
  color: var(--cat-ink);
  font-size: 18px;
  line-height: 1;
  transition: transform 0.2s var(--ease-out);
}

@media (hover: hover) {
  .paper:hover {
    transform: translateY(-6px) rotate(0deg) rotateX(1.5deg);
  }

  .paper:hover .card {
    border-color: var(--cat-line);
    box-shadow:
      0 1px 0 rgba(43, 38, 34, 0.03),
      0 12px 26px rgba(43, 38, 34, 0.08),
      0 36px 70px -30px rgba(43, 38, 34, 0.2);
  }

  .paper:hover .card__arrow {
    transform: translate(3px, -3px);
  }

  .paper:hover .card__action {
    color: var(--c-ink);
  }
}

/* 骨架与状态 */
.bento__loading {
  display: flex;
  flex-direction: column;
  gap: 48px;
  margin-top: 46px;
}

.sk-group__head {
  display: flex;
  align-items: flex-end;
  gap: 14px;
  margin-bottom: 22px;
}

.sk {
  display: block;
  border-radius: var(--r-pill);
  background: var(--c-line);
  animation: sk-pulse 1.4s ease-in-out infinite;
}

.sk--ghost {
  width: 92px;
  height: 66px;
  border-radius: 8px;
}

.sk--title {
  width: 82px;
  height: 22px;
}

.sk--line {
  flex: 1;
  height: 1px;
  border-radius: 0;
}

.sk-cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.sk-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 218px;
  padding: 22px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background: var(--c-card);
}

.sk-card--wide {
  grid-column: span 2;
  min-height: 280px;
}

.sk--meta {
  width: 60px;
  height: 12px;
}

.sk--name {
  width: 58%;
  height: 24px;
}

.sk--copy {
  width: 100%;
  height: 10px;
}

.state {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  margin-top: 34px;
  padding: 30px 26px;
  border: 1px dashed var(--c-line);
  border-radius: var(--r-card);
  background: var(--c-card);
}

.state--empty {
  align-items: center;
  padding: 42px 24px;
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

.state :deep(.btn) {
  margin-top: 6px;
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

@keyframes note-rule-in {
  from {
    transform: scaleX(0);
  }
  to {
    transform: scaleX(1);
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
  .bento__cards,
  .sk-cards {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .bento__cell--featured,
  .sk-card--wide {
    grid-column: span 2;
  }
}

@media (max-width: 720px) {
  .bento {
    padding: 22px 16px 28px;
    border-radius: 22px;
  }

  .bento__head {
    flex-wrap: wrap;
    align-items: flex-end;
  }

  .bento__count {
    font-size: 48px;
  }

  .bento__groups {
    gap: 44px;
    margin-top: 30px;
  }

  .bento__cards,
  .sk-cards {
    grid-template-columns: minmax(0, 1fr);
  }

  .bento__cell--featured,
  .sk-card--wide {
    grid-column: auto;
  }

  .card,
  .sk-card {
    min-height: 0;
  }

  .card--featured {
    min-height: 0;
  }

  .card__watermark {
    font-size: 96px;
  }

  .card--featured .card__watermark {
    font-size: 120px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .bento__note-rule {
    transform: scaleX(1);
    animation: none;
  }

  .paper,
  .paper:hover {
    transform: none;
    transition: none;
  }

  .sk {
    animation: none;
  }

  .bento__count {
    /* CountUp 已在 JS 里直接落值。 */
    transition: none;
  }
}
</style>
