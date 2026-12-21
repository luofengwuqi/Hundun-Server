<template>
  <div class="admin-surface help-settings">
    <p class="text-muted">为每项服务上传一份 HTML 帮助文档，并选择是否在门厅显示「?」。</p>
    <AdminLoadError :message="loadError" @retry="load" />
    <p v-if="loading" role="status" class="text-muted">正在读取服务配置……</p>
    <p v-else-if="!loadError && !rows.length" class="text-muted">暂无服务。请先在「服务管理」中添加服务。</p>
    <ul v-if="rows.length" class="help-settings__list">
      <li v-for="item in rows" :key="item.serviceId" class="help-settings__row">
        <div class="help-settings__details">
          <div class="help-settings__title">
            <h2>{{ item.name }}</h2>
            <span class="mono text-muted">{{ item.code }}</span>
            <el-tag size="small" :type="item.enabled ? 'success' : 'info'">
              {{ item.enabled ? '问号已开启' : item.fileName ? '问号已关闭' : '未配置' }}
            </el-tag>
          </div>
          <p v-if="item.fileName" class="help-settings__filename">{{ item.fileName }}</p>
        </div>
        <el-button plain :aria-label="`配置 ${item.name} 的帮助`" @click="edit(item)">配置</el-button>
      </li>
    </ul>

    <el-dialog
      v-model="dialogOpen"
      class="admin-dialog"
      :title="`帮助配置 · ${selected?.name || ''}`"
      width="520px"
      :close-on-click-modal="!saving"
      :close-on-press-escape="!saving"
      :show-close="!saving"
    >
      <form id="service-help-form" class="help-settings__form" @submit.prevent="save">
        <div class="help-settings__switch">
          <label for="service-help-enabled">显示问号入口</label>
          <el-switch
            id="service-help-enabled"
            v-model="enabled"
            :disabled="saving"
          />
        </div>
        <p class="text-muted">
          {{ selected?.status === 'offline' ? '服务下线期间，用户无法打开帮助页。' : '有权限看到该服务的用户可以阅读。' }}
        </p>

        <label for="service-help-file">HTML 帮助文档</label>
        <p v-if="selected?.fileName" class="help-settings__filename">当前文件：{{ selected.fileName }}</p>
        <input
          id="service-help-file"
          :key="selected?.serviceId"
          ref="fileInput"
          type="file"
          accept=".html,.htm"
          aria-describedby="service-help-file-hint"
          :aria-invalid="fileError ? 'true' : undefined"
          :disabled="saving"
          @change="chooseFile"
        />
        <p id="service-help-file-hint" class="text-muted">
          请选择不超过 2 MiB 的 UTF-8 HTML 文件。支持内联样式、嵌入图片和页内目录。脚本、表单、外链和外部资源会被停用。
        </p>
        <p v-if="fileError || saveError" role="alert" class="help-settings__error">{{ fileError || saveError }}</p>
      </form>
      <template #footer>
        <el-button :disabled="saving" @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="service-help-form" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listServiceHelpSettings, saveServiceHelpSettings } from '@/api/admin'
import { useAdminQuery } from '@/composables/useAdminQuery'
import AdminLoadError from './AdminLoadError.vue'

const MAX_FILE_BYTES = 2 * 1024 * 1024
const { data: rows, loading, error: loadError, load } = useAdminQuery(
  listServiceHelpSettings,
  [],
  '暂时取不到服务帮助配置。',
)
const dialogOpen = ref(false)
const selected = ref(null)
const enabled = ref(false)
const fileInput = ref(null)
const file = ref(null)
const fileError = ref('')
const saveError = ref('')
const saving = ref(false)

function edit(item) {
  selected.value = item
  enabled.value = item.enabled
  file.value = null
  fileError.value = ''
  saveError.value = ''
  dialogOpen.value = true
  void nextTick(() => {
    if (fileInput.value) fileInput.value.value = ''
  })
}

function chooseFile(event) {
  file.value = event.target.files[0] || null
  fileError.value = ''
  saveError.value = ''
  if (!file.value) return
  if (!/\.html?$/i.test(file.value.name)) fileError.value = '请选择 .html 或 .htm 文件。'
  else if (file.value.size === 0) fileError.value = 'HTML 文件不能为空。'
  else if (file.value.size > MAX_FILE_BYTES) fileError.value = 'HTML 文件不能超过 2 MiB。'
}

async function save() {
  if (saving.value || !selected.value) return
  saveError.value = ''
  if (fileError.value || (enabled.value && !file.value && !selected.value.fileName)) {
    if (!fileError.value) saveError.value = '请先选择 HTML 文件，再开启问号入口。'
    fileInput.value?.focus()
    return
  }

  saving.value = true
  try {
    const saved = await saveServiceHelpSettings(selected.value.serviceId, enabled.value, file.value)
    rows.value = rows.value.map((item) => item.serviceId === saved.serviceId ? saved : item)
    dialogOpen.value = false
    ElMessage.success('已保存帮助配置')
  } catch (error) {
    saveError.value = error.message || '没能保存帮助配置，请重试。'
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.help-settings__list {
  margin: var(--sp-4) 0 0;
  padding: 0;
  border-top: 1px solid var(--c-border);
  list-style: none;
}

.help-settings__row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--sp-3);
  padding: var(--sp-3) 0;
  border-bottom: 1px solid var(--c-border);
}

.help-settings__details {
  min-width: 0;
}

.help-settings__title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-2);
}

.help-settings__title h2 {
  font-size: 16px;
  overflow-wrap: anywhere;
}

.help-settings__filename {
  margin-top: var(--sp-1);
  color: var(--c-text-2);
  overflow-wrap: anywhere;
}

.help-settings__form {
  display: grid;
  gap: var(--sp-2);
}

.help-settings__switch {
  display: flex;
  align-items: center;
  gap: var(--sp-3);
}

.help-settings__form label[for='service-help-file'] {
  margin-top: var(--sp-3);
}

.help-settings__form input[type='file'] {
  width: 100%;
  min-width: 0;
}

.help-settings__form input::file-selector-button {
  min-height: var(--touch-target);
  margin-right: var(--sp-2);
  padding: 0 var(--sp-3);
  border: 1px solid var(--c-border);
  border-radius: var(--r-ctl);
  background: var(--c-card);
  color: var(--c-text);
  font: inherit;
  cursor: pointer;
}

.help-settings__error {
  color: var(--c-error);
}
</style>
