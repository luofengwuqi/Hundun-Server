import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/api/session'
import LoginView from '@/views/LoginView.vue'

const landing = () => (getToken() ? { name: 'home' } : { name: 'login' })

const routes = [
  { path: '/', redirect: landing },
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { title: '登录', guestOnly: true },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册', guestOnly: true },
  },
  {
    path: '/home',
    name: 'home',
    component: () => import('@/views/HomeView.vue'),
    meta: { title: '首页', requiresAuth: true },
  },
  { path: '/:pathMatch(.*)*', redirect: landing },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const authed = Boolean(getToken())

  if (to.meta.requiresAuth && !authed) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (authed && to.meta.guestOnly) {
    return { name: 'home' }
  }

  return true
})

router.afterEach((to) => {
  const title = to.meta?.title
  document.title = title ? `${title} · Hundun Server` : 'Hundun Server'
})

export default router
