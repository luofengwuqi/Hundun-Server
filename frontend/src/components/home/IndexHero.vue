<script setup>
import { computed } from 'vue'
import SealStamp from '@/components/SealStamp.vue'

/**
 * 索引页导语：问候、可访问入口数、右侧访问清单。
 * 数据全部由父级按真实接口结果传入，组件不自己取数。
 */
const props = defineProps({
  greeting: { type: String, default: '' },
  displayName: { type: String, default: '' },
  identityText: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  servicesLoading: { type: Boolean, default: false },
  loadError: { type: String, default: '' },
  servicesError: { type: String, default: '' },
  serviceCount: { type: Number, default: 0 },
  onlineCount: { type: Number, default: 0 },
  preparingCount: { type: Number, default: 0 },
  categoryCounts: { type: Array, default: () => [] },
  buildLabel: { type: String, default: 'v0.1' },
})

defineEmits(['retry'])

const pending = computed(() => props.loading || props.servicesLoading)

const headline = computed(() => {
  const name = props.displayName
  return name ? `${props.greeting}，${name}。` : `${props.greeting}。`
})

function countValue(value) {
  if (props.loading || props.servicesLoading) return '…'
  if (props.servicesError) return '—'
  return value
}
</script>

<template>
  <section class="hero" aria-labelledby="hero-title">
    <div class="hero__grid">
      <div class="hero__lead">
        <p class="hero__eyebrow">
          <span class="hero__mark" aria-hidden="true" />
          自托管服务目录 / SERVICE DIRECTORY
        </p>

        <h1 id="hero-title" class="hero__title">
          <span class="hero__line">{{ headline }}</span>
          <span class="hero__line hero__line--accent">
            <template v-if="pending">正在核对你的服务…</template>
            <template v-else-if="servicesError">服务清单暂时没取到。</template>
            <template v-else-if="serviceCount > 0">
              <span class="hero__statement">今天有 <em>{{ serviceCount }}</em> 个入口</span>
              <span class="hero__statement">为你打开。</span>
            </template>
            <template v-else>
              <span class="hero__statement">今天还没有为你</span>
              <span class="hero__statement">开放的入口。</span>
            </template>
          </span>
        </h1>

        <p class="hero__lede">
          这份目录按你的身份生成。没有授权的服务不会出现在这份清单里。
        </p>

        <p v-if="loadError" class="hero__alert" role="alert">
          <span>{{ loadError }}</span>
          <button type="button" class="hero__retry" @click="$emit('retry')">重试</button>
        </p>

        <div class="hero__foot" aria-hidden="true">
          <span class="hero__foot-rule" />
          <span class="hero__foot-text">按身份生成 · 实时校验</span>
        </div>
      </div>

      <aside class="manifest" aria-label="访问清单">
        <header class="manifest__head">
          <span class="manifest__label">ACCESS MANIFEST</span>
          <span class="manifest__build">{{ buildLabel }}</span>
        </header>

        <dl class="manifest__list">
          <div class="manifest__row">
            <dt>身份</dt>
            <dd class="manifest__identity">{{ loading ? '…' : identityText }}</dd>
          </div>
          <div class="manifest__row">
            <dt>可见服务</dt>
            <dd class="manifest__big">{{ countValue(serviceCount) }}</dd>
          </div>
          <div class="manifest__row manifest__row--online">
            <dt>在线</dt>
            <dd class="manifest__num">{{ countValue(onlineCount) }}</dd>
          </div>
          <div class="manifest__row manifest__row--preparing">
            <dt>筹备中</dt>
            <dd class="manifest__num">{{ countValue(preparingCount) }}</dd>
          </div>
        </dl>

        <div v-if="!pending && !servicesError && categoryCounts.length" class="manifest__cats">
          <span class="manifest__cats-label">分类</span>
          <span
            v-for="category in categoryCounts"
            :key="category.key"
            class="cat"
            :class="`cat--${category.key.toLowerCase()}`"
          >
            {{ category.label }} {{ category.count }}
          </span>
        </div>

        <p class="manifest__note">身份每次请求实时校验，刷新后生效。</p>

        <SealStamp class="manifest__seal" />
      </aside>
    </div>
  </section>
</template>

<style scoped>
.hero {
  position: relative;
  padding: clamp(32px, 5vh, 56px) 0 clamp(24px, 3.4vw, 40px);
}

.hero__grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(300px, 360px);
  gap: clamp(32px, 5vw, 76px);
  align-items: start;
}

.hero__lead {
  min-width: 0;
  padding-top: 6px;
}

.hero__eyebrow {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.22em;
  line-height: 1.4;
  text-transform: uppercase;
}

.hero__mark {
  flex: none;
  width: 8px;
  height: 8px;
  background: var(--c-primary);
  transform: rotate(45deg);
}

.hero__title {
  margin-top: clamp(18px, 2.4vw, 26px);
  color: var(--c-ink);
  font-size: var(--fs-hero);
  font-weight: 800;
  letter-spacing: -0.035em;
  line-height: 1.04;
}

.hero__line {
  display: block;
}

.hero__line:first-child {
  margin-bottom: 0.18em;
  color: var(--c-ink-2);
  font-size: 0.56em;
  font-weight: 600;
  letter-spacing: 0;
  line-height: 1.2;
}

.hero__line--accent {
  position: relative;
  padding-left: 0.34em;
}

.hero__statement {
  display: block;
}

/* 红色索引竖线：只做一次，不铺满整页 */
.hero__line--accent::before {
  content: "";
  position: absolute;
  top: 0.08em;
  bottom: 0.08em;
  left: 0;
  width: 4px;
  background: var(--c-primary);
}

