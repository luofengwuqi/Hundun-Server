<template>
  <div :inert="nav.pending || Boolean(nav.error)">
    <RouterView />
  </div>
  <RouteTransition />
  <ToastHost />
</template>

<script setup>
import { onBeforeUnmount, onMounted, watch } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import RouteTransition from '@/components/RouteTransition.vue'
import ToastHost from '@/components/ToastHost.vue'
import { SESSION_EXPIRED_EVENT } from '@/api/http'
import { useNavigationStore } from '@/stores/navigation'
import { useToastStore } from '@/stores/toast'

const router = useRouter()
const route = useRoute()
const toast = useToastStore()
const nav = useNavigationStore()

// 页面标记挂在 body 上：纹样底、配色等按页切换，避免两套视觉互相污染
watch(
  () => route.meta.page,
  (page) => {
    document.body.dataset.page = page ?? 'app'
  },
  { immediate: true },
)

// 会话被吊销 / 过期：提示一句，并把人送回登录页，登录后回到原来那一页
function onSessionExpired() {
  const current = router.currentRoute.value
  if (current.meta.guestOnly) return
  toast.push('登录已过期，请重新登录。', 'error')
  if (current.name) router.replace({ name: 'login', query: { redirect: current.fullPath } })
}

onMounted(() => window.addEventListener(SESSION_EXPIRED_EVENT, onSessionExpired))
onBeforeUnmount(() => window.removeEventListener(SESSION_EXPIRED_EVENT, onSessionExpired))
</script>
