import { request } from './http'

/** 当前身份可见的服务列表（GET /api/services，按 sort_order 升序）。 */
export function getServices({ signal } = {}) {
  return request('/services', { signal })
}

/**
 * 按服务取入口（GET /api/services/{code}/entry，D018）。
 * 可用 → { code, url, entryType }；存在但不可见 → 403；不存在或已下线 → 404。
 */
export function getServiceEntry(code, { signal } = {}) {
  return request(`/services/${encodeURIComponent(code)}/entry`, { signal })
}

export function getServiceHelp(code, { signal } = {}) {
  return request(`/services/${encodeURIComponent(code)}/help`, { signal })
}

export function getFileBrowserLaunch({ signal } = {}) {
  return request('/services/F2/launch', { method: 'POST', signal })
}

export function getMagpieLaunch({ signal } = {}) {
  return request('/services/A7/magpie-launch', { method: 'POST', signal })
}
