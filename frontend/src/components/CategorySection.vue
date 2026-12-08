<template>
  <section class="room">
    <h2 class="room-head">
      <!-- 门牌：分类色胶带，像贴在门框上 -->
      <span class="room-sign" :class="`sign-${group.key}`">
        <span class="room-letter mono">{{ group.meta.letter }}</span>
        <span class="room-title">{{ group.meta.label }}</span>
      </span>
      <span class="room-note">{{ group.meta.note }}</span>
      <span class="room-count mono">{{ group.services.length }} 扇门</span>
    </h2>

    <div class="room-grid">
      <ServiceCard
        v-for="service in group.services"
        :key="service.code"
        :service="service"
        @open="$emit('open', $event)"
      />
    </div>
  </section>
</template>

<script setup>
import ServiceCard from '@/components/ServiceCard.vue'

defineProps({
  group: { type: Object, required: true },
})

defineEmits(['open'])
</script>

<style scoped>
.room {
  display: grid;
  gap: var(--sp-4);
}

.room {
  width: min(100% - 2 * var(--pad), var(--container));
  margin-inline: auto;
}

.room-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--sp-3);
  font-size: inherit;
  font-weight: inherit;
}

.room-sign {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 14px 4px 10px;
  border: 1.5px solid currentColor;
  border-radius: 4px;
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
  font-size: 13px;
}

/* 走廊式排法：门牌从左到右依次排开，不暗示固定列数 */
.room-grid {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-4);
}

/* 桌面两列走廊：每间房里的门牌卡竖排、占满列宽，一两扇门也不显得缺 */
@media (min-width: 1024px) {
  .room-grid {
    display: grid;
    grid-template-columns: 1fr;
  }

  .room-grid :deep(.service-card) {
    min-height: 132px;
  }
}

@media (max-width: 639px) {
  .room-note {
    display: none;
  }
}
</style>
