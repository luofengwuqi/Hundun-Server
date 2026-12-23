<template>
  <main class="phone">
    <SnowFall active />

    <div class="phone__slot">
      <LoginPanel />
    </div>

    <img class="phone__art" :src="snow" alt="" aria-hidden="true" />
  </main>
</template>

<script setup>
import LoginPanel from '@/components/login/LoginPanel.vue'
import SnowFall from '@/components/SnowFall.vue'
import snow from '@/assets/images/snowfield-dusk.jpg'
</script>

<style scoped>
/* 手机版：表单占满上方，雪原压在底部一条 */
.phone {
  --paper: #fbf2df;
  --ink: #3e2e22;
  --line: rgba(62, 46, 34, 0.18);
  --rust: #8c4a31;

  position: relative;
  min-height: 100vh;
  min-height: 100svh;
  overflow: hidden;
  background: var(--paper);
  color: var(--ink);
  font-family: 'Noto Serif CJK SC', 'Songti SC', 'Noto Serif', serif;
}

.phone__slot {
  position: relative;
  z-index: 2;
  padding: max(13vh, var(--safe-top)) max(24px, var(--safe-right))
    max(40vh, calc(var(--safe-bottom) + 24px)) max(24px, var(--safe-left));
  padding: max(13svh, var(--safe-top)) max(24px, var(--safe-right)) max(40svh, var(--safe-bottom)) max(24px, var(--safe-left));
}

.phone__art {
  position: absolute;
  right: -10%;
  bottom: 0;
  z-index: 1;
  width: 108%;
  aspect-ratio: 16 / 9;
  height: auto;
  object-fit: contain;
  object-position: 88% 100%;
  pointer-events: none;
  mix-blend-mode: multiply;
  mask-image:
    linear-gradient(to right, transparent 0%, #000 40%),
    linear-gradient(to bottom, transparent 0%, #000 46%);
  mask-composite: intersect;
  -webkit-mask-image:
    linear-gradient(to right, transparent 0%, #000 40%),
    linear-gradient(to bottom, transparent 0%, #000 46%);
  -webkit-mask-composite: source-in;
}
</style>
