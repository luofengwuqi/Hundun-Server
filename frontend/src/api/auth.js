import { request } from './http'
import { timeoutSignal } from '@/utils/abort'

export function register(payload) {
  return request('/auth/register', { method: 'POST', body: payload })
}

export function getMe() {
  return request('/me')
}

/** 登出：尽力通知后端删除 Redis 会话；即使失败，本地也要清掉 token。 */
export function logout() {
  return request('/auth/logout', { method: 'POST', signal: timeoutSignal(8000) })
}

export function loginWithUsername(payload) {
  return request('/auth/login/username', { method: 'POST', body: payload })
}

export function loginWithPhone(payload) {
  return request('/auth/login/phone', { method: 'POST', body: payload })
}

export function loginWithEmail(payload) {
  return request('/auth/login/email', { method: 'POST', body: payload })
}

export function loginWithEmailCode(payload) {
  return request('/auth/login/email-code', { method: 'POST', body: payload })
}

export function sendEmailCode(payload) {
  return request('/auth/email-code/send', { method: 'POST', body: payload })
}
