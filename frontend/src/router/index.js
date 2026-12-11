import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getToken } from '@/api/session'
import LoginView from '@/views/LoginView.vue'
import HomeView from '@/views/HomeView.vue'

/**
 * 两条路由：/login 独立，其余所有页面都长在 / 上（2026-12-09 新要求）。
 * 后续新增内容一律做 HomeView 里的分区，不再开新路由。
 * 例外：/admin 是 A2 服务的站内落点（D014、D022），ADMIN 专属。
 */
const routes = [
  {
    path: '/',
    name: 'home',
    component: HomeView,
    meta: { title: '门厅', requiresAuth: true, page: 'home' },
  },
  {
    path: '/admin',
    name: 'admin',
    component: () => import('@/views/AdminView.vue'),
    meta: { title: '管理', requiresAuth: true, adminOnly: true, page: 'admin' },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册', guestOnly: true, page: 'login' },
  },
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { title: '登录', guestOnly: true, page: 'login' },
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: { name: 'home' },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  // 刚刷新页面：先确认 token 还有效、拿到身份，再决定放不放行
  if (getToken() && !auth.user) await auth.ensureUser()

  // 需要登录的页面：未登录送回登录页，并记住原地址
  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  // 已登录还去登录页：直接回门厅
  if (to.meta.guestOnly && auth.isAuthenticated) {
    return { name: 'home' }
  }

  // 管理页只给 ADMIN；这里只是体验层的门，真正的 403 由接口给
  if (to.meta.adminOnly && !auth.isAdmin) {
    return { name: 'home' }
  }

  return true
})

router.afterEach((to) => {
  const title = to.meta?.title
  document.title = title ? `${title} · Hundun Server` : 'Hundun Server'
})

export default router
