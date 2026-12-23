import { request } from './http'
import { combineSignals, timeoutSignal } from '@/utils/abort'

export function getHostMonitor({ signal } = {}) {
  const combined = signal ? combineSignals(signal, timeoutSignal(15000)) : undefined
  return request('/admin/host-monitor', { signal: combined })
}
