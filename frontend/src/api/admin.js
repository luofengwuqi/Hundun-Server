import { request } from './http'
import { timeoutSignal } from '@/utils/abort'
export { uploadImage } from './uploads'

/** 管理端接口（IMPLEMENTATION §4）。全部要求 ADMIN，403 表示没权限。 */

export function listUsers(params) {
  return request('/admin/users', { query: params })
}

export function getUser(id) {
  return request(`/admin/users/${id}`)
}

export function updateUserProfile(id, body) {
  return request(`/admin/users/${id}/profile`, { method: 'PATCH', body })
}

export function setUserStatus(id, enabled) {
  return request(`/admin/users/${id}/status`, { method: 'PATCH', body: { enabled } })
}

export function deleteUser(id) {
  return request(`/admin/users/${id}`, { method: 'DELETE' })
}

export function setIdentities(id, identities) {
  return request(`/admin/users/${id}/identities`, { method: 'PATCH', body: { identities } })
}

export function setServiceGrant(id, serviceId, allow) {
  return request(`/admin/users/${id}/services`, {
    method: 'PATCH',
    body: { serviceId, allow },
  })
}

export function clearServiceGrant(id, serviceId) {
  return request(`/admin/users/${id}/services/${serviceId}`, { method: 'DELETE' })
}
export function listServices() {
  return request('/admin/services')
}

export function createService(body) {
  return request('/admin/services', { method: 'POST', body })
}

export function updateService(id, body) {
  return request(`/admin/services/${id}`, { method: 'PATCH', body })
}

export function listServiceHelpSettings() {
  return request('/admin/service-help')
}

export function saveServiceHelpSettings(serviceId, enabled, file) {
  const body = new FormData()
  body.append('enabled', String(enabled))
  if (file) body.append('file', file)
  return request(`/admin/service-help/${serviceId}`, { method: 'PUT', body, signal: timeoutSignal(30000) })
}

export function listInviteCodes(params) {
  return request('/admin/invite-codes', { query: params })
}

export function createInviteCode(body) {
  return request('/admin/invite-codes', { method: 'POST', body })
}

export function deleteInviteCode(id) {
  return request(`/admin/invite-codes/${id}`, { method: 'DELETE' })
}

export function listSoftwareActivationCodes(params) {
  return request('/admin/software-activation-codes', { query: params })
}

export function createSoftwareActivationCode() {
  return request('/admin/software-activation-codes', { method: 'POST', signal: timeoutSignal(15000) })
}

export function setSoftwareActivationCodeStatus(id, enabled) {
  return request(`/admin/software-activation-codes/${id}/status`, {
    method: 'PATCH',
    body: { enabled },
    signal: timeoutSignal(15000),
  })
}

export function listPosts(params) {
  return request('/admin/posts', { query: params })
}

export function createPost(body) {
  return request('/admin/posts', { method: 'POST', body })
}

export function updatePost(id, body) {
  return request(`/admin/posts/${id}`, { method: 'PATCH', body })
}

export function deletePost(id) {
  return request(`/admin/posts/${id}`, { method: 'DELETE' })
}

export function listLogs(params) {
  return request('/admin/logs', { query: params })
}

/**
 * 用当前 Bearer 会话换取管理应用子路径 Cookie。
 * 仅服务端确认当前账号为 ADMIN 后才会下发 HttpOnly/Secure/SameSite=Lax Cookie。
 */
export function createAdminAppSession() {
  return request('/admin/apps/session', {
    method: 'POST',
    signal: timeoutSignal(10000),
  })
}
