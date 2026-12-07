<template>
  <div class="admin">
    <AppHeader />

    <main class="content">
      <header class="page-head reveal">
        <div>
          <h1 class="title-page display">用户管理</h1>
          <p class="text-muted head-note">调整身份、给某个人单独开关服务、签发邀请码。每次改动立即生效。</p>
        </div>
        <nav class="tabs" aria-label="管理分区">
          <RouterLink class="tab" :class="{ active: tab === 'users' }" :to="{ query: { ...route.query, tab: 'users' } }">用户与授权</RouterLink>
          <RouterLink class="tab" :class="{ active: tab === 'invites' }" :to="{ query: { ...route.query, tab: 'invites' } }">邀请码</RouterLink>
        </nav>
      </header>

      <div v-if="admin.isDemo" class="notice" role="status">
        <strong>演示数据</strong>：管理接口（M7）尚未就绪，下面的人和码都是假的，只用于审阅布局与交互。
        <RouterLink :to="{ query: { ...route.query, demo: undefined } }">切回真实接口</RouterLink>
      </div>

      <!-- 接口未就绪：明确说，不假装有数据 -->
      <EmptyState v-if="notReady" text="管理接口还没有就绪。" :hint="notReady">
        <RouterLink class="btn btn-secondary" :to="{ query: { ...route.query, demo: '1' } }">用演示数据看看布局</RouterLink>
      </EmptyState>

      <UsersPanel v-else-if="tab === 'users'" :admin="admin" @not-ready="onNotReady" />
      <InvitesPanel v-else :admin="admin" @not-ready="onNotReady" />
    </main>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import AppHeader from '@/components/AppHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import UsersPanel from '@/components/admin/UsersPanel.vue'
import InvitesPanel from '@/components/admin/InvitesPanel.vue'
import { createDemoAdmin, createRealAdmin } from '@/demo/adminDemo'

const route = useRoute()
const tab = computed(() => (route.query.tab === 'invites' ? 'invites' : 'users'))

// 演示模式必须显式打开（?demo=1），不会在接口失败时悄悄顶替真实数据
const admin = route.query.demo === '1' ? createDemoAdmin() : createRealAdmin()
const notReady = ref('')

function onNotReady(message) {
  notReady.value = message
}
</script>

<style scoped>
.admin {
  min-height: 100vh;
}

.content {
  width: min(100%, 1180px);
  margin: 0 auto;
  padding: var(--sp-8) var(--sp-6) var(--sp-12);
}

.page-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--sp-4);
  margin-bottom: var(--sp-6);
}

.head-note {
  font-size: 14px;
  margin-top: var(--sp-1);
}

.tabs {
  display: inline-flex;
  padding: 3px;
  border: 1px solid var(--c-border);
  border-radius: var(--r-pill);
  background: var(--c-card);
}

.tab {
  padding: 6px 16px;
  border-radius: var(--r-pill);
  font-size: 14px;
  color: var(--c-text-2);
  text-decoration: none;
  transition: background-color var(--dur-fast) ease, color var(--dur-fast) ease;
}

.tab.active {
  background: var(--c-primary);
  color: #fff;
}

.notice {
  margin-bottom: var(--sp-6);
  padding: 10px 16px;
  border: 1px solid #ead7b5;
  border-radius: var(--r-ctl);
  background: #fff4dc;
  font-size: 13px;
  color: var(--c-warn);
}

@media (max-width: 639px) {
  .content {
    padding: var(--sp-6) var(--sp-4);
  }
}
</style>
