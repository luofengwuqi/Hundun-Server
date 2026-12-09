/** 身份与分类的中文说法、颜色映射。身份是唯一授权维度（PROJECT_PLAN §3），这里只做展示映射。 */

export const IDENTITY_LABELS = {
  ADMIN: '管理员',
  FRIEND: '朋友',
  ENGINEER: '工程师',
  GUEST: '游客',
}

export const IDENTITY_ORDER = ['ADMIN', 'ENGINEER', 'FRIEND', 'GUEST']

export function identityLabel(type) {
  return IDENTITY_LABELS[type] || type
}

/**
 * 服务分类 = "房间"。首页按 O → S → F → A 排列（DESIGN.md §6.2）。
 */
export const CATEGORY_ORDER = ['O', 'S', 'F', 'A']

export const CATEGORY_META = {
  O: { label: '开放区', letter: 'O', note: '不用钥匙，登录就能进' },
  S: { label: '机房', letter: 'S', note: '服务器的状态与性能' },
  F: { label: '朋友间', letter: 'F', note: '只给熟人开的项目' },
  A: { label: '管理处', letter: 'A', note: '只有管理员能进' },
}

export const STATUS_META = {
  online: { label: '在线', tone: 'ok' },
  offline: { label: '离线', tone: 'off' },
  preparing: { label: '筹备中', tone: 'warn' },
}

/** 把服务列表按分类分桶，并保持后端给的 sort_order 顺序。 */
export function groupByCategory(services) {
  const buckets = { O: [], S: [], F: [], A: [] }
  services.forEach((service) => {
    if (buckets[service.category]) buckets[service.category].push(service)
  })
  return CATEGORY_ORDER.filter((key) => buckets[key].length > 0).map((key) => ({
    key,
    meta: CATEGORY_META[key],
    services: buckets[key],
  }))
}

export function greeting(date = new Date()) {
  const hour = date.getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 18) return '下午好'
  return '晚上好'
}

export function formatDateTime(value) {
  if (!value) return '长期有效'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(
    date.getDate(),
  ).padStart(2, '0')}`
}
