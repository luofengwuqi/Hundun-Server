<template>
  <div class="activation-page admin-surface">
    <el-card shadow="never">
      <template #header>豪猫的错题本</template>
      <div class="issue-actions">
        <el-button :type="isMobile && issued ? 'default' : 'primary'" :loading="generating"
          :disabled="changingId !== null" @click="generate">
          {{ issued ? '再生成一个' : '生成激活码' }}
        </el-button>
        <div v-if="issued" class="issued-code" role="status">
          <code>{{ issued.code }}</code>
          <el-button :type="isMobile ? 'primary' : 'default'" @click="copyCode(issued.code)">复制激活码</el-button>
        </div>
      </div>
      <p v-if="generationError" class="issue-error" role="alert">{{ generationError }}</p>
    </el-card>

    <el-card shadow="never">
      <template #header><span ref="listHeading" tabindex="-1">已发出的激活码</span></template>
      <AdminLoadError :message="listError" @retry="loadCodes" />
      <div v-if="isMobile" class="code-list" v-loading="loading" :aria-busy="loading">
        <p v-if="!loading && !listError && !codes.items.length" class="empty">暂无激活码</p>
        <ul v-if="!listError">
          <li v-for="row in codes.items" :key="row.id" class="code-record">
            <code>{{ row.code }}</code>
            <div class="code-status">
              <el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '有效' : '已停用' }}</el-tag>
              <span>{{ row.boundAt ? '已激活' : '未激活' }}</span>
              <time v-if="row.boundAt" :datetime="row.boundAt">{{ dateTime.format(new Date(row.boundAt)) }}</time>
            </div>
            <div class="code-actions">
              <el-button @click="copyCode(row.code)">复制</el-button>
              <el-button :type="row.enabled ? 'danger' : 'primary'" plain :loading="changingId === row.id"
                :disabled="changingId !== null || loading || generating" @click="toggleStatus(row)">
                {{ row.enabled ? '停用' : '启用' }}
              </el-button>
            </div>
          </li>
        </ul>
      </div>
      <el-table v-else :data="listError ? [] : codes.items" row-key="id" v-loading="loading"
        :empty-text="listError ? '列表加载失败' : '暂无激活码'"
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
              :disabled="changingId !== null || loading || generating" @click="toggleStatus(row)">
              {{ row.enabled ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-if="codes.total > PAGE_SIZE || page > 1" class="code-pagination"
        small :layout="isMobile ? 'prev, slot, next' : 'prev, pager, next'" :current-page="page"
        :page-size="PAGE_SIZE" :total="codes.total" :disabled="loading || changingId !== null || generating"
        @current-change="changePage">
        <span class="page-number">{{ page }} / {{ Math.ceil(codes.total / PAGE_SIZE) }}</span>
      </el-pagination>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createSoftwareActivationCode, listSoftwareActivationCodes, setSoftwareActivationCodeStatus } from '@/api/admin'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { useViewport } from '@/composables/useViewport'
import AdminLoadError from './AdminLoadError.vue'

const PAGE_SIZE = 20
const { isMobile } = useViewport()
const listHeading = ref(null)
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

async function changePage(currentPage) {
  await loadCodes(currentPage)
  if (isMobile.value) listHeading.value?.scrollIntoView({ block: 'start' })
}

async function generate() {
  if (generating.value || changingId.value !== null) return
  generationError.value = ''
  generating.value = true
  try {
    const result = await createSoftwareActivationCode()
    if (!result?.code) throw new Error('没有收到激活码，请先刷新列表核对。')
    issued.value = result
    await loadCodes(1)
  } catch (error) {
    issued.value = null
    generationError.value = error.network ? '发码结果未确认，请先核对下方列表。' : error.message || '生成失败，请刷新列表核对。'
    if (error.network) await loadCodes(1)
  } finally {
    generating.value = false
  }
}

async function copyCode(code) {
  try {
    await navigator.clipboard.writeText(code)
    ElMessage.success({ message: '已复制激活码', grouping: true, duration: 1600 })
  } catch {
    ElMessage.warning(isMobile.value ? '请长按激活码，选择「复制」。' : '无法访问剪贴板，请选中激活码手动复制。')
  }
}

async function toggleStatus(row) {
  if (changingId.value !== null || loading.value || generating.value || listError.value) return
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
    if (!enabled && issued.value?.id === row.id) issued.value = null
    ElMessage.success(enabled ? '已启用激活码' : '已停用激活码')
    await loadCodes()
  } catch (error) {
    if (error.network) {
      if (issued.value?.id === row.id) issued.value = null
      ElMessage.warning('更新结果未确认，请核对最新状态。')
      await loadCodes()
    } else if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '更新状态失败，请重试。')
    }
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
  font-family: var(--font-mono);
  user-select: all;
  overflow-wrap: anywhere;
}

.issued-code code {
  font-weight: 700;
}

.issue-error {
  margin-top: var(--sp-3);
  color: var(--c-error);
}

.code-pagination {
  justify-content: center;
  margin-top: var(--sp-3);
}

@media (max-width: 899px) {
  .activation-page {
    padding: 0;
    gap: var(--sp-3);
    background: transparent;
  }

  .activation-page :deep(.el-card) {
    --el-card-padding: var(--sp-4);
    --el-card-bg-color: var(--c-card);
    --el-card-border-color: var(--c-border);
    color: var(--c-text);
  }

  .activation-page :deep(.el-card__header) {
    font-size: 17px;
    font-weight: 600;
  }

  .activation-page .el-button {
    border-radius: var(--r-ctl);
    font-size: 15px;
  }

  .issue-actions .el-button--primary {
    --el-button-bg-color: var(--c-primary);
    --el-button-border-color: var(--c-primary);
    --el-button-hover-bg-color: var(--c-primary-deep);
    --el-button-hover-border-color: var(--c-primary-deep);
  }

  .issue-actions,
  .issued-code,
  .code-record,
  .code-actions {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: var(--sp-2);
  }

  .issued-code {
    padding-top: var(--sp-2);
    text-align: center;
  }

  .activation-page code {
    font-size: clamp(15px, 4.4vw, 18px);
    font-weight: 600;
    line-height: 1.5;
  }

  .code-list ul {
    margin: 0;
    padding: 0;
  }

  .code-list[aria-busy="true"] {
    min-height: var(--touch-target);
  }

  .code-record + .code-record {
    margin-top: var(--sp-4);
    padding-top: var(--sp-4);
    border-top: 1px solid var(--c-border);
  }

  .code-status {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
    color: var(--c-text-2);
    font-size: 14px;
  }

  .code-actions {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .code-actions .el-button {
    margin: 0;
  }

  .code-actions .is-plain:not(:disabled) {
    color: var(--c-primary-deep);
    background: var(--c-primary-soft);
    border-color: var(--c-border);
  }

  .code-status .el-tag {
    color: var(--c-text-2);
  }

  .code-status .el-tag--success,
  .code-actions .el-button--primary:not(:disabled) {
    color: var(--cat-o-text);
    background: var(--cat-o-bg);
    border-color: var(--cat-o-border);
  }

  .empty,
  .page-number {
    padding: var(--sp-3);
    text-align: center;
    color: var(--c-text-2);
  }
}
</style>
