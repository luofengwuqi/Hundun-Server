import { apiBase } from '@/config'
import { timeoutSignal } from '@/utils/abort'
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
  413: '文件太大了，压缩一下再传。',
  415: '文件格式不支持，请使用 jpg、png 或 webp。',
  429: '尝试太频繁，歇一会儿再试。',
  503: '这项服务暂未开启。',
}

/**
 * 统一响应：{ code: 0, message: 'ok', data: ... }
 * 错误走标准 HTTP 状态码，不读业务码（docs/IMPLEMENTATION.md §4）。
 */
export async function request(path, { method = 'GET', body, query, signal } = {}) {
  const headers = { Accept: 'application/json' }
  const isForm = body instanceof FormData
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json'

  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`

  const url = new URL(`${apiBase}${path}`, window.location.origin)
  if (query) {
    Object.entries(query).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, value)
    })
  }

  let response
  let payload = null
  try {
    response = await fetch(url, {
      method,
      headers,
      body: isForm ? body : JSON.stringify(body),
      signal: signal ?? (method === 'GET' ? timeoutSignal(15000) : undefined),
    })
    if (response.headers.get('content-type')?.includes('application/json')) {
      payload = await response.json().catch((error) => {
        if (error.name !== 'SyntaxError') throw error
        return null
      })
    }
  } catch (error) {
    if (error?.name === 'AbortError') throw error
    if (error?.name === 'TimeoutError') throw new ApiError('请求超时，请重试。', { network: true })
    throw new ApiError('连不上服务器，请稍后再试。', { network: true })
  }

  if (!response.ok) {
    // 5xx 且没有统一响应体，通常是网关后面没有服务在听
    if (response.status >= 500 && !payload) {
      throw new ApiError('连不上服务器，请稍后再试。', { status: response.status, network: true })
    }
    // 带着会话却被拒 → 会话已被吊销或过期（D006），交给全局处理
    if (response.status === 401 && token && getToken() === token) {
      window.dispatchEvent(new CustomEvent(SESSION_EXPIRED_EVENT))
    }
    throw new ApiError(payload?.message || STATUS_TEXT[response.status] || '请求失败，请稍后再试。', {
      status: response.status,
      payload,
    })
  }

  return payload?.data ?? null
}
