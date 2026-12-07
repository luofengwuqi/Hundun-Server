<template>
  <span class="brand" :class="{ reverse }">
    <img class="brand-logo" :src="logo" alt="" :style="{ height: `${size}px` }" />
    <span v-if="wordmark" class="brand-word">Hundun <em>Server</em></span>
  </span>
</template>

<script setup>
import { computed } from 'vue'
import logoLight from '@/assets/brand/logo.svg'
import logoReverse from '@/assets/brand/logo-reverse.svg'

const props = defineProps({
  /** 图形高度，24–40 之间（DESIGN.md §10） */
  size: { type: Number, default: 32 },
  /** 红底 / 深底时用米白线稿版 */
  reverse: { type: Boolean, default: false },
  wordmark: { type: Boolean, default: true },
})

const logo = computed(() => (props.reverse ? logoReverse : logoLight))
</script>

<style scoped>
.brand {
  display: inline-flex;
  align-items: center;
  gap: var(--sp-3);
  color: var(--c-text);
}

.brand-logo {
  width: auto;
}

.brand-word {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 500;
  letter-spacing: 0.02em;
  white-space: nowrap;
}

.brand-word em {
  font-style: normal;
  color: var(--c-primary);
}

.reverse {
  color: #fff8e8;
}

.reverse .brand-word em {
  color: #fff8e8;
}
</style>
