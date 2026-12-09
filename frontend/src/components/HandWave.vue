<template>
  <!-- 手绘波浪线：标题下的"划重点"，描边动画一次画完 -->
  <svg
    class="wave"
    :viewBox="`0 0 ${width} 10`"
    :style="{ width: `${width}px` }"
    aria-hidden="true"
    preserveAspectRatio="none"
  >
    <path
      class="wave-path"
      :d="`M2 6 ${segments}`"
      fill="none"
      :stroke="color"
      stroke-width="2.4"
      stroke-linecap="round"
    />
  </svg>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  width: { type: Number, default: 120 },
  color: { type: String, default: 'var(--c-primary)' },
})

// 每 16px 起伏一次，像用笔随手划的一道
const segments = computed(() => {
  const count = Math.max(2, Math.floor((props.width - 4) / 16))
  return Array.from({ length: count }, (_, index) => {
    const x = 2 + (index + 1) * 16
    const lift = index % 2 === 0 ? 1.5 : 9
    return `Q ${x - 8} ${lift} ${Math.min(x, props.width - 2)} 6`
  }).join(' ')
})
</script>

<style scoped>
.wave {
  height: 10px;
  overflow: visible;
}

.wave-path {
  stroke-dasharray: 600;
  stroke-dashoffset: 600;
  animation: draw 700ms var(--ease-out) 240ms forwards;
}

@keyframes draw {
  to {
    stroke-dashoffset: 0;
  }
}
</style>
