<template>
  <el-container class="adm">
    <el-aside width="228px" class="aside">
      <div class="brand">
        <p class="brand__mark">HUNDUN SERVER</p>
        <p class="brand__title">管理</p>
      </div>

      <el-menu :default-active="admin.tab.value" class="menu" @select="admin.selectTab">
        <el-menu-item index="users">用户管理</el-menu-item>
        <el-menu-item index="invites">邀请码</el-menu-item>
        <el-menu-item index="posts">第五屏内容</el-menu-item>
        <el-menu-item index="logs">操作记录</el-menu-item>
      </el-menu>

      <div class="aside__foot">
        <el-button link @click="router.push('/')">← 回门厅</el-button>
      </div>
    </el-aside>

    <el-container>
      <el-header class="head">
        <span class="head__title">{{ title }}</span>
        <span v-if="admin.error.value" class="head__err">{{ admin.error.value }}</span>
      </el-header>

      <el-main class="main">
        <!-- 用户 -->
        <template v-if="admin.tab.value === 'users'">
          <el-form :inline="true" class="bar" @submit.prevent>
            <el-form-item label="搜索">
              <el-input
                v-model="admin.keyword.value"
                placeholder="用户名或邮箱"
                clearable
                style="width: 220px"
                @keyup.enter="admin.loadUsers(1)"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="admin.loadUsers(1)">查询</el-button>
            </el-form-item>
          </el-form>

          <el-table :data="admin.users.value" border style="width: 100%" @row-click="onRowClick">
            <el-table-column prop="username" label="用户名" min-width="150" />
            <el-table-column prop="email" label="邮箱" min-width="200" show-overflow-tooltip />
            <el-table-column label="身份" width="190">
              <template #default="{ row }">
                <el-tag v-for="type in row.identities" :key="type" size="small" class="tag">
                  {{ label(type) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="注册" width="120">
              <template #default="{ row }">{{ fmtDate(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
        </template>

        <!-- 邀请码 -->
        <template v-else-if="admin.tab.value === 'invites'">
          <el-form :inline="true" class="bar">
            <el-form-item label="预设身份">
              <el-checkbox-group v-model="admin.inviteDraft.presets">
                <el-checkbox
                  v-for="item in IDENTITIES"
                  :key="item.key"
                  :value="item.key"
                  :disabled="item.key === 'ADMIN'"
                >
                  {{ item.label }}
                </el-checkbox>
              </el-checkbox-group>
            </el-form-item>
            <el-form-item label="可用次数">
              <el-input-number v-model="admin.inviteDraft.maxUses" :min="1" :max="100" />
            </el-form-item>
            <el-form-item label="过期">
              <el-date-picker
                v-model="admin.inviteDraft.expiresAt"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="永久"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="admin.createInvite()">生成</el-button>
            </el-form-item>
          </el-form>
          <p class="hint">管理员身份不能靠邀请码扩散，只能直接授予。</p>

          <el-table :data="admin.invites.value" border style="width: 100%">
            <el-table-column prop="code" label="邀请码" width="150" />
            <el-table-column prop="presetIdentities" label="预设身份" min-width="180" />
            <el-table-column label="已用 / 上限" width="130">
              <template #default="{ row }">{{ row.usedCount }} / {{ row.maxUses }}</template>
            </el-table-column>
            <el-table-column label="过期" width="140">
              <template #default="{ row }">{{ row.expiresAt ? fmtDate(row.expiresAt) : '永久' }}</template>
            </el-table-column>
          </el-table>
        </template>

        <!-- 内容 -->
        <template v-else-if="admin.tab.value === 'posts'">
          <el-form :inline="true" class="bar">
            <el-form-item label="类型">
              <el-select v-model="admin.postFilter.type" style="width: 130px" @change="admin.loadPosts()">
                <el-option label="全部" value="" />
                <el-option v-for="t in POST_TYPES" :key="t.key" :label="t.label" :value="t.key" />
              </el-select>
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="admin.postFilter.status" style="width: 130px" @change="admin.loadPosts()">
                <el-option label="全部" value="" />
                <el-option label="已发布" value="published" />
                <el-option label="草稿" value="draft" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="openEditor(null)">新建</el-button>
            </el-form-item>
          </el-form>

          <el-table :data="admin.posts.value" border style="width: 100%">
            <el-table-column label="类型" width="100">
              <template #default="{ row }">{{ typeLabel(row.type) }}</template>
            </el-table-column>
            <el-table-column label="标题 / 摘要" min-width="260">
              <template #default="{ row }">
                <span>{{ row.title || row.content.slice(0, 30) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'draft' ? 'info' : 'success'">
                  {{ row.status === 'draft' ? '草稿' : '已发布' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="置顶" width="80">
              <template #default="{ row }">{{ row.pinned ? '是' : '' }}</template>
            </el-table-column>
            <el-table-column label="时间" width="130">
              <template #default="{ row }">{{ fmtDate(row.publishedAt || row.updatedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openEditor(row)">编辑</el-button>
                <el-button link type="danger" @click="removePost(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </template>

        <!-- 记录 -->
        <template v-else>
          <el-form :inline="true" class="bar">
            <el-form-item label="动作">
              <el-select v-model="admin.logAction.value" style="width: 150px" @change="admin.loadLogs()">
                <el-option label="全部" value="" />
                <el-option label="改身份" value="USER_IDENTITIES" />
                <el-option label="服务授权" value="SERVICE_GRANT" />
                <el-option label="发邀请码" value="INVITE_CREATE" />
                <el-option label="新建内容" value="POST_CREATE" />
                <el-option label="修改内容" value="POST_UPDATE" />
                <el-option label="删除内容" value="POST_DELETE" />
              </el-select>
            </el-form-item>
          </el-form>

          <el-table :data="admin.logs.value" border style="width: 100%">
            <el-table-column label="时间" width="150">
              <template #default="{ row }">{{ fmtTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column prop="actorName" label="操作人" width="180" show-overflow-tooltip />
            <el-table-column label="动作" width="110">
              <template #default="{ row }">
                <el-tag size="small">{{ actionLabel(row.action) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="target" label="对象" min-width="150" show-overflow-tooltip />
            <el-table-column prop="detail" label="变更" min-width="220" show-overflow-tooltip />
            <el-table-column prop="ip" label="IP" width="130" />
          </el-table>
        </template>
      </el-main>
    </el-container>

    <!-- 用户详情 -->
    <el-dialog :model-value="Boolean(admin.detail.value)" title="用户详情" width="620px" @close="admin.closeUser()">
      <template v-if="admin.detail.value">
        <p class="dlg__name">{{ admin.detail.value.user.username }}</p>
        <p class="dlg__mail">{{ admin.detail.value.user.email }}</p>

        <el-divider content-position="left">身份</el-divider>
        <el-checkbox-group
          :model-value="admin.detail.value.user.identities"
          @change="admin.setUserIdentities($event)"
        >
          <el-checkbox v-for="item in IDENTITIES" :key="item.key" :value="item.key">
            {{ item.label }}
          </el-checkbox>
        </el-checkbox-group>

        <el-divider content-position="left">服务覆盖</el-divider>
        <el-table :data="admin.services.value" size="small" border>
          <el-table-column prop="code" label="代号" width="70" />
          <el-table-column prop="name" label="服务" min-width="140" />
          <el-table-column label="覆盖" width="150">
            <template #default="{ row }">
              <el-button
                size="small"
                :type="admin.grantMap.value[row.id] === 1 ? 'primary' : 'info'"
                :plain="admin.grantMap.value[row.id] !== 1"
                @click="admin.toggleGrant(row.id, true)"
              >
                开
              </el-button>
              <el-button
                size="small"
                :type="admin.grantMap.value[row.id] === 0 ? 'danger' : 'info'"
                :plain="admin.grantMap.value[row.id] !== 0"
                @click="admin.toggleGrant(row.id, false)"
              >
                关
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        <p class="hint">都不亮 = 跟随身份默认；「开」单独开通，「关」单独关闭。</p>
      </template>
    </el-dialog>

    <!-- 内容编辑 -->
    <el-dialog v-model="postDialog" :title="admin.postDraft.id ? '编辑内容' : '新建内容'" width="620px">
      <el-form label-width="70px">
        <el-form-item label="类型">
          <el-select v-model="admin.postDraft.type" :disabled="!!admin.postDraft.id" style="width: 160px">
            <el-option v-for="t in POST_TYPES" :key="t.key" :label="t.label" :value="t.key" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="admin.postDraft.type !== 'THOUGHT'" label="标题">
          <el-input v-model="admin.postDraft.title" maxlength="120" />
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="admin.postDraft.content" type="textarea" :rows="7" />
        </el-form-item>
        <el-form-item label="配图">
          <div class="cover">
            <el-input v-model="admin.postDraft.coverUrl" placeholder="上传后自动填入" readonly style="flex: 1" />
            <el-button @click="fileInput?.click()">上传</el-button>
            <input
              ref="fileInput"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              hidden
              @change="onUpload($event.target.files[0])"
            />
          </div>
          <img v-if="admin.postDraft.coverUrl" :src="admin.postDraft.coverUrl" class="cover__img" alt="" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="admin.postDraft.status">
            <el-radio value="published">已发布</el-radio>
            <el-radio value="draft">草稿</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="admin.postDraft.type === 'ANNOUNCEMENT'" label="置顶">
          <el-switch v-model="admin.postDraft.pinned" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="postDialog = false">取消</el-button>
        <el-button type="primary" :loading="admin.busy.value" @click="savePost">保存</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElAside,
  ElButton,
  ElCheckbox,
  ElCheckboxGroup,
  ElContainer,
  ElDatePicker,
  ElDialog,
  ElDivider,
  ElForm,
  ElFormItem,
  ElHeader,
  ElInput,
  ElInputNumber,
  ElMain,
  ElMenu,
  ElMenuItem,
  ElOption,
  ElRadio,
  ElRadioGroup,
  ElSelect,
  ElSwitch,
  ElTable,
  ElTableColumn,
  ElTag,
  ElMessage,
} from 'element-plus'
import { IDENTITIES, POST_TYPES, actionLabel, useAdmin } from '@/composables/useAdmin'

const admin = useAdmin()
const router = useRouter()

const TITLES = {
  users: '用户管理',
  invites: '邀请码',
  posts: '第五屏内容',
  logs: '操作记录',
}
const title = computed(() => TITLES[admin.tab.value] || '管理')

const postDialog = ref(false)
const fileInput = ref(null)

const label = (key) => IDENTITIES.find((i) => i.key === key)?.label || key
const typeLabel = (key) => POST_TYPES.find((t) => t.key === key)?.label || key

function fmtDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}
function fmtTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

function onRowClick(row) {
  admin.openUser(row.id)
}

function openEditor(post) {
  if (post) admin.editPost(post)
  else admin.resetPost()
  postDialog.value = true
}

async function savePost() {
  await admin.savePost()
  if (!admin.error.value) {
    postDialog.value = false
    ElMessage.success('已保存')
  }
}

async function removePost(post) {
  await admin.removePost(post)
  if (!admin.error.value) ElMessage.success('已删除')
}

async function onUpload(file) {
  if (!file) return
  await admin.uploadCover(file)
  if (admin.error.value) ElMessage.error(admin.error.value)
  else ElMessage.success('已上传')
}

onMounted(() => admin.loadUsers(1))
</script>

<style scoped>
.adm {
  min-height: 100vh;
  min-width: 1080px;
  background: #fbf2df;
  font-family: 'Noto Serif CJK SC', 'Songti SC', 'Noto Serif', serif;
  --el-color-primary: #3e2e22;
  --el-text-color-primary: #3e2e22;
  --el-border-color: rgba(62, 46, 34, 0.18);
}

.aside {
  display: flex;
  flex-direction: column;
  border-right: 1px solid rgba(62, 46, 34, 0.14);
  background: #fbf2df;
}

.brand {
  padding: 26px 20px 14px;
}

.brand__mark {
  margin: 0 0 6px;
  font-size: 10px;
  letter-spacing: 0.4em;
  color: rgba(62, 46, 34, 0.45);
}

.brand__title {
  margin: 0;
  font-size: 24px;
  font-weight: 300;
  letter-spacing: 0.14em;
}

.menu {
  border-right: 0;
  background: transparent;
  --el-menu-bg-color: transparent;
  --el-menu-hover-bg-color: rgba(62, 46, 34, 0.05);
  --el-menu-active-color: #3e2e22;
  --el-menu-text-color: rgba(62, 46, 34, 0.62);
}

.aside__foot {
  margin-top: auto;
  padding: 18px 20px 24px;
}

.head {
  display: flex;
  align-items: center;
  gap: 16px;
  height: 58px;
  border-bottom: 1px solid rgba(62, 46, 34, 0.14);
  background: #fdf7ea;
}

.head__title {
  font-size: 15px;
  letter-spacing: 0.2em;
}

.head__err {
  margin-left: auto;
  font-size: 12px;
  color: #8c4a31;
}

.main {
  background: #fbf2df;
}

.bar {
  margin-bottom: 8px;
}

.hint {
  margin: 6px 0 0;
  font-size: 12px;
  color: rgba(62, 46, 34, 0.5);
}

.tag {
  margin-right: 6px;
}

.dlg__name {
  margin: 0;
  font-size: 18px;
  font-weight: 300;
}

.dlg__mail {
  margin: 4px 0 12px;
  font-size: 12px;
  color: rgba(62, 46, 34, 0.5);
}

.cover {
  display: flex;
  gap: 8px;
  width: 100%;
}

.cover__img {
  width: 120px;
  margin-top: 8px;
  border: 1px solid rgba(62, 46, 34, 0.18);
}

/* tag 默认是浅蓝，压回纸墨 */
.adm :deep(.el-tag) {
  --el-tag-bg-color: rgba(62, 46, 34, 0.05);
  --el-tag-border-color: rgba(62, 46, 34, 0.2);
  --el-tag-text-color: rgba(62, 46, 34, 0.72);
  --el-tag-hover-color: #3e2e22;
}

.adm :deep(.el-tag--success) {
  --el-tag-bg-color: rgba(74, 106, 74, 0.1);
  --el-tag-border-color: rgba(74, 106, 74, 0.28);
  --el-tag-text-color: #4a6a4a;
}

.adm :deep(.el-tag--info) {
  --el-tag-bg-color: rgba(62, 46, 34, 0.05);
  --el-tag-border-color: rgba(62, 46, 34, 0.2);
  --el-tag-text-color: rgba(62, 46, 34, 0.55);
}

.adm :deep(.el-menu-item) {
  font-size: 13px;
  letter-spacing: 0.1em;
}

/* tag 默认是浅蓝，压回纸墨 */
.adm :deep(.el-tag) {
  --el-tag-bg-color: rgba(62, 46, 34, 0.05);
  --el-tag-border-color: rgba(62, 46, 34, 0.2);
  --el-tag-text-color: rgba(62, 46, 34, 0.72);
  --el-tag-hover-color: #3e2e22;
}

.adm :deep(.el-tag--success) {
  --el-tag-bg-color: rgba(74, 106, 74, 0.1);
  --el-tag-border-color: rgba(74, 106, 74, 0.28);
  --el-tag-text-color: #4a6a4a;
}

.adm :deep(.el-tag--info) {
  --el-tag-bg-color: rgba(62, 46, 34, 0.05);
  --el-tag-border-color: rgba(62, 46, 34, 0.2);
  --el-tag-text-color: rgba(62, 46, 34, 0.55);
}

.adm :deep(.el-menu-item) {
  font-size: 13px;
  letter-spacing: 0.1em;
}

/* 表格与弹窗压回纸墨 */
.adm :deep(.el-table) {
  --el-table-border-color: rgba(62, 46, 34, 0.14);
  --el-table-header-bg-color: #fdf7ea;
  --el-table-row-hover-bg-color: rgba(62, 46, 34, 0.04);
  background: transparent;
}

.adm :deep(.el-table th.el-table__cell) {
  font-weight: 500;
  letter-spacing: 0.08em;
  color: rgba(62, 46, 34, 0.7);
}

.adm :deep(.el-dialog) {
  background: #fbf2df;
}

.adm :deep(.el-dialog__title) {
  letter-spacing: 0.14em;
}
</style>
