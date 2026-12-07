<template>
  <main class="error-page">
    <div class="card box reveal">
      <svg class="art" viewBox="0 0 160 120" width="160" height="120" aria-hidden="true">
        <template v-if="kind === '403'">
          <!-- 一扇锁着的门 -->
          <path d="M36 108 38 26c0-3 2-5 5-5h58c3 0 5 2 5 5l-2 82" fill="#FFFDF7" stroke="#EBDFC9" stroke-width="2.5" stroke-linejoin="round" />
          <path d="M36 108h68" stroke="#C3272B" stroke-width="2.5" stroke-linecap="round" />
          <rect x="70" y="58" width="20" height="16" rx="3" fill="#C3272B" />
          <path d="M74 58v-6a6 6 0 0 1 12 0v6" stroke="#C3272B" stroke-width="2.5" fill="none" />
          <path d="M22 108h116" stroke="#EBDFC9" stroke-width="2.5" stroke-linecap="round" />
        </template>
        <template v-else>
          <!-- 一条走不通的走廊 -->
          <path d="M20 108 70 40h60l-20 68" fill="#FFFDF7" stroke="#EBDFC9" stroke-width="2.5" stroke-linejoin="round" />
          <path d="M20 108h140" stroke="#EBDFC9" stroke-width="2.5" stroke-linecap="round" />
          <path d="M92 78c8-6 14 6 22 0" stroke="#C3272B" stroke-width="2.5" stroke-linecap="round" fill="none" />
          <circle cx="84" cy="66" r="2.5" fill="#2B2622" />
          <circle cx="118" cy="66" r="2.5" fill="#2B2622" />
        </template>
      </svg>

      <p class="mono code">{{ kind }}</p>
      <h1 class="title-page display">{{ title }}</h1>
      <p class="text-muted">{{ text }}</p>
      <RouterLink to="/" class="btn btn-primary">回到首页</RouterLink>
    </div>
  </main>
</template>

<script setup>
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

const route = useRoute()
const kind = computed(() => route.meta.kind || '404')
const title = computed(() => (kind.value === '403' ? '这扇门你还没有钥匙。' : '找不到这间房。'))
const text = computed(() =>
  kind.value === '403'
    ? '如果你觉得自己应该能进，请联系管理员调整身份或单独授权。'
    : '地址可能敲错了，或者这个页面已经搬走了。',
)
</script>

<style scoped>
.error-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: var(--sp-8) var(--sp-4);
}

.box {
  display: grid;
  justify-items: center;
  gap: var(--sp-3);
  width: min(100%, 440px);
  padding: var(--sp-8) var(--sp-6);
  text-align: center;
}

.art {
  margin-bottom: var(--sp-2);
}

.code {
  color: var(--c-primary);
}

.box .btn {
  margin-top: var(--sp-3);
}
</style>
