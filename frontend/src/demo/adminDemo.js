/*
 * 管理页演示数据 —— 仅在 ?demo=1 时使用，页面上会明确标注「演示数据」。
 * 后端 M7（管理接口）尚未实现，这些数据只是为了让布局与交互可以先审阅，
 * 不代表任何真实用户，也不得当作验收依据。
 */

const DAY = 24 * 60 * 60 * 1000

/** 服务种子清单（IMPLEMENTATION §3.5），仅在拿不到 /api/services 时给演示模式兜底。 */
export const SEED_SERVICES = [
  { code: 'A1', category: 'A', name: 'Hermes', description: '服务器管理入口', status: 'online' },
  { code: 'A2', category: 'A', name: '用户管理', description: '管理本站用户、身份与服务授权', status: 'online' },
  { code: 'S1', category: 'S', name: 'Uptime Kuma', description: '服务器性能检测', status: 'online' },
  { code: 'O1', category: 'O', name: 'HundunLab', description: '馄饨系列软件官网', status: 'preparing' },
  { code: 'O2', category: 'O', name: '博客', description: '个人博客', status: 'preparing' },
  { code: 'F1', category: 'F', name: '大肥鱼', description: '拉进 QQ 群 / 私聊、能记住很多人的 agent', status: 'preparing' },
  { code: 'F2', category: 'F', name: '文件存档', description: '一人一个独立文件夹', status: 'preparing' },
].map((service, index) => ({ id: index + 1, ...service }))

export function createDemoAdmin() {
  const users = [
    { id: 1, username: 'wuqi', email: 'wuqi@example.invalid', identities: ['ADMIN'], status: 1, grants: [] },
    { id: 2, username: 'adu', email: 'adu@example.invalid', identities: ['ADMIN', 'ENGINEER'], status: 1, grants: [] },
    {
      id: 3,
      username: 'xiaoyu',
      email: 'xiaoyu@example.invalid',
      identities: ['FRIEND'],
      status: 1,
      grants: [{ serviceId: 1, allow: false, serviceCode: 'A1' }],
    },
    { id: 4, username: 'visitor', email: 'visitor@example.invalid', identities: ['GUEST'], status: 0, grants: [{ serviceId: 6, allow: true, serviceCode: 'F1' }] },
    { id: 5, username: 'lin', email: 'lin@example.invalid', identities: ['ENGINEER', 'FRIEND'], status: 1, grants: [] },
  ]

  const codes = [
    {
      id: 1,
      code: 'HUNDUN-FRIEND-2026',
      presetIdentities: ['FRIEND'],
      maxUses: 5,
      usedCount: 3,
      expiresAt: new Date(Date.now() + 20 * DAY).toISOString(),
      createdAt: new Date(Date.now() - 6 * DAY).toISOString(),
    },
    {
      id: 2,
      code: 'HUNDUN-ENG-ONCE',
      presetIdentities: ['ENGINEER'],
      maxUses: 1,
      usedCount: 1,
      expiresAt: null,
      createdAt: new Date(Date.now() - 12 * DAY).toISOString(),
    },
    {
      id: 3,
      code: 'HUNDUN-OLD',
      presetIdentities: ['FRIEND'],
      maxUses: 3,
      usedCount: 1,
      expiresAt: new Date(Date.now() - 2 * DAY).toISOString(),
      createdAt: new Date(Date.now() - 40 * DAY).toISOString(),
    },
  ]

  const wait = () => new Promise((resolve) => setTimeout(resolve, 220))
  const normalize = (value) => String(value || '').trim().toLowerCase()

  return {
    isDemo: true,

    async listUsers({ page = 1, size = 20, keyword = '' } = {}) {
      await wait()
      const key = normalize(keyword)
      const hit = users.filter((user) => !key || normalize(user.username).includes(key) || normalize(user.email).includes(key))
      const start = (page - 1) * size
      return { items: hit.slice(start, start + size).map((user) => ({ ...user })), page, size, total: hit.length }
    },

    async setIdentities(userId, identities) {
      await wait()
      const user = users.find((item) => item.id === userId)
      if (user) user.identities = [...identities]
      return { ...user }
    },

    async setServiceGrant(userId, serviceId, allow) {
      await wait()
      const user = users.find((item) => item.id === userId)
      if (!user) return null
      const grant = user.grants.find((item) => item.serviceId === serviceId)
      if (grant) grant.allow = allow
      else user.grants.push({ serviceId, allow, serviceCode: '' })
      return { ...user }
    },

    async listInviteCodes() {
      await wait()
      return codes.map((code) => ({ ...code }))
    },

    async createInviteCode({ presetIdentities, maxUses, expiresAt }) {
      await wait()
      const code = {
        id: codes.length + 1,
        code: `HUNDUN-${Math.random().toString(36).slice(2, 8).toUpperCase()}`,
        presetIdentities: [...presetIdentities],
        maxUses,
        usedCount: 0,
        expiresAt: expiresAt || null,
        createdAt: new Date().toISOString(),
      }
      codes.unshift(code)
      return { ...code }
    },
  }
}

/** 生产用：直接调后端契约接口。 */
export function createRealAdmin() {
  return {
    isDemo: false,
    listUsers: (params) => import('@/api/admin').then((api) => api.adminListUsers(params)),
    setIdentities: (userId, identities) => import('@/api/admin').then((api) => api.adminSetIdentities(userId, identities)),
    setServiceGrant: (userId, serviceId, allow) =>
      import('@/api/admin').then((api) => api.adminSetServiceGrant(userId, serviceId, allow)),
    listInviteCodes: () => import('@/api/admin').then((api) => api.adminListInviteCodes()),
    createInviteCode: (payload) => import('@/api/admin').then((api) => api.adminCreateInviteCode(payload)),
  }
}
