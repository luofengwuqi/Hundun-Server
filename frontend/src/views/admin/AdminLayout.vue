<script setup>
import { computed, defineAsyncComponent, h, ref } from 'vue'
import Aside from '@/views/admin/Aside.vue'
import User from '@/views/admin/component/User.vue'
import AdminLoadError from '@/views/admin/component/AdminLoadError.vue'

const menu = ref(0)
const panels = [
  { label: '用户管理', component: User },
  { label: '服务管理', component: lazyPanel(() => import('./component/ServicePanel.vue')) },
  { label: '服务帮助', component: lazyPanel(() => import('./component/ServiceHelpPanel.vue')) },
  { label: '邀请用户', component: lazyPanel(() => import('./component/InviteAdmin.vue')) },
  { label: '软件激活码', component: lazyPanel(() => import('./component/SoftwareActivationAdmin.vue')) },
  { label: '文章管理', component: lazyPanel(() => import('./component/ContentPanel.vue')) },
  { label: '操作记录', component: lazyPanel(() => import('./component/OperationPanel.vue')) },
  { label: '关于页', component: lazyPanel(() => import('./component/AboutPanel.vue')) },
]
const menuItems = panels.map((item) => item.label)
const header = computed(() => menuItems[menu.value])

function lazyPanel(loader) {
  return defineAsyncComponent({
    loader,
    loadingComponent: () => h('p', { class: 'admin-surface', role: 'status' }, '正在加载面板……'),
    errorComponent: () => h(AdminLoadError, {
      message: '面板加载失败，请刷新管理页后重新打开。',
      onRetry: () => window.location.reload(),
    }),
  })
}
</script>

<template>
  <div class="admin">
    <el-container class="admin-layout">
      <el-aside>
        <Aside v-model="menu" :items="menuItems" />
      </el-aside>
      <el-container direction="vertical" class="admin-workspace">
        <el-header><h1>{{ header }}</h1></el-header>
        <el-main>
          <transition name="slide-fade" mode="out-in">
            <div :key="menu"><component :is="panels[menu].component" /></div>
          </transition>
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<style scoped>
.admin-layout {
  --layout-gap: var(--sp-4);
  display: grid;
  grid-template-columns: clamp(234px, 23vw, 300px) minmax(0, 1fr);
  gap: var(--layout-gap);
  min-height: 100vh;
  min-height: 100svh;
  padding: max(var(--layout-gap), var(--safe-top)) max(var(--layout-gap), var(--safe-right))
    max(var(--layout-gap), var(--safe-bottom)) max(var(--layout-gap), var(--safe-left));
}

.el-aside,
.el-header {
  background-color: var(--c-bg);
  border-radius: var(--r-card);
  box-shadow: var(--shadow-card);
}

.el-aside {
  width: 100%;
  height: calc(100vh - 2 * var(--layout-gap));
  height: calc(100svh - 2 * var(--layout-gap));
  position: sticky;
  top: var(--layout-gap);
  overflow-y: auto;
}

.admin-workspace {
  min-width: 0;
  gap: var(--layout-gap);
}

.el-header {
  display: flex;
  align-items: center;
}

.el-header h1 {
  font-size: 20px;
  font-weight: 700;
}

.el-main {
  padding: 0;
  min-width: 0;
}

@media (max-width: 899px) {
  .admin-layout {
    --layout-gap: var(--sp-3);
    grid-template-columns: minmax(0, 1fr);
  }

  .el-aside {
    position: static;
    height: auto;
    overflow: visible;
  }

  .el-header {
    --el-header-height: 44px;
    min-height: 44px;
    padding-inline: var(--sp-4);
  }

  .el-header h1 {
    font-size: 18px;
  }

  .el-main {
    padding-bottom: max(var(--sp-6), calc(var(--safe-bottom) + var(--sp-3)));
  }
}

.slide-fade-enter-active,
.slide-fade-leave-active {
  transition: opacity var(--dur-fast) ease, transform var(--dur-fast) var(--ease-out);
}

.slide-fade-enter-from {
  transform: translateX(20px);
  opacity: 0;
}

.slide-fade-leave-to {
  transform: translateX(-20px);
  opacity: 0;
}
</style>
