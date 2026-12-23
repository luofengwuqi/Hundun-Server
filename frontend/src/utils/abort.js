/**
 * 旧版 Android WebView 兼容：
 * AbortSignal.timeout（Chrome 103+）与 AbortSignal.any（Chrome 116+）并非所有目标设备都提供。
 */
export function timeoutSignal(milliseconds) {
  if (typeof AbortSignal !== 'undefined' && typeof AbortSignal.timeout === 'function') {
    return AbortSignal.timeout(milliseconds)
  }
  const controller = new AbortController()
  const timer = window.setTimeout(() => {
    controller.abort(new DOMException('请求超时', 'TimeoutError'))
  }, milliseconds)
  controller.signal.addEventListener('abort', () => window.clearTimeout(timer), { once: true })
  return controller.signal
}

export function combineSignals(...signals) {
  const active = signals.filter(Boolean)
  if (!active.length) return undefined
  if (typeof AbortSignal !== 'undefined' && typeof AbortSignal.any === 'function') {
    return AbortSignal.any(active)
  }
  const controller = new AbortController()
  const abortFrom = (source) => {
    cleanup()
    controller.abort(source?.reason)
  }
  const cleanup = () => {
    active.forEach((signal) => signal.removeEventListener('abort', onAbort))
  }
  const onAbort = (event) => abortFrom(event.target)
  const alreadyAborted = active.find((signal) => signal.aborted)
  if (alreadyAborted) {
    controller.abort(alreadyAborted.reason)
    return controller.signal
  }
  active.forEach((signal) => signal.addEventListener('abort', onAbort, { once: true }))
  controller.signal.addEventListener('abort', cleanup, { once: true })
  return controller.signal
}