.hero__line em {
  color: var(--c-primary);
  font-family: var(--font-mono);
  font-size: 1.12em;
  font-style: normal;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.06em;
}

.hero__lede {
  max-width: 30em;
  margin-top: clamp(18px, 2.4vw, 26px);
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.8;
}

.hero__alert {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  max-width: 34em;
  margin-top: 18px;
  padding: 10px 14px;
  border: 1px solid color-mix(in srgb, var(--c-error) 34%, var(--c-line));
  border-radius: 6px;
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

.hero__foot {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: clamp(22px, 3vw, 32px);
}

.hero__foot-rule {
  flex: none;
  width: 64px;
  height: 1px;
  background: var(--c-primary);
}

.hero__foot-text {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.2em;
  text-transform: uppercase;
}

/* 访问清单：白纸卡片，像随目录附的一页登记表 */
.manifest {
  position: relative;
  padding: 22px 24px 20px;
  border: 1px solid var(--c-line);
  border-radius: 14px;
  background-color: var(--c-card);
  background-image: var(--texture-grain);
  box-shadow: var(--shadow-card);
}

.manifest__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--c-line);
}

.manifest__label {
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.manifest__build {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.12em;
}

.manifest__list {
  margin: 0;
}

.manifest__row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding: 11px 0;
  border-bottom: 1px solid var(--c-line);
}

.manifest__row dt {
  flex: none;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  letter-spacing: 0.04em;
}

.manifest__row dd {
  min-width: 0;
  margin: 0;
  color: var(--c-ink);
  font-family: var(--font-mono);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.01em;
  line-height: 1.4;
  text-align: right;
  overflow-wrap: anywhere;
}

.manifest__identity {
  font-family: var(--font-sans) !important;
  font-size: var(--fs-small) !important;
  font-weight: 500 !important;
}

.manifest__big {
  color: var(--c-primary) !important;
  font-size: 30px !important;
  font-weight: 700 !important;
  letter-spacing: -0.05em !important;
  line-height: 0.9 !important;
}

.manifest__num {
  color: var(--c-ink) !important;
}

/* 颜色只放在小圆点上，文字保持可读的暖黑 */
.manifest__row--online dt::before,
.manifest__row--preparing dt::before {
  content: "";
  display: inline-block;
  width: 6px;
  height: 6px;
  margin-right: 7px;
  border-radius: 50%;
  vertical-align: 1px;
}

.manifest__row--online dt::before {
  background: var(--c-success);
}

.manifest__row--preparing dt::before {
  background: var(--c-warn);
}

.manifest__cats {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  padding: 12px 0 2px;
}

.manifest__cats-label {
  margin-right: 2px;
  color: var(--c-ink-2);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.cat {
  --cat-line: var(--c-line);
  --cat-ink: var(--c-ink-2);
  --cat-bg: var(--c-bg);

  display: inline-block;
  padding: 1px 8px;
  border: 1px solid var(--cat-line);
  border-radius: var(--r-pill);
  background: var(--cat-bg);
  color: var(--cat-ink);
  font-size: 11px;
  line-height: 1.6;
  white-space: nowrap;
}

.cat--a {
  --cat-line: var(--c-a-line);
  --cat-ink: var(--c-a-ink);
  --cat-bg: var(--c-a-bg);
}

.cat--s {
  --cat-line: var(--c-s-line);
  --cat-ink: var(--c-s-ink);
  --cat-bg: var(--c-s-bg);
}

.cat--o {
  --cat-line: var(--c-o-line);
  --cat-ink: var(--c-o-ink);
  --cat-bg: var(--c-o-bg);
}

.cat--f {
  --cat-line: var(--c-f-line);
  --cat-ink: var(--c-f-ink);
  --cat-bg: var(--c-f-bg);
}

.manifest__note {
  max-width: 30em;
  margin-top: 12px;
  padding-right: 56px;
  color: var(--c-ink-2);
  font-size: 11px;
  line-height: 1.6;
}

.manifest__seal {
  position: absolute;
  right: 18px;
  bottom: 16px;
  transform: scale(0.82) rotate(-7deg);
  transform-origin: 100% 100%;
}

@media (max-width: 1023px) {
  .hero__grid {
    grid-template-columns: minmax(0, 1fr) minmax(280px, 320px);
    gap: 32px;
  }
}

@media (max-width: 900px) {
  .hero__grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .hero__lede {
    max-width: 38em;
  }

  .manifest {
    max-width: none;
  }

  .manifest__list {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 0 18px;
  }

  .manifest__row {
    display: block;
    padding: 10px 0 8px;
  }

  .manifest__row dt {
    display: block;
    margin-bottom: 4px;
  }

  .manifest__row dd {
    text-align: left;
  }

  .manifest__note {
    padding-right: 64px;
  }
}

@media (max-width: 720px) {
  .hero {
    padding-top: 24px;
    padding-bottom: 24px;
  }

  .hero__eyebrow {
    font-size: 11px;
    letter-spacing: 0.14em;
  }

  .hero__line:first-child {
    font-size: 0.62em;
  }

  .hero__lede {
    font-size: 14px;
    line-height: 1.75;
  }

  /* 手机上把服务索引提前：这两块是解释性内容，可在窄屏让位 */
  .hero__foot {
    display: none;
  }

  .manifest {
    padding: 16px 16px 14px;
  }

  .manifest__list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 16px;
  }

  .manifest__row {
    padding: 8px 0 7px;
  }

  .manifest__big {
    font-size: 26px !important;
  }

  .manifest__cats {
    padding: 10px 0 0;
  }

  .manifest__note,
  .manifest__seal {
    display: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero__mark {
    transform: none;
  }
}
</style>
