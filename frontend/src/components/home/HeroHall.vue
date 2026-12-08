<template>
  <section
    ref="heroEl"
    class="hero"
    aria-labelledby="hero-h"
    data-fx="bayer-dither"
    data-fx-seed="12"
    data-fx-params='{"pixel":3,"intensity":0.5,"spread":0.46,"calm":0.78,"calmX":0.16,"calmY":0.46,"speed":0.35,"ink":0}'
  >
    <div class="wrap hero__grid">
      <div class="hero__text">
        <p class="hero__kicker hero__in" style="--d: 0ms">
          <span class="dot" :class="onlineCount > 0 ? 'dot-ok' : 'dot-off'" aria-hidden="true"></span>
          {{ onlineCount }} 个服务在线
        </p>
        <h1 id="hero-h" class="hero__title display">
          <span class="m-w"><span class="m-w__in">{{ greeting }}，</span></span>
          <span class="m-w"><span class="m-w__in">{{ username }}。</span></span>
        </h1>
        <p class="hero__lead hero__in" style="--d: 300ms">
          按你的身份，今天有 {{ roomCount }} 个房间、{{ serviceCount }} 扇门为你开着。
        </p>
      </div>

      <!-- 拼贴：四张真实数据的卡片（钥匙、门牌簿、一扇门、时钟），尺寸用容器单位，手机上同一张图缩小 -->
      <div class="ly-collage" role="img" :aria-label="collageLabel">
        <div class="ly-piece pc-key">
          <span class="pc-key__lbl">钥匙</span>
          <strong class="pc-key__name">{{ username }}</strong>
          <span class="pc-key__pills" aria-hidden="true">
            <span v-for="type in identities" :key="type" class="pill" :class="`pill-id-${type}`">{{ identityLabel(type) }}</span>
          </span>
          <span class="pc-key__foot">能开 {{ roomCount }} 个房间</span>
        </div>

        <div class="ly-piece pc-ledger" aria-hidden="true">
          <span class="pc-ledger__lbl">门牌簿</span>
          <span v-for="group in groups" :key="group.key" class="pc-ledger__row">
            <span class="mono" :class="`tone-${group.key}`">{{ group.meta.letter }}</span>
            <span>{{ group.meta.label }}</span>
            <span class="pc-ledger__n mono">{{ group.services.length }}</span>
          </span>
        </div>

        <div v-if="firstDoor" class="ly-piece pc-door" aria-hidden="true">
          <span class="pc-door__code mono">{{ firstDoor.code }}</span>
          <span class="pc-door__name">{{ firstDoor.name }}</span>
          <span class="pc-door__cta">推门进入
            <svg width="18" height="18" viewBox="0 0 18 18" fill="none" aria-hidden="true"><path d="M3 9h11M10 4.5 14.5 9 10 13.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>
          </span>
        </div>

        <div class="ly-piece pc-clock" aria-hidden="true">
          <strong class="pc-clock__time mono">{{ clock }}</strong>
          <span class="pc-clock__date">{{ dateLabel }}</span>
          <span class="pc-clock__hi">{{ greeting }}</span>
        </div>
      </div>

      <div class="hero__cta hero__in" style="--d: 420ms">
        <a class="btn btn-primary btn--xl" href="#rooms">
          去挑一扇门
          <svg class="m-arrow" viewBox="0 0 12 12" aria-hidden="true"><path class="m-arrow__stem" d="M1 6h8"/><path class="m-arrow__head" d="M4.5 2.5 8 6l-3.5 3.5"/></svg>
        </a>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { identityLabel } from '@/utils/labels'

const props = defineProps({
  username: { type: String, default: '' },
  identities: { type: Array, default: () => [] },
  groups: { type: Array, default: () => [] },
  serviceCount: { type: Number, default: 0 },
  onlineCount: { type: Number, default: 0 },
  firstDoor: { type: Object, default: null },
  greeting: { type: String, default: '' },
})

const heroEl = ref(null)
const clock = ref('')
const dateLabel = ref('')
let timer = 0
let fxApi = null

/** 按需插入一个原生 module script，等它把运行时挂到 window 上。 */
function loadKit(name, src) {
  const key = `__taste${name[0].toUpperCase()}${name.slice(1)}`
  if (window[key]) return Promise.resolve(window[key])
  return new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.type = 'module'
    script.src = src
    script.onload = () => (window[key] ? resolve(window[key]) : reject(new Error(`${src} 没有挂上 ${key}`)))
    script.onerror = () => reject(new Error(`${src} 加载失败`))
    document.head.append(script)
  })
}

const roomCount = computed(() => props.groups.length)

