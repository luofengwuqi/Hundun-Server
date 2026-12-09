<template>
  <RouterView />
  <ToastHost />
</template>

<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import { RouterView, useRouter } from 'vue-router'
import ToastHost from '@/components/ToastHost.vue'
import { SESSION_EXPIRED_EVENT } from '@/api/http'
import { useToastStore } from '@/stores/toast'

const router = useRouter()
const toast = useToastStore()

// 会话被吊销 / 过期：提示一句，并把人送回登录页，登录后回到原来那一页
function onSessionExpired() {
  const current = router.currentRoute.value
  if (current.meta.guestOnly) return
  toast.push('登录已过期，请重新登录。', 'error')
  router.replace({ name: 'login', query: { redirect: current.fullPath } })
}

onMounted(() => window.addEventListener(SESSION_EXPIRED_EVENT, onSessionExpired))
onBeforeUnmount(() => window.removeEventListener(SESSION_EXPIRED_EVENT, onSessionExpired))
</script>
