import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import {
  getMe,
  loginWithEmail,
  loginWithEmailCode,
  loginWithPhone,
  loginWithUsername,
  logout as logoutRequest,
  register as registerRequest,
} from '@/api/auth'
import { SESSION_EXPIRED_EVENT } from '@/api/http'
import { getToken, setToken } from '@/api/session'

const LOGIN_BY_MODE = {
  username: loginWithUsername,
  phone: loginWithPhone,
  email: loginWithEmail,
  code: loginWithEmailCode,
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(getToken())
  const user = ref(null)
  const pending = ref(false)
  const loggingOut = ref(false)
  let userRequest = null

  const isAuthenticated = computed(() => Boolean(token.value))
  const identities = computed(() => user.value?.identities || [])
  const isAdmin = computed(() => identities.value.includes('ADMIN'))

  function applySession(data) {
    token.value = data?.token || ''
    setToken(token.value)
    user.value = data?.user || null
    return user.value
  }

  function clearSession() {
    token.value = ''
    user.value = null
    setToken('')
  }

  async function login(mode, payload) {
    const action = LOGIN_BY_MODE[mode]
    if (!action) throw new Error(`未知的登录方式：${mode}`)
    pending.value = true
    try {
      return applySession(await action(payload))
    } finally {
      pending.value = false
    }
  }

  async function register(payload) {
    pending.value = true
    try {
      return applySession(await registerRequest(payload))
    } finally {
      pending.value = false
    }
  }

  function ensureUser() {
    if (!token.value || user.value) return user.value
    const expectedToken = token.value
    if (userRequest?.token === expectedToken) return userRequest.promise

    const promise = getMe()
      .then((profile) => {
        if (token.value === expectedToken) user.value = profile
        return user.value
      })
      .catch((error) => {
        if (token.value !== expectedToken || error.status === 401) return user.value
        throw error
      })
      .finally(() => {
        if (userRequest?.promise === promise) userRequest = null
      })
    userRequest = { token: expectedToken, promise }
    return promise
  }

  async function logout() {
    if (loggingOut.value) return
    loggingOut.value = true
    try {
      if (token.value) await logoutRequest()
    } catch {
      /* 后端不可达时也要在本地退出 */
    } finally {
      clearSession()
      loggingOut.value = false
    }
  }

  // 任何带会话的请求被 401 拒绝：立即清会话，页面随后由路由守卫送回登录页
  window.addEventListener(SESSION_EXPIRED_EVENT, clearSession)

  return {
    token,
    user,
    pending,
    loggingOut,
    isAuthenticated,
    identities,
    isAdmin,
    login,
    register,
    ensureUser,
    logout,
    clearSession,
  }
})