const collageLabel = computed(() => {
  const parts = [`${props.username} 的钥匙，能开 ${roomCount.value} 个房间`]
  if (props.firstDoor) parts.push(`第一扇门：${props.firstDoor.name}`)
  return parts.join('；')
})

function tick() {
  const now = new Date()
  clock.value = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  dateLabel.value = `${now.getMonth() + 1} 月 ${now.getDate()} 日 · 星期${week}`
}

onMounted(async () => {
  tick()
  timer = setInterval(tick, 15000)
  // 效果地面只在桌面、细指针下挂 WebGL；手机与触屏走 fx 自带的静态 CSS 兜底
  const fine = window.matchMedia('(min-width: 1024px) and (hover: hover) and (pointer: fine)').matches
  if (!fine || heroEl.value?.__fx) return
  try {
    const fx = await loadKit('fx', `${import.meta.env.BASE_URL}taste/effects/loader.js`)
    const [ctl] = await fx.mountAll(heroEl.value)
    fxApi = ctl
  } catch (error) {
    console.warn('效果地面没挂上，用静态底图。', error)
  }
})

onBeforeUnmount(() => {
  clearInterval(timer)
  fxApi?.destroy()
})
</script>

<style scoped>
.hero {
  position: relative;
  isolation: isolate;
  display: flex;
  align-items: center;
  min-height: calc(100svh - var(--nav-h));
  padding: var(--sp-8) 0;
  overflow: clip;
  background: transparent;
}

.wrap {
  width: min(100% - 2 * var(--pad), var(--container));
  margin-inline: auto;
}

.hero__grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  column-gap: var(--gutter);
  align-items: center;
}

.hero__text {
  grid-column: 1 / span 3;
}

.hero__kicker {
  display: inline-flex;
  align-items: center;
  gap: var(--sp-2);
  font-size: 13px;
  font-weight: 500;
  color: var(--c-text-2);
}

.hero__title {
  margin-top: var(--sp-4);
  font-size: clamp(40px, 3.9vw, 56px);
  line-height: 1.08;
  letter-spacing: 0.01em;
  color: var(--c-text);
  overflow: hidden;
  padding-bottom: 0.08em;
}

.hero__lead {
  margin-top: var(--sp-4);
  font-size: var(--t-lead);
  line-height: 1.6;
  color: var(--c-text-2);
  max-width: 30ch;
}

.hero__cta {
  grid-column: 10 / span 3;
  justify-self: end;
}

/* ---------- 入场：标题两行从遮罩里升起，其余依次淡入上浮（只在加载时一次） ---------- */
.m-w {
  display: block;
  overflow: hidden;
}

.m-w__in {
  display: block;
  animation: m-rise 700ms var(--ease-out) both;
}

.m-w:nth-child(2) .m-w__in {
  animation-delay: 80ms;
}

.hero__in {
  animation: hero-in 520ms var(--ease-out) both;
  animation-delay: 280ms + var(--d);
}

@keyframes m-rise {
  from {
    transform: translateY(105%);
  }
  to {
    transform: none;
  }
}

@keyframes hero-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

/* ---------- 拼贴：卡片用容器单位排，手机上同一张图缩小 ---------- */
.ly-collage {
  grid-column: 4 / span 6;
  position: relative;
  container-type: inline-size;
  height: min(716px, calc(100svh - var(--nav-h) - 64px));
  min-height: 420px;
}

.ly-piece {
  position: absolute;
  border-radius: 3cqw;
  background: var(--c-card);
  border: 1px solid var(--c-border);
  box-shadow: 0 1px 2px rgba(43, 38, 34, 0.06), 0 24px 48px -24px rgba(43, 38, 34, 0.28);
  display: grid;
  align-content: start;
  gap: 2.2cqw;
  padding: 4cqw 4.4cqw;
  font-size: max(13px, 2.1cqw);
  line-height: 1.35;
  color: var(--c-text);
}

/* 四张卡的位置：按拼贴框的百分比排 */
.pc-key { left: 4%; top: 5%; width: 48%; }
.pc-ledger { left: 55%; top: 8%; width: 41%; }
.pc-door { left: 44%; top: 52%; width: 54%; height: 38%; }
.pc-clock { left: 6%; top: 57%; width: 34%; }

.pc-key__lbl,
.pc-ledger__lbl {
  font-size: max(12px, 1.7cqw);
  color: var(--c-text-3);
  letter-spacing: 0.06em;
}

.pc-key__name {
  font-family: var(--font-display);
  font-size: max(24px, 6.4cqw);
  font-weight: 500;
  line-height: 1;
}

.pc-key__pills {
  display: flex;
  flex-wrap: wrap;
  gap: 1.4cqw;
}

