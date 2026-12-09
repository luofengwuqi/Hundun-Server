<template>
  <div
    v-show="active"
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
 * 只在细指针（鼠标）上启用；触屏不挂。
 */
const props = defineProps({
  active: { type: Boolean, default: false },
})

const SIZE = 26 // 静止时的准星边长
const PAD = 7 // 吸附时比元素外扩多少
const LERP = 0.22 // 跟随速度，越小越"重"

const boxEl = ref(null)
const snapped = ref(false)

let raf = 0
let fine = false
let cur = { x: -100, y: -100, w: SIZE, h: SIZE }
let aim = { x: -100, y: -100, w: SIZE, h: SIZE }

function pick(event) {
  const el = event.target instanceof Element ? event.target.closest('a, button, [data-cursor]') : null
  if (!el) {
    snapped.value = false
    aim.w = SIZE
    aim.h = SIZE
    aim.x = event.clientX - SIZE / 2
    aim.y = event.clientY - SIZE / 2
    return
  }
  const rect = el.getBoundingClientRect()
  snapped.value = true
  aim.x = rect.left - PAD
  aim.y = rect.top - PAD
  aim.w = rect.width + PAD * 2
  aim.h = rect.height + PAD * 2
}

function tick() {
  cur.x += (aim.x - cur.x) * LERP
  cur.y += (aim.y - cur.y) * LERP
  cur.w += (aim.w - cur.w) * LERP
  cur.h += (aim.h - cur.h) * LERP
  const el = boxEl.value
  if (el) {
    el.style.transform = `translate3d(${cur.x.toFixed(2)}px, ${cur.y.toFixed(2)}px, 0)`
    el.style.width = `${cur.w.toFixed(2)}px`
    el.style.height = `${cur.h.toFixed(2)}px`
  }
  raf = window.requestAnimationFrame(tick)
}

function start() {
  if (fine) return
  fine = true
  window.addEventListener('pointermove', pick, { passive: true })
  raf = window.requestAnimationFrame(tick)
}

function stop() {
  if (!fine) return
  fine = false
  window.removeEventListener('pointermove', pick)
  window.cancelAnimationFrame(raf)
  snapped.value = false
}

onMounted(() => {
  if (!window.matchMedia('(pointer: fine)').matches) return
  if (props.active) start()
})

watch(
  () => props.active,
  (on) => (on ? start() : stop()),
)

onBeforeUnmount(stop)
</script>

<style scoped>
.tcur {
  position: fixed;
  top: 0;
  left: 0;
  z-index: 40;
  pointer-events: none;
  will-change: transform, width, height;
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
