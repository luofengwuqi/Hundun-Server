<template>
  <div class="toast-host" aria-live="polite" aria-atomic="false">
    <TransitionGroup name="toast">
      <div v-for="item in toast.items" :key="item.id" class="toast" :class="`toast-${item.type}`" role="status">
        <span class="toast-dot" aria-hidden="true"></span>
        {{ item.message }}
      </div>
    </TransitionGroup>
  </div>
</template>

<script setup>
import { useToastStore } from '@/stores/toast'

const toast = useToastStore()
</script>

<style scoped>
.toast-host {
  position: fixed;
  left: 50%;
  bottom: max(var(--sp-6), var(--safe-bottom));
  z-index: 100;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--sp-2);
  transform: translateX(-50%);
  pointer-events: none;
}

.toast {
  display: inline-flex;
  align-items: center;
  gap: var(--sp-2);
  max-width: min(92vw, 480px);
  padding: 10px 18px;
  border-radius: var(--r-pill);
  background: var(--c-card);
  border: 1px solid var(--c-border);
  box-shadow: var(--shadow-card-hover);
  font-size: 14px;
  color: var(--c-text);
}

.toast-dot {
  width: 8px;
  height: 8px;
  flex: none;
  border-radius: 50%;
  background: var(--c-text-3);
}

.toast-success .toast-dot {
  background: var(--c-success);
}

.toast-error {
  border-color: #e8c4c5;
}

.toast-error .toast-dot {
  background: var(--c-error);
}

.toast-enter-active,
.toast-leave-active {
  transition:
    opacity var(--dur-base) var(--ease-out),
    transform var(--dur-base) var(--ease-out);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(8px);
}
</style>
