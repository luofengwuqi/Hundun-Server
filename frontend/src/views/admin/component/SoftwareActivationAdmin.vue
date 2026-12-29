<template>
  <div class="activation-page admin-surface">
    <el-card shadow="never">
      <template #header>豪猫的错题本</template>
      <div class="issue-actions">
        <el-button type="primary" :loading="generating" @click="generate">
          {{ issued ? '再生成一个' : '生成激活码' }}
        </el-button>
        <div v-if="issued" class="issued-code" role="status">
          <code>{{ issued.code }}</code>
          <el-button @click="copyCode(issued.code)">复制激活码</el-button>
        </div>
      </div>
      <p v-if="generationError" class="issue-error" role="alert">{{ generationError }}</p>
    </el-card>

    <el-card shadow="never">
      <template #header>已发出的激活码</template>
      <AdminLoadError :message="listError" @retry="loadCodes" />
      <el-table :data="codes.items" row-key="id" v-loading="loading" empty-text="暂无激活码"
        scrollbar-always-on :scrollbar-tabindex="0" size="small" border>
        <el-table-column label="激活码" min-width="230">
          <template #default="{ row }"><code>{{ row.code }}</code></template>
        </el-table-column>
        <el-table-column label="有效状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '有效' : '已停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="激活状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.boundAt ? 'success' : 'info'">{{ row.boundAt ? '已激活' : '未激活' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="激活时间" min-width="165">
          <template #default="{ row }">{{ row.boundAt ? dateTime.format(new Date(row.boundAt)) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="copyCode(row.code)">复制</el-button>
            <el-button link :type="row.enabled ? 'danger' : 'primary'" :loading="changingId === row.id"
              :disabled="changingId !== null || loading" @click="toggleStatus(row)">
              {{ row.enabled ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-if="codes.total > PAGE_SIZE || page > 1" class="code-pagination"
        small layout="prev, pager, next" :current-page="page" :page-size="PAGE_SIZE" :total="codes.total"
        :disabled="loading || changingId !== null" @current-change="loadCodes" />
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createSoftwareActivationCode, listSoftwareActivationCodes, setSoftwareActivationCodeStatus } from '@/api/admin'
import { useAdminQuery } from '@/composables/useAdminQuery'
import AdminLoadError from './AdminLoadError.vue'

const PAGE_SIZE = 20
const dateTime = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const page = ref(1)
const generating = ref(false)
const issued = ref(null)
const generationError = ref('')
const changingId = ref(null)

const { data: codes, loading, error: listError, load } = useAdminQuery(
  (currentPage) => listSoftwareActivationCodes({ page: currentPage, size: PAGE_SIZE }),
  { items: [], total: 0 },
  '暂时取不到激活码列表。',
)

function loadCodes(currentPage = page.value) {
  page.value = currentPage
  return load(currentPage)
}

async function generate() {
  if (generating.value) return
  generationError.value = ''
  generating.value = true
  try {
    const result = await createSoftwareActivationCode()
    if (!result?.code) throw new Error('没有收到激活码，请先刷新列表核对。')
    issued.value = result
    await loadCodes(1)
  } catch (error) {
    generationError.value = error.message || '生成失败，请刷新列表核对。'
  } finally {
    generating.value = false
  }
}

async function copyCode(code) {
  try {
    await navigator.clipboard.writeText(code)
    ElMessage.success('已复制激活码')
  } catch {
    ElMessage.warning('无法访问剪贴板，请选中激活码手动复制。')
  }
}

async function toggleStatus(row) {
  if (changingId.value !== null) return
  changingId.value = row.id
  const enabled = !row.enabled
  try {
    if (!enabled) {
      await ElMessageBox.confirm('停用后服务器会拒绝新的激活请求，已激活的设备仍可离线使用。', '停用激活码', {
        customClass: 'admin-confirm',
        type: 'warning',
        confirmButtonType: 'danger',
        confirmButtonText: '停用',
        cancelButtonText: '取消',
      })
    }
    await setSoftwareActivationCodeStatus(row.id, enabled)
    ElMessage.success(enabled ? '已启用激活码' : '已停用激活码')
    await loadCodes()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message || '更新状态失败，请重试。')
  } finally {
    changingId.value = null
  }
}

onMounted(loadCodes)
</script>

<style scoped>
.activation-page {
  display: grid;
  gap: var(--sp-4);
}

.activation-page :deep(.el-card) {
  min-width: 0;
  border-radius: var(--r-card);
}

.issue-actions,
.issued-code {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-3);
}

.activation-page code {
  user-select: all;
}

.issued-code code {
  font-weight: 700;
  overflow-wrap: anywhere;
}

.issue-error {
  margin-top: var(--sp-3);
  color: var(--c-error);
}

.code-pagination {
  justify-content: center;
  margin-top: var(--sp-3);
}
</style>
