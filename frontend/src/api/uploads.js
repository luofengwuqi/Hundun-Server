import { apiBase } from '@/config'
import { ApiError } from './http'
import { getToken } from './session'

/** 与后端约定的上传限制（D023）：超限/类型不符由后端判定，这里先拦一次给出可读提示。 */
export const UPLOAD_MAX_BYTES = 5 * 1024 * 1024
export const UPLOAD_ACCEPT = ['image/jpeg', 'image/png', 'image/webp']

export function checkImage(file) {
  if (!file) return '没有选到文件。'
  if (!UPLOAD_ACCEPT.includes(file.type)) return '只支持 jpg / png / webp。'
  if (file.size > UPLOAD_MAX_BYTES) return '图片不能超过 5MB。'
  return ''
}

/**
 * POST /api/admin/uploads（multipart，字段名 file）→ { url }
 * 与 http.js 分开写：FormData 不能让浏览器自己带 Content-Type 边界以外的头。
 */
export async function uploadImage(file) {
  const invalid = checkImage(file)
  if (invalid) throw new ApiError(invalid, { status: 400 })

  const form = new FormData()
  form.append('file', file)

  const headers = { Accept: 'application/json' }
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(new URL(`${apiBase}/admin/uploads`, window.location.origin), {
      method: 'POST',
      headers,
      body: form,
    })
  } catch {
    throw new ApiError('连不上服务器，请稍后再试。', { network: true })
  }

  const payload = (response.headers.get('content-type') || '').includes('application/json')
    ? await response.json().catch(() => null)
    : null

  if (!response.ok) {
    const fallback =
      response.status === 413
        ? '图片太大了，压缩一下再传。'
        : response.status === 415
          ? '只支持 jpg / png / webp。'
          : '上传失败，请稍后再试。'
    throw new ApiError(payload?.message || fallback, { status: response.status, payload })
  }

  const url = payload?.data?.url
  if (!url) throw new ApiError('上传成功但没拿到地址，请检查后端返回。', { status: 500 })
  return url
}
