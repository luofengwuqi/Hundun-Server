<template>
  <header class="header">
    <RouterLink to="/" class="header-brand" aria-label="Hundun Server 首页">
      <BrandMark :size="34" />
    </RouterLink>

    <div v-if="auth.isAuthenticated && auth.user" class="header-me">
      <span class="header-pills" aria-label="我的身份">
        <span v-for="type in auth.identities" :key="type" class="pill" :class="`pill-id-${type}`">
          {{ identityLabel(type) }}
        </span>
      </span>
      <span class="header-name">{{ auth.user.username }}</span>
      <RouterLink v-if="auth.isAdmin" to="/admin" class="btn btn-secondary btn-sm header-admin">
        用户管理
      </RouterLink>
      <button type="button" class="btn btn-ghost btn-sm" @click="onLogout">退出</button>
    </div>
  </header>
</template>

<script setup>
import { RouterLink, useRouter } from 'vue-router'
import BrandMark from '@/components/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'
import { identityLabel } from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()

async function onLogout() {
  await auth.logout()
  router.replace({ name: 'login' })
}
</script>

<style scoped>
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-4);
  min-height: 64px;
  padding: 0 var(--sp-6);
  border-bottom: 1px solid var(--c-border);
  background: rgba(255, 248, 232, 0.85);
  backdrop-filter: blur(6px);
  position: sticky;
  top: 0;
  z-index: 10;
}

.header-brand {
  text-decoration: none;
  border-radius: var(--r-ctl);
}

.header-me {
  display: flex;
  align-items: center;
  gap: var(--sp-3);
  min-width: 0;
}

.header-pills {
  display: inline-flex;
  gap: 6px;
}

.header-name {
  font-weight: 500;
}

@media (max-width: 639px) {
  .header {
    padding: 0 var(--sp-4);
  }

  .header-pills {
    display: none;
  }

  .header-admin {
    display: none;
  }
}
</style>
