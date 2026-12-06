<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

/**
 * 逐字压力文本。
 *
 * 每个字符根据「光标到字心的距离」插值出缩放 / 倾斜 / 位移：
 *   距离 0        → scale 1.14
 *   距离 radius   → scale 0.92
 *   超出 radius   → 平滑回到 1
 * 光标离开后走 ±3.5% 的 idle 正弦波（约 4.5s 一个来回）；
 * 点击时从点击点向外荡开一圈压力波，峰值 scale 1.18，900ms 衰减完。
 * 全部用原生 rAF + transform，不引入动画库。
 */
const props = defineProps({
  text: { type: String, default: '' },
  minFontSize: { type: Number, default: 16 },
  /** 0 表示自动取文本宽度的 0.5 倍。 */
  radius: { type: Number, default: 0 },
  /** 大于 0 时按「字符高度 × 该比例」计算影响半径，优先于 radius。 */
  radiusRatio: { type: Number, default: 0 },
  /** 光标正压时的最大缩放，用来避免超大字号被撑破版心。 */
  maxScale: { type: Number, default: 1.14 },
  smoothing: { type: Number, default: 0.14 },
  idle: { type: Boolean, default: true },
  className: { type: String, default: '' },
})

const root = ref(null)
const chars = computed(() => Array.from(props.text || ''))
const charEls = []
const states = []

let boxes = []
let rootRect = { left: 0, top: 0, width: 0 }
let raf = 0
let last = 0
let running = false
let reduced = false
let motionQuery = null
let resizeObserver = null

const pointer = { x: 0, y: 0, active: false }
let wave = null

const IDLE_PERIOD = 4.5 // 秒：idle 一个来回
const IDLE_AMPLITUDE = 0.035 // ±3.5% scale
const WAVE_DURATION = 900
const WAVE_PEAK = 1.18
const MAX_SKEW = 7
const MAX_SHIFT = 6

const supportsVariation =
  typeof CSS !== 'undefined' && typeof CSS.supports === 'function'
    ? CSS.supports('font-variation-settings', '"wght" 400')
    : false

function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value))
}

function smoothstep(value) {
  const x = clamp(value, 0, 1)
  return x * x * (3 - 2 * x)
}

function isLatin(char) {
  return /[A-Za-z0-9]/.test(char)
}

/** 距离 → 缩放：中心鼓到 maxScale，radius 处压到 0.92，再平滑收回 1。 */
function scaleForDistance(distance, radius, maxScale) {
  const r = Math.max(1, radius)
  if (distance <= r) return maxScale - (maxScale - 0.92) * smoothstep(distance / r)
  return 0.92 + 0.08 * smoothstep((distance - r) / (r * 0.6))
}

function setCharEl(el) {
  if (!el) return
  const index = Number(el.dataset.i)
  if (Number.isFinite(index)) charEls[index] = el
}

function initStates() {
  states.length = 0
  for (let i = 0; i < chars.value.length; i += 1) {
    states.push({ scale: 1, skew: 0, shift: 0, wght: 400, wdth: 100 })
  }
}

function measure() {
  const el = root.value
  if (!el) return
  const rootBox = el.getBoundingClientRect()
  rootRect = rootBox
  boxes = charEls.map((node) => {
    if (!node) return null
    const rect = node.getBoundingClientRect()
    return {
      x: rect.left + rect.width / 2 - rootBox.left,
      y: rect.top + rect.height / 2 - rootBox.top,
    }
  })
}

function setPointer(event) {
  const rect = root.value.getBoundingClientRect()
  pointer.x = event.clientX - rect.left
  pointer.y = event.clientY - rect.top
  pointer.active = true
}

function onPointerEnter(event) {
  if (reduced || !root.value) return
  if (!boxes.some(Boolean)) measure()
  setPointer(event)
  start()
}

function onPointerMove(event) {
  if (reduced || !root.value) return
  if (event.pointerType === 'touch') {
    pointer.active = false
    return
  }
  if (!boxes.some(Boolean)) measure()
  setPointer(event)
  start()
}

function onPointerLeave() {
  pointer.active = false
}

function onClick(event) {
  if (reduced || !root.value) return
  if (!boxes.some(Boolean)) measure()
  const rect = root.value.getBoundingClientRect()
  wave = {
    x: event.clientX - rect.left,
    y: event.clientY - rect.top,
    start: performance.now(),
  }
  start()
}

function applyStatic() {
  for (const node of charEls) {
    if (!node) continue
    node.style.transform = ''
    node.style.fontVariationSettings = ''
  }
}

