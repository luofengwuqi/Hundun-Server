<script setup>
import { computed } from 'vue'

/**
 * 报头跑马灯：两条反向的红色横幅，内容按服务名循环。
 * 轨道里放两份完全相同的序列，translate3d(-50%) 即可无缝衔接。
 */
const props = defineProps({
  items: { type: Array, default: () => [] },
})

const FALLBACK = ['混沌服务器', 'HUNDUN SERVER', '自托管服务目录', '按身份显示']

const lane = computed(() => {
  const source = (props.items || []).map((item) => String(item || '').trim()).filter(Boolean)
  const base = source.length ? source : FALLBACK
  const repeated = []
  // 至少铺满一段足够长的内容，避免服务很少时出现空白。
  while (repeated.length < 18) repeated.push(...base)
  return repeated
})
</script>

<template>
  <div class="marquee" aria-hidden="true">
    <div class="marquee__lane">
      <div class="marquee__track marquee__track--fwd">
        <div v-for="copy in 2" :key="`f-${copy}`" class="marquee__group">
          <template v-for="(item, index) in lane" :key="`${copy}-${index}`">
            <span class="marquee__item">{{ item }}</span>
            <span class="marquee__diamond" />
          </template>
        </div>
      </div>
    </div>

    <div class="marquee__lane marquee__lane--rev">
      <div class="marquee__track marquee__track--rev">
        <div v-for="copy in 2" :key="`r-${copy}`" class="marquee__group">
          <template v-for="(item, index) in lane" :key="`${copy}-${index}`">
            <span class="marquee__item">{{ item }}</span>
            <span class="marquee__diamond" />
          </template>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.marquee {
  position: relative;
  overflow: hidden;
  width: 100%;
  background: var(--c-primary);
  color: var(--c-card);
  border-top: 1px solid var(--c-primary-deep);
  box-shadow: inset 0 1px 0 rgba(255, 253, 247, 0.16);
}

.marquee__lane {
  display: flex;
  align-items: center;
  height: 48px;
  overflow: hidden;
}

.marquee__lane--rev {
  border-top: 1px solid rgba(255, 253, 247, 0.22);
}

.marquee__track {
  display: flex;
  flex: none;
  width: max-content;
  will-change: transform;
}

.marquee__track--fwd {
  animation: marquee-left 40s linear infinite;
}

.marquee__track--rev {
  animation: marquee-right 55s linear infinite;
}

.marquee:hover .marquee__track {
  animation-play-state: paused;
}

.marquee__group {
  display: flex;
  flex: none;
  align-items: center;
}

.marquee__item {
  padding: 0 6px;
  font-family: var(--font-mono);
  font-size: 14px;
  letter-spacing: 0.18em;
  line-height: 1;
  text-transform: uppercase;
  white-space: nowrap;
}

.marquee__diamond {
  flex: none;
  width: 6px;
  height: 6px;
  margin: 0 18px;
  background: var(--c-primary-soft);
  transform: rotate(45deg);
}

@keyframes marquee-left {
  from {
    transform: translate3d(0, 0, 0);
  }
  to {
    transform: translate3d(-50%, 0, 0);
  }
}

@keyframes marquee-right {
  from {
    transform: translate3d(-50%, 0, 0);
  }
  to {
    transform: translate3d(0, 0, 0);
  }
}

@media (max-width: 720px) {
  .marquee__lane {
    height: 36px;
  }

  .marquee__lane--rev {
    display: none;
  }

  .marquee__item {
    font-size: 12px;
    letter-spacing: 0.14em;
  }

  .marquee__diamond {
    width: 5px;
    height: 5px;
    margin: 0 12px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .marquee__track {
    animation: none;
    transform: none;
    will-change: auto;
  }

  /* 静止时只保留一份内容，避免重复文本糊成一片。 */
  .marquee__group:nth-child(2) {
    display: none;
  }

  .marquee__lane--rev {
    display: none;
  }
}
</style>
