<template>
  <div class="empty">
    <!-- 简笔：一扇关着的门，门缝里透出一点光 -->
    <svg class="empty-art" viewBox="0 0 160 120" width="160" height="120" aria-hidden="true">
      <path d="M36 108 38 26c0-3 2-5 5-5h58c3 0 5 2 5 5l-2 82" fill="#FFFDF7" stroke="#EBDFC9" stroke-width="2.5" stroke-linejoin="round" />
      <path d="M36 108h68" stroke="#C3272B" stroke-width="2.5" stroke-linecap="round" />
      <path d="M47 36c14-4 30-4 50 0" stroke="#EBDFC9" stroke-width="2" stroke-linecap="round" fill="none" />
      <circle cx="96" cy="68" r="3.5" fill="#C3272B" />
      <path d="M108 108c10-6 20-6 30-1" stroke="#EBDFC9" stroke-width="2" stroke-linecap="round" fill="none" />
      <path d="M22 108h116" stroke="#EBDFC9" stroke-width="2.5" stroke-linecap="round" />
      <path d="M120 40c6 2 8 8 4 14M128 34c10 4 13 14 6 24" stroke="#F2B8B5" stroke-width="2" stroke-linecap="round" fill="none" />
    </svg>
    <p class="empty-text">{{ text }}</p>
    <p v-if="hint" class="empty-hint">{{ hint }}</p>
    <div v-if="$slots.default" class="empty-action">
      <slot />
    </div>
  </div>
</template>

<script setup>
defineProps({
  text: { type: String, required: true },
  hint: { type: String, default: '' },
})
</script>

<style scoped>
.empty {
  display: grid;
  justify-items: center;
  gap: var(--sp-3);
  padding: var(--sp-12) var(--sp-4);
  text-align: center;
}

.empty-art {
  margin-bottom: var(--sp-2);
}

.empty-text {
  font-family: var(--font-display);
  font-size: 18px;
}

.empty-hint {
  font-size: 13px;
  color: var(--c-text-2);
  max-width: 420px;
}

.empty-action {
  margin-top: var(--sp-2);
}
</style>
