import { computed, reactive, ref } from 'vue'
import { useAdminQuery } from './useAdminQuery'
import {
  createInviteCode,
  createPost,
  deletePost,
  getUser,
  listInviteCodes,
  listLogs,
  listPosts,
  listServices,
  listUsers,
  setIdentities,
  setServiceGrant,
  updatePost,
  uploadImage,
} from '@/api/admin'

export const IDENTITIES = [
  { key: 'ADMIN', label: '管理员' },
  { key: 'FRIEND', label: '朋友' },
  { key: 'ENGINEER', label: '工程师' },
  { key: 'GUEST', label: '游客' },
]

export const POST_TYPES = [
  { key: 'ANNOUNCEMENT', label: '公告' },
  { key: 'THOUGHT', label: '碎碎念' },
  { key: 'LOG', label: '日志' },
]

const ACTION_LABELS = {
  USER_IDENTITIES: '改身份',
  SERVICE_GRANT: '服务授权',
  SERVICE_HELP_UPDATE: '服务帮助配置',
  INVITE_CREATE: '发邀请码',
  POST_CREATE: '新建内容',
  POST_UPDATE: '修改内容',
  POST_DELETE: '删除内容',
}

export const actionLabel = (value) => ACTION_LABELS[value] || value

/**
 * 管理页的状态与动作。桌面与手机共用这一份，只管数据，不碰版式。
 */
