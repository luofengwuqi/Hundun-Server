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
  marqueeSubItems: { type: Array, default: () => [] },
  serviceCount: { type: Number, default: 0 },
  onlineCount: { type: Number, default: 0 },
  buildLabel: { type: String, default: 'v0.1' },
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
                <span
                  class="hero__char"
                  :class="index === 0 ? 'hero__char--solid' : 'hero__char--outline'"
                >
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

          <aside class="hero__panel" aria-label="站点信息">
            <dl class="hero__panel-list">
              <div class="hero__panel-row">
                <dt>IDENTITY</dt>
                <dd>{{ loading ? '…' : identityText }}</dd>
              </div>
              <div class="hero__panel-row">
                <dt>SERVICES</dt>
                <dd>{{ loading ? '…' : serviceCount }}</dd>
              </div>
              <div class="hero__panel-row">
                <dt>ONLINE</dt>
                <dd>{{ loading ? '…' : onlineCount }}</dd>
              </div>
              <div class="hero__panel-row">
                <dt>BUILD</dt>
                <dd>{{ buildLabel }}</dd>
              </div>
            </dl>

            <div class="hero__stamp" aria-hidden="true">
              <svg viewBox="0 0 160 160" class="hero__seal-svg" focusable="false">
                <rect class="seal-bg" x="5" y="5" width="150" height="150" rx="9" />
                <rect class="seal-inner" x="15" y="15" width="130" height="130" rx="4" />
                <circle class="seal-dot" cx="80" cy="25" r="2.4" />
                <text class="seal-char" x="80" y="72" text-anchor="middle">馄</text>
                <text class="seal-char" x="80" y="118" text-anchor="middle">饨</text>
                <text class="seal-small" x="80" y="137" text-anchor="middle">HUNDUN</text>
              </svg>
            </div>
          </aside>
        </div>
      </div>

      <MarqueeTicker
        class="hero__marquee"
        :items="marqueeItems"
        :sub-items="marqueeSubItems"
      />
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
  --panel-w: clamp(280px, 34vw, 460px);
  --panel-gap: clamp(20px, 4vw, 56px);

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

/* 桌面：左侧内容给红面板让出整块宽度，避免标题压到面板上。 */
@media (min-width: 901px) {
  .hero__inner {
    padding-right: calc(var(--panel-w) + var(--panel-gap) + clamp(24px, 3vw, 48px));
  }
}

/* 背景描边编号：压在标题右后方，滚动时上移。 */
.hero__index {
  position: absolute;
  z-index: 0;
  top: clamp(64px, 11vh, 132px);
  /* 锚在红面板左侧，整字留在视口内，不被面板盖住。 */
  right: calc(var(--panel-w) + var(--panel-gap) + 16px);
  color: transparent;
  font-family: var(--font-sans);
  font-size: clamp(320px, 30vw, 420px);
  font-weight: 900;
  letter-spacing: -0.06em;
  line-height: 0.72;
  opacity: 0.16;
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
  left: clamp(4px, 0.8vw, 12px);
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

/* 双色套印：「混」实心馄饨红，「沌」暖黑描边、内部透出米白纸底。 */
.hero__char--solid {
  color: var(--c-primary);
}

.hero__char--outline {
  color: transparent;
  -webkit-text-stroke: 2px var(--c-ink);
  paint-order: stroke fill;
}

@supports not (-webkit-text-stroke: 1px black) {
  .hero__char--outline {
    color: var(--c-ink);
  }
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

/* 右侧实心红面板：四行站点信息，白字小表，底部一枚反白印章。 */
.hero__panel {
  position: absolute;
  z-index: 3;
  top: 50%;
  right: var(--panel-gap);
  display: flex;
  flex-direction: column;
  width: var(--panel-w);
  height: min(62vh, 560px);
  max-height: calc(100% - 96px);
  padding: clamp(20px, 2.6vw, 34px);
  border-radius: 4px;
  background: var(--c-primary);
  color: var(--c-card);
  box-shadow: 0 30px 70px -34px rgba(195, 39, 43, 0.65);
  transform: translateY(-50%);
  animation: hero-fade-up 0.8s 0.5s var(--ease-out) both;
}

.hero__panel-list {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  margin: 0;
}

.hero__panel-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 14px;
  padding: clamp(9px, 1.3vh, 15px) 0;
  border-bottom: 1px solid rgba(255, 253, 247, 0.22);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.16em;
  line-height: 2;
  text-transform: uppercase;
}

.hero__panel-row:first-child {
  border-top: 1px solid rgba(255, 253, 247, 0.22);
}

.hero__panel-row dt {
  flex: none;
  opacity: 0.64;
}

.hero__panel-row dd {
  min-width: 0;
  margin: 0;
  font-size: 12px;
  letter-spacing: 0.08em;
  text-align: right;
  overflow-wrap: anywhere;
}

.hero__stamp {
  flex: none;
  width: clamp(64px, 6vw, 86px);
  margin: 18px 0 0 auto;
  transform: rotate(-7deg);
  transform-origin: 50% 60%;
  animation: stamp-breathe 8s ease-in-out 1.9s infinite;
}

.hero__seal-svg {
  display: block;
  width: 100%;
  height: auto;
  filter: drop-shadow(0 8px 20px rgba(43, 38, 34, 0.18));
}

/* 红底上的反白印章：白底、红字。 */
.hero__panel .seal-bg {
  fill: var(--c-card);
}

.hero__panel .seal-inner {
  fill: none;
  stroke: var(--c-primary);
  stroke-width: 1.5;
  opacity: 0.8;
}

.hero__panel .seal-char {
  fill: var(--c-primary);
  font-family: var(--font-hand);
  font-size: 44px;
  font-weight: 700;
}

.hero__panel .seal-small {
  fill: var(--c-primary);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 2.4px;
  opacity: 0.85;
}

.hero__panel .seal-dot {
  fill: var(--c-primary-deep);
}

.hero__marquee {
  flex: none;
  animation: marquee-in 1s 0.78s var(--ease-out) both;
}

@media (hover: hover) {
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

@keyframes stamp-breathe {
  0%,
  100% {
    transform: rotate(-7deg) scale(0.98);
  }
  50% {
    transform: rotate(-7deg) scale(1.02);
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
    right: 16px;
    font-size: clamp(180px, 44vw, 260px);
    opacity: 0.16;
  }

  /* 手机：右侧面板变成一条横向信息带，压在跑马灯上方。 */
  .hero__panel {
    top: auto;
    right: 14px;
    bottom: 10px;
    left: 14px;
    width: auto;
    height: auto;
    max-height: none;
    padding: 8px 12px;
    transform: none;
  }

  .hero__panel-list {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 0 12px;
  }

  .hero__panel-row {
    display: block;
    padding: 4px 0;
    border-top: 0;
    border-bottom: 0;
    font-size: 9px;
    letter-spacing: 0.1em;
    line-height: 1.5;
  }

  .hero__panel-row:first-child {
    border-top: 0;
  }

  .hero__panel-row dt {
    display: block;
    line-height: 1.5;
  }

  .hero__panel-row dd {
    font-size: 11px;
    line-height: 1.5;
    text-align: left;
  }

  .hero__stamp {
    display: none;
  }

  .hero__stroke {
    width: min(420px, 84vw);
  }

  .hero__identity {
    letter-spacing: 0.02em;
  }
}

@media (max-width: 420px) {
  .hero__panel-list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 16px;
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
  .hero__marquee {
    animation: none;
    opacity: 1;
    transform: none;
  }

  .hero__panel {
    animation: none;
  }

  .hero__stamp {
    animation: none;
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
