<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import MarqueeTicker from './MarqueeTicker.vue'
import TextPressure from '@/components/motion/TextPressure.vue'

/**
 * 首屏：巨型「混沌」、纵向拉丁字、描边编号、红印章与手绘笔触。
 * Hero 自身 sticky，滚动时由 rAF 写入 scale / opacity 与编号视差。
 */
const props = defineProps({
  greeting: { type: String, default: '' },
  displayName: { type: String, default: '' },
  identityText: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  loadError: { type: String, default: '' },
  marqueeItems: { type: Array, default: () => [] },
})

const emit = defineEmits(['retry'])

const sceneRef = ref(null)
const indexRef = ref(null)

let raf = 0
let reduced = false
let motionQuery = null

const TITLE_CHARS = ['混', '沌']

function update() {
  raf = 0
  const scene = sceneRef.value
  if (!scene) return

  if (reduced) {
    scene.style.setProperty('--hero-scale', '1')
    scene.style.setProperty('--hero-opacity', '1')
    if (indexRef.value) indexRef.value.style.transform = ''
    return
  }

  const y = window.scrollY || 0
  const viewport = window.innerHeight || 1
  const progress = Math.min(1, Math.max(0, y / (viewport * 0.85)))

  scene.style.setProperty('--hero-scale', (1 - progress * 0.06).toFixed(4))
  scene.style.setProperty('--hero-opacity', (1 - progress * 0.65).toFixed(4))
  if (indexRef.value) {
    indexRef.value.style.transform = `translate3d(0, ${(-y * 0.15).toFixed(1)}px, 0)`
  }
}

function onScroll() {
  if (raf) return
  raf = requestAnimationFrame(update)
}

function handleMotion(event) {
  reduced = event.matches
  update()
}

onMounted(() => {
  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  reduced = motionQuery.matches
  motionQuery.addEventListener?.('change', handleMotion)
  window.addEventListener('scroll', onScroll, { passive: true })
  update()
})

onBeforeUnmount(() => {
  cancelAnimationFrame(raf)
  motionQuery?.removeEventListener?.('change', handleMotion)
  window.removeEventListener('scroll', onScroll)
})
</script>

<template>
  <section class="hero" aria-labelledby="hero-title">
    <div ref="sceneRef" class="hero__scene">
      <div class="hero__stage">
        <span ref="indexRef" class="hero__index" aria-hidden="true">01</span>

        <div class="hero__inner">
          <p class="hero__eyebrow">
            <span class="hero__eyebrow-rule" aria-hidden="true" />
            自托管 · 身份路由首页
          </p>

          <span class="hero__vertical" aria-hidden="true">
            SELF-HOSTED SERVICE DIRECTORY · 2026
          </span>

          <h1 id="hero-title" class="hero__title">
            <span class="sr-only">混沌 Hundun Server</span>
            <span class="hero__title-visual" aria-hidden="true">
              <span
                v-for="(char, index) in TITLE_CHARS"
                :key="char"
                class="hero__char-mask"
                :style="{ '--i': index }"
              >
                <span class="hero__char">
                  <TextPressure
                    :text="char"
                    :min-font-size="72"
                    :radius-ratio="0.65"
                    :max-scale="1.1"
                    :smoothing="0.13"
                  />
                </span>
              </span>
            </span>
          </h1>

          <p class="hero__latin">HUNDUN SERVER</p>

          <div class="hero__meta">
            <span class="hero__greet">{{ greeting }}，{{ displayName }}</span>
            <span class="hero__dot" aria-hidden="true">·</span>
            <span class="hero__identity">{{ loading ? '正在确认身份…' : `身份 · ${identityText}` }}</span>
            <span class="hero__note">这里只显示你这个身份能看的服务。</span>
          </div>

          <p v-if="loadError" class="hero__alert" role="alert">
            <span>{{ loadError }}</span>
            <button class="hero__retry" type="button" @click="emit('retry')">重试</button>
          </p>

          <div class="hero__stroke" aria-hidden="true">
            <svg viewBox="0 0 560 26" preserveAspectRatio="none" focusable="false">
              <path
                pathLength="1"
                d="M4 18C118 4 226 23 338 12 428 3 502 5 556 15"
              />
            </svg>
          </div>

          <div class="hero__seal" aria-hidden="true">
            <div class="hero__seal-breathe">
              <div class="hero__seal-press">
                <svg viewBox="0 0 160 160" class="hero__seal-svg" focusable="false">
                  <rect class="seal-bg" x="5" y="5" width="150" height="150" rx="9" />
                  <rect class="seal-inner" x="15" y="15" width="130" height="130" rx="4" />
                  <circle class="seal-dot" cx="80" cy="25" r="2.4" />
                  <text class="seal-char" x="80" y="72" text-anchor="middle">馄</text>
                  <text class="seal-char" x="80" y="118" text-anchor="middle">饨</text>
                  <text class="seal-small" x="80" y="137" text-anchor="middle">HUNDUN</text>
                </svg>
              </div>
            </div>
          </div>
        </div>
      </div>

      <MarqueeTicker class="hero__marquee" :items="marqueeItems" />
    </div>
  </section>
