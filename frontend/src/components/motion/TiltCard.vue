<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * 服务卡片外壳：3D 悬停倾斜 + 磁吸位移 + 跟随光标的高光。
 *
 * 倾斜只发生在内层，卡片本身的语义与焦点环不受影响。
 * 能力判定以真实指针事件为准（pointerType === 'mouse' / 'pen'）：
 * 触摸设备即使媒体查询报告 hover，也不会启用倾斜；
 * prefers-reduced-motion 下关闭倾斜，只保留入场。
 */
const props = defineProps({
  /** 入场延迟（毫秒），由列表索引计算。 */
  delay: { type: Number, default: 0 },
  maxTilt: { type: Number, default: 8 },
  magnetic: { type: Number, default: 6 },
})

const root = ref(null)
const inner = ref(null)
const live = ref(false)

let raf = 0
let running = false
let hovering = false
let last = 0
let reduced = false
let motionQuery = null

const target = { rx: 0, ry: 0, tx: 0, ty: 0, mx: 50, my: 50 }
const current = { rx: 0, ry: 0, tx: 0, ty: 0, mx: 50, my: 50 }

function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value))
}

function isMouseLike(event) {
  const type = event.pointerType
  if (!type) return true // 老浏览器没有 pointerType，按鼠标处理
  return type !== 'touch'
}

function updateCapability() {
  reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  const canHover = window.matchMedia('(hover: hover)').matches
  live.value = canHover && !reduced
  if (!live.value) reset(true)
}

function apply() {
  const el = inner.value
  if (!el) return
  el.style.transform =
    `translate3d(${current.tx.toFixed(2)}px, ${current.ty.toFixed(2)}px, 0) ` +
    `rotateX(${current.rx.toFixed(3)}deg) rotateY(${current.ry.toFixed(3)}deg)`
  el.style.setProperty('--tilt-mx', `${current.mx.toFixed(2)}%`)
  el.style.setProperty('--tilt-my', `${current.my.toFixed(2)}%`)
}

function onPointerMove(event) {
  if (reduced || !root.value) return
  // 触摸与笔的拖动不触发悬停倾斜；真实鼠标事件到来时再点亮（不依赖媒体查询）。
  if (!isMouseLike(event)) return
  if (!live.value) live.value = true

  const rect = root.value.getBoundingClientRect()
  if (!rect.width || !rect.height) return

  const nx = clamp(((event.clientX - rect.left) / rect.width) * 2 - 1, -1, 1)
  const ny = clamp(((event.clientY - rect.top) / rect.height) * 2 - 1, -1, 1)

  target.ry = nx * props.maxTilt
  target.rx = -ny * props.maxTilt
  target.tx = nx * props.magnetic
  target.ty = ny * props.magnetic
  target.mx = ((event.clientX - rect.left) / rect.width) * 100
  target.my = ((event.clientY - rect.top) / rect.height) * 100

  hovering = true
  start()
}

function onPointerLeave() {
  hovering = false
  reset()
}

function reset(immediate = false) {
  target.rx = 0
  target.ry = 0
  target.tx = 0
  target.ty = 0
  target.mx = 50
  target.my = 50

  if (immediate) {
    Object.assign(current, target)
    apply()
  } else {
    start()
  }
}

function tick(now) {
  if (!running) return
  raf = requestAnimationFrame(tick)

  const delta = clamp((now - last) / 1000 || 0.016, 0.001, 0.05)
  last = now
  const ease = 1 - Math.pow(1 - 0.16, delta * 60)

  current.rx += (target.rx - current.rx) * ease
  current.ry += (target.ry - current.ry) * ease
  current.tx += (target.tx - current.tx) * ease
  current.ty += (target.ty - current.ty) * ease
  current.mx += (target.mx - current.mx) * ease
  current.my += (target.my - current.my) * ease

  apply()

  if (
    !hovering &&
    Math.abs(current.rx) < 0.01 &&
    Math.abs(current.ry) < 0.01 &&
    Math.abs(current.tx) < 0.01 &&
    Math.abs(current.ty) < 0.01
  ) {
    stop()
  }
}

function start() {
  if (running || !live.value) return
  running = true
  last = performance.now()
  raf = requestAnimationFrame(tick)
}

function stop() {
  running = false
  cancelAnimationFrame(raf)
}

function handleMotion() {
  updateCapability()
}

function handleVisibility() {
  if (document.hidden) stop()
  else if (hovering) start()
}

onMounted(() => {
  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  motionQuery.addEventListener?.('change', handleMotion)

  updateCapability()
  window.addEventListener('resize', updateCapability, { passive: true })
  document.addEventListener('visibilitychange', handleVisibility)
})

onBeforeUnmount(() => {
  stop()
  motionQuery?.removeEventListener?.('change', handleMotion)
  window.removeEventListener('resize', updateCapability)
  document.removeEventListener('visibilitychange', handleVisibility)
})
</script>

<template>
  <div
    ref="root"
    class="tilt"
    :class="{ 'tilt--live': live }"
    :style="{ '--tilt-delay': `${delay}ms` }"
    @pointerenter="onPointerMove"
    @pointermove="onPointerMove"
    @pointerleave="onPointerLeave"
    @pointercancel="onPointerLeave"
  >
    <div ref="inner" class="tilt__inner">
      <slot />
      <span class="tilt__glow" aria-hidden="true" />
    </div>
  </div>
</template>

<style scoped>
.tilt {
  height: 100%;
  border-radius: var(--r-card);
  perspective: 800px;
}

.tilt__inner {
  position: relative;
  height: 100%;
  border-radius: inherit;
  transform-style: preserve-3d;
}

.tilt--live .tilt__inner {
  will-change: transform;
}

.tilt__inner > :slotted(*) {
  height: 100%;
  animation: tilt-in 0.62s var(--ease-out) var(--tilt-delay, 0ms) backwards;
}

.tilt__glow {
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: radial-gradient(
    circle 220px at var(--tilt-mx, 50%) var(--tilt-my, 50%),
    var(--c-primary-soft),
    transparent 70%
  );
  mix-blend-mode: multiply;
  opacity: 0;
  pointer-events: none;
  transition: opacity 0.28s var(--ease-out);
}

@media (hover: hover) {
  .tilt--live:hover .tilt__glow {
    opacity: 0.55;
  }
}

@keyframes tilt-in {
  from {
    opacity: 0;
    translate: 0 18px;
    filter: blur(7px);
  }
  to {
    opacity: 1;
    translate: 0 0;
    filter: blur(0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .tilt__inner > :slotted(*) {
    animation: none;
  }

  .tilt__glow {
    display: none;
  }
}
</style>
