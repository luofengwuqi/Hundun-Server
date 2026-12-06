<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * 分组编号：180px 描边数字压在背景里，前面是中文组名、数量与一条展开的细线。
 * 进入视口后用 IntersectionObserver 触发一次，只揭示不隐藏。
 */
const props = defineProps({
  number: { type: String, default: '01' },
  label: { type: String, default: '' },
  count: { type: Number, default: 0 },
  headingId: { type: String, default: '' },
})

const root = ref(null)
const revealed = ref(false)
const chars = () => Array.from(props.label || '')

let observer = null

onMounted(() => {
  if (typeof IntersectionObserver === 'undefined') {
    revealed.value = true
    return
  }
  observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue
        revealed.value = true
        observer?.disconnect()
      }
    },
    { threshold: 0.25, rootMargin: '0px 0px -8% 0px' },
  )
  if (root.value) observer.observe(root.value)
})

onBeforeUnmount(() => {
  observer?.disconnect()
})
</script>

<template>
  <header ref="root" class="section-number" :class="{ 'is-revealed': revealed }">
    <span class="section-number__ghost" aria-hidden="true">{{ number }}</span>

    <div class="section-number__body">
      <h3 :id="headingId" class="section-number__label">
        <span
          v-for="(char, index) in chars()"
          :key="index"
          class="section-number__char"
          :style="{ '--ci': index }"
        >{{ char }}</span>
      </h3>
      <span class="section-number__count">{{ count }} 个</span>
      <span class="section-number__line" aria-hidden="true" />
    </div>
  </header>
</template>

<style scoped>
.section-number {
  position: relative;
  display: flex;
  align-items: flex-end;
  min-height: clamp(104px, 13vw, 150px);
  margin-bottom: clamp(20px, 3vw, 30px);
}

.section-number__ghost {
  position: absolute;
  z-index: 0;
  bottom: -0.18em;
  left: clamp(-10px, -0.6vw, 0px);
  color: transparent;
  font-family: var(--font-sans);
  font-size: clamp(120px, 15vw, 180px);
  font-weight: 900;
  letter-spacing: -0.05em;
  line-height: 0.72;
  opacity: 0.12;
  -webkit-text-stroke: 1px var(--c-ink);
  pointer-events: none;
  user-select: none;
}

.section-number__body {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: baseline;
  gap: clamp(10px, 1.4vw, 18px);
  width: 100%;
  margin-left: clamp(72px, 11vw, 148px);
  padding-bottom: 6px;
}

.section-number__label {
  flex: none;
  color: var(--c-ink);
  font-size: clamp(22px, 2.6vw, 34px);
  font-weight: 600;
  letter-spacing: 0.02em;
  line-height: 1;
}

.section-number__char {
  display: inline-block;
  opacity: 0;
  translate: 0 0.35em;
  filter: blur(5px);
}

.section-number.is-revealed .section-number__char {
  animation: section-char-in 0.55s var(--ease-out) both;
  animation-delay: calc(var(--ci, 0) * 46ms + 80ms);
}

.section-number__count {
  flex: none;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: var(--fs-label);
  letter-spacing: 0.08em;
  white-space: nowrap;
}

.section-number__line {
  flex: 1;
  height: 1px;
  min-width: 24px;
  background: var(--c-ink-3);
  opacity: 0.55;
  transform: scaleX(0);
  transform-origin: left center;
  transition: transform 1s var(--ease-out) 0.12s, opacity 0.3s linear;
}

.section-number.is-revealed .section-number__line {
  transform: scaleX(1);
}

@keyframes section-char-in {
  from {
    opacity: 0;
    translate: 0 0.35em;
    filter: blur(5px);
  }
  to {
    opacity: 1;
    translate: 0 0;
    filter: blur(0);
  }
}

@media (max-width: 720px) {
  .section-number {
    min-height: 92px;
  }

  .section-number__ghost {
    font-size: 104px;
    bottom: -0.14em;
  }

  .section-number__body {
    margin-left: 58px;
    gap: 10px;
  }

  .section-number__label {
    font-size: 21px;
  }

  .section-number__count {
    font-size: 11px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .section-number__char {
    opacity: 1;
    translate: none;
    filter: none;
  }

  .section-number__line {
    transform: scaleX(1);
  }
}
</style>
