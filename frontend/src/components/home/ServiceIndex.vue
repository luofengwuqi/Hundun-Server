<script setup>
import AppButton from '@/components/ui/AppButton.vue'
import ServiceRow from './ServiceRow.vue'

/**
 * 服务索引：分类分组 + 表头 + 等高行。
 * 加载、错误、空态都在同一套骨架里，避免页面结构跳动。
 */
defineProps({
  groups: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  opening: { type: String, default: '' },
  total: { type: Number, default: 0 },
})

defineEmits(['open', 'retry'])
</script>

<template>
  <section class="index" aria-labelledby="index-title">
    <header class="index__head">
      <div>
        <p class="index__kicker">SERVICE INDEX</p>
        <h2 id="index-title" class="index__title">服务索引</h2>
      </div>
      <p class="index__hint">
        <span>{{ loading ? '正在取服务清单…' : error ? '清单未取到' : `共 ${total} 个` }}</span>
        <span v-if="!error && !loading && total > 0" class="index__hint-extra">
          · 按分类排序 · 点击整行打开
        </span>
      </p>
    </header>

    <div v-if="loading" class="skeleton">
      <p class="sr-only" role="status">正在取服务清单…</p>
      <div v-for="group in 2" :key="group" class="sk-group" aria-hidden="true">
        <div class="sk-head">
          <span class="sk sk--no" />
          <span class="sk sk--title" />
          <span class="sk sk--rule" />
          <span class="sk sk--count" />
        </div>
        <div v-for="row in 3" :key="row" class="sk-row">
          <span class="sk sk--code" />
          <span class="sk sk--name" />
          <span class="sk sk--status" />
          <span class="sk sk--action" />
        </div>
      </div>
    </div>

    <div v-else-if="error" class="state" role="alert">
      <p class="state__title">服务清单没取到</p>
      <p class="state__copy">{{ error }}</p>
      <AppButton variant="secondary" @click="$emit('retry')">再试一次</AppButton>
    </div>

    <div v-else-if="groups.length === 0" class="state state--empty">
      <svg class="state__art" viewBox="0 0 148 104" fill="none" aria-hidden="true" focusable="false">
        <path class="a-line" d="M10 88c20-4 38-5 62-4 26 1 44 4 66 2" stroke-width="1.5" stroke-linecap="round" />
        <path class="a-frame" d="M38 84V34a4 4 0 0 1 4-4h64a4 4 0 0 1 4 4v50" stroke-width="1.5" stroke-dasharray="4 6" stroke-linecap="round" />
        <path class="a-door" d="M54 84V48h40v36" stroke-width="1.8" stroke-linejoin="round" />
        <circle class="a-dot" cx="86" cy="67" r="2" />
        <path class="a-wave" d="M28 38c5-7 11-9 17-7" stroke-width="1.6" stroke-linecap="round" />
        <path class="a-spark" d="m116 30 3.2 6.8L126 40l-6.8 3.2L116 50l-3.2-6.8L106 40l6.8-3.2L116 30Z" stroke-width="1.2" stroke-linejoin="round" />
      </svg>
      <p class="state__title">这里还没有你能看的服务。</p>
      <p class="state__copy">找管理员给你开通，或者过一会儿再来看看。</p>
    </div>

    <div v-else class="index__groups">
      <section
        v-for="group in groups"
        :key="group.key"
        class="group"
        :aria-labelledby="`group-${group.key || 'unknown'}`"
      >
        <header class="group__head">
          <span class="group__no" aria-hidden="true">{{ group.key || '·' }}</span>
          <h3 :id="`group-${group.key || 'unknown'}`" class="group__title">
            {{ group.label }}
            <span class="group__en">{{ group.en }}</span>
          </h3>
          <span class="group__rule" aria-hidden="true" />
          <span class="group__count">{{ group.items.length }} 个</span>
        </header>

        <div class="group__cols" aria-hidden="true">
          <span>编号</span>
          <span>服务</span>
          <span>状态</span>
          <span class="group__cols-action">入口</span>
        </div>

        <ul class="group__rows">
          <ServiceRow
            v-for="(service, index) in group.items"
            :key="service.code"
            :service="service"
            :index="index"
            :opening="opening === service.code"
            @open="(item, event) => $emit('open', item, event)"
          />
        </ul>
      </section>
    </div>
  </section>
</template>

<style scoped>
.index {
  padding-top: clamp(10px, 2vw, 20px);
}

.index__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding-top: 16px;
  border-top: 2px solid var(--c-ink);
}

.index__kicker {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.24em;
  line-height: 1;
}

.index__title {
  margin-top: 9px;
  color: var(--c-ink);
  font-size: var(--fs-section);
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1;
}

.index__hint {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.1em;
  line-height: 1.6;
  text-align: right;
}

.index__groups {
  margin-top: clamp(30px, 4vw, 46px);
}

.group + .group {
  margin-top: clamp(38px, 5vw, 58px);
}

