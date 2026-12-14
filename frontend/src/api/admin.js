import { apiBase } from '@/config'
import { getToken } from './session'
import { request } from './http'

/** 管理端接口（IMPLEMENTATION §4）。全部要求 ADMIN，403 表示没权限。 */

export function listUsers(params) {
  return request('/admin/users', { query: params })
}

export function getUser(id) {
  return request(`/admin/users/${id}`)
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

export function listServices() {
  return request('/admin/services')
}

export function createService(body) {
  return request('/admin/services', { method: 'POST', body })
}

export function updateService(id, body) {
  return request(`/admin/services/${id}`, { method: 'PATCH', body })
}

export function listInviteCodes(params) {
  return request('/admin/invite-codes', { query: params })
}

export function createInviteCode(body) {
  return request('/admin/invite-codes', { method: 'POST', body })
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

/** 关于页三类内容：一套接口，kind 只能是 honors / works / socials。 */
export function listAbout(kind) {
  return request(`/admin/about/${kind}`)
}

export function createAbout(kind, body) {
  return request(`/admin/about/${kind}`, { method: 'POST', body })
}

export function updateAbout(kind, id, body) {
  return request(`/admin/about/${kind}/${id}`, { method: 'PUT', body })
}

export function patchAbout(kind, id, body) {
  return request(`/admin/about/${kind}/${id}`, { method: 'PATCH', body })
}

export function deleteAbout(kind, id) {
  return request(`/admin/about/${kind}/${id}`, { method: 'DELETE' })
}

/** 上传走 multipart，request() 只发 JSON，这里单独写。 */
export async function uploadImage(file) {
  const form = new FormData()
  form.append('file', file)
  const response = await fetch(`${apiBase}/admin/uploads`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${getToken()}` },
    body: form,
  })
  const payload = await response.json().catch(() => null)
  if (!response.ok) {
    throw new Error(payload?.message || '上传失败')
  }
  return payload?.data?.url || ''
}
