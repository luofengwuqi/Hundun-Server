import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import {
  getMe,
  loginWithEmail,
  loginWithEmailCode,
  loginWithUsername,
  register as registerRequest,
} from '@/api/auth'
import { getToken, setToken } from '@/api/session'

const LOGIN_BY_MODE = {
  username: loginWithUsername,
  email: loginWithEmail,
  code: loginWithEmailCode,
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(getToken())
  const user = ref(null)
  const pending = ref(false)

  const isAuthenticated = computed(() => Boolean(token.value))

  async function login(mode, payload) {
    const action = LOGIN_BY_MODE[mode]
    if (!action) throw new Error(`未知的登录方式：${mode}`)

    pending.value = true
    try {
      const data = await action(payload)
      token.value = data?.token || ''
      setToken(token.value)
      user.value = data?.user || null
      return user.value
    } finally {
      pending.value = false
    }
  }

  async function register(payload) {
    pending.value = true
    try {
      const data = await registerRequest(payload)
      token.value = data?.token || ''
      setToken(token.value)
      user.value = data?.user || null
      return user.value
    } finally {
      pending.value = false
    }
  }

  async function fetchMe() {
    const me = await getMe()
    user.value = me
    return me
  }

  function logout() {
    token.value = ''
    user.value = null
    setToken('')
  }

  return { token, user, pending, isAuthenticated, login, register, fetchMe, logout }
})
