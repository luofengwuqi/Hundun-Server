import { ApiError, request } from './http'

/** 与后端约定的上传限制（D023）：超限/类型不符由后端判定，这里先拦一次给出可读提示。 */
export const UPLOAD_MAX_BYTES = 5 * 1024 * 1024
export const UPLOAD_ACCEPT = ['image/jpeg', 'image/png', 'image/webp']

export function checkImage(file) {
  if (!file) return '没有选到文件。'
  if (!UPLOAD_ACCEPT.includes(file.type)) return '只支持 jpg / png / webp。'
  if (file.size > UPLOAD_MAX_BYTES) return '图片不能超过 5MB。'
  return ''
}

export function uploadImage(file) {
  return sendImage('/admin/uploads', file)
}

export function uploadThoughtImage(file) {
  return sendImage('/write/uploads', file)
}

async function sendImage(path, file) {
  const invalid = checkImage(file)
  if (invalid) throw new ApiError(invalid, { status: 400 })

  const form = new FormData()
  form.append('file', file)
  const { url } = (await request(path, { method: 'POST', body: form })) || {}
  if (!url) throw new ApiError('上传成功但没拿到地址，请检查后端返回。', { status: 500 })
  return url
}