</template>

<style scoped>
.hero {
  position: sticky;
  top: 0;
  z-index: 1;
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
}

.hero__scene {
  --hero-scale: 1;
  --hero-opacity: 1;

  display: flex;
  flex-direction: column;
  height: 100%;
  /* 与服务面板的负 margin 对齐：跑马灯正好停在面板上沿，不被盖住。 */
  padding-bottom: clamp(44px, 8vh, 108px);
  transform: scale(var(--hero-scale));
  opacity: var(--hero-opacity);
  transform-origin: 50% 42%;
  will-change: transform, opacity;
}

.hero__stage {
  position: relative;
  display: flex;
  flex: 1;
  min-height: 0;
}

.hero__inner {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  justify-content: center;
  width: 100%;
  max-width: 1240px;
  margin: 0 auto;
  padding: clamp(88px, 12vh, 136px) clamp(20px, 6vw, 72px) clamp(24px, 4vh, 44px);
}

/* 背景描边编号：压在标题右后方，滚动时上移。 */
.hero__index {
  position: absolute;
  z-index: 0;
  top: clamp(64px, 11vh, 132px);
  right: clamp(-20px, 0.6vw, 28px);
  color: transparent;
  font-family: var(--font-sans);
  font-size: clamp(320px, 30vw, 420px);
  font-weight: 900;
  letter-spacing: -0.06em;
  line-height: 0.72;
  opacity: 0.12;
  -webkit-text-stroke: 1px var(--c-ink);
  pointer-events: none;
  user-select: none;
  will-change: transform;
}

.hero__eyebrow {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.28em;
  line-height: 1;
  text-transform: uppercase;
  animation: hero-fade-up 0.65s 0.34s var(--ease-out) both;
}

.hero__eyebrow-rule {
  flex: none;
  width: 30px;
  height: 1px;
  background: var(--c-primary);
}

.hero__vertical {
  position: absolute;
  top: clamp(118px, 17vh, 188px);
  right: clamp(6px, 2vw, 30px);
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 12px;
  letter-spacing: 0.3em;
  line-height: 1;
  text-transform: uppercase;
  writing-mode: vertical-rl;
  animation: hero-fade 0.9s 0.8s var(--ease-out) both;
}

.hero__title {
  margin-top: clamp(16px, 2.6vh, 34px);
  color: var(--c-ink);
  font-family: var(--font-sans);
  font-size: clamp(110px, 13vw, 240px);
  font-weight: 900;
  letter-spacing: -0.04em;
  line-height: 0.82;
}

.hero__title-visual {
  display: inline-flex;
  align-items: flex-end;
  max-width: 100%;
}

.hero__char-mask {
  display: inline-block;
  overflow: hidden;
  padding: 0.08em 0.02em 0.06em;
  margin: -0.08em -0.02em -0.06em;
  vertical-align: bottom;
}

.hero__char {
  display: block;
  transform: translate3d(0, 110%, 0);
  animation: char-rise 0.95s var(--ease-out) both;
  animation-delay: calc(80ms + var(--i, 0) * 40ms);
  will-change: transform;
}

.hero__latin {
  margin-top: clamp(8px, 1.4vh, 18px);
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: clamp(20px, 2.4vw, 34px);
  font-weight: 400;
  letter-spacing: 0.42em;
  line-height: 1.1;
  text-transform: uppercase;
  animation: hero-fade-up 0.8s 0.42s var(--ease-out) both;
}

.hero__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 14px;
  max-width: 680px;
  margin-top: clamp(18px, 3vh, 30px);
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  animation: hero-fade-up 0.8s 0.56s var(--ease-out) both;
}

.hero__greet {
  color: var(--c-ink);
  font-weight: 500;
}

.hero__dot {
  color: var(--c-ink-3);
}

.hero__identity {
  padding: 3px 11px;
  border: 1px solid rgba(195, 39, 43, 0.24);
  border-radius: var(--r-pill);
  background: var(--c-primary-soft);
  color: var(--c-primary-deep);
  font-size: var(--fs-label);
  letter-spacing: 0.04em;
  line-height: 1.5;
  white-space: nowrap;
}

.hero__note {
  flex-basis: 100%;
  color: var(--c-ink-3);
  font-size: var(--fs-micro);
  letter-spacing: 0.02em;
}

.hero__alert {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  max-width: 560px;
  margin-top: 16px;
  padding: 10px 12px;
  border: 1px solid rgba(161, 29, 32, 0.28);
  border-radius: var(--r-input);
  background: var(--c-primary-soft);
  color: var(--c-error);
  font-size: var(--fs-small);
  line-height: 1.5;
}

