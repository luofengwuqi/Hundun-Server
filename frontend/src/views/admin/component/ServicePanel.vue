<template>
  <div class="service-panel">
    <div class="panel-header">
      <h1 class="panel-title">服务</h1>
      <p class="panel-subtitle">
        编码按分类自动生成；分类锁定，改分类请新建一条再下线旧的
      </p>
      <el-button type="primary" class="add-btn" @click="openCreate">新增服务</el-button>
    </div>

    <el-table :data="rows" v-loading="loading" border style="width: 100%">
      <el-table-column label="编码" width="90">
        <template #default="{ row }"><span class="mono">{{ row.code }}</span></template>
      </el-table-column>
      <el-table-column prop="name" label="名称" min-width="150" />
      <el-table-column label="描述" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">{{ row.description || '—' }}</template>
      </el-table-column>
      <el-table-column label="地址" min-width="220" show-overflow-tooltip>
        <template #default="{ row }"><span class="mono url">{{ row.url }}</span></template>
      </el-table-column>
      <el-table-column label="状态" width="110" align="center">
        <template #default="{ row }">
          <el-tag size="small" effect="light" :type="statusTone(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="80" align="center" />
      <el-table-column label="操作" width="100" fixed="right" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 新增：先选分类，编码由后端生成 -->
    <el-dialog v-model="createOpen" title="新增服务" width="520px">
      <el-form label-width="76px">
        <el-form-item label="分类">
          <el-radio-group v-model="createForm.category">
            <el-radio v-for="c in CATEGORIES" :key="c.key" :value="c.key">{{ c.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <p class="dialog-hint">
          编码会是 <span class="mono">{{ nextCode }}</span>，由系统按该类最大编号 +1 生成，之后不可改
        </p>
        <el-form-item label="名称">
          <el-input v-model="createForm.name" maxlength="64" placeholder="给用户看的名字" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="createForm.description" maxlength="255" placeholder="一句话说明（可空）" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="createForm.url" maxlength="512" placeholder="https://… 或站内 /path" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="createForm.sortOrder" :min="0" :max="9999" />
          <span class="dialog-hint inline">数字越小越靠前</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <!-- 编辑：编码与分类只读 -->
    <el-dialog v-model="editOpen" :title="`编辑 ${editForm.code}`" width="520px">
      <el-form label-width="76px">
        <el-form-item label="编码">
          <el-input :model-value="editForm.code" disabled />
        </el-form-item>
        <el-form-item label="分类">
          <el-input :model-value="categoryLabel(editForm.category)" disabled />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="editForm.name" maxlength="64" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="editForm.description" maxlength="255" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="editForm.url" maxlength="512" :disabled="editForm.code === 'A2'" />
          <span v-if="editForm.code === 'A2'" class="dialog-hint">后台入口，地址锁定为 /admin</span>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="editForm.status" style="width: 160px">
            <el-option label="上线" value="online" />
            <el-option label="筹备中" value="preparing" />
            <el-option
              label="下线"
              value="offline"
              :disabled="editForm.category === 'A'"
            />
          </el-select>
          <span v-if="editForm.category === 'A'" class="dialog-hint">A 类不允许下线</span>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="editForm.sortOrder" :min="0" :max="9999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createService, listServices, updateService } from '@/api/admin'

const CATEGORIES = [
  { key: 'A', label: 'A 管理' },
  { key: 'S', label: 'S 服务器' },
  { key: 'O', label: 'O 公开' },
  { key: 'F', label: 'F 朋友' },
]

const rows = ref([])
const loading = ref(false)
const saving = ref(false)
const createOpen = ref(false)
const editOpen = ref(false)

const createForm = reactive({ category: 'F', name: '', description: '', url: '', sortOrder: 0 })
const editForm = reactive({ id: 0, code: '', category: '', name: '', description: '', url: '', status: 'online', sortOrder: 0 })

const statusLabel = (v) => ({ online: '上线', preparing: '筹备中', offline: '下线' }[v] || v)
const statusTone = (v) => ({ online: 'success', preparing: 'warning', offline: 'info' }[v] || 'info')
const categoryLabel = (key) => CATEGORIES.find((c) => c.key === key)?.label || key

/** 预演后端规则：该类最大编号 +1，不补洞 */
const nextCode = computed(() => {
  const same = rows.value.filter((r) => r.category === createForm.category)
  const max = same.reduce((acc, r) => {
    const n = parseInt(String(r.code).slice(1), 10)
    return Number.isFinite(n) ? Math.max(acc, n) : acc
  }, 0)
  return createForm.category + (max + 1)
})

async function load() {
  loading.value = true
  try {
    rows.value = await listServices()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(createForm, {
    category: 'F',
    name: '',
    description: '',
    url: '',
    sortOrder: (rows.value.reduce((a, r) => Math.max(a, r.sortOrder || 0), 0) || 0) + 10,
  })
  createOpen.value = true
}

async function submitCreate() {
  saving.value = true
  try {
    await createService({ ...createForm, description: createForm.description || null })
    ElMessage.success('已创建，状态为「筹备中」')
    createOpen.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function openEdit(row) {
  Object.assign(editForm, {
    id: row.id,
    code: row.code,
    category: row.category,
    name: row.name,
    description: row.description || '',
    url: row.url,
    status: row.status,
    sortOrder: row.sortOrder,
  })
  editOpen.value = true
}

async function submitEdit() {
  saving.value = true
  try {
    await updateService(editForm.id, {
      name: editForm.name,
      description: editForm.description || null,
      url: editForm.url,
      status: editForm.status,
      sortOrder: editForm.sortOrder,
    })
    ElMessage.success('已保存')
    editOpen.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped lang="less">
.service-panel {
  padding: 20px 24px 40px;
  min-height: 100%;
  background: linear-gradient(135deg, #fffbf8 0%, #fff8e8 100%);
}

.panel-header {
  position: relative;
  margin-bottom: 18px;
}

.panel-title {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 600;
  color: #3e2e22;
}

.panel-subtitle {
  margin: 0;
  font-size: 13px;
  color: #8a7a6a;
}

.add-btn {
  position: absolute;
  right: 0;
  top: 2px;
}

.mono {
  font-family: 'JetBrains Mono', 'SF Mono', Consolas, monospace;
  letter-spacing: 0.06em;
}

.url {
  font-size: 12px;
  color: #6d5c4c;
}

.dialog-hint {
  margin: 0 0 12px;
  font-size: 12px;
  color: #a39484;
}

.dialog-hint.inline {
  margin-left: 10px;
}
</style>
