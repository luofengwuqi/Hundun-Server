<template>
  <main class="home">
    <!-- 第一屏：一帧静止的画面，随滚动展开到满屏 -->
    <section class="stage" :style="{ '--p': progress }">
      <div class="pin">
        <figure class="frame">
          <img class="frame__img" :src="snow" alt="雪原黄昏：一串脚印通向远处的小屋" />
          <h1 class="brand">HUNDUN SERVER</h1>
        </figure>

        <p class="hint" aria-hidden="true"><span class="hint__line"></span>向下滚动</p>

        <div class="greet">
          <h2 class="greet__h">晚上好，{{ username }}</h2>
          <p class="greet__p">欢迎来到馄炖Server。</p>
        </div>
      </div>
    </section>

    <!-- 第二屏：几乎没有东西。房间以后开在这里 -->
    <section class="rest">
      <div class="rest__body">
        <hr class="rest__rule" />
        <p class="rest__note">还没有开门的房间。</p>
      </div>

      <footer class="rest__foot">
        <span class="rest__mark">HUNDUN SERVER</span>
        <button type="button" class="rest__quit" @click="onQuit">退出</button>
      </footer>
    </section>
  </main>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import snow from '@/assets/images/snowfield-dusk.jpg'
import { useAuthStore } from '@/stores/auth'

/*
 * 展开 / 收起：不再跟滚动位置绑定。
 * 向下滚一下 → 用固定时长补间到满屏；向上滚一下 → 补间回小画框。
 * 方向判定走 scroll 事件（滚轮、触摸、拖滚动条都覆盖），视觉只认 progress。
 */
const DURATION = 900 // 一次展开/收起的时长，毫秒
const OPEN_THRESHOLD = 24 // 页面顶到多少像素时视为"已经开滚"

const auth = useAuthStore()
const router = useRouter()

const username = computed(() => auth.user?.username ?? '旅人')
const progress = ref(0)

let animId = 0
let from = 0
let to = 0
let startedAt = 0
let duration = DURATION
let lastY = 0
let reduced = false

const easeInOutCubic = (t) => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2)

function step(now) {
  const t = duration === 0 ? 1 : Math.min(1, (now - startedAt) / duration)
  progress.value = from + (to - from) * easeInOutCubic(t)
  if (t < 1) {
    animId = window.requestAnimationFrame(step)
  } else {
    progress.value = to
    animId = 0
  }
}

function animateTo(value) {
  if (value === to && (animId || progress.value === value)) return
  from = progress.value
  to = value
  startedAt = performance.now()
  duration = reduced ? 0 : DURATION
  window.cancelAnimationFrame(animId)
  animId = window.requestAnimationFrame(step)
}

function onScroll() {
  const y = window.scrollY
  const dy = y - lastY
  lastY = y
  if (dy > 2) animateTo(1)
  else if (dy < -2) animateTo(0)
}

function onQuit() {
  auth.logout()
  router.replace({ name: 'login' })
}

onMounted(() => {
  reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  lastY = window.scrollY

  // 刷新时停在半路：按当前位置直接给结果，别补一段动画
  if (lastY > OPEN_THRESHOLD) {
    progress.value = 1
    to = 1
  }

  window.addEventListener('scroll', onScroll, { passive: true })
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  window.cancelAnimationFrame(animId)
})
</script>

<style scoped>
/* 空、孤独：只用一张画面、一根细线、一句话撑起两屏 */
.home {
  --paper: #fbf2df;
  --ink: #3e2e22;
  --ink-soft: rgba(62, 46, 34, 0.5);
  --line: rgba(62, 46, 34, 0.16);
  --w0: 42vw;
  --h0: 58vh;
  --z0: 1.35;

  min-height: 100vh;
  background: var(--paper);
  color: var(--ink);
  font-family: 'Noto Serif CJK SC', 'Songti SC', 'Noto Serif', serif;
  overflow-x: clip;
}

/* ---------- 第一屏 ---------- */

.stage {
  position: relative;
  /* 一屏画面 + 一屏钉住：动画播完还有余量，之后才进入第二屏 */
  height: 200vh;
  height: 200svh;
}

.pin {
  position: sticky;
  top: 0;
  height: 100vh;
  height: 100svh;
  display: grid;
  place-items: center;
  overflow: clip;
}

.frame {
  position: relative;
  margin: 0;
  width: calc(var(--w0) + (100vw - var(--w0)) * var(--p));
  height: calc(var(--h0) + (100svh - var(--h0)) * var(--p));
  border-radius: calc(26px * (1 - var(--p)));
  overflow: hidden;
  background: var(--paper);
  box-shadow: 0 30px 90px -50px rgba(62, 46, 34, calc(0.5 * (1 - var(--p))));
  will-change: width, height, border-radius;
}

