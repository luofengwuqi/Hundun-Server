<template>
  <div
    v-show="visible"
    ref="boxEl"
    class="tcur"
    :class="{ 'is-snap': snapped }"
    aria-hidden="true"
  >
    <span class="tcur__c tcur__c--tl"></span>
    <span class="tcur__c tcur__c--tr"></span>
    <span class="tcur__c tcur__c--bl"></span>
    <span class="tcur__c tcur__c--br"></span>
    <span class="tcur__dot"></span>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

/*
 * 参考 reactbits「Target Cursor」：四角括号组成的准星跟着指针走，
 * 遇到可点元素时四角张开、吸附到它的边框上；离开后收回成一个小准星。
 * 只在支持悬停的细指针上启用。
 */
const props = defineProps({
  active: { type: Boolean, default: false },
})
const visible = defineModel('visible', { type: Boolean, required: true })

const SIZE = 26 // 静止时的准星边长
const PAD = 7 // 吸附时比元素外扩多少
const POINTER_MEDIA = '(hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference)'

const boxEl = ref(null)
const snapped = ref(false)

let raf = 0
let pointerMedia
let tracking = false
let point = null

function updatePosition() {
  raf = 0
  const box = boxEl.value
  if (!box || !point) return

  const hit = point.target ?? document.elementFromPoint(point.clientX, point.clientY)
  const target = hit instanceof Element ? hit.closest('a, button, [data-cursor]') : null
  const rect = target?.getBoundingClientRect()
  const left = rect ? rect.left - PAD : point.clientX - SIZE / 2
  const top = rect ? rect.top - PAD : point.clientY - SIZE / 2
  const width = `${rect ? Math.round(rect.width + PAD * 2) : SIZE}px`
  const height = `${rect ? Math.round(rect.height + PAD * 2) : SIZE}px`
  const transform = `translate3d(${left}px, ${top}px, 0px)`

  if (box.style.transform !== transform) box.style.transform = transform
  if (box.style.width !== width) box.style.width = width
  if (box.style.height !== height) box.style.height = height
  snapped.value = Boolean(rect)
  visible.value = true
}

function queuePosition() {
  if (!raf) raf = window.requestAnimationFrame(updatePosition)
}

function onPointerMove(event) {
  if (event.pointerType !== 'mouse') {
    resetCursor()
    return
  }
  point = { clientX: event.clientX, clientY: event.clientY, target: event.target }
  queuePosition()
}

function refreshTarget() {
  if (!point) return
  point.target = null
  queuePosition()
}

function resetCursor() {
  window.cancelAnimationFrame(raf)
  raf = 0
  point = null
  snapped.value = false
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
  window.addEventListener('scroll', refreshTarget, { capture: true, passive: true })
  window.addEventListener('resize', refreshTarget)
  window.addEventListener('blur', resetCursor)
  document.documentElement.addEventListener('pointerleave', resetCursor)
}

function stopTracking() {
  if (!tracking) return
  tracking = false
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('scroll', refreshTarget, true)
  window.removeEventListener('resize', refreshTarget)
  window.removeEventListener('blur', resetCursor)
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
  will-change: transform;
}

.tcur__c {
  position: absolute;
  width: 9px;
  height: 9px;
  border: 0 solid rgba(62, 46, 34, 0.7);
  transition: border-color 220ms ease;
}

.tcur__c--tl {
  top: 0;
  left: 0;
  border-top-width: 1px;
  border-left-width: 1px;
}

.tcur__c--tr {
  top: 0;
  right: 0;
  border-top-width: 1px;
  border-right-width: 1px;
}

.tcur__c--bl {
  bottom: 0;
  left: 0;
  border-bottom-width: 1px;
  border-left-width: 1px;
}

.tcur__c--br {
  bottom: 0;
  right: 0;
  border-bottom-width: 1px;
  border-right-width: 1px;
}

/* 中间的小点：静止时有，吸附到元素上就收掉 */
.tcur__dot {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 2px;
  height: 2px;
  margin: -1px 0 0 -1px;
  border-radius: 50%;
  background: rgba(62, 46, 34, 0.6);
  opacity: 1;
  transition: opacity 180ms ease;
}

.tcur.is-snap .tcur__dot {
  opacity: 0;
}

.tcur.is-snap .tcur__c {
  border-color: rgba(62, 46, 34, 0.5);
}
</style>
