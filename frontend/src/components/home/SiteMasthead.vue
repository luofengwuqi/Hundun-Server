<script setup>
import logoUrl from '@/assets/brand/logo.svg'

/**
 * 索引页报头：品牌、目录性质、身份与退出。
 * 只做吸顶与细线，不参与页面滚动叙事。
 */
defineProps({
  displayName: { type: String, default: '' },
  identities: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  signingOut: { type: Boolean, default: false },
})

defineEmits(['logout'])
</script>

<template>
  <header class="masthead">
    <div class="masthead__inner">
      <RouterLink class="masthead__brand" :to="{ name: 'home' }" aria-label="Hundun Server 首页">
        <img class="masthead__logo" :src="logoUrl" alt="" width="64" height="32" />
        <span class="masthead__wordmark">
          <span class="masthead__name">HUNDUN SERVER</span>
          <span class="masthead__sub">自托管服务目录</span>
        </span>
      </RouterLink>

      <p class="masthead__meta" aria-hidden="true">SELF-HOSTED · SERVICE DIRECTORY</p>

      <div class="masthead__user">
        <template v-if="loading">
          <span class="masthead__id masthead__id--muted">核对身份…</span>
        </template>
        <template v-else>
          <span v-for="identity in identities" :key="identity" class="masthead__id">
            {{ identity }}
          </span>
        </template>
        <span class="masthead__name-user" :title="displayName">
          {{ loading && !displayName ? '…' : displayName || '访客' }}
        </span>
        <span class="masthead__divider" aria-hidden="true" />
        <button
          type="button"
          class="masthead__logout"
          :disabled="signingOut"
          @click="$emit('logout')"
        >
          {{ signingOut ? '退出中…' : '退出' }}
        </button>
      </div>
    </div>
  </header>
</template>

<style scoped>
.masthead {
  position: sticky;
  top: 0;
  z-index: 50;
  border-bottom: 1px solid var(--c-line);
  background-color: color-mix(in srgb, var(--c-bg) 88%, transparent);
  backdrop-filter: blur(14px) saturate(1.04);
  -webkit-backdrop-filter: blur(14px) saturate(1.04);
}

.masthead__inner {
  display: flex;
  align-items: center;
  gap: clamp(16px, 3vw, 36px);
  width: min(var(--w-page), calc(100% - clamp(32px, 7vw, 112px)));
  height: 68px;
  margin: 0 auto;
}

.masthead__brand {
  display: flex;
  flex: none;
  align-items: center;
  gap: 12px;
  min-height: 44px;
  color: var(--c-ink);
  line-height: 1;
}

.masthead__logo {
  display: block;
  width: auto;
  height: 34px;
}

.masthead__wordmark {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.masthead__name {
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.2em;
  line-height: 1;
}

.masthead__sub {
  color: var(--c-ink-2);
  font-size: 11px;
  letter-spacing: 0.16em;
  line-height: 1;
}

.masthead__meta {
  flex: 1;
  overflow: hidden;
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.3em;
  line-height: 1;
  text-align: center;
  white-space: nowrap;
}

.masthead__user {
  display: flex;
  flex: none;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.masthead__id {
  padding: 2px 9px;
  border: 1px solid color-mix(in srgb, var(--c-primary) 28%, var(--c-line));
  border-radius: var(--r-pill);
  background: var(--c-primary-soft);
  color: var(--c-primary-deep);
  font-size: 11px;
  letter-spacing: 0.04em;
  line-height: 1.6;
  white-space: nowrap;
}

.masthead__id--muted {
  border-color: var(--c-line);
  background: transparent;
  color: var(--c-ink-3);
}

.masthead__name-user {
  overflow: hidden;
  max-width: 22vw;
  color: var(--c-ink);
  font-size: var(--fs-small);
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.masthead__divider {
  width: 1px;
  height: 14px;
  background: var(--c-line);
}

.masthead__logout {
  min-height: 40px;
  padding: 0 2px;
  border: 0;
  background: none;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  letter-spacing: 0.04em;
  transition: color 0.16s var(--ease-out);
}

.masthead__logout:hover:not(:disabled) {
  color: var(--c-primary);
}

.masthead__logout:disabled {
  cursor: progress;
  opacity: 0.6;
}

@media (max-width: 900px) {
  .masthead__meta {
    display: none;
  }

  .masthead__user {
    margin-left: auto;
  }
}

@media (max-width: 720px) {
  .masthead__inner {
    width: calc(100% - 28px);
    height: 58px;
  }

  .masthead__logo {
    height: 28px;
  }

  .masthead__wordmark {
    display: none;
  }

  .masthead__id {
    display: none;
  }

  .masthead__name-user {
    max-width: 32vw;
    font-size: var(--fs-micro);
  }
}
</style>
