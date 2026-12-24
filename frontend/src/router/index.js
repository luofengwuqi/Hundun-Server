import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useNavigationStore } from '@/stores/navigation'
import { useToastStore } from '@/stores/toast'
import { getToken } from '@/api/session'
import { getServiceEntry } from '@/api/services'
import { isAdminAppPath } from '@/utils/adminApps'
import HomeView from '@/views/HomeView.vue'

const routes = [
  {
    path: '/',
    name: 'home',
    component: HomeView,
    meta: { title: '门厅', page: 'home', serviceEntry: true },
  },
  {
    path: '/admin',
    name: 'admin',
    component: () => import('@/views/AdminView.vue'),
    meta: { title: '管理', requiresAuth: true, adminOnly: true, page: 'admin', serviceEntry: true },
  },
  {
    path: '/write',
    name: 'write',
    component: () => import('@/views/WriteView.vue'),
    meta: { title: '写点什么', requiresAuth: true, permissionService: 'A3', page: 'write', serviceEntry: true },
  },
  {
    path: '/admin/host-monitor',
    name: 'host-monitor',
    component: () => import('@/views/HostMonitorView.vue'),
    meta: { title: '主机监控', requiresAuth: true, permissionService: 'A6', page: 'admin', serviceEntry: true },
  },
  {
    path: '/services/:code/help',
    name: 'service-help',
    component: () => import('@/views/ServiceHelpView.vue'),
    meta: { title: '服务帮助', requiresAuth: true },
  },
  {
    path: '/admin/gateway',
    name: 'admin-gateway',
    component: () => import('@/views/AdminAppEntryView.vue'),
    meta: { title: '管理入口', requiresAuth: true, adminOnly: true, page: 'admin' },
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
    component: () => import('@/views/LoginView.vue'),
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
const attempts = new WeakMap()

router.beforeEach(async (to) => {
  const nav = useNavigationStore()
  const attempt = nav.start()
  attempts.set(to, attempt)

  try {
    const auth = useAuthStore()

    if (to.name !== 'home' && getToken() && !auth.user) await auth.ensureUser()

    // 需要登录的页面：未登录送回登录页，并记住原地址
    if (to.meta.requiresAuth && !auth.isAuthenticated) {
      return { name: 'login', query: { redirect: to.fullPath } }
    }

    // 已登录还去登录页：直接回门厅
    if (to.meta.guestOnly && auth.isAuthenticated) {
      const redirect = to.query.redirect
      if (typeof redirect === 'string' && isAdminAppPath(redirect)) {
        return { name: 'admin-gateway', query: { to: redirect } }
      }
      return { name: 'home' }
    }

    // 管理页只给 ADMIN；这里只是体验层的门，真正的 403 由接口给
    if (to.meta.adminOnly && !auth.isAdmin) {
      useToastStore().push('当前账号没有访问权限，请使用管理员账号。', 'error')
      return { name: 'home' }
    }

    if (to.meta.permissionService) {
      try {
        const entry = await getServiceEntry(to.meta.permissionService)
        if (entry.entryType !== 'INTERNAL' || entry.url !== to.path) {
          useToastStore().push('该服务入口当前不可用。', 'error')
          return { name: 'home' }
        }
      } catch (error) {
        if (![401, 403, 404, 409].includes(error.status)) throw error
        useToastStore().push(error.message, 'error')
        return { name: 'home' }
      }
    }

    return true
  } catch (error) {
    // 守卫自身出错（例如 /api/me 抛出未捕获异常）：停在失败态，不无限转
    nav.fail('服务台没能接上，请重试。', to.fullPath, attempt)
    return false
  }
})

router.afterEach((to, _from, failure) => {
  const nav = useNavigationStore()
  if (!nav.isCurrent(attempts.get(to)) || (failure && nav.error)) return
  const title = to.meta?.title
  if (!failure) document.title = title ? `${title} · Hundun Server` : 'Hundun Server'
  nav.finish()
})

router.onError((error, to) => {
  // 动态 import 或守卫解析失败都走这里；失败态保留目标，供重试按钮使用
  useNavigationStore().fail('这一段路暂时没铺好，请重试。', to.fullPath, attempts.get(to))
})

export default router
