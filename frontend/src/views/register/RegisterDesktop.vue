<template>
  <main class="desk">
    <img class="desk__bg" :src="snow" alt="" aria-hidden="true" />
    <div class="desk__scrim" aria-hidden="true"></div>
    <SnowFall active />

    <div class="desk__slot">
      <RegisterPanel />
    </div>
  </main>
</template>

<script setup>
import RegisterPanel from '@/components/register/RegisterPanel.vue'
import SnowFall from '@/components/SnowFall.vue'
import snow from '@/assets/images/snowfield-dusk.jpg'
</script>

<style scoped>
/* 桌面版：整张雪原铺满屏幕，左边压一层纸色让表单读得清 */
.desk {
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

.desk__bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  /* 取景偏右，保证小屋在画面里 */
  object-position: 66% 58%;
  pointer-events: none;
}

/* 左浓右透：字压在纸上，画留在右边 */
.desk__scrim {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: linear-gradient(
    100deg,
    var(--paper) 0%,
    var(--paper) 30%,
    rgba(251, 242, 223, 0.92) 46%,
    rgba(251, 242, 223, 0.42) 64%,
    rgba(251, 242, 223, 0) 80%
  );
}

.desk__slot {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  justify-content: center;
  width: min(46vw, 580px);
  min-height: 100vh;
  min-height: 100svh;
  padding: clamp(48px, 10vh, 110px) clamp(24px, 8vw, 128px);
}
</style>
