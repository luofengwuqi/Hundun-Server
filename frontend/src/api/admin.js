import { request } from './http'

/*
 * 管理接口契约见 docs/IMPLEMENTATION.md §4。
 * 后端 M7 尚未实现这些接口；页面在接口缺失时会明确提示，并提供显式的演示模式（?demo=1）。
 */

export function adminListUsers({ page = 1, size = 20, keyword = '' } = {}) {
  return request('/admin/users', { query: { page, size, keyword } })
}

/** 覆盖式设置身份：{ identities: ['FRIEND', 'ENGINEER'] } */
export function adminSetIdentities(userId, identities) {
  return request(`/admin/users/${userId}/identities`, { method: 'PATCH', body: { identities } })
}

/** 个人服务覆盖：{ serviceId, allow: true|false }（第二层授权，D009） */
export function adminSetServiceGrant(userId, serviceId, allow) {
  return request(`/admin/users/${userId}/services`, {
    method: 'PATCH',
    body: { serviceId, allow },
  })
}

/** 签发邀请码：{ presetIdentities: ['FRIEND'], maxUses, expiresAt } */
export function adminCreateInviteCode(payload) {
  return request('/admin/invite-codes', { method: 'POST', body: payload })
}

export function adminListInviteCodes() {
  return request('/admin/invite-codes')
}
