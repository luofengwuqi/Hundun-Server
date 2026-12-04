<script setup>
defineProps({
  width: { type: [Number, String], default: 172 },
})
</script>

<template>
  <svg
    class="hand-wave"
    :width="width"
    viewBox="0 0 172 14"
    fill="none"
    aria-hidden="true"
    focusable="false"
  >
    <path
      class="hand-wave__line"
      pathLength="1"
      d="M2.5 8.6C15 4.4 25 3.2 36.5 6.1c11.5 2.9 19 5.5 30.5 3.2 11-2.2 16.5-5 27.5-3.1 11 1.9 18.5 4.8 29 2.5 10.5-2.3 18-3.3 27-1.2 5.6 1.3 11 1.1 17 .1"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
    />
    <path
      class="hand-wave__line hand-wave__line--soft"
      pathLength="1"
      d="M14 11.2c13-1.9 22-1.3 34 .2 12 1.5 21 1 31-1.1"
      stroke="currentColor"
      stroke-width="1.2"
      stroke-linecap="round"
    />
  </svg>
</template>

<style scoped>
.hand-wave {
  display: block;
  height: auto;
  color: var(--c-primary);
  overflow: visible;
}

.hand-wave__line {
  stroke-dasharray: 1;
  stroke-dashoffset: 1;
  animation: hand-wave-draw 0.95s 0.42s var(--ease-out) forwards;
}

.hand-wave__line--soft {
  opacity: 0.5;
  animation-delay: 0.58s;
}

@keyframes hand-wave-draw {
  to {
    stroke-dashoffset: 0;
  }
}
</style>
