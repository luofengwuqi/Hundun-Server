import { request } from './http'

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
