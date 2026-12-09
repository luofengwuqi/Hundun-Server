<template>
  <canvas
    ref="canvasEl"
    class="snow"
    :class="{ 'is-on': active }"
    aria-hidden="true"
  ></canvas>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

/*
 * 下雪：一块全屏 canvas，粒子按视口面积给量，只画小圆点。
 * 参考主流实现的三条共识——Canvas 而非 DOM、rAF 驱动、DPR 适配；
 * 另加两条：不在屏上就停 rAF，prefers-reduced-motion 时完全不动。
 */
const props = defineProps({
  active: { type: Boolean, default: false },
})

const DENSITY = 20000 // 每多少平方像素一颗，数字越大越稀
const MAX_FLAKES = 130
const MIN_FLAKES = 34
const INK = '62, 46, 34' // 与正文同色，压成很淡的灰，落在纸面上像雪屑

const canvasEl = ref(null)

let ctx = null
let flakes = []
let raf = 0
let running = false
let reduced = false
let w = 0
let h = 0
let dpr = 1

function makeFlake(anywhere) {
  return {
    x: Math.random() * w,
    y: anywhere ? Math.random() * h : -12,
    r: 0.7 + Math.random() * 1.6,
    vy: 0.16 + Math.random() * 0.5, // 下落速度，刻意很慢
    drift: 0.3 + Math.random() * 0.6, // 左右摆幅
    phase: Math.random() * Math.PI * 2,
    alpha: 0.08 + Math.random() * 0.22,
  }
}

function seed() {
  const target = Math.round((w * h) / DENSITY)
  const count = Math.min(MAX_FLAKES, Math.max(MIN_FLAKES, target))
  flakes = Array.from({ length: count }, () => makeFlake(true))
}

function resize() {
  const el = canvasEl.value
  if (!el) return
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  w = window.innerWidth
  h = window.innerHeight
  el.width = Math.floor(w * dpr)
  el.height = Math.floor(h * dpr)
  el.style.width = `${w}px`
  el.style.height = `${h}px`
  ctx = el.getContext('2d')
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  seed()
  // 没在跑（未展开的第一屏）就留空画布，别留下静止的雪点
  if (running) draw()
  else ctx.clearRect(0, 0, w, h)
}

function draw() {
  if (!ctx) return
  ctx.clearRect(0, 0, w, h)
  ctx.fillStyle = `rgba(${INK}, 1)`
  for (const f of flakes) {
    ctx.globalAlpha = f.alpha
    ctx.beginPath()
    ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2)
    ctx.fill()
  }
  ctx.globalAlpha = 1
}

function step() {
  for (const f of flakes) {
    f.phase += 0.006 + f.r * 0.002
    f.y += f.vy
    f.x += Math.sin(f.phase) * f.drift * 0.32
    if (f.y - f.r > h) {
      const next = makeFlake(false)
      next.x = Math.random() * w
      Object.assign(f, next)
    }
    if (f.x < -10) f.x = w + 10
    else if (f.x > w + 10) f.x = -10
  }
  draw()
  raf = window.requestAnimationFrame(step)
}

function start() {
  if (running || reduced) return
  running = true
  raf = window.requestAnimationFrame(step)
}

function stop() {
  if (!running) return
  running = false
  window.cancelAnimationFrame(raf)
}

function onVisibility() {
  if (document.hidden) stop()
  else if (props.active) start()
}

onMounted(() => {
  reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  resize()
  window.addEventListener('resize', resize)
  document.addEventListener('visibilitychange', onVisibility)
  if (props.active) start()
})

watch(
  () => props.active,
  (on) => {
    if (on) start()
    else {
      stop()
      ctx?.clearRect(0, 0, w, h)
    }
  },
)

onBeforeUnmount(() => {
  stop()
  window.removeEventListener('resize', resize)
  document.removeEventListener('visibilitychange', onVisibility)
})
</script>

<style scoped>
.snow {
  position: fixed;
  inset: 0;
  z-index: 5;
  pointer-events: none;
  opacity: 0;
  transition: opacity 700ms ease;
}

.snow.is-on {
  opacity: 1;
}
</style>
