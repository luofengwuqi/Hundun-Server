<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

/**
 * Hero 下方统计条：全宽、上下细线，四块等分。
 * 数字用 rAF 做一次 CountUp；prefers-reduced-motion 下直接落值。
 */
const props = defineProps({
  visible: { type: Number, default: 0 },
  online: { type: Number, default: 0 },
  preparing: { type: Number, default: 0 },
  identities: { type: Number, default: 0 },
  loading: { type: Boolean, default: false },
})

const cells = computed(() => [
  { key: 'visible', label: '可见服务', value: props.visible },
  { key: 'online', label: '在线', value: props.online },
  { key: 'preparing', label: '筹备中', value: props.preparing },
  { key: 'identities', label: '身份数', value: props.identities },
])

const display = ref([0, 0, 0, 0])

let raf = 0
let reduced = false
let motionQuery = null

function animate() {
  cancelAnimationFrame(raf)
  const targets = cells.value.map((cell) => cell.value)

  if (reduced) {
    display.value = [...targets]
    return
  }

  const from = [...display.value]
  const start = performance.now()
  const duration = 900
  const step = (now) => {
    const progress = Math.min(1, (now - start) / duration)
    const eased = 1 - Math.pow(1 - progress, 3)
    display.value = targets.map((target, index) =>
      Math.round(from[index] + (target - from[index]) * eased),
    )
    if (progress < 1) raf = requestAnimationFrame(step)
  }
  raf = requestAnimationFrame(step)
}

function handleMotion(event) {
  reduced = event.matches
  animate()
}

watch(
  () => cells.value.map((cell) => cell.value).join(','),
  () => {
    if (!props.loading) animate()
  },
)

onMounted(() => {
  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  reduced = motionQuery.matches
  motionQuery.addEventListener?.('change', handleMotion)
  if (props.loading) display.value = [0, 0, 0, 0]
  else animate()
})

onBeforeUnmount(() => {
  cancelAnimationFrame(raf)
  motionQuery?.removeEventListener?.('change', handleMotion)
})
</script>

<template>
  <section class="stats" aria-label="站点统计">
    <div class="stats__inner">
      <div v-for="(cell, index) in cells" :key="cell.key" class="stats__cell">
        <span class="stats__num">{{ loading ? '—' : display[index] }}</span>
        <span class="stats__label">{{ cell.label }}</span>
      </div>
    </div>
  </section>
</template>

<style scoped>
.stats {
  position: relative;
  z-index: 2;
  width: 100%;
  border-top: 1px solid var(--c-line);
  border-bottom: 1px solid var(--c-line);
  background-color: var(--c-bg);
  background-image: var(--texture-grain);
}

.stats__inner {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  width: min(1240px, calc(100% - clamp(32px, 10vw, 144px)));
  margin: 0 auto;
}

.stats__cell {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 10px;
  min-height: 60px;
  padding: 14px 10px;
  border-left: 1px solid var(--c-line);
}

.stats__cell:first-child {
  border-left: 0;
}

.stats__num {
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.03em;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.stats__label {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.18em;
  line-height: 1.4;
  text-transform: uppercase;
  white-space: nowrap;
}

@media (max-width: 720px) {
  .stats__inner {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    width: calc(100% - 32px);
  }

  .stats__cell {
    min-height: 52px;
    padding: 10px 8px;
    border-top: 1px solid var(--c-line);
  }

  .stats__cell:nth-child(-n + 2) {
    border-top: 0;
  }

  .stats__cell:nth-child(odd) {
    border-left: 0;
  }

  .stats__num {
    font-size: 21px;
  }

  .stats__label {
    font-size: 10px;
    letter-spacing: 0.14em;
  }
}
</style>
