import { request } from './http'

export function register(payload) {
  return request('/auth/register', { method: 'POST', body: payload })
}

export function getMe() {
  return request('/me')
}

export function logout() {
  return request('/auth/logout', { method: 'POST' })
}

export function loginWithUsername(payload) {
  return request('/auth/login/username', { method: 'POST', body: payload })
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
