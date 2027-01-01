<template>
  <div
    v-show="visible"
    class="tcur"
    :class="{ 'is-snap': snapped, 'is-pressed': pressed }"
    aria-hidden="true"
  >
    <div ref="boxEl" class="tcur__box">
      <span class="tcur__c tcur__c--tl"></span>
      <span class="tcur__c tcur__c--tr"></span>
      <span class="tcur__c tcur__c--bl"></span>
      <span class="tcur__c tcur__c--br"></span>
    </div>
    <span ref="dotEl" class="tcur__dot"></span>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps({
  active: { type: Boolean, default: false },
})
const visible = defineModel('visible', { type: Boolean, required: true })

const SIZE = 26
const PAD = 7
const SPIN_SPEED = 360 / 2500
const CORNERS = [[-1, -1], [1, -1], [-1, 1], [1, 1]]
const POINTER_MEDIA = '(hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference)'
const TARGET_SELECTOR = 'a[href], button:not(:disabled), [data-cursor]'

const boxEl = ref(null)
const dotEl = ref(null)
const snapped = ref(false)
const pressed = ref(false)

let raf = 0
let pointerMedia
let tracking = false
let point = null
let rect = null
let corners = null
let needsHitTest = false
let lastFrame = 0
let spin = 0

function updatePosition(time) {
  raf = 0
  const box = boxEl.value
  const dot = dotEl.value
  if (!box || !dot || !point) return

  corners ??= CORNERS.map(([sideX, sideY]) => ({
    x: point.x + sideX * SIZE / 2,
    y: point.y + sideY * SIZE / 2,
    angle: 0,
  }))
  if (needsHitTest) {
    const target = document.elementFromPoint(point.x, point.y)?.closest(TARGET_SELECTOR)
    rect = target && !target.closest('[inert], [aria-disabled="true"]') ? target.getBoundingClientRect() : null
    snapped.value = Boolean(rect)
    needsHitTest = false
  }

  const elapsed = lastFrame ? Math.min(time - lastFrame, 40) : 16.67
  const blend = 1 - Math.exp(-elapsed / 54)
  const padding = pressed.value ? PAD - 3 : PAD
  const size = pressed.value ? SIZE - 6 : SIZE
  spin = rect ? 0 : (spin + elapsed * SPIN_SPEED) % 360
  const radians = spin * Math.PI / 180
  const cosine = Math.cos(radians)
  const sine = Math.sin(radians)

  let moving = false
  for (const [index, [sideX, sideY]] of CORNERS.entries()) {
    const corner = corners[index]
    const goal = {
      x: rect ? (sideX < 0 ? rect.left - padding : rect.right + padding) : point.x + (sideX * cosine - sideY * sine) * size / 2,
      y: rect ? (sideY < 0 ? rect.top - padding : rect.bottom + padding) : point.y + (sideX * sine + sideY * cosine) * size / 2,
    }
    for (const key of ['x', 'y']) {
      const delta = goal[key] - corner[key]
      const close = Math.abs(delta) < 0.2
      corner[key] = close ? goal[key] : corner[key] + delta * blend
      moving ||= !close
    }
    const turn = ((spin - corner.angle + 540) % 360) - 180
    const aligned = Math.abs(turn) < 0.2
    corner.angle = aligned ? spin : (corner.angle + turn * blend + 360) % 360
    moving ||= !aligned
    box.children[index].style.transform = `translate3d(${corner.x}px, ${corner.y}px, 0) rotate(${corner.angle}deg)`
  }
  dot.style.translate = `${point.x}px ${point.y}px`
  visible.value = true

  if (!rect || moving) {
    lastFrame = time
    queuePosition()
  } else {
    lastFrame = 0
  }
}

function queuePosition() {
  if (!raf) raf = window.requestAnimationFrame(updatePosition)
}

function onPointerMove(event) {
  if (event.pointerType !== 'mouse') {
    resetCursor()
    return
  }
  point = { x: event.clientX, y: event.clientY }
  refreshTarget()
}

function refreshTarget() {
  if (!point) return
  needsHitTest = true
  queuePosition()
}

function onPointerDown(event) {
  if (event.pointerType !== 'mouse' || !point || event.button !== 0) return
  pressed.value = true
  refreshTarget()
}

function releasePointer() {
  pressed.value = false
  refreshTarget()
}

function resetCursor() {
  window.cancelAnimationFrame(raf)
  raf = 0
  point = null
  rect = null
  corners = null
  needsHitTest = false
  lastFrame = 0
  spin = 0
  snapped.value = false
  pressed.value = false
  visible.value = false
}

function syncTracking() {
  if (!props.active || !pointerMedia?.matches) {
    stopTracking()
    return
  }
  if (tracking) return
  tracking = true
  window.addEventListener('pointermove', onPointerMove, { passive: true })
  window.addEventListener('pointerdown', onPointerDown, { passive: true })
  window.addEventListener('pointerup', releasePointer, { passive: true })
  window.addEventListener('pointercancel', resetCursor)
  window.addEventListener('scroll', refreshTarget, { capture: true, passive: true })
  window.addEventListener('resize', refreshTarget)
  window.addEventListener('blur', resetCursor)
  document.addEventListener('visibilitychange', resetCursor)
  document.documentElement.addEventListener('pointerleave', resetCursor)
}

function stopTracking() {
  if (!tracking) return
  tracking = false
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerdown', onPointerDown)
  window.removeEventListener('pointerup', releasePointer)
  window.removeEventListener('pointercancel', resetCursor)
  window.removeEventListener('scroll', refreshTarget, true)
  window.removeEventListener('resize', refreshTarget)
  window.removeEventListener('blur', resetCursor)
  document.removeEventListener('visibilitychange', resetCursor)
  document.documentElement.removeEventListener('pointerleave', resetCursor)
  resetCursor()
}

onMounted(() => {
  pointerMedia = window.matchMedia(POINTER_MEDIA)
  pointerMedia.addEventListener('change', syncTracking)
  syncTracking()
})

watch(() => props.active, syncTracking)

onBeforeUnmount(() => {
  pointerMedia?.removeEventListener('change', syncTracking)
  stopTracking()
})
</script>

<style scoped>
.tcur {
  position: fixed;
  top: 0;
  left: 0;
  z-index: 40;
  pointer-events: none;
}

.tcur__box {
  position: absolute;
  inset: 0 auto auto 0;
}

.tcur__c {
  position: absolute;
  top: 0;
  left: 0;
  width: 9px;
  height: 9px;
  border: 0 solid rgba(62, 46, 34, 0.7);
  transition: border-color 220ms ease;
}

.tcur__c--tl {
  transform-origin: top left;
  border-top-width: 1px;
  border-left-width: 1px;
}

.tcur__c--tr {
  margin-left: -9px;
  transform-origin: top right;
  border-top-width: 1px;
  border-right-width: 1px;
}

.tcur__c--bl {
  margin-top: -9px;
  transform-origin: bottom left;
  border-bottom-width: 1px;
  border-left-width: 1px;
}

.tcur__c--br {
  margin: -9px 0 0 -9px;
  transform-origin: bottom right;
  border-bottom-width: 1px;
  border-right-width: 1px;
}

.tcur__dot {
  position: absolute;
  top: 0;
  left: 0;
  width: 4px;
  height: 4px;
  margin: -2px 0 0 -2px;
  border-radius: 50%;
  background: var(--ink);
  transition: scale 160ms ease;
}

.tcur.is-pressed .tcur__dot {
  scale: 0.65;
}

.tcur.is-snap .tcur__c {
  border-color: rgba(62, 46, 34, 0.5);
}
</style>
