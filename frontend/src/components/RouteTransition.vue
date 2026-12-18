<template>
  <!-- 失败态同样全屏拦点击：不再空转，也不让用户隔着提示连点路由 -->
  <div
    v-if="visible"
    class="nav-veil"
    :class="{ 'is-leaving': leaving }"
  >
    <!-- 失败态只由 nav.error 决定；淡出期间 isBusy 已 false 但 error 仍为空，
         若用 v-else 判断会把正常收尾误显示成「加载失败」 -->
    <div v-if="!isFailed" class="nav-veil__center" role="status">
      <span class="nav-veil__spinner" aria-hidden="true"></span>
      <p class="nav-veil__text">正在加载页面……</p>
    </div>

    <div v-else class="nav-veil__center">
      <p class="nav-veil__text">加载失败</p>
      <p v-if="nav.error" class="nav-veil__error" role="alert">{{ nav.error }}</p>
      <button ref="retryButton" type="button" class="nav-veil__retry" @click="retry">重试</button>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useNavigationStore } from '@/stores/navigation'

const nav = useNavigationStore()
const router = useRouter()

/*
 * pending 一落下立刻显示（连点已被拦住）；pending 收起后留 240ms 淡出。
 * 失败态不走淡出：它停在那里等人点重试，避免「似乎好了又弹回来」。
 */
const shown = ref(nav.pending || Boolean(nav.error))
const leaving = ref(false)
const retryButton = ref(null)
let hideTimer = 0

const visible = computed(() => nav.pending || Boolean(nav.error) || shown.value)
const isFailed = computed(() => Boolean(nav.error))

watch(
  () => nav.pending,
  (pending, wasPending) => {
    window.clearTimeout(hideTimer)
    leaving.value = false
    if (pending) {
      shown.value = true
      return
    }
    if (nav.error) {
      shown.value = false
      return
    }
    if (wasPending) {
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
      retryButton.value?.focus()
    }
  },
  { flush: 'post' },
)

onBeforeUnmount(() => window.clearTimeout(hideTimer))

function retry() {
  const to = nav.consumeRetry()
  if (!to) return
  const target = new URL(router.resolve(to).href, window.location.origin)
  const sameDocument =
    target.pathname === window.location.pathname && target.search === window.location.search
  if (sameDocument) {
    window.history.replaceState(window.history.state, '', target.href)
    window.location.reload()
    return
  }
  window.location.replace(target.href)
}
</script>

<style scoped>
/* 朴素版：纸色满屏，中央只有一个转圈与一行 Loading... */
.nav-veil {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: grid;
  place-items: center;
  background: var(--c-bg);
  color: var(--c-text);
  pointer-events: auto; /* 盖住底下所有按钮：连点不会触发第二次导航 */
  animation: veil-in 160ms ease-out both;
}

.nav-veil__center {
  display: grid;
  justify-items: center;
  gap: 18px;
  padding: 24px;
  text-align: center;
}

.nav-veil__spinner {
  width: 34px;
  height: 34px;
  border: 2px solid var(--c-border);
  border-top-color: var(--c-primary);
  border-radius: 50%;
  animation: spin 800ms linear infinite;
}

.nav-veil__text {
  margin: 0;
  font-size: 15px;
  letter-spacing: 0.04em;
  color: var(--c-text-2);
}

.nav-veil__error {
  max-width: min(440px, 76vw);
  margin: -6px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--c-text-2);
}

.nav-veil__retry {
  min-height: var(--touch-target);
  margin-top: 2px;
  padding: 8px 20px;
  border: 1px solid var(--c-border);
  border-radius: 0;
  background: none;
  color: var(--c-text);
  font: inherit;
  font-size: 14px;
  cursor: pointer;
  transition:
    border-color 200ms ease,
    color 200ms ease;
}

.nav-veil__retry:hover,
.nav-veil__retry:focus-visible {
  border-color: var(--c-primary);
  color: var(--c-primary);
}

@keyframes spin {
  to {
    transform: rotate(360deg);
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
  .nav-veil.is-leaving {
    animation: none;
  }

  /* 转圈降级成静态圆环，仍可看出在等待 */
  .nav-veil__spinner {
    animation: none;
    border-top-color: var(--c-primary);
    border-right-color: var(--c-primary);
  }
}
</style>
