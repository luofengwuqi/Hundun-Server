<template>
  <section class="room" :style="{ '--i': index }">
    <header class="room-head">
      <!-- 门牌：分类色胶带，轻微倾斜，像贴在门框上 -->
      <span class="room-sign" :class="`sign-${group.key}`">
        <span class="room-letter mono">{{ group.meta.letter }}</span>
        <span class="room-title">{{ group.meta.label }}</span>
      </span>
      <span class="room-note">{{ group.meta.note }}</span>
      <span class="room-count mono">{{ group.services.length }}</span>
    </header>

    <div class="room-grid">
      <ServiceCard
        v-for="(service, i) in group.services"
        :key="service.code"
        :service="service"
        :index="index + i"
        @open="$emit('open', $event)"
      />
    </div>
  </section>
</template>

<script setup>
import ServiceCard from '@/components/ServiceCard.vue'

defineProps({
  group: { type: Object, required: true },
  index: { type: Number, default: 0 },
})

defineEmits(['open'])
</script>

<style scoped>
.room {
  display: grid;
  gap: var(--sp-4);
}

.room-head {
  display: flex;
  align-items: center;
  gap: var(--sp-3);
  padding-left: var(--sp-2);
  animation: reveal-up 520ms var(--ease-out) both;
  animation-delay: calc(var(--i) * 60ms);
}

.room-sign {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 14px 4px 10px;
  border: 1.5px solid currentColor;
  border-radius: 4px;
  transform: rotate(-1.5deg);
  box-shadow: 1px 2px 0 rgba(43, 38, 34, 0.08);
}

.sign-A {
  color: var(--cat-a-text);
  background: var(--cat-a-bg);
}

.sign-S {
  color: var(--cat-s-text);
  background: var(--cat-s-bg);
}

.sign-O {
  color: var(--cat-o-text);
  background: var(--cat-o-bg);
}

.sign-F {
  color: var(--cat-f-text);
  background: var(--cat-f-bg);
}

.room-letter {
  font-size: 13px;
  font-weight: 700;
}

.room-title {
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 500;
}

.room-note {
  font-size: 13px;
  color: var(--c-text-2);
}

.room-count {
  margin-left: auto;
  color: var(--c-text-3);
}

/* 走廊式排法：门牌从左到右依次排开，不暗示固定列数，少几张也不显得缺 */
.room-grid {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-4);
}

.room-grid :deep(.service-card) {
  flex: 0 1 300px;
}

@media (max-width: 1023px) {
  .room-grid :deep(.service-card) {
    flex-basis: calc(50% - var(--sp-4) / 2);
  }
}

@media (max-width: 639px) {
  .room-grid :deep(.service-card) {
    flex: 1 1 100%;
  }

  .room-note {
    display: none;
  }
}
</style>
