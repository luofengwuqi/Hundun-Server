import { request } from './http'

/** 当前身份可见的服务列表（GET /api/services，按 sort_order 升序）。 */
export function getServices() {
  return request('/services')
}

/**
 * 按服务取入口（GET /api/services/{code}/entry，D018）。
 * 可见 → { code, url }；存在但不可见 → 403；不存在 → 404。
 */
export function getServiceEntry(code) {
  return request(`/services/${encodeURIComponent(code)}/entry`)
}
