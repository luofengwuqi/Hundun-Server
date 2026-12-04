<script setup>
import { computed } from 'vue'

const props = defineProps({
  variant: { type: String, default: 'primary' }, // primary | secondary | text
  type: { type: String, default: 'button' },
  block: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
})

const classes = computed(() => [
  'btn',
  `btn--${props.variant}`,
  { 'btn--block': props.block },
])
</script>

<template>
  <button
    :type="type"
    :class="classes"
    :disabled="disabled || loading"
    :aria-busy="loading || undefined"
  >
    <span v-if="loading" class="btn__spinner" aria-hidden="true" />
    <slot />
  </button>
</template>

<style scoped>
.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 44px;
  padding: 0 18px;
  border: 1px solid transparent;
  border-radius: var(--r-input);
  font-size: var(--fs-body);
  font-weight: 500;
  letter-spacing: 0.02em;
  white-space: nowrap;
  transition: background-color 0.16s var(--ease-out), border-color 0.16s var(--ease-out),
    color 0.16s var(--ease-out), transform 0.16s var(--ease-out),
    box-shadow 0.16s var(--ease-out);
}

.btn:active:not(:disabled) {
  transform: translateY(1px);
}

.btn:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.btn--primary {
  background: var(--c-primary);
  color: #fff;
}

.btn--primary:hover:not(:disabled) {
  background: var(--c-primary-deep);
}

/* 只做 1px 位移，不加发光或投影 */
@media (hover: hover) {
  .btn--primary:hover:not(:disabled) {
    transform: translateY(-1px);
  }
}

.btn--primary:active:not(:disabled) {
  transform: translateY(0);
}

.btn--secondary {
  border-color: var(--c-primary);
  background: transparent;
  color: var(--c-primary);
}

.btn--secondary:hover:not(:disabled) {
  background: var(--c-primary-soft);
}

.btn--text {
  height: auto;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--c-primary);
  font-weight: 400;
}

.btn--text:hover:not(:disabled) {
  color: var(--c-primary-deep);
}

.btn--block {
  width: 100%;
}

.btn__spinner {
  width: 14px;
  height: 14px;
  border: 2px solid currentColor;
  border-top-color: transparent;
  border-radius: 50%;
  animation: btn-spin 0.7s linear infinite;
}

@keyframes btn-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
