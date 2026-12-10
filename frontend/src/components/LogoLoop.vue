<script setup>
import { computed } from 'vue'

/**
 * 一行无缝滚动的图片横条（改自 ReactBits LogoLoop 的思路，Vue 重写）。
 * 只保留项目需要的三件事：无缝、两侧渐隐、悬停暂停。
 * items: [{ src, alt, href?, title? }]
 */
const props = defineProps({
  items: { type: Array, required: true },
  height: { type: Number, default: 26 },
  gap: { type: Number, default: 48 },
  duration: { type: Number, default: 30 }, // 走完一轮的秒数，越大越慢
  reverse: { type: Boolean, default: false },
  pauseOnHover: { type: Boolean, default: true },
  fade: { type: Number, default: 0.1 },
  grayscale: { type: Boolean, default: true },
  ariaLabel: { type: String, default: '链接' },
})

const loopItems = computed(() => [...props.items, ...props.items])
</script>

<template>
  <div
    class="logoloop"
    :class="{ 'is-reverse': reverse, 'is-paused': pauseOnHover }"
    :style="{
      '--h': height + 'px',
      '--gap': gap + 'px',
      '--dur': duration + 's',
      '--fade': fade * 100 + '%',
    }"
    role="region"
    :aria-label="ariaLabel"
  >
    <div class="logoloop__track">
      <template v-for="(item, i) in loopItems" :key="`${item.src}-${i}`">
        <a
          v-if="item.href"
          class="logoloop__item"
          :class="{ 'is-gray': grayscale }"
          :href="item.href"
          target="_blank"
          rel="noopener noreferrer"
          :title="item.title || item.alt"
          :aria-hidden="i >= items.length ? 'true' : undefined"
          :tabindex="i >= items.length ? -1 : undefined"
        >
          <img :src="item.src" :alt="item.alt" loading="lazy" />
        </a>
        <span
          v-else
          class="logoloop__item"
          :class="{ 'is-gray': grayscale }"
          :title="item.title || item.alt"
          :aria-hidden="i >= items.length ? 'true' : undefined"
        >
          <img :src="item.src" :alt="item.alt" loading="lazy" />
        </span>
      </template>
    </div>
  </div>
</template>

<style scoped>
.logoloop {
  width: 100%;
  overflow: hidden;
  -webkit-mask-image: linear-gradient(
    to right,
    transparent 0,
    #000 var(--fade),
    #000 calc(100% - var(--fade)),
    transparent 100%
  );
  mask-image: linear-gradient(
    to right,
    transparent 0,
    #000 var(--fade),
    #000 calc(100% - var(--fade)),
    transparent 100%
  );
}

.logoloop__track {
  display: flex;
  align-items: center;
  gap: var(--gap);
  width: max-content;
  will-change: transform;
  animation: logoloop-marquee var(--dur) linear infinite;
}

.logoloop__item {
  display: flex;
  align-items: center;
  height: var(--h);
  text-decoration: none;
}

.logoloop__item img {
  height: var(--h);
  width: auto;
  display: block;
}

/* 默认压暗，悬停复原：安静，但点得到 */
.logoloop__item.is-gray img {
  opacity: 0.62;
  transition: opacity 0.3s ease;
}

.logoloop__item:hover img,
.logoloop__item:focus-visible img {
  opacity: 0.92;
}

.logoloop.is-paused:hover .logoloop__track,
.logoloop.is-paused:focus-within .logoloop__track {
  animation-play-state: paused;
}

.logoloop.is-reverse .logoloop__track {
  animation-direction: reverse;
}

@keyframes logoloop-marquee {
  from {
    transform: translate3d(0, 0, 0);
  }
  to {
    transform: translate3d(calc(-50% - var(--gap) / 2), 0, 0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .logoloop__track {
    animation: none;
    flex-wrap: wrap;
    width: 100%;
    justify-content: flex-start;
  }
}
</style>
