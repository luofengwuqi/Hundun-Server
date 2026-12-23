<template>
  <main class="phone">
    <SnowFall active />

    <div class="phone__slot">
      <RegisterPanel />
    </div>

  </main>
</template>

<script setup>
import RegisterPanel from '@/components/register/RegisterPanel.vue'
import SnowFall from '@/components/SnowFall.vue'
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
  padding: max(12vh, var(--safe-top)) max(24px, var(--safe-right))
    max(48px, calc(var(--safe-bottom) + 24px)) max(24px, var(--safe-left));
  padding: max(12svh, var(--safe-top)) max(24px, var(--safe-right))
    max(48px, calc(var(--safe-bottom) + 24px)) max(24px, var(--safe-left));
}

</style>
