<script setup>
import { storeToRefs } from 'pinia'
import { useToastStore } from '@/stores/toast'

const toast = useToastStore()
const { items } = storeToRefs(toast)
</script>

<template>
  <div class="toast-host" role="status" aria-live="polite">
    <TransitionGroup name="toast">
      <div
        v-for="item in items"
        :key="item.id"
        class="toast"
        :class="`toast--${item.type}`"
      >
        <span class="toast__dot" aria-hidden="true" />
        <span class="toast__text">{{ item.message }}</span>
        <button class="toast__close" type="button" aria-label="关闭提示" @click="toast.remove(item.id)">
          ×
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-host {
  position: fixed;
  left: 50%;
  bottom: calc(24px + env(safe-area-inset-bottom));
  z-index: 60;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  width: max-content;
  max-width: calc(100vw - 32px);
  transform: translateX(-50%);
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px 10px 14px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-input);
  background: var(--c-card);
  box-shadow: var(--shadow-card-hover);
  color: var(--c-ink);
  font-size: var(--fs-small);
  line-height: 1.5;
  pointer-events: auto;
}

.toast__dot {
  flex: none;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--c-ink-3);
}

.toast--success .toast__dot {
  background: var(--c-success);
}

.toast--error .toast__dot {
  background: var(--c-error);
}

.toast--info .toast__dot {
  background: var(--c-warn);
}

.toast__text {
  min-width: 0;
}

.toast__close {
  flex: none;
  width: 22px;
  height: 22px;
  margin-left: 2px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--c-ink-3);
  font-size: 16px;
  line-height: 1;
  transition: color 0.16s ease, background-color 0.16s ease;
}

.toast__close:hover {
  color: var(--c-ink);
  background: var(--c-bg);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.22s ease, transform 0.22s var(--ease-out);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(6px);
}
</style>
