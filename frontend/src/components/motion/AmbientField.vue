<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * 背景氛围层：暖色光斑缓慢漂移 + 极细纸张颗粒。
 *
 * 两层 canvas：光斑层按 ~30fps 重绘，颗粒层只在尺寸变化时重绘一次。
 * 页面隐藏时暂停；prefers-reduced-motion 下只保留静止的一帧。
 * 颜色全部从 tokens.css 的 CSS 变量读取，不新增色值。
 */
const blobCanvas = ref(null)
const grainCanvas = ref(null)

const FRAME_INTERVAL = 1000 / 30

let blobCtx = null
let grainCtx = null
let raf = 0
let running = false
let lastDraw = 0
let width = 0
let height = 0
let dpr = 1
let reduced = false
let motionQuery = null
let resizeQueued = false

const palette = {
  primary: '195, 39, 43',
  soft: '251, 234, 232',
  ink: '43, 38, 34',
}

const blobs = [
  {
    x: 0.16, y: 0.24, r: 0.48, color: 'primary', alpha: 0.05,
    ax: 0.055, ay: 0.045, sx: 0.00006, sy: 0.000045, px: 0, py: 1.2,
  },
  {
    x: 0.86, y: 0.16, r: 0.42, color: 'soft', alpha: 0.55,
    ax: 0.045, ay: 0.05, sx: 0.00005, sy: 0.00006, px: 2.1, py: 0.4,
  },
  {
    x: 0.78, y: 0.82, r: 0.5, color: 'primary', alpha: 0.04,
    ax: 0.05, ay: 0.04, sx: 0.000045, sy: 0.00005, px: 4.2, py: 2.6,
  },
  {
    x: 0.32, y: 0.78, r: 0.38, color: 'soft', alpha: 0.4,
    ax: 0.04, ay: 0.055, sx: 0.00006, sy: 0.00004, px: 1.3, py: 3.4,
  },
]

function hexToRgb(hex) {
  const match = /^#?([0-9a-f]{3}|[0-9a-f]{6})$/i.exec(String(hex || '').trim())
  if (!match) return null
  let value = match[1]
  if (value.length === 3) {
    value = value.split('').map((part) => part + part).join('')
  }
  const number = parseInt(value, 16)
  return `${(number >> 16) & 255}, ${(number >> 8) & 255}, ${number & 255}`
}

function readPalette() {
  const styles = getComputedStyle(document.documentElement)
  palette.primary =
    hexToRgb(styles.getPropertyValue('--c-primary')) || palette.primary
  palette.soft =
    hexToRgb(styles.getPropertyValue('--c-primary-soft')) || palette.soft
  palette.ink = hexToRgb(styles.getPropertyValue('--c-ink')) || palette.ink
}

function buildGrainTile() {
  const tile = document.createElement('canvas')
  const size = 180
  tile.width = size
  tile.height = size
  const context = tile.getContext('2d')
  const image = context.createImageData(size, size)
  const [r, g, b] = palette.ink.split(',').map((part) => parseInt(part, 10))
  for (let i = 0; i < image.data.length; i += 4) {
    image.data[i] = r
    image.data[i + 1] = g
    image.data[i + 2] = b
    image.data[i + 3] = Math.random() < 0.5 ? Math.random() * 15 : 0
  }
  context.putImageData(image, 0, 0)
  return tile
}

function draw(now) {
  if (!blobCtx) return
  const context = blobCtx
  context.clearRect(0, 0, width, height)
  const maxSide = Math.max(width, height)

  for (const blob of blobs) {
    const cx = (blob.x + Math.sin(now * blob.sx + blob.px) * blob.ax) * width
    const cy = (blob.y + Math.cos(now * blob.sy + blob.py) * blob.ay) * height
    const radius = blob.r * maxSide
    const rgb = palette[blob.color]
    const gradient = context.createRadialGradient(cx, cy, 0, cx, cy, radius)
    gradient.addColorStop(0, `rgba(${rgb}, ${blob.alpha})`)
    gradient.addColorStop(0.55, `rgba(${rgb}, ${blob.alpha * 0.42})`)
    gradient.addColorStop(1, `rgba(${rgb}, 0)`)
    context.fillStyle = gradient
    context.fillRect(cx - radius, cy - radius, radius * 2, radius * 2)
  }
}

function loop(now) {
  if (!running) return
  raf = requestAnimationFrame(loop)
  if (now - lastDraw < FRAME_INTERVAL) return
  lastDraw = now
  draw(now)
}

function start() {
  if (running || reduced) return
  running = true
  lastDraw = 0
  raf = requestAnimationFrame(loop)
}

function stop() {
  running = false
  cancelAnimationFrame(raf)
}

function resize() {
  const blob = blobCanvas.value
  const grain = grainCanvas.value
  if (!blob || !grain) return

  width = window.innerWidth
  height = window.innerHeight
  dpr = Math.min(window.devicePixelRatio || 1, 1.5)

  for (const canvas of [blob, grain]) {
    canvas.width = Math.round(width * dpr)
    canvas.height = Math.round(height * dpr)
    canvas.style.width = `${width}px`
    canvas.style.height = `${height}px`
  }

  blobCtx = blob.getContext('2d')
  grainCtx = grain.getContext('2d')
  blobCtx.setTransform(dpr, 0, 0, dpr, 0, 0)
  grainCtx.setTransform(dpr, 0, 0, dpr, 0, 0)

  const pattern = grainCtx.createPattern(buildGrainTile(), 'repeat')
  grainCtx.clearRect(0, 0, width, height)
  grainCtx.fillStyle = pattern
  grainCtx.fillRect(0, 0, width, height)

  draw(performance.now())
}

function queueResize() {
  if (resizeQueued) return
  resizeQueued = true
  requestAnimationFrame(() => {
    resizeQueued = false
    resize()
  })
}

function handleVisibility() {
  if (document.hidden) stop()
  else if (!reduced) start()
}

function handleMotion(event) {
  reduced = event.matches
  if (reduced) {
    stop()
    draw(performance.now())
  } else {
    start()
  }
}

onMounted(() => {
  readPalette()
  resize()

  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  reduced = motionQuery.matches
  motionQuery.addEventListener?.('change', handleMotion)

  document.addEventListener('visibilitychange', handleVisibility)
  window.addEventListener('resize', queueResize, { passive: true })
  window.addEventListener('orientationchange', queueResize, { passive: true })

  if (!reduced) start()
})

onBeforeUnmount(() => {
  stop()
  motionQuery?.removeEventListener?.('change', handleMotion)
  document.removeEventListener('visibilitychange', handleVisibility)
  window.removeEventListener('resize', queueResize)
  window.removeEventListener('orientationchange', queueResize)
})
</script>

<template>
  <div class="ambient" aria-hidden="true">
    <canvas ref="blobCanvas" class="ambient__blobs" />
    <canvas ref="grainCanvas" class="ambient__grain" />
  </div>
</template>

<style scoped>
.ambient {
  position: fixed;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
}

.ambient__blobs,
.ambient__grain {
  position: absolute;
  inset: 0;
  display: block;
  width: 100%;
  height: 100%;
}

.ambient__grain {
  opacity: 0.42;
  mix-blend-mode: multiply;
}

@media (prefers-reduced-motion: reduce) {
  .ambient {
    opacity: 0.85;
  }
}
</style>