.hero__retry {
  padding: 0;
  border: 0;
  background: none;
  color: var(--c-error);
  font-size: var(--fs-small);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.hero__stroke {
  width: min(560px, 72vw);
  margin-top: clamp(8px, 1.8vh, 20px);
  animation: hero-fade 0.4s 0.9s var(--ease-out) both;
}

.hero__stroke svg {
  display: block;
  width: 100%;
  height: 26px;
  overflow: visible;
}

.hero__stroke path {
  fill: none;
  stroke: var(--c-primary);
  stroke-width: 3;
  stroke-linecap: round;
  stroke-dasharray: 1;
  stroke-dashoffset: 1;
  opacity: 0.9;
  animation: stroke-draw 1.4s 0.9s var(--ease-out) forwards;
}

.hero__seal {
  position: absolute;
  z-index: 3;
  top: 46%;
  right: clamp(16px, 8vw, 138px);
  width: clamp(104px, 12vw, 160px);
  transform-origin: 50% 62%;
  animation: seal-drop 0.9s 0.64s var(--ease-spring) both;
}

.hero__seal-breathe {
  animation: seal-breathe 8s ease-in-out 1.7s infinite;
}

.hero__seal-press {
  transform: rotate(-9deg);
}

.hero__seal-svg {
  display: block;
  width: 100%;
  height: auto;
  filter: drop-shadow(0 8px 20px rgba(195, 39, 43, 0.18));
}

.seal-bg {
  fill: var(--c-primary);
}

.seal-inner {
  fill: none;
  stroke: var(--c-card);
  stroke-width: 1.5;
  opacity: 0.85;
}

.seal-char {
  fill: var(--c-card);
  font-family: var(--font-hand);
  font-size: 44px;
  font-weight: 700;
}

.seal-small {
  fill: var(--c-card);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 2.4px;
  opacity: 0.9;
}

.seal-dot {
  fill: var(--c-primary-soft);
}

.hero__marquee {
  flex: none;
  animation: marquee-in 1s 0.78s var(--ease-out) both;
}

@media (hover: hover) {
  .hero__seal:hover .hero__seal-press {
    animation: seal-press 0.55s var(--ease-spring);
  }

  .hero__identity:hover {
    border-color: rgba(195, 39, 43, 0.4);
  }
}

@keyframes char-rise {
  from {
    transform: translate3d(0, 110%, 0);
  }
  to {
    transform: translate3d(0, 0, 0);
  }
}

@keyframes hero-fade-up {
  from {
    opacity: 0;
    transform: translate3d(0, 12px, 0);
  }
  to {
    opacity: 1;
    transform: translate3d(0, 0, 0);
  }
}

@keyframes hero-fade {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes stroke-draw {
  from {
    stroke-dashoffset: 1;
  }
  to {
    stroke-dashoffset: 0;
  }
}

@keyframes seal-drop {
  0% {
    opacity: 0;
    transform: scale(1.4);
  }
  58% {
    opacity: 1;
    transform: scale(0.975);
  }
  78% {
    transform: scale(1.015);
  }
  100% {
    opacity: 1;
    transform: scale(1);
  }
}

@keyframes seal-breathe {
  0%,
  100% {
    transform: scale(0.98);
  }
  50% {
    transform: scale(1.02);
  }
}

@keyframes seal-press {
  0% {
    transform: rotate(-9deg) scale(1);
  }
  35% {
    transform: rotate(-9deg) scale(0.9);
  }
  68% {
    transform: rotate(-9deg) scale(1.045);
  }
  100% {
    transform: rotate(-9deg) scale(1);
  }
}

@keyframes marquee-in {
  from {
    opacity: 0;
    transform: translate3d(16%, 0, 0);
  }
  to {
    opacity: 1;
    transform: translate3d(0, 0, 0);
  }
}

@media (max-width: 720px) {
  .hero__inner {
    padding-top: 92px;
    padding-bottom: 22px;
  }

  .hero__title {
    font-size: clamp(72px, 18vw, 120px);
  }

  .hero__latin {
    letter-spacing: 0.3em;
  }

  .hero__vertical {
    display: none;
  }

  .hero__index {
    top: 84px;
    right: -24px;
    font-size: clamp(180px, 44vw, 260px);
    opacity: 0.1;
  }

  .hero__seal {
    top: 38%;
    right: 10px;
    width: 92px;
  }

  .hero__stroke {
    width: min(420px, 84vw);
  }

  .hero__identity {
    letter-spacing: 0.02em;
  }
}

@media (max-width: 420px) {
  .hero__seal {
    top: 33%;
    width: 78px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero__scene {
    transform: none;
    opacity: 1;
    will-change: auto;
  }

  .hero__char,
  .hero__eyebrow,
  .hero__vertical,
  .hero__latin,
  .hero__meta,
  .hero__stroke,
  .hero__seal,
  .hero__seal-breathe,
  .hero__marquee {
    animation: none;
    opacity: 1;
    transform: none;
  }

  .hero__seal-breathe {
    animation: none;
  }

  .hero__seal-press {
    transform: rotate(-9deg);
  }

  .hero__stroke path {
    stroke-dashoffset: 0;
    animation: none;
  }

  .hero__index {
    will-change: auto;
  }
}
</style>
