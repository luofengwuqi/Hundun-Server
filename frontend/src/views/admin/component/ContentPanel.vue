<template>
  <div class="content-panel">
    <div class="panel-header">
      <p class="panel-subtitle">公告 / 碎碎念 / 日志，三类共用一张表；前台只读已发布</p>
    </div>

    <el-form :inline="true" class="content-filter">
      <el-form-item label="类型">
        <el-select v-model="filter.type" style="width: 130px" clearable placeholder="全部" @change="load">
          <el-option v-for="t in POST_TYPES" :key="t.key" :label="t.label" :value="t.key" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="filter.status" style="width: 130px" clearable placeholder="全部" @change="load">
          <el-option label="已发布" value="published" />
          <el-option label="草稿" value="draft" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="openEditor(null)">新建</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" v-loading="loading" border style="width: 100%">
      <el-table-column label="类型" width="100">
        <template #default="{ row }">{{ typeLabel(row.type) }}</template>
      </el-table-column>
      <el-table-column label="标题 / 摘要" min-width="260">
        <template #default="{ row }">{{ row.title || row.content.slice(0, 40) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" effect="light" :type="row.status === 'draft' ? 'info' : 'success'">
            {{ row.status === 'draft' ? '草稿' : '已发布' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="置顶" width="80" align="center">
        <template #default="{ row }">{{ row.pinned ? '是' : '' }}</template>
      </el-table-column>
      <el-table-column label="时间" width="130" align="center">
        <template #default="{ row }">{{ fmtDate(row.publishedAt || row.updatedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEditor(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialog" :title="form.id ? '编辑内容' : '新建内容'" width="620px">
      <el-form label-width="70px">
        <el-form-item label="类型">
          <el-select v-model="form.type" :disabled="!!form.id" style="width: 160px">
            <el-option v-for="t in POST_TYPES" :key="t.key" :label="t.label" :value="t.key" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.type !== 'THOUGHT'" label="标题">
          <el-input v-model="form.title" maxlength="120" />
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="form.content" type="textarea" :rows="7" />
        </el-form-item>
        <el-form-item label="配图">
          <div class="cover-row">
            <el-input v-model="form.coverUrl" placeholder="上传后自动填入" readonly />
            <el-button @click="fileInput?.click()">上传</el-button>
            <input
              ref="fileInput"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              hidden
              @change="onUpload($event.target.files[0])"
            />
          </div>
          <img v-if="form.coverUrl" :src="form.coverUrl" class="cover-img" alt="" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="published">已发布</el-radio>
            <el-radio value="draft">草稿</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.type === 'ANNOUNCEMENT'" label="置顶">
          <el-switch v-model="form.pinned" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createPost, deletePost, listPosts, updatePost, uploadImage } from '@/api/admin'
import { POST_TYPES } from '@/composables/useAdmin'

/* 老项目没有内容管理页（ComingSoon），这页沿用 OperationPanel 的页面外壳 */
const rows = ref([])
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const fileInput = ref(null)
const filter = reactive({ type: '', status: '' })
const form = reactive({
  id: null,
  type: 'ANNOUNCEMENT',
  title: '',
  content: '',
  coverUrl: '',
  pinned: false,
  status: 'published',
})

const typeLabel = (key) => POST_TYPES.find((t) => t.key === key)?.label || key
const fmtDate = (value) => (value ? String(value).slice(0, 10) : '—')

async function load() {
  loading.value = true
  try {
    const data = await listPosts({
      page: 1,
      size: 30,
      type: filter.type || undefined,
      status: filter.status || undefined,
    })
    rows.value = data.items
  } finally {
    loading.value = false
  }
}

function openEditor(post) {
  Object.assign(form, {
    id: post?.id ?? null,
    type: post?.type ?? 'ANNOUNCEMENT',
    title: post?.title ?? '',
    content: post?.content ?? '',
    coverUrl: post?.coverUrl ?? '',
    pinned: post?.pinned === 1,
    status: post?.status ?? 'published',
  })
  dialog.value = true
}

async function save() {
  saving.value = true
  try {
    const body = {
      type: form.type,
      title: form.type === 'THOUGHT' ? null : form.title || null,
      content: form.content,
      coverUrl: form.coverUrl || null,
      pinned: form.type === 'ANNOUNCEMENT' && form.pinned ? 1 : 0,
      status: form.status,
    }
    if (form.id) await updatePost(form.id, body)
    else await createPost(body)
    ElMessage.success('已保存')
    dialog.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function remove(post) {
  try {
    await deletePost(post.id)
    ElMessage.success('已删除')
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  }
}

async function onUpload(file) {
  if (!file) return
  try {
    form.coverUrl = await uploadImage(file)
    ElMessage.success('已上传')
  } catch (error) {
    ElMessage.error(error.message)
  }
}

onMounted(load)
</script>

<style scoped lang="less">
.content-panel {
  padding: 24px;
  min-height: 100%;
  background: linear-gradient(135deg, #fffbf8 0%, #fff8e8 100%);
}

.panel-header {
  margin-bottom: 18px;
}

.panel-subtitle {
  margin: 0;
  font-size: 13px;
  color: #8a7a6a;
}

.cover-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

.cover-img {
  width: 120px;
  margin-top: 8px;
  border: 1px solid rgba(62, 46, 34, 0.16);
}
</style>
