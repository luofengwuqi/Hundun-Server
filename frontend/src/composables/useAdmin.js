import { computed, reactive, ref } from 'vue'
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
  const users = ref([])
  const userTotal = ref(0)
  const userPage = ref(1)
  const keyword = ref('')
  const detail = ref(null) // { user, grants }
  const services = ref([])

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
  async function loadUsers(page = 1) {
    const data = await run(() => listUsers({ page, size: 20, keyword: keyword.value || undefined }))
    if (data) {
      users.value = data.items
      userTotal.value = data.total
      userPage.value = data.page
    }
  }

  async function openUser(id) {
    detail.value = null
    const data = await run(() => getUser(id))
    if (data) {
      detail.value = data
      if (!services.value.length) services.value = (await run(() => listServices())) || []
    }
  }

  function closeUser() {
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
    if (!detail.value) return
    const data = await run(() => setIdentities(detail.value.user.id, list))
    if (data) {
      detail.value = { ...detail.value, user: { ...detail.value.user, identities: data } }
      await loadUsers(userPage.value)
    }
  }

  async function toggleGrant(serviceId, allow) {
    if (!detail.value) return
    const userId = detail.value.user.id
    // 这两个接口成功时 data 是 null，只能靠 error 判断，不能看返回值
    await run(() => setServiceGrant(userId, serviceId, allow))
    if (!error.value) await openUser(userId)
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
    keyword,
    detail,
    services,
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
