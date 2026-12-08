<template>
  <!-- 整卡可点（DESIGN.md §5.3）；用 button 保证键盘可达 -->
  <button
    type="button"
    class="service-card"
    :class="[`tone-${service.category}`, { 'is-static': !enterable }]"
    @click="$emit('open', service)"
  >
    <span class="card-top">
      <span class="badge mono" :class="`badge-${service.category}`">{{ service.code }}</span>
      <span class="status" :class="`status-${statusMeta.tone}`">
        <span class="dot" :class="`dot-${statusMeta.tone}`" aria-hidden="true"></span>
        {{ statusMeta.label }}
      </span>
    </span>

    <span class="card-name">{{ service.name }}</span>
    <span class="card-desc">{{ service.description || '这个服务还没有写简介。' }}</span>

    <span class="card-foot">
      <span class="card-cta">
        <template v-if="enterable">推门进入</template>
        <template v-else-if="service.status === 'preparing'">还在筹备</template>
        <template v-else>暂时离线</template>
      </span>
      <span class="card-arrow" aria-hidden="true">
        <svg width="18" height="18" viewBox="0 0 18 18" fill="none">
          <path d="M3 9h11M10 4.5 14.5 9 10 13.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </span>
    </span>
  </button>
</template>

<script setup>
import { computed } from 'vue'
import { STATUS_META } from '@/utils/labels'

const props = defineProps({
  service: { type: Object, required: true },
})

defineEmits(['open'])

const statusMeta = computed(() => STATUS_META[props.service.status] || STATUS_META.offline)
const enterable = computed(() => props.service.status === 'online')
</script>

<style scoped>
.service-card {
  --tone: var(--c-border);
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  gap: var(--sp-2);
  width: 100%;
  min-height: 150px;
  padding: var(--sp-4) var(--sp-4) var(--sp-3);
  text-align: left;
  background: var(--c-card);
  border: 1px solid var(--c-border);
  border-radius: var(--r-card);
  box-shadow: var(--shadow-card);
  transition:
    transform 180ms var(--ease-out),
    box-shadow 180ms var(--ease-out),
    border-color 180ms var(--ease-out);
}

/* 卡片左侧一条分类色细边，像门牌上贴的色标 */
.service-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 18px;
  bottom: 18px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--tone);
}

.service-card:not(.is-static):hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-card-hover);
  border-color: var(--line-strong, #d9c9a8);
}

.service-card:not(.is-static):hover .card-arrow,
.service-card:not(.is-static):focus-visible .card-arrow {
  transform: translateX(3px);
  color: var(--c-primary);
}

.service-card:not(.is-static):active {
  transform: translateY(0);
}

@media (hover: none) {
  .service-card:not(.is-static):hover {
    transform: none;
  }
}

.service-card.is-static {
  cursor: default;
}

.card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--sp-1);
}

.badge {
  padding: 2px 7px;
  border: 1px solid currentColor;
  border-radius: var(--r-badge);
  background: transparent;
}

.badge-A {
  color: var(--cat-a-text);
}

.badge-S {
  color: var(--cat-s-text);
}

.badge-O {
  color: var(--cat-o-text);
}

.badge-F {
  color: var(--cat-f-text);
}

.status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--c-text-2);
}

.status-warn {
  color: var(--c-warn);
}

.status-ok {
  color: var(--c-success);
}

.card-name {
  font-size: 18px;
  font-weight: 600;
  line-height: 1.3;
}

.card-desc {
  flex: 1;
  font-size: 13px;
  line-height: 1.55;
  color: var(--c-text-2);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: var(--sp-2);
  font-size: 13px;
  color: var(--c-text-3);
}

.is-static .card-cta {
  color: var(--c-warn);
}

.card-arrow {
  display: inline-flex;
  color: var(--c-text-3);
  transition:
    transform var(--dur-base) var(--ease-out),
    color var(--dur-base) ease;
}

/* 分类色标 */
.tone-A {
  --tone: var(--cat-a-border);
}

.tone-S {
  --tone: var(--cat-s-border);
}

.tone-O {
  --tone: var(--cat-o-border);
}

.tone-F {
  --tone: var(--cat-f-border);
}
</style>