.pc-key__pills .pill {
  font-size: max(12px, 1.8cqw);
}

.pc-key__foot {
  padding-top: 2cqw;
  border-top: 1px solid var(--c-border);
  color: var(--c-text-2);
}

.pc-ledger__row {
  display: grid;
  grid-template-columns: 2.4cqw 1fr auto;
  align-items: center;
  gap: 1.6cqw;
  padding-top: 1.8cqw;
  border-top: 1px solid var(--c-border);
  font-size: max(13px, 2.1cqw);
}

.pc-ledger__row:first-of-type {
  border-top: 0;
  padding-top: 0;
}

.pc-ledger__row .mono {
  font-size: max(12px, 1.8cqw);
  font-weight: 700;
}

.tone-A { color: var(--cat-a-text); }
.tone-S { color: var(--cat-s-text); }
.tone-O { color: var(--cat-o-text); }
.tone-F { color: var(--cat-f-text); }

.pc-ledger__n {
  color: var(--c-text-3);
  font-size: max(12px, 1.8cqw);
}

/* 一扇门：红底门牌 */
.pc-door {
  background: var(--c-primary);
  color: #fff;
  border-color: var(--c-primary-deep);
  align-content: center;
}

.pc-door__code {
  font-size: max(12px, 1.8cqw);
  opacity: 0.85;
}

.pc-door__name {
  font-family: var(--font-display);
  font-size: max(22px, 5.6cqw);
  font-weight: 500;
  line-height: 1.1;
}

.pc-door__cta {
  display: inline-flex;
  align-items: center;
  gap: 0.8cqw;
  font-size: max(13px, 2.1cqw);
  font-weight: 500;
}

.pc-clock__time {
  font-size: max(28px, 7.4cqw);
  font-weight: 500;
  line-height: 1;
  letter-spacing: -0.02em;
}

.pc-clock__date,
.pc-clock__hi {
  color: var(--c-text-2);
  font-size: max(12px, 1.8cqw);
}

.pc-clock__hi {
  color: var(--c-primary);
  font-weight: 500;
}

/* ---------- 平板：文字左、拼贴右，按钮落到文字下方 ---------- */
@media (max-width: 1023px) {
  .hero {
    padding: var(--sp-8) 0 var(--sp-12);
  }

  .hero__grid {
    grid-template-columns: repeat(12, minmax(0, 1fr));
    row-gap: var(--sp-6);
  }

  .hero__text {
    grid-column: 1 / span 5;
    grid-row: 1;
    align-self: end;
  }

  .hero__cta {
    grid-column: 1 / span 5;
    grid-row: 2;
    align-self: start;
    justify-self: start;
  }

  .ly-collage {
    grid-column: 6 / span 7;
    grid-row: 1 / span 2;
    height: 520px;
  }
}

/* ---------- 手机：另一套排法。只留钥匙卡，门牌簿与门改成两行并排 ---------- */
@media (max-width: 639px) {
  .hero {
    padding: var(--sp-6) 0 var(--sp-8);
  }

  .hero__title {
    font-size: clamp(36px, 10.5vw, 44px);
  }

  .hero__lead {
    font-size: 15px;
  }

  .hero__grid {
    display: flex;
    flex-direction: column;
    align-items: stretch;
    gap: 0;
  }

  .hero__text {
    align-self: stretch;
  }

  .hero__cta {
    order: 3;
    align-self: stretch;
    width: 100%;
    margin-top: var(--sp-6);
  }

  .hero__cta .btn {
    width: 100%;
  }

  .ly-collage {
    order: 2;
    height: auto;
    min-height: 0;
    display: grid;
    grid-template-columns: 1fr;
    gap: var(--sp-3);
    margin-top: var(--sp-4);
  }

  .ly-piece {
    position: static;
    width: auto;
    height: auto;
    padding: var(--sp-4);
    border-radius: var(--r-card);
    font-size: 14px;
    gap: var(--sp-2);
  }

  .pc-key__name {
    font-size: 26px;
  }

  .pc-clock,
  .pc-ledger {
    display: none;
  }

  .pc-key,
  .pc-door {
    grid-column: 1 / -1;
  }

  .pc-door {
    grid-template-columns: 1fr;
    justify-items: start;
  }

  .pc-door {
    padding: var(--sp-4);
  }

  .pc-door__name {
    font-size: 20px;
  }

  .pc-door__code,
  .pc-door__cta,
  .pc-key__lbl,
  .pc-ledger__lbl,
  .pc-clock__date,
  .pc-clock__hi,
  .pc-ledger__row,
  .pc-key__pills .pill,
  .pc-ledger__n,
  .pc-ledger__row .mono {
    font-size: 12px;
  }
}
</style>