.frame__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 63% 46%;
  transform: scale(calc(var(--z0) - (var(--z0) - 1) * var(--p)));
  transform-origin: 63% 46%;
  will-change: transform;
}

/* 展开到满屏后压一层米色，让左下角的问候读得清 */
.frame::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: linear-gradient(
    to top,
    rgba(251, 242, 223, 0.92) 0%,
    rgba(251, 242, 223, 0.3) 34%,
    rgba(251, 242, 223, 0) 62%
  );
  opacity: calc(var(--p) * 0.95);
}

/* 静止时压在画面上的标题；一开滚就抬起来让位 */
.brand {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  padding-bottom: clamp(28px, 9vh, 88px);
  margin: 0;
  font-size: clamp(24px, 1.9vw, 30px);
  font-weight: 300;
  letter-spacing: 0.52em;
  text-indent: 0.52em;
  text-transform: uppercase;
  color: rgba(62, 46, 34, 0.82);
  opacity: calc(1 - var(--p) * 2.4);
  transform: translateY(calc(-14px * var(--p)));
  transition: none;
}

.hint {
  position: absolute;
  bottom: clamp(24px, 6vh, 56px);
  left: 50%;
  transform: translateX(-50%);
  display: grid;
  justify-items: center;
  gap: 10px;
  font-size: 11px;
  letter-spacing: 0.42em;
  text-indent: 0.42em;
  color: rgba(62, 46, 34, 0.45);
  opacity: calc(1 - var(--p) * 4);
}

.hint__line {
  width: 1px;
  height: 28px;
  background: linear-gradient(to bottom, rgba(62, 46, 34, 0), rgba(62, 46, 34, 0.32));
}

.greet {
  position: absolute;
  left: clamp(20px, 8vw, 128px);
  bottom: clamp(64px, 15vh, 150px);
  display: grid;
  gap: 14px;
  max-width: min(560px, 72vw);
  opacity: calc((var(--p) - 0.62) / 0.28);
  transform: translateY(calc(18px * (1 - var(--p))));
}

.greet__h {
  margin: 0;
  font-size: clamp(26px, 3.4vw, 46px);
  font-weight: 300;
  letter-spacing: 0.06em;
  line-height: 1.3;
}

.greet__p {
  margin: 0;
  font-size: clamp(13px, 1.05vw, 15px);
  font-weight: 300;
  letter-spacing: 0.16em;
  color: rgba(62, 46, 34, 0.62);
}

/* ---------- 第二屏 ---------- */

.rest {
  /* 至少一屏：滚到底时上一屏的画面刚好完全离开，不会在页顶留一条被切断的残影 */
  min-height: 100vh;
  min-height: 100svh;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 18vh clamp(20px, 8vw, 128px) clamp(24px, 6vh, 56px);
}

.rest__body {
  display: grid;
  gap: clamp(20px, 3vh, 36px);
  justify-items: start;
}

.rest__rule {
  width: clamp(60px, 9vw, 120px);
  height: 1px;
  margin: 0;
  border: 0;
  background: var(--line);
}

.rest__note {
  margin: 0;
  font-size: 14px;
  font-weight: 300;
  letter-spacing: 0.2em;
  color: rgba(62, 46, 34, 0.58);
}

.rest__foot {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding-top: 24px;
  border-top: 1px solid var(--line);
}

.rest__mark {
  font-size: 10px;
  letter-spacing: 0.38em;
  color: rgba(62, 46, 34, 0.32);
}

.rest__quit {
  padding: 6px 2px;
  border: 0;
  background: none;
  font: inherit;
  font-size: 12px;
  letter-spacing: 0.2em;
  color: rgba(62, 46, 34, 0.55);
  border-bottom: 1px solid transparent;
  transition: color 200ms ease, border-color 200ms ease;
}

.rest__quit:hover,
.rest__quit:focus-visible {
  color: var(--ink);
  border-bottom-color: var(--ink);
}

/* ---------- 窄屏：画框更宽更矮，文字缩一档 ---------- */

@media (max-width: 720px) {
  .home {
    --w0: 78vw;
    --h0: 46vh;
    --z0: 1.12;
  }

  .frame {
    border-radius: calc(18px * (1 - var(--p)));
  }

  /* 竖屏裁得更狠：把取景中心右移，保证小屋始终在画面里 */
  .frame__img {
    object-position: 72% 46%;
    transform-origin: 72% 46%;
  }

  .brand {
    font-size: 22px;
    letter-spacing: 0.26em;
    text-indent: 0.26em;
  }

  .greet {
    left: 24px;
    bottom: 16vh;
  }

  .rest {
    padding-top: 14vh;
  }
}

@media (prefers-reduced-motion: reduce) {
  .frame,
  .frame__img {
    will-change: auto;
  }
}
</style>
