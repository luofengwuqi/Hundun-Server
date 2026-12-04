import { apiBase } from '@/config'
import { getToken } from './session'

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
  401: '账号或密码不对，再试一次。',
  403: '这个账号暂时没有访问权限。',
  409: '操作和当前状态冲突，请刷新后再试。',
  429: '尝试太频繁，请稍后再试。',
  503: '服务暂未开启。',
}

/**
 * 统一响应：{ code: 0, message: 'ok', data: ... }
 * 错误走标准 HTTP 状态码，不读业务码（docs/IMPLEMENTATION.md 第 4 节）。
 */
export async function request(path, { method = 'GET', body, signal } = {}) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(`${apiBase}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    })
  } catch (error) {
    if (error?.name === 'AbortError') throw error
    throw new ApiError('连不上服务器，请确认后端已启动。', { network: true })
  }

  let payload = null
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    payload = await response.json().catch(() => null)
  }

  if (!response.ok) {
    // 5xx 且没有统一响应体，通常是网关/代理后面没有服务在听。
    if (response.status >= 500 && !payload) {
      throw new ApiError('连不上服务器，请确认后端已启动。', {
        status: response.status,
        network: true,
      })
    }
    throw new ApiError(payload?.message || STATUS_TEXT[response.status] || '请求失败，请稍后再试。', {
      status: response.status,
      payload,
    })
  }

  return payload?.data ?? null
}
