<template>
  <div v-show="!detailStatus">
    <!-- 搜索栏：沿用老项目的 inline 表单 + 圆角输入 -->
    <el-form :inline="true" :model="searchForm" class="search-form" @submit.prevent>
      <el-form-item label="用户名">
        <el-input
          v-model="searchForm.name"
          placeholder="用户名或邮箱"
          clearable
          @keydown.enter.prevent="handleSearch"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" class="search-btn" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </el-form-item>
    </el-form>

    <AdminLoadError :message="usersError" @retry="load" />
      <el-table
        :data="tableData"
        v-loading="usersLoading"
        empty-text="暂无符合条件的用户"
        scrollbar-always-on
        :scrollbar-tabindex="0"
        :header-cell-style="{ background: '#FFEFD5', color: '#606266', fontWeight: '600' }"
        :cell-style="{ padding: '12px 0' }"
        border
      >
        <el-table-column prop="username" label="用户名" min-width="150" show-overflow-tooltip />
        <el-table-column prop="email" label="邮箱" min-width="200" show-overflow-tooltip />
        <el-table-column label="手机号" width="140">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column label="预设身份" width="200">
          <template #default="{ row }">
            <span class="preset-text">{{ presetText(row.identities) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="账号状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '正常' : '已封禁' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="注册" width="130" align="center">
          <template #default="{ row }">{{ fmtDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="140" align="center">
          <template #default="scope">
            <el-button type="primary" size="small" plain @click="handleViewDetail(scope.row)">
              修改
            </el-button>
          </template>
        </el-table-column>
      </el-table>

    <!-- 分页 -->
    <el-pagination
      v-model:current-page="pagination.page"
      v-model:page-size="pagination.size"
      :page-sizes="[10, 20, 50]"
      :total="userTotal"
      :pager-count="5"
      layout="total, sizes, prev, pager, next"
      @size-change="handleSizeChange"
      class="pagination"
      background
    />
  </div>

  <!-- 详情：沿用老项目的整页切换 + 卡片 -->
  <transition name="detail-fade">
    <div v-show="detailStatus" class="user-detail-container">
      <div class="detail-header">
        <el-button type="primary" class="back-btn" :disabled="busy" @click="handleBackToList">
          <el-icon><ArrowLeft /></el-icon>
          返回列表
        </el-button>
        <h2 ref="detailHeading" class="detail-title" tabindex="-1">用户详细信息</h2>
      </div>

      <p v-if="detailLoading" class="detail-status" role="status">正在读取用户详情……</p>
      <AdminLoadError :message="detailError" @retry="openDetail" />
      <el-card v-if="currentUser" class="detail-card" shadow="hover">
        <div class="detail-content">
          <div class="account-header">
            <div class="basic-info">
              <h3 class="username">
                {{ currentUser.username }}
                <el-tag :type="isBanned ? 'danger' : 'success'" size="small">
                  {{ isBanned ? '已封禁' : '正常' }}
                </el-tag>
              </h3>
              <p class="nickname">{{ currentUser.email }}</p>
            </div>
            <div class="account-actions" aria-label="账号操作">
              <el-button :disabled="busy" @click="openProfile">编辑资料</el-button>
              <el-button
                :type="isBanned ? 'success' : 'warning'"
                :disabled="busy || isSelf"
                plain
                @click="changeAccountStatus"
              >
                {{ isBanned ? '解除封禁' : '封禁用户' }}
              </el-button>
              <el-button type="danger" plain :disabled="busy || isSelf" @click="confirmDelete">
                删除用户
              </el-button>
              <p v-if="isSelf" class="account-actions__note">当前登录账号不能封禁或删除</p>
            </div>
          </div>

          <el-divider />

          <p class="meta-line">
            注册于 {{ fmtDate(currentUser?.createdAt) }} ·
            {{ currentUser?.phone || '未填手机号' }} ·
            当前 {{ currentUser?.identities?.length || 0 }} 个身份
          </p>

          <el-divider content-position="left">服务授权</el-divider>
          <p v-if="isBanned" class="hint-text account-warning">账号封禁期间无法登录，解除封禁后恢复以下授权。</p>
          <el-table :data="sortedServices" row-key="id" empty-text="暂无可设置的服务" scrollbar-always-on :scrollbar-tabindex="0" size="small" border>
            <el-table-column prop="code" label="代号" width="70" />
            <el-table-column prop="name" label="服务" min-width="160" />
            <el-table-column label="用户启用状态" min-width="200">
              <template #default="{ row }">
                <div class="service-setting">
                  <el-switch
                    :model-value="serviceIsEnabled(row)"
                    :aria-label="`${row.name}服务授权`"
                    :disabled="busy || !row.assignable"
                    @change="setGrant(row.id, $event)"
                  />
                  <span class="service-setting__status">
                    {{ serviceLabel(row) }}
                  </span>
                  <button
                    v-if="grantMap[row.id] !== undefined"
                    class="service-setting__reset"
                    type="button"
                    :aria-label="`${row.name}恢复默认`"
                    :disabled="busy"
                    @click="setGrant(row.id, null)"
                  >
                    恢复默认
                  </button>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <p class="hint-text">
            拨动开关会为该用户单独设置授权。「恢复默认」后随预设身份变化。
          </p>

          <div class="preset-block">
            <span class="preset-label">预设身份</span>
            <el-checkbox-group
              :model-value="currentUser?.identities || []"
              :disabled="busy"
              @change="onIdentitiesChange"
            >
              <el-checkbox v-for="item in IDENTITIES" :key="item.key" :value="item.key">
                {{ item.label }}
              </el-checkbox>
            </el-checkbox-group>
            <span class="preset-note">决定该账号默认可访问的服务，勾选即保存</span>
          </div>
        </div>
      </el-card>
    </div>
  </transition>

  <el-dialog
    v-model="profileOpen"
    title="编辑用户资料"
    class="account-profile-dialog"
    :width="'min(480px, calc(100vw - 24px))'"
    :close-on-click-modal="false"
    :close-on-press-escape="!busy"
    :show-close="!busy"
    destroy-on-close
    @closed="resetProfile"
  >
    <el-form label-position="top" :disabled="busy" @submit.prevent="saveProfile">
      <el-form-item label="用户名" required for="profile-username">
        <el-input id="profile-username" v-model.trim="profile.username" maxlength="32" autocomplete="off" />
      </el-form-item>
      <el-form-item label="邮箱" required for="profile-email">
        <el-input id="profile-email" v-model.trim="profile.email" type="email" maxlength="128" autocomplete="off" />
      </el-form-item>
      <el-form-item label="手机号" for="profile-phone">
        <el-input id="profile-phone" v-model.trim="profile.phone" type="tel" maxlength="20" placeholder="留空可清除手机号" autocomplete="off" />
      </el-form-item>
      <el-form-item label="新密码" for="profile-password">
        <el-input id="profile-password" v-model="profile.password" type="password" maxlength="20" show-password placeholder="留空保留原密码，6–20 个字符" autocomplete="new-password" />
      </el-form-item>
      <el-form-item v-if="profile.password" label="确认新密码" for="profile-password-confirm">
        <el-input id="profile-password-confirm" v-model="profile.confirmPassword" type="password" maxlength="20" autocomplete="new-password" />
      </el-form-item>
      <p class="hint-text">保存修改后，该账号需重新登录。</p>
      <p v-if="profileError" class="profile-error" role="alert">{{ profileError }}</p>
      <div class="account-actions account-actions--dialog">
        <el-button :disabled="busy" @click="profileOpen = false">取消</el-button>
        <el-button type="primary" native-type="submit" :loading="busy">保存资料</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>

<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { IDENTITIES, useAdmin } from '@/composables/useAdmin'
import { useAuthStore } from '@/stores/auth'
import AdminLoadError from './AdminLoadError.vue'

/*
 * 版式来自 Hundun-Bone 的 admin/User.vue（搜索栏 + 表格 + 整页详情 + 分页），
 * 只把字段与接口换成本项目的：身份是多值、服务按人覆盖，没有手机号/头像/最后登录。
 */
const admin = useAdmin()
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const selectedUserId = ref(null)
const detailStatus = computed(() => selectedUserId.value !== null)
const searchForm = reactive({ name: '' })
const {
  users: tableData, userTotal, usersLoading, usersError, detailLoading, detailError,
  grantMap, busy,
} = admin
const currentUser = computed(() => admin.detail.value?.user || null)
const sortedServices = computed(() => {
  const services = admin.detail.value?.services || []
  return [...services].sort((first, second) => serviceSortRank(first) - serviceSortRank(second))
})
const isBanned = computed(() => currentUser.value?.status !== 1)
const isSelf = computed(() => currentUser.value?.id === auth.user?.id)
const pagination = reactive({ page: 1, size: 20 })
const detailHeading = ref(null)
const profileOpen = ref(false)
const profileError = ref('')
const profile = reactive({ username: '', email: '', phone: '', password: '', confirmPassword: '' })
let detailTrigger = null

const identityLabel = (key) => IDENTITIES.find((i) => i.key === key)?.label || key
// 身份只是预设，用一行淡字带过，不做成标签墙
const presetText = (list) => (list && list.length ? list.map(identityLabel).join(' · ') : '—')
// 身份只是预设，用一行淡字带过，不做成标签墙
const fmtDate = (value) => (value ? String(value).slice(0, 10) : '—')

function load() {
  return admin.loadUsers(pagination.page, pagination.size)
}

function handleSearch() {
  const keyword = searchForm.name.trim()
  const unchanged = admin.keyword.value === keyword && pagination.page === 1
  admin.keyword.value = keyword
  pagination.page = 1
  if (unchanged) void load()
}

function handleReset() {
  searchForm.name = ''
  handleSearch()
}

function handleSizeChange() {
  pagination.page = 1
}

function openDetail() {
  return admin.openUser(selectedUserId.value)
}

async function handleViewDetail(row) {
  detailTrigger = document.activeElement
  selectedUserId.value = row.id
  void openDetail()
  await nextTick()
  detailHeading.value?.focus()
}

async function handleBackToList() {
  admin.closeUser()
  selectedUserId.value = null
  await nextTick()
  detailTrigger?.focus()
}

async function onIdentitiesChange(list) {
  if (busy.value) return
  await admin.setUserIdentities(list)
  if (admin.error.value) ElMessage.error(admin.error.value)
  else ElMessage.success('身份已更新')
}

async function setGrant(serviceId, allow) {
  if (busy.value) return
  await admin.toggleGrant(serviceId, allow)
  if (admin.error.value) ElMessage.error(admin.error.value)
  else ElMessage.success(allow === null ? '已恢复默认授权' : '服务授权已更新')
}

function serviceIsEnabled(row) {
  return row.assignable && (grantMap.value[row.id] === undefined
    ? row.defaultVisible
    : grantMap.value[row.id] === 1)
}

function serviceSortRank(row) {
  if (row.status === 'offline') return 2
  return serviceIsEnabled(row) ? 0 : 1
}

function serviceLabel(row) {
  if (!row.assignable) return row.status === 'offline' ? '已下线' : '仅管理员'
  if (!serviceIsEnabled(row)) return '已关闭'
  return row.status === 'preparing' ? '已启用 · 筹备中' : '已启用'
}

function resetProfile() {
  Object.assign(profile, { username: '', email: '', phone: '', password: '', confirmPassword: '' })
  profileError.value = ''
}

function openProfile() {
  resetProfile()
  const user = currentUser.value
  Object.assign(profile, { username: user.username, email: user.email, phone: user.phone || '' })
  profileOpen.value = true
}

async function saveProfile() {
  if (busy.value) return
  const { username, email, phone, password, confirmPassword } = profile
  if (!username || !email) {
    profileError.value = '请填写用户名和邮箱。'
    return
  }
  if (password && (password.trim() === '' || password.length < 6 || password !== confirmPassword)) {
    profileError.value = '请填写 6–20 个字符的新密码，并确认两次输入一致。'
    return
  }
  profileError.value = ''
  const changed = await admin.saveUserProfile({ username, email, phone, password: password || null })
  if (admin.error.value) {
    profileError.value = admin.error.value
    return
  }
  profileOpen.value = false
  if (!changed) return
  ElMessage.success('资料已保存，请使用更新后的信息登录')
  if (isSelf.value) {
    auth.clearSession()
    await router.replace({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  await Promise.all([openDetail(), load()])
}

async function changeAccountStatus() {
  if (busy.value || isSelf.value) return
  const enable = isBanned.value
  const label = enable ? '解除封禁' : '封禁用户'
  const username = currentUser.value.username
  const message = enable ? `解除「${username}」的封禁，让该账号恢复登录？`
    : `封禁「${username}」后，该账号将立即退出且无法登录。`
  try {
    await ElMessageBox.confirm(message, label, {
      type: 'warning',
      confirmButtonText: label,
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  if (await admin.changeUserStatus(enable)) ElMessage.success(enable ? '已解除封禁' : '用户已封禁')
  else if (admin.error.value) ElMessage.error(admin.error.value)
}

async function confirmDelete() {
  if (busy.value || isSelf.value) return
  try {
    await ElMessageBox.confirm(
      `将永久删除「${currentUser.value.username}」的账号、身份和服务授权。已发布内容保留，账号无法恢复。`,
      '删除用户',
      { type: 'warning', confirmButtonText: '永久删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  if (!(await admin.removeUser())) {
    if (admin.error.value) ElMessage.error(admin.error.value)
    return
  }
  await handleBackToList()
  const lastPage = Math.max(1, Math.ceil((userTotal.value - 1) / pagination.size))
  if (pagination.page > lastPage) pagination.page = lastPage
  else await load()
  ElMessage.success('用户已删除')
}

watch([() => pagination.page, () => pagination.size, admin.keyword], load, { immediate: true })
</script>
<style scoped>
.search-form {
  margin-bottom: 20px;
  background: #FFF8E8;
  padding: 24px 24px 16px;
  border-radius: 8px;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.05);
}

/* 查询按钮样式 */
.search-btn {
  background-color: #C3272B !important;
  border-color: #C3272B !important;
}

.search-btn:hover {
  background-color: #D64A4F !important;
  border-color: #D64A4F !important;
}

.pagination {
  margin-top: 24px;
  display: flex;
  justify-content: flex-end;
  padding: 16px 0;
  background: #FFF8E8;
  border-radius: 8px;
}

/* 分页当前页样式 */
:deep(.el-pagination.is-background .el-pager li.is-active) {
  background-color: #C3272B !important;
  color: #fff !important;
}

:deep(.el-pagination.is-background .el-pager li:not(.is-active):hover) {
  color: #C3272B !important;
}

.el-table {
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.1);
  background-color: #FFF8E8;
}

.el-table .super-admin-row {
  background-color: #ecf5ff !important;
}

.el-table .super-admin-row .cell {
  color: #409eff;
  font-weight: 500;
}

/* 表格头部样式 */
.el-table th {
  background-color: #FFEFD5 !important;
  color: #606266;
  font-weight: 600;
}

/* 表格行样式 */
:deep(.el-table__row) {
  background-color: #FFF8E8 !important;
}

:deep(.el-table__row td) {
  background-color: #FFF8E8 !important;
}

:deep(.el-table th.el-table__cell) {
  background-color: #FFEFD5 !important;
}

:deep(.el-table td.el-table__cell) {
  background-color: #FFF8E8 !important;
}

:deep(.el-table__body tr) {
  background-color: #FFF8E8 !important;
}

/* 按钮组样式 */
.el-table .el-button {
  margin: 2px;
  min-width: 60px;
}

/* 状态标签样式 */
.el-tag--small {
  padding: 4px 10px;
  border-radius: 4px;
  font-size: 12px;
}

/* 表格列表过渡动画 */
.table-list-enter-active,
.table-list-leave-active {
  transition: all 0.4s ease;
}

.table-list-enter-from {
  opacity: 0;
  transform: translateY(20px);
}

.table-list-enter-to {
  opacity: 1;
  transform: translateY(0);
}

/* 表格行逐个出现动画 */
:deep(.el-table__body tr) {
  animation: table-row-fade-in 0.3s ease-in-out forwards;
  opacity: 0;
}

:deep(.el-table__body tr:nth-child(1)) {
  animation-delay: 0.05s;
}

:deep(.el-table__body tr:nth-child(2)) {
  animation-delay: 0.1s;
}

:deep(.el-table__body tr:nth-child(3)) {
  animation-delay: 0.15s;
}

:deep(.el-table__body tr:nth-child(4)) {
  animation-delay: 0.2s;
}

:deep(.el-table__body tr:nth-child(5)) {
  animation-delay: 0.25s;
}

:deep(.el-table__body tr:nth-child(6)) {
  animation-delay: 0.3s;
}

:deep(.el-table__body tr:nth-child(7)) {
  animation-delay: 0.35s;
}

:deep(.el-table__body tr:nth-child(8)) {
  animation-delay: 0.4s;
}

:deep(.el-table__body tr:nth-child(9)) {
  animation-delay: 0.45s;
}

:deep(.el-table__body tr:nth-child(10)) {
  animation-delay: 0.5s;
}

@keyframes table-row-fade-in {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* 用户详情页面样式 */
.user-detail-container {
  padding: 20px 20px 32px;
  animation: slideInRight 0.4s ease-out;
}

@keyframes slideInRight {
  from {
    opacity: 0;
    transform: translateX(30px);
  }
  to {
    opacity: 1;
    transform: translateX(0);
  }
}

.detail-header {
  display: flex;
  align-items: center;
  gap: 20px;
  margin-bottom: 24px;
}

.detail-status {
  padding: var(--sp-4);
  color: var(--c-text-2);
}

.back-btn {
  background-color: #C3272B !important;
  border-color: #C3272B !important;
}

.back-btn:hover {
  background-color: #D64A4F !important;
  border-color: #D64A4F !important;
}

.detail-title {
  font-size: 24px;
  color: #333;
  margin: 0;
  font-weight: 600;
}

.detail-card {
  background-color: #FFF8E8;
  border-radius: 12px;
  overflow: hidden;
}

.detail-content {
  padding: 20px;
  overflow-wrap: anywhere;
}

@media (max-width: 899px) {
  .detail-header {
    flex-wrap: wrap;
    gap: var(--sp-3);
  }

  .detail-content {
    padding: 0;
  }

  .search-form {
    padding: var(--sp-3);
  }
}

.avatar-section {
  display: flex;
  align-items: center;
  gap: 30px;
  margin-bottom: 20px;
}

.user-avatar {
  border: 3px solid #FFEFD5;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  background-color: #FFEFD5;
}

.basic-info {
  flex: 1 1 220px;
  min-width: 0;
}

.account-header {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 12px 24px;
}

.username {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 12px;
  font-size: 22px;
  color: #333;
  margin: 0 0 8px 0;
  font-weight: 600;
}

.nickname {
  font-size: 16px;
  color: #666;
  margin: 0 0 12px 0;
}

.account-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.account-actions .el-button + .el-button {
  margin-left: 0;
}

.account-actions__note {
  flex-basis: 100%;
  color: var(--c-text-2);
  font-size: 12px;
}

.account-actions--dialog {
  justify-content: flex-end;
  margin-top: 20px;
}

.account-warning {
  margin-bottom: 10px;
}

.profile-error {
  margin-top: 8px;
  color: var(--c-error);
}

.service-setting {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  min-height: 34px;
  gap: 2px 8px;
  font-size: 12px;
}

.service-setting__status {
  color: var(--c-text-2);
}

.service-setting .el-switch {
  --el-switch-on-color: var(--c-primary);
  --el-switch-off-color: #80756a;
}

.service-setting__reset {
  padding: 3px 1px;
  border: 0;
  background: transparent;
  color: var(--c-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.service-setting__reset:disabled {
  opacity: 0.5;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20px;
  margin-top: 20px;
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 16px;
  background-color: rgba(255, 239, 213, 0.5);
  border-radius: 8px;
  transition: all 0.3s ease;
}

.info-item:hover {
  background-color: rgba(255, 239, 213, 0.8);
  transform: translateY(-2px);
  box-shadow: 0 4px 8px rgba(0, 0, 0, 0.08);
}

.info-item.full-width {
  grid-column: 1 / -1;
}

.info-label {
  font-size: 14px;
  color: #999;
  font-weight: 500;
}

.info-value {
  font-size: 16px;
  color: #333;
  font-weight: 500;
  word-break: break-all;
}

/* 可编辑字段样式 */
.info-value.editable {
  cursor: pointer;
  transition: all 0.2s ease;
  padding: 4px 8px;
  border-radius: 4px;
}

.info-value.editable:hover {
  background-color: rgba(195, 39, 43, 0.1);
  color: #C3272B;
}

/* 编辑输入框样式 */
.edit-input {
  width: 100%;
}

:deep(.edit-input .el-input__wrapper) {
  background-color: rgba(255, 239, 213, 0.8) !important;
  box-shadow: 0 0 0 1px #C3272B inset !important;
  padding: 4px 12px !important;
}

:deep(.edit-input .el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px #C3272B inset !important;
}

:deep(.edit-input .el-input__inner) {
  font-size: 16px !important;
  color: #333 !important;
  font-weight: 500 !important;
}

.password-masked {
  font-family: 'Courier New', monospace;
  letter-spacing: 2px;
  color: #C3272B;
  font-weight: 600;
}

/* 详情页面过渡动画 */
.detail-fade-enter-active,
.detail-fade-leave-active {
  transition: all 0.4s ease;
}

.detail-fade-enter-from {
  opacity: 0;
  transform: translateX(30px);
}

.detail-fade-leave-to {
  opacity: 0;
  transform: translateX(-30px);
}
.meta-line {
  margin: 14px 0 6px;
  font-size: 13px;
  color: #8a7a6a;
}
.meta-line {
  margin: 14px 0 6px;
  font-size: 13px;
  color: #8a7a6a;
}
.preset-text {
  font-size: 13px;
  color: #8a7a6a;
}

.hint-text {
  margin-top: 8px;
  font-size: 12px;
  color: #a39484;
}

.preset-block {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px dashed #e6d9c6;
}

.preset-label {
  font-size: 12px;
  letter-spacing: 0.12em;
  color: #8a7a6a;
}

.preset-note {
  font-size: 11px;
  color: #b3a596;
}
.preset-text {
  font-size: 13px;
  color: #8a7a6a;
}

.hint-text {
  margin-top: 8px;
  font-size: 12px;
  color: #a39484;
}

.preset-block {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px dashed #e6d9c6;
}

.preset-label {
  font-size: 12px;
  letter-spacing: 0.12em;
  color: #8a7a6a;
}

.preset-note {
  font-size: 11px;
  color: #b3a596;
}
</style>
