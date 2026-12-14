<template>
  <!-- 失败态同样全屏拦点击：不再空转，也不让用户隔着提示连点路由 -->
  <div
    v-if="visible"
    class="nav-veil"
    :class="{ 'is-leaving': leaving }"
    role="status"
    aria-live="polite"
    :aria-busy="isBusy ? 'true' : undefined"
  >
    <div class="nav-veil__grain" aria-hidden="true"></div>

    <div v-if="isBusy" class="nav-veil__center">
      <span class="nav-veil__stamp" aria-hidden="true">馄饨</span>
      <p class="nav-veil__words">正在铺开管理台…</p>
      <div class="nav-veil__track" aria-hidden="true">
        <span class="nav-veil__line"></span>
      </div>
    </div>

    <div v-else class="nav-veil__center nav-veil__center--failed">
      <span class="nav-veil__stamp nav-veil__stamp--failed" aria-hidden="true">未成</span>
      <p class="nav-veil__words">没铺开，重试一次？</p>
      <p class="nav-veil__error">{{ nav.error }}</p>
      <button type="button" class="nav-veil__retry" @click="retry">重试一次</button>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useNavigationStore } from '@/stores/navigation'

const nav = useNavigationStore()
const router = useRouter()

/*
 * pending 一落下立刻显示（连点已被拦住）；pending 收起后留 240ms 淡出。
 * 失败态不走淡出：它停在那里等人点重试，避免「似乎好了又弹回来」。
 */
const shown = ref(nav.pending || Boolean(nav.error))
const isBusy = ref(nav.pending)
const leaving = ref(false)
let hideTimer = 0

const visible = computed(() => nav.pending || Boolean(nav.error) || shown.value)

watch(
  () => nav.pending,
  (pending, wasPending) => {
    window.clearTimeout(hideTimer)
    leaving.value = false
    if (pending) {
      shown.value = true
      isBusy.value = true
      return
    }
    if (nav.error) {
      shown.value = false
      isBusy.value = false
      return
    }
    if (wasPending) {
      isBusy.value = false
      leaving.value = true
      hideTimer = window.setTimeout(() => {
        shown.value = false
        leaving.value = false
      }, 240)
    }
  },
)

watch(
  () => nav.error,
  (error) => {
    if (error) {
      window.clearTimeout(hideTimer)
      shown.value = false
      leaving.value = false
      isBusy.value = false
    }
  },
)

function retry() {
  const to = nav.consumeRetry()
  if (!to) return
  // chunk 拉取失败后 Vue Router 会记住失败模块；重试必须换一个 URL 才会重新发起请求
  const separator = to.includes('?') ? '&' : '?'
  router.push(`${to}${separator}navRetry=${Date.now()}`)
}
</script>

<style scoped>
.nav-veil {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: grid;
  place-items: center;
  overflow: hidden;
  background: var(--c-bg);
  color: var(--c-text);
  pointer-events: auto; /* 盖住底下所有按钮：连点不会触发第二次导航 */
  animation: veil-in var(--dur-fast) ease-out both;
}

.nav-veil__grain {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.08;
  mix-blend-mode: multiply;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='220' height='220'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.8' numOctaves='2' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='220' height='220' filter='url(%23n)'/%3E%3C/svg%3E");
}

.nav-veil__center {
  position: relative;
  display: grid;
  justify-items: center;
  gap: var(--sp-6);
  padding: var(--sp-8);
  text-align: center;
  animation: center-in var(--dur-base) var(--ease-out) both;
}

.nav-veil__stamp {
  display: grid;
  place-items: center;
  width: 72px;
  height: 72px;
  border: 2px solid var(--c-primary);
  border-radius: 50%;
  color: var(--c-primary);
  font-family: var(--font-display);
  font-size: 20px;
  letter-spacing: 0.08em;
  transform: rotate(-15deg);
  box-shadow: inset 0 0 0 4px var(--c-bg), inset 0 0 0 5px var(--c-primary-soft);
}

.nav-veil__stamp--failed {
  border-color: var(--c-error);
  color: var(--c-error);
}

.nav-veil__words {
  font-family: var(--font-display);
  font-size: clamp(22px, 4vw, 32px);
  letter-spacing: 0.04em;
  line-height: 1.4;
}

.nav-veil__error {
  margin-top: calc(-1 * var(--sp-3));
  color: var(--c-text-2);
  font-size: 14px;
}

.nav-veil__retry {
  min-height: 42px;
  padding: 0 var(--sp-8);
  border: 1px solid var(--c-primary);
  border-radius: var(--r-pill);
  background: var(--c-card);
  color: var(--c-primary);
  font-family: var(--font-display);
  font-size: 16px;
  transition:
    background-color var(--dur-fast) ease,
    color var(--dur-fast) ease;
}

.nav-veil__retry:hover {
  background: var(--c-primary);
  color: var(--c-card);
}

/* 不确定进度：一小截馄饨红细线在轨道里往复，不表达百分比 */
.nav-veil__track {
  position: relative;
  width: min(320px, 72vw);
  height: 2px;
  overflow: hidden;
  background: var(--c-border);
  border-radius: var(--r-pill);
}

.nav-veil__line {
  position: absolute;
  inset: 0 auto 0 0;
  width: 34%;
  border-radius: inherit;
  background: var(--c-primary);
  animation: veil-sweep 1.35s cubic-bezier(0.45, 0, 0.55, 1) infinite alternate;
}

@keyframes veil-sweep {
  from {
    transform: translateX(-105%);
  }
  to {
    transform: translateX(305%);
  }
}

@keyframes veil-in {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes center-in {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

/* 收尾淡出只作用于状态残留的 240ms；失败态没有这层，直接停住 */
.nav-veil.is-leaving {
  animation: veil-out 240ms ease-in both;
}

@keyframes veil-out {
  from {
    opacity: 1;
  }
  to {
    opacity: 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .nav-veil,
  .nav-veil__center,
  .nav-veil.is-leaving {
    animation: none;
  }

  .nav-veil__line {
    animation: none;
    left: 33%;
    width: 34%;
    transform: none;
  }
}
</style>