export function useAdmin() {
  const tab = ref('users')
  const error = ref('')
  const busy = ref(false)

  /* ---- 用户 ---- */
  const userList = useAdminQuery(listUsers, { items: [], total: 0, page: 1 }, '暂时取不到用户列表。')
  const users = computed(() => userList.data.value.items)
  const userTotal = computed(() => userList.data.value.total)
  const userPage = computed(() => userList.data.value.page)
  const userSize = ref(20)
  const keyword = ref('')
  const detail = ref(null)
  const detailLoading = ref(false)
  const detailError = ref('')
  let detailAttempt = 0
  const services = ref([])
  const servicesLoading = ref(false)
  const servicesError = ref('')
  let servicesLoaded = false

  /* ---- 邀请码 ---- */
  const invites = ref([])
  const inviteTotal = ref(0)
  const inviteDraft = reactive({ presets: ['GUEST'], maxUses: 1, expiresAt: '' })

  /* ---- 内容 ---- */
  const posts = ref([])
  const postTotal = ref(0)
  const postFilter = reactive({ type: '', status: '' })
  const postDraft = reactive({
    id: null,
    type: 'ANNOUNCEMENT',
    title: '',
    content: '',
    coverUrl: '',
    pinned: false,
    status: 'published',
  })

  /* ---- 记录 ---- */
  const logs = ref([])
  const logTotal = ref(0)
  const logAction = ref('')

  const grantMap = computed(() => {
    const map = {}
    ;(detail.value?.grants || []).forEach((g) => {
      map[g.serviceId] = g.allow
    })
    return map
  })

  async function run(task) {
    busy.value = true
    error.value = ''
    try {
      return await task()
    } catch (e) {
      error.value = e.message || '操作失败'
      return null
    } finally {
      busy.value = false
    }
  }

  /* ---- 加载 ---- */
  function loadUsers(page = 1, size = userSize.value) {
    userSize.value = size
    return userList.load({ page, size, keyword: keyword.value })
  }

  async function openUser(id) {
    const current = ++detailAttempt
    detailLoading.value = true
    detailError.value = ''
    detail.value = null
    try {
      const data = await getUser(id)
      if (current !== detailAttempt) return
      if (!data?.user) throw new Error('没有收到用户详情，请重试。')
      detail.value = data
      if (!servicesLoaded) void loadGrantServices()
    } catch (cause) {
      if (current === detailAttempt) detailError.value = cause.message || '暂时取不到用户详情。'
    } finally {
      if (current === detailAttempt) detailLoading.value = false
    }
  }

  async function loadGrantServices() {
    if (servicesLoading.value) return
    servicesLoading.value = true
    servicesError.value = ''
    try {
      services.value = (await listServices()) || []
      servicesLoaded = true
    } catch (cause) {
      servicesError.value = cause.message || '暂时取不到服务列表。'
    } finally {
      servicesLoading.value = false
    }
  }

  function closeUser() {
    detailAttempt += 1
    detailLoading.value = false
    detailError.value = ''
    detail.value = null
  }

  async function toggleIdentity(type) {
    if (!detail.value) return
    const current = new Set(detail.value.user.identities)
    if (current.has(type)) current.delete(type)
    else current.add(type)
    const next = [...current]
    const data = await run(() => setIdentities(detail.value.user.id, next))
    if (data) {
      detail.value = { ...detail.value, user: { ...detail.value.user, identities: data } }
      await loadUsers(userPage.value)
    }
  }

  /** 整表覆盖身份：勾选框直接调这个，比逐个 toggle 稳。 */
  async function setUserIdentities(list) {
    if (!detail.value || busy.value) return
    const userId = detail.value.user.id
    const data = await run(() => setIdentities(userId, list))
    if (data && detail.value?.user.id === userId) {
      detail.value = { ...detail.value, user: { ...detail.value.user, identities: data } }
    }
    if (data) await loadUsers(userPage.value)
  }

  async function toggleGrant(serviceId, allow) {
    if (!detail.value || busy.value) return
    const userId = detail.value.user.id
    await run(() => setServiceGrant(userId, serviceId, allow))
    if (!error.value && detail.value?.user.id === userId) {
      const grants = (detail.value.grants || []).filter((grant) => grant.serviceId !== serviceId)
      detail.value = { ...detail.value, grants: [...grants, { serviceId, allow: Number(allow) }] }
    }
  }

  async function loadInvites() {
    const data = await run(() => listInviteCodes({ page: 1, size: 30 }))
    if (data) {
      invites.value = data.items
      inviteTotal.value = data.total
    }
  }

  async function createInvite() {
    if (!inviteDraft.presets.length) {
      error.value = '至少选一个身份'
      return
    }
    const body = {
      presetIdentities: inviteDraft.presets,
      maxUses: Number(inviteDraft.maxUses) || 1,
      expiresAt: inviteDraft.expiresAt ? `${inviteDraft.expiresAt}T23:59:59` : null,
    }
    const data = await run(() => createInviteCode(body))
    if (data) {
      inviteDraft.presets = ['GUEST']
      inviteDraft.maxUses = 1
      inviteDraft.expiresAt = ''
      await loadInvites()
    }
  }

  async function loadPosts() {
    const data = await run(() =>
      listPosts({
        page: 1,
        size: 30,
        type: postFilter.type || undefined,
        status: postFilter.status || undefined,
      }),
    )
    if (data) {
      posts.value = data.items
      postTotal.value = data.total
    }
  }

  function editPost(post) {
    Object.assign(postDraft, {
      id: post.id,
      type: post.type,
      title: post.title || '',
      content: post.content || '',
      coverUrl: post.coverUrl || '',
      pinned: post.pinned === 1,
      status: post.status || 'published',
    })
  }

  function resetPost() {
    Object.assign(postDraft, {
      id: null,
      type: 'ANNOUNCEMENT',
      title: '',
      content: '',
      coverUrl: '',
      pinned: false,
      status: 'published',
    })
  }

  async function savePost() {
    const body = {
      type: postDraft.type,
      title: postDraft.type === 'THOUGHT' ? null : postDraft.title || null,
      content: postDraft.content,
      coverUrl: postDraft.coverUrl || null,
      pinned: postDraft.type === 'ANNOUNCEMENT' && postDraft.pinned ? 1 : 0,
      status: postDraft.status,
    }
    const saved = await run(() =>
      postDraft.id ? updatePost(postDraft.id, body) : createPost(body),
    )
    if (saved) {
      resetPost()
      await loadPosts()
    }
  }

  async function removePost(post) {
    await run(() => deletePost(post.id))
    if (error.value) return
    if (postDraft.id === post.id) resetPost()
    await loadPosts()
  }

  async function uploadCover(file) {
    if (!file) return
    const url = await run(() => uploadImage(file))
    if (url) postDraft.coverUrl = url
  }

  async function loadLogs() {
    const data = await run(() =>
      listLogs({ page: 1, size: 50, action: logAction.value || undefined }),
    )
    if (data) {
      logs.value = data.items
      logTotal.value = data.total
    }
  }

  async function selectTab(next) {
    tab.value = next
    error.value = ''
    if (next === 'users' && !users.value.length) await loadUsers(1)
    if (next === 'invites' && !invites.value.length) await loadInvites()
    if (next === 'posts' && !posts.value.length) await loadPosts()
    if (next === 'logs' && !logs.value.length) await loadLogs()
  }

  return {
    tab,
    error,
    busy,
    users,
    userTotal,
    userPage,
    usersLoading: userList.loading,
    usersError: userList.error,
    keyword,
    detail,
    detailLoading,
    detailError,
    services,
    servicesLoading,
    servicesError,
    invites,
    inviteTotal,
    inviteDraft,
    posts,
    postTotal,
    postFilter,
    postDraft,
    logs,
    logTotal,
    logAction,
    grantMap,
    loadUsers,
    openUser,
    loadGrantServices,
    closeUser,
    toggleIdentity,
    setUserIdentities,
    toggleGrant,
    loadInvites,
    createInvite,
    loadPosts,
    editPost,
    resetPost,
    savePost,
    removePost,
    uploadCover,
    loadLogs,
    selectTab,
  }
}