.group__head {
  display: grid;
  grid-template-columns: 64px minmax(0, auto) 1fr auto;
  gap: 16px;
  align-items: baseline;
  padding: 10px 12px 0 8px;
  border-top: 1px solid var(--c-line);
}

/* 用分类字母而不是 01/02：避免与 O1/O2 这类服务编号在等宽字体里撞形 */
.group__no {
  color: var(--c-primary);
  font-family: var(--font-sans);
  font-size: 34px;
  font-weight: 800;
  letter-spacing: -0.03em;
  line-height: 0.9;
}

.group__title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  color: var(--c-ink);
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.01em;
  line-height: 1.1;
}

.group__en {
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 400;
  letter-spacing: 0.18em;
}

.group__rule {
  align-self: center;
  height: 1px;
  background: var(--c-line);
}

.group__count {
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.08em;
  white-space: nowrap;
}

.group__cols {
  display: grid;
  grid-template-columns: var(--cols-index);
  gap: var(--gap-index);
  padding: 11px 12px 8px 8px;
  border-bottom: 1px solid var(--c-line);
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.16em;
  line-height: 1;
}

.group__cols-action {
  text-align: right;
}

.group__rows {
  margin: 0;
  padding: 0;
}

/* 加载骨架 */
.skeleton {
  margin-top: clamp(30px, 4vw, 46px);
}

.sk-group + .sk-group {
  margin-top: 44px;
}

.sk-head {
  display: grid;
  grid-template-columns: 64px 120px 1fr 44px;
  gap: 16px;
  align-items: center;
  padding: 14px 12px 0 8px;
  border-top: 1px solid var(--c-line);
}

.sk {
  display: block;
  border-radius: 4px;
  background: color-mix(in srgb, var(--c-line) 68%, var(--c-card));
  animation: sk-pulse 1.5s ease-in-out infinite;
}

.sk--no {
  width: 42px;
  height: 26px;
}

.sk--title {
  width: 96px;
  height: 20px;
}

.sk--rule {
  height: 1px;
  border-radius: 0;
}

.sk--count {
  width: 34px;
  height: 10px;
}

.sk-row {
  display: grid;
  grid-template-columns: var(--cols-index);
  gap: var(--gap-index);
  align-items: center;
  min-height: 74px;
  padding: 14px 12px 14px 8px;
  border-bottom: 1px solid var(--c-line);
}

.sk--code {
  width: 46px;
  height: 24px;
}

.sk--name {
  width: 58%;
  height: 16px;
}

.sk--status {
  width: 48px;
  height: 10px;
}

.sk--action {
  justify-self: end;
  width: 44px;
  height: 10px;
}

/* 错误 / 空态 */
.state {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  margin-top: 34px;
  padding: 28px 26px;
  border: 1px dashed var(--c-line);
  border-radius: 12px;
  background: var(--c-card);
}

.state--empty {
  align-items: center;
  padding: 44px 24px;
  text-align: center;
}

.state__art {
  width: 148px;
  max-width: 58%;
  height: auto;
  margin-bottom: 2px;
}

.state__art .a-line {
  stroke: var(--c-line);
}

.state__art .a-frame {
  stroke: var(--c-ink-3);
}

.state__art .a-door {
  stroke: var(--c-ink-2);
}

.state__art .a-dot {
  fill: var(--c-primary);
}

.state__art .a-wave {
  stroke: var(--c-primary);
}

.state__art .a-spark {
  stroke: var(--c-ink-3);
}

.state__title {
  color: var(--c-ink);
  font-size: var(--fs-body);
  font-weight: 600;
  line-height: 1.5;
}

.state__copy {
  max-width: 42ch;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.7;
}

.state :deep(.btn) {
  margin-top: 6px;
}

@keyframes sk-pulse {
  0%,
  100% {
    opacity: 0.55;
  }
  50% {
    opacity: 1;
  }
}

@media (max-width: 1023px) {
  .index__hint {
    max-width: 16em;
  }
}

@media (max-width: 720px) {
  .index__head {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
    padding-top: 14px;
  }

  .index__hint {
    max-width: none;
    text-align: left;
  }

  .index__hint-extra {
    display: none;
  }

  .group__head {
    grid-template-columns: auto minmax(0, 1fr) auto;
    gap: 12px;
    padding-top: 10px;
  }

  .group__no {
    font-size: 27px;
  }

  .group__title {
    font-size: 20px;
  }

  .group__en {
    display: none;
  }

  .group__rule {
    display: none;
  }

  .group__cols {
    display: none;
  }

  .group__rows {
    margin-top: 10px;
  }

  .sk-head {
    grid-template-columns: 40px 1fr 40px;
  }

  .sk--rule {
    display: none;
  }

  .sk-row {
    grid-template-columns: 46px 1fr 60px;
    gap: 12px;
    min-height: 96px;
  }

  .sk--status {
    display: none;
  }

  .state {
    padding: 24px 18px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .sk {
    animation: none;
  }
}
</style>