function tick(now) {
  if (!running) return
  raf = requestAnimationFrame(tick)

  const delta = clamp((now - last) / 1000 || 0.016, 0.001, 0.05)
  last = now
  // 帧率无关的阻尼插值，60fps 下约等于 props.smoothing。
  const ease = 1 - Math.pow(1 - props.smoothing, delta * 60)
  const width = rootRect.width || root.value?.offsetWidth || 320
  const height = rootRect.height || root.value?.offsetHeight || width
  const radius =
    props.radiusRatio > 0
      ? Math.max(24, height * props.radiusRatio)
      : props.radius > 0
        ? props.radius
        : Math.max(80, width * 0.5)
  const time = now / 1000
  const idleMix = pointer.active ? 0.35 : 1

  for (let i = 0; i < states.length; i += 1) {
    const state = states[i]
    const box = boxes[i]
    const node = charEls[i]
    if (!state || !box || !node) continue

    const latin = isLatin(chars.value[i])
    let targetScale = 1
    let targetSkew = 0
    let targetShift = 0
    let influence = 0

    if (props.idle) {
      targetScale += Math.sin((time / IDLE_PERIOD) * Math.PI * 2 + i * 0.62) *
        IDLE_AMPLITUDE * idleMix
    }

    if (pointer.active) {
      const dx = box.x - pointer.x
      const dy = box.y - pointer.y
      const distance = Math.hypot(dx, dy)
      influence = 1 - smoothstep(clamp(distance / radius, 0, 1))
      targetScale = scaleForDistance(distance, radius, props.maxScale) +
        (props.idle ? Math.sin((time / IDLE_PERIOD) * Math.PI * 2 + i * 0.62) *
          IDLE_AMPLITUDE * idleMix : 0)

      // 光标在字的左边 → 向右倾；在右边 → 向左倾。
      const direction = pointer.x === box.x ? 0 : pointer.x < box.x ? 1 : -1
      targetSkew = direction * MAX_SKEW * influence
      targetShift = direction * MAX_SHIFT * influence
    }

    if (wave) {
      const elapsed = now - wave.start
      if (elapsed >= WAVE_DURATION) {
        wave = null
      } else {
        const progress = elapsed / WAVE_DURATION
        const distance = Math.hypot(box.x - wave.x, box.y - wave.y)
        const ringRadius = progress * (radius * 1.5 + 40)
        const spread = radius * 0.22 + 20
        const band = Math.exp(-Math.pow((distance - ringRadius) / spread, 2))
        const strength = band * (1 - progress)
        if (strength > 0.001) {
          const peak = Math.min(WAVE_PEAK, Math.max(props.maxScale, 1))
          targetScale += (peak - targetScale) * strength
        }
      }
    }

    // 超大标题不允许被光标或波纹推过 cap。
    targetScale = Math.min(targetScale, props.maxScale)

    const targetWeight = latin ? 400 + influence * 340 : 400
    const targetWidth = latin ? 100 + influence * 20 : 100

    state.scale += (targetScale - state.scale) * ease
    state.skew += (targetSkew - state.skew) * ease
    state.shift += (targetShift - state.shift) * ease
    state.wght += (targetWeight - state.wght) * ease
    state.wdth += (targetWidth - state.wdth) * ease

    node.style.transform =
      `translate3d(${state.shift.toFixed(2)}px, 0, 0) ` +
      `scale(${state.scale.toFixed(4)}) skewX(${state.skew.toFixed(3)}deg)`

    if (latin && supportsVariation) {
      node.style.fontVariationSettings =
        `'wght' ${Math.round(state.wght)}, 'wdth' ${Math.round(state.wdth)}`
    }
  }
}

function start() {
  if (running || reduced) return
  running = true
  last = performance.now()
  raf = requestAnimationFrame(tick)
}

function stop() {
  running = false
  cancelAnimationFrame(raf)
}

function handleVisibility() {
  if (document.hidden) stop()
  else if (!reduced) start()
}

function handleMotion(event) {
  reduced = event.matches
  if (reduced) {
    stop()
    applyStatic()
  } else {
    measure()
    start()
  }
}

watch(chars, async () => {
  charEls.length = 0
  states.length = 0
  await nextTick()
  charEls.length = chars.value.length
  initStates()
  measure()
  if (reduced) applyStatic()
})

onMounted(async () => {
  initStates()

  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  reduced = motionQuery.matches
  motionQuery.addEventListener?.('change', handleMotion)

  document.addEventListener('visibilitychange', handleVisibility)
  window.addEventListener('resize', measure, { passive: true })

  await nextTick()
  charEls.length = chars.value.length
  measure()

  if (reduced) applyStatic()
  else start()

  document.fonts?.ready?.then(() => measure())

  if (typeof ResizeObserver !== 'undefined' && root.value) {
    resizeObserver = new ResizeObserver(() => measure())
    resizeObserver.observe(root.value)
  }
})

onBeforeUnmount(() => {
  stop()
  motionQuery?.removeEventListener?.('change', handleMotion)
  document.removeEventListener('visibilitychange', handleVisibility)
  window.removeEventListener('resize', measure)
  resizeObserver?.disconnect()
})
</script>

<template>
  <span
    ref="root"
    class="tp"
    :class="className"
    :style="{ fontSize: `max(${minFontSize}px, 1em)` }"
    @pointerenter="onPointerEnter"
    @pointermove="onPointerMove"
    @pointerleave="onPointerLeave"
    @click="onClick"
  >
    <span class="tp__sr">{{ text }}</span>
    <span class="tp__chars" aria-hidden="true">
      <span
        v-for="(char, index) in chars"
        :key="index"
        :ref="setCharEl"
        :data-i="index"
        class="tp__char"
      >{{ char === ' ' ? ' ' : char }}</span>
    </span>
  </span>
</template>

<style scoped>
.tp {
  position: relative;
  display: inline-block;
  line-height: inherit;
  cursor: default;
  -webkit-user-select: none;
  user-select: none;
}

/* 读屏副本：绝对定位 + 1px 裁剪，既不占位也不重复显示。 */
.tp__sr {
  position: absolute;
  top: 0;
  left: 0;
  width: 1px;
  height: 1px;
  margin: -1px;
  padding: 0;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  clip-path: inset(50%);
  -webkit-clip-path: inset(50%);
  white-space: nowrap;
  border: 0;
  pointer-events: none;
}

.tp__chars {
  display: inline;
}

.tp__char {
  display: inline-block;
  transform-origin: 50% 55%;
  backface-visibility: hidden;
  will-change: transform;
}

@media (prefers-reduced-motion: reduce) {
  .tp__char {
    transform: none !important;
    font-variation-settings: normal !important;
    will-change: auto;
  }
}
</style>
