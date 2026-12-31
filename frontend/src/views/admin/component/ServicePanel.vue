<template>
  <div class="admin-surface">
    <div class="panel-header">
      <h2 class="panel-title">服务管理</h2>
      <el-button type="primary" @click="openForm()">新增服务</el-button>
    </div>

    <AdminLoadError :message="loadError" @retry="load" />
    <el-table :data="rows" v-loading="loading" empty-text="暂无服务" scrollbar-always-on :scrollbar-tabindex="0" border>
      <el-table-column prop="code" label="编码" width="76" />
      <el-table-column label="名称" min-width="150">
        <template #default="{ row }">
          <span class="service-name">
            <component :is="serviceIcon(row.icon)" v-if="serviceIcon(row.icon)" aria-hidden="true" />
            {{ row.name }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="150" show-overflow-tooltip />
      <el-table-column label="入口" min-width="210" show-overflow-tooltip>
        <template #default="{ row }">
          <span class="entry-type">{{ SERVICE_ENTRY_LABELS[row.entryType] }}</span>
          <span class="url">{{ row.url }}</span>
        </template>
      </el-table-column>
      <el-table-column label="注册开放范围" min-width="135" show-overflow-tooltip>
        <template #default="{ row }">{{ scopeLabel(row) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="94" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="STATUSES[row.status]?.tone">{{ STATUSES[row.status]?.label }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="70" align="center" />
      <el-table-column label="操作" width="76" fixed="right" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="openForm(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="dialogOpen"
      class="admin-dialog"
      :title="form.id ? `编辑 ${form.code}` : '新增服务'"
      width="600px"
      :close-on-click-modal="!saving"
      :close-on-press-escape="!saving"
      :show-close="!saving"
    >
      <el-form label-position="top" @submit.prevent="save">
        <p v-if="saveError" class="field-error" role="alert">{{ saveError }}</p>
        <div class="form-grid">
          <el-form-item label="名称" required>
            <el-input v-model="form.name" maxlength="64" />
          </el-form-item>
          <el-form-item label="分类" required>
            <el-select v-model="form.category" :disabled="Boolean(form.id)" @change="changeCategory">
              <el-option v-for="(category, key) in CATEGORIES" :key="key" :label="category.label" :value="key" />
            </el-select>
          </el-form-item>

          <el-form-item label="入口类型" required>
            <el-select v-model="form.entryType" :disabled="fixedRoute" @change="form.url = ''">
              <el-option v-for="(label, key) in SERVICE_ENTRY_LABELS" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.entryType === 'INTERNAL'" label="站内路由" required>
            <el-select v-model="form.url" :disabled="fixedRoute" placeholder="选择已上线的站内页面">
              <el-option v-for="route in internalRoutes" :key="route.path" :label="`${route.meta.title} · ${route.path}`" :value="route.path" />
            </el-select>
          </el-form-item>
          <el-form-item v-else label="外部 URL" required>
            <el-input v-model="form.url" maxlength="512" placeholder="https://…" />
          </el-form-item>
          <el-form-item v-if="form.entryType === 'EXTERNAL'" label="内网地址（选填）">
            <el-input v-model="form.lanUrl" maxlength="512" placeholder="如 http://192.168.0.119:3426/" />
            <p class="field-hint">从内网入口访问主站时优先打开此地址；留空沿用上方地址。</p>
          </el-form-item>

          <el-form-item label="图标">
            <el-select v-model="form.icon" placeholder="分类字母">
              <el-option v-for="icon in SERVICE_ICONS" :key="icon.value" :label="icon.label" :value="icon.value">
                <span class="service-name">
                  <component :is="icon.component" v-if="icon.component" aria-hidden="true" />
                  {{ icon.label }}
                </span>
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="排序">
            <el-input-number v-model="form.sortOrder" :min="0" :max="9999" :step="1" />
          </el-form-item>
        </div>

        <el-form-item label="描述">
          <el-input v-model="form.description" maxlength="255" />
        </el-form-item>
        <el-form-item label="注册开放范围">
          <p v-if="form.adminOnly" class="field-hint">仅管理员</p>
          <template v-else>
            <el-select v-model="form.visibleIdentities" multiple clearable :placeholder="CATEGORIES[form.category].scope">
              <el-option v-for="identity in IDENTITY_ORDER" :key="identity" :label="identityLabel(identity)" :value="identity" />
            </el-select>
            <p class="field-hint">只在注册时发放服务。留空使用分类默认范围。</p>
          </template>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status">
            <el-option
              v-for="(status, key) in STATUSES"
              :key="key"
              :label="status.label"
              :value="key"
              :disabled="form.code === 'A2' && key === 'offline'"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ form.id ? '保存' : '创建' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { createService, listServices, updateService } from '@/api/admin'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { identityLabel, IDENTITY_ORDER } from '@/utils/labels'
import { SERVICE_ENTRY_LABELS, SERVICE_ICONS, serviceIcon } from '@/utils/serviceEntries'
import AdminLoadError from './AdminLoadError.vue'

const CATEGORIES = {
  A: { label: 'A 管理', scope: '管理员' },
  S: { label: 'S 服务器', scope: '管理员、工程师' },
  O: { label: 'O 公开', scope: '管理员、游客' },
  F: { label: 'F 朋友', scope: '管理员、朋友' },
}

const STATUSES = {
  preparing: { label: '筹备中', tone: 'warning' },
  online: { label: '上线', tone: 'success' },
  offline: { label: '下线', tone: 'info' },
}

const router = useRouter()
const { data: rows, loading, error: loadError, load } = useAdminQuery(listServices, [], '暂时取不到服务列表。')
const saving = ref(false)
const saveError = ref('')
const dialogOpen = ref(false)
const form = reactive({
  id: null,
  code: '',
  category: 'F',
  name: '',
  entryType: 'EXTERNAL',
  url: '',
  lanUrl: '',
  description: '',
  icon: '',
  visibleIdentities: [],
  adminOnly: false,
  status: 'preparing',
  sortOrder: 0,
})

const fixedRoute = computed(() => ['A2', 'A3'].includes(form.code))
const internalRoutes = computed(() => router.getRoutes().filter((route) =>
  route.meta.serviceEntry && (!(route.meta.adminOnly || route.meta.permissionService) || form.category === 'A'),
))

function scopeLabel(row) {
  if (row.adminOnly) return '仅管理员'
  if (!row.visibleIdentities?.length) return CATEGORIES[row.category]?.scope
  return [...new Set(['ADMIN', ...row.visibleIdentities])].map(identityLabel).join('、')
}

function openForm(row) {
  saveError.value = ''
  Object.assign(form, {
    id: row?.id ?? null,
    code: row?.code ?? '',
    category: row?.category ?? 'F',
    name: row?.name ?? '',
    entryType: row?.entryType ?? 'EXTERNAL',
    url: row?.url ?? '',
    lanUrl: row?.lanUrl ?? '',
    description: row?.description ?? '',
    icon: row?.icon ?? '',
    visibleIdentities: [...(row?.visibleIdentities ?? [])],
    adminOnly: row?.adminOnly ?? false,
    status: row?.status ?? 'preparing',
    sortOrder: row?.sortOrder ?? Math.min(
      9999, rows.value.reduce((max, service) => Math.max(max, service.sortOrder || 0), 0) + 10,
    ),
  })
  dialogOpen.value = true
}

function changeCategory() {
  if (form.entryType === 'INTERNAL' && !internalRoutes.value.some((route) => route.path === form.url)) {
    form.url = ''
  }
}

async function save() {
  if (saving.value) return
  saveError.value = ''
  if (!form.name.trim() || !form.url.trim()) {
    saveError.value = '请填写名称并选择或填写入口地址。'
    return
  }
  saving.value = true
  const { id, category, name, entryType, url, lanUrl, description, icon, visibleIdentities, status, sortOrder } = form
  const payload = { name, entryType, url, lanUrl: entryType === 'EXTERNAL' ? lanUrl : '', description, icon, visibleIdentities, status, sortOrder }
  try {
    if (id) await updateService(id, payload)
    else await createService({ ...payload, category })
    ElMessage.success(id ? '已保存' : '已创建')
    dialogOpen.value = false
    await load()
  } catch (error) {
    saveError.value = error.message || '没能保存服务，请重试。'
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

.panel-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: #3e2e22;
}

.service-name {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.service-name svg {
  width: 15px;
  height: 15px;
  flex-shrink: 0;
}

.entry-type {
  display: block;
  font-weight: 600;
}

.url {
  font: 12px ui-monospace, monospace;
  color: #6d5c4c;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 16px;
}

@media (max-width: 480px) {
  .form-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.field-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: #6d5c4c;
}
</style>
