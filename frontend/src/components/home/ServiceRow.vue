<script setup>
import { computed } from 'vue'

/**
 * 索引中的一行服务。整行是一个按钮：桌面按列对齐，手机折成四行。
 */
const props = defineProps({
  service: { type: Object, required: true },
  index: { type: Number, default: 0 },
  opening: { type: Boolean, default: false },
})

defineEmits(['open'])

const STATUS = {
  online: { label: '在线', tone: 'online' },
  preparing: { label: '筹备中', tone: 'warn' },
  offline: { label: '未上线', tone: 'offline' },
}

const categoryKey = computed(() => String(props.service?.category || '').toUpperCase())

const status = computed(() => {
  const key = String(props.service?.status || '').toLowerCase()
  return STATUS[key] || { label: '状态未知', tone: 'offline' }
})

const name = computed(() => props.service?.name || props.service?.code || '未命名服务')
const code = computed(() => props.service?.code || '—')
const description = computed(() => String(props.service?.description || '').trim() || '暂无简介')

const delayIndex = computed(() => Math.min(props.index, 8))

const ariaLabel = computed(
  () => `打开 ${code.value} ${name.value}：${description.value}（${status.value.label}）`,
)
</script>

<template>
  <li
    class="row"
    :class="`row--${(categoryKey || 'unknown').toLowerCase()}`"
    :style="{ '--i': delayIndex }"
  >
    <button
      type="button"
      class="row__btn"
      :disabled="opening"
      :aria-busy="opening || undefined"
      :aria-label="ariaLabel"
      @click="$emit('open', service, $event)"
    >
      <span class="row__code">{{ code }}</span>
      <span class="row__name">{{ name }}</span>
      <span class="row__desc">{{ description }}</span>

      <span class="row__status" :class="`row__status--${status.tone}`">
        <span class="row__dot" aria-hidden="true" />
        {{ status.label }}
      </span>

      <span class="row__action">
        {{ opening ? '正在打开…' : '打开' }}
        <span class="row__arrow" aria-hidden="true">↗</span>
      </span>
    </button>
  </li>
</template>

<style scoped>
.row {
  --cat-line: var(--c-line);
  --cat-ink: var(--c-ink-2);
  --cat-bg: var(--c-bg);

  list-style: none;
  border-bottom: 1px solid var(--c-line);
}

.row--a {
  --cat-line: var(--c-a-line);
  --cat-ink: var(--c-a-ink);
  --cat-bg: var(--c-a-bg);
}

.row--s {
  --cat-line: var(--c-s-line);
  --cat-ink: var(--c-s-ink);
  --cat-bg: var(--c-s-bg);
}

.row--o {
  --cat-line: var(--c-o-line);
  --cat-ink: var(--c-o-ink);
  --cat-bg: var(--c-o-bg);
}

.row--f {
  --cat-line: var(--c-f-line);
  --cat-ink: var(--c-f-ink);
  --cat-bg: var(--c-f-bg);
}

.row__btn {
  display: grid;
  grid-template-columns: var(--cols-index);
  grid-template-areas:
    "code name status action"
    "code desc status action";
  gap: 2px var(--gap-index);
  align-items: center;
  width: 100%;
  min-height: 74px;
  padding: 14px 12px 14px 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  box-shadow: inset 3px 0 0 transparent;
  color: var(--c-ink);
  font: inherit;
  text-align: left;
  animation: row-in 0.5s calc(var(--i, 0) * 45ms + 60ms) var(--ease-out) both;
  transition:
    background-color 0.18s var(--ease-out),
    box-shadow 0.18s var(--ease-out);
}

.row__btn:disabled {
  cursor: progress;
  opacity: 0.58;
}

.row__btn:focus-visible {
  outline: 2px solid var(--c-primary);
  outline-offset: -3px;
  background: var(--c-card);
}

.row__code {
  grid-area: code;
  justify-self: start;
  align-self: center;
  min-width: 46px;
  padding: 3px 8px;
  border: 1px solid var(--cat-line);
  border-radius: 5px;
  background: var(--cat-bg);
  color: var(--cat-ink);
  font-family: var(--font-sans);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.02em;
  line-height: 1.5;
  text-align: center;
}

.row__name {
  grid-area: name;
  align-self: end;
  color: var(--c-ink);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.005em;
  line-height: 1.35;
  overflow-wrap: anywhere;
  transition: color 0.18s var(--ease-out);
}

.row__desc {
  grid-area: desc;
  align-self: start;
  overflow: hidden;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  line-height: 1.55;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row__status {
  grid-area: status;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  align-self: center;
  color: var(--c-ink-2);
  font-size: var(--fs-label);
  letter-spacing: 0.02em;
  white-space: nowrap;
}

.row__dot {
  flex: none;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--c-ink-3);
}

.row__status--online .row__dot {
  background: var(--c-success);
}

.row__status--warn .row__dot {
  background: var(--c-warn);
}

.row__status--offline .row__dot {
  background: var(--c-ink-3);
}

.row__action {
  grid-area: action;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  justify-self: end;
  align-self: center;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.1em;
  white-space: nowrap;
  transition: color 0.18s var(--ease-out);
}

.row__arrow {
  color: var(--cat-ink);
  font-size: 15px;
  line-height: 1;
  transition:
    color 0.18s var(--ease-out),
    transform 0.2s var(--ease-out);
}

@media (hover: hover) {
  .row__btn:hover {
    background: var(--c-card);
    box-shadow: inset 3px 0 0 var(--c-primary);
  }

  .row__btn:hover .row__name {
    color: var(--c-primary-deep);
  }

  .row__btn:hover .row__action {
    color: var(--c-primary);
  }

  .row__btn:hover .row__arrow {
    color: var(--c-primary);
    transform: translate(3px, -3px);
  }
}

@keyframes row-in {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 720px) {
  .row__btn {
    grid-template-columns: auto 1fr auto;
    grid-template-areas:
      "code status status"
      "name name name"
      "desc desc desc"
      "action action action";
    gap: 8px 10px;
    min-height: 0;
    padding: 16px 12px;
  }

  .row__name {
    margin-top: 2px;
    font-size: 20px;
  }

  .row__desc {
    white-space: normal;
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
  }

  .row__status {
    justify-self: end;
  }

  .row__action {
    justify-self: stretch;
    justify-content: flex-end;
    width: 100%;
    margin-top: 2px;
    padding-top: 9px;
    border-top: 1px dashed var(--c-line);
    font-size: 12px;
  }

  .row__arrow {
    font-size: 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .row__btn {
    animation: none;
  }
}
</style>
