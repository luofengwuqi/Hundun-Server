import { request } from './http'

export function getHostMonitor({ signal } = {}) {
  const combined = signal ? AbortSignal.any([signal, AbortSignal.timeout(15000)]) : undefined
  return request('/admin/host-monitor', { signal: combined })
}
