import { request } from './http'

/**
 * F06 内容接口（docs/IMPLEMENTATION.md §4，D022）。
 * 三类共用一张 posts 表，前台读只返回 published。
 */
export const POST_TYPE = {
  ANNOUNCEMENT: 'ANNOUNCEMENT',
  THOUGHT: 'THOUGHT',
  LOG: 'LOG',
}

export const POST_TYPE_LABEL = {
  ANNOUNCEMENT: '公告',
  THOUGHT: '碎碎念',
  LOG: '日志',
}

const POST_MAX_BYTES = 65535
const textEncoder = new TextEncoder()

export function checkPostText(content, allowEmpty = false) {
  const text = content.trim()
  if (!text && !allowEmpty) return '请填写正文。'
  if (textEncoder.encode(text).length > POST_MAX_BYTES) return '正文太长，请缩短后再提交（最多 65,535 字节）。'
  return ''
}

/** 前台读：`/api/posts?type&limit`，按 pinned desc, published_at desc 返回数组。 */
export async function listPosts(type, limit = 20) {
  const data = await request('/posts', { query: { type, limit } })
  // 契约：带 type 时返回数组；不带 type 时返回三类对象。这里两者都兼容。
  if (Array.isArray(data)) return data
  return data?.[type] || []
}

export function getPost(id) {
  return request(`/posts/${encodeURIComponent(id)}`)
}

/** 管理端列表：包含草稿。 */
export function listAdminPosts({ type, status, page = 1, size = 50 } = {}) {
  return request('/admin/posts', { query: { type, status, page, size } })
}

export function createPost(payload) {
  return request('/admin/posts', { method: 'POST', body: payload })
}

export function publishThought(body) {
  return request('/write/posts', { method: 'POST', body })
}

export function updatePost(id, payload) {
  return request(`/admin/posts/${encodeURIComponent(id)}`, { method: 'PATCH', body: payload })
}

export function deletePost(id) {
  return request(`/admin/posts/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
