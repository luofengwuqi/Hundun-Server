import { apiBase } from '@/config'
import { getToken } from './session'

/** 会话失效事件：带 token 的请求被后端拒绝（401）时发出，由 auth store 统一处理。 */
export const SESSION_EXPIRED_EVENT = 'hundun:session-expired'

export class ApiError extends Error {
  constructor(message, { status = 0, payload = null, network = false } = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.payload = payload
    this.network = network
  }
}

const STATUS_TEXT = {
  400: '填写的内容有点问题，检查一下再试。',
  401: '账号或密码不对，再试一次。',
  403: '这个账号暂时没有访问权限。',
  404: '没有找到对应的内容。',
  409: '操作和当前状态冲突，请刷新后再试。',
  429: '尝试太频繁，歇一会儿再试。',
  503: '这项服务暂未开启。',
}

/**
 * 统一响应：{ code: 0, message: 'ok', data: ... }
 * 错误走标准 HTTP 状态码，不读业务码（docs/IMPLEMENTATION.md §4）。
 */
export async function request(path, { method = 'GET', body, query, signal } = {}) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const token = getToken()
  const hadToken = Boolean(token)
  if (token) headers.Authorization = `Bearer ${token}`

  const url = new URL(`${apiBase}${path}`, window.location.origin)
  if (query) {
    Object.entries(query).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, value)
    })
  }

  let response
  try {
    response = await fetch(url, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    })
  } catch (error) {
    if (error?.name === 'AbortError') throw error
    throw new ApiError('连不上服务器，请稍后再试。', { network: true })
  }

  let payload = null
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    payload = await response.json().catch(() => null)
  }

  if (!response.ok) {
    // 5xx 且没有统一响应体，通常是网关后面没有服务在听
    if (response.status >= 500 && !payload) {
      throw new ApiError('连不上服务器，请稍后再试。', { status: response.status, network: true })
    }
    // 带着会话却被拒 → 会话已被吊销或过期（D006），交给全局处理
    if (response.status === 401 && hadToken) {
      window.dispatchEvent(new CustomEvent(SESSION_EXPIRED_EVENT))
    }
    throw new ApiError(payload?.message || STATUS_TEXT[response.status] || '请求失败，请稍后再试。', {
      status: response.status,
      payload,
    })
  }

  return payload?.data ?? null
}
