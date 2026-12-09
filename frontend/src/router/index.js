import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getToken } from '@/api/session'
import LoginView from '@/views/LoginView.vue'

/**
 * 当前只有登录页（2026-12-09 前端重构，D019）。
 * 首页与其余页面尚未重建：任何未知路径一律回登录页，不做 404 页。
 * 新页面写好后再往 routes 里加，meta.requiresAuth / guestOnly 的约定沿用即可。
 */
const routes = [
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { title: '登录' },
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: { name: 'login' },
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

  // 需要登录的页面：未登录送回登录页，并记住原地址（等页面重建后会用到）
  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  return true
})

router.afterEach((to) => {
  const title = to.meta?.title
  document.title = title ? `${title} · Hundun Server` : 'Hundun Server'
})

export default router
