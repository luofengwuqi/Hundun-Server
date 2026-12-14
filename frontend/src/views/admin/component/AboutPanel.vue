<template>
  <div class="about-panel">
    <div class="panel-header">
      <h1 class="panel-title">关于页</h1>
      <p class="panel-subtitle">
        荣誉 / 作品 / 外链三段内容，改动保存后公开屏即刻跟着变；隐藏项仅对游客不可见
      </p>
    </div>

    <section v-for="section in SECTIONS" :key="section.kind" class="section">
      <div class="section-head">
        <div>
          <h2 class="section-title">{{ section.label }}</h2>
          <p class="section-hint">{{ section.hint }}</p>
        </div>
        <el-button type="primary" size="small" @click="openCreate(section)">新增</el-button>
      </div>

      <el-table :data="rows[section.kind]" v-loading="loading[section.kind]" border style="width: 100%" size="small">
        <el-table-column prop="sortOrder" label="排序" width="70" align="center">
          <template #default="{ row }"><span class="mono">{{ row.sortOrder }}</span></template>
        </el-table-column>

        <!-- 荣誉：年份 + 内容 -->
        <template v-if="section.kind === 'honors'">
          <el-table-column prop="year" label="年份" width="80" />
          <el-table-column prop="text" label="内容" min-width="280" show-overflow-tooltip />
        </template>

        <!-- 作品：名称 + 标签 + 描述 + 地址 -->
        <template v-else-if="section.kind === 'works'">
          <el-table-column prop="name" label="名称" min-width="130" />
          <el-table-column label="标签" width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ row.tag || '—' }}</template>
          </el-table-column>
          <el-table-column label="描述" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">{{ row.description || '—' }}</template>
          </el-table-column>
          <el-table-column label="地址" min-width="200" show-overflow-tooltip>
            <template #default="{ row }"><span class="mono url">{{ row.href }}</span></template>
          </el-table-column>
        </template>

        <!-- 外链：标题 + 图标路径 + 地址 -->
        <template v-else>
          <el-table-column prop="title" label="标题" width="110" />
          <el-table-column prop="alt" label="图片说明" width="110" />
          <el-table-column label="图标路径" min-width="170" show-overflow-tooltip>
            <template #default="{ row }"><span class="mono url">{{ row.iconUrl }}</span></template>
          </el-table-column>
          <el-table-column label="地址" min-width="200" show-overflow-tooltip>
            <template #default="{ row }"><span class="mono url">{{ row.href }}</span></template>
          </el-table-column>
        </template>

        <el-table-column label="显示" width="72" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.visible === 1"
              size="small"
              @change="(value) => toggleVisible(section.kind, row, value)"
            />
          </template>
        </el-table-column>

        <el-table-column label="操作" width="180" fixed="right" align="center">
          <template #default="{ row, $index }">
            <el-button link type="primary" :disabled="$index === 0" @click="move(section.kind, row, -1)">上移</el-button>
            <el-button link type="primary" :disabled="$index === rows[section.kind].length - 1" @click="move(section.kind, row, 1)">下移</el-button>
            <el-button link type="primary" @click="openEdit(section.kind, row)">编辑</el-button>
            <el-button link type="danger" @click="remove(section.kind, row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty><span class="empty">暂无内容，点「新增」添加一条</span></template>
      </el-table>
    </section>

    <!-- 新增 / 编辑共用弹窗，字段按 kind 显示 -->
    <el-dialog v-model="dialogOpen" :title="`${dialogTitle} · ${currentSection?.label}`" width="560px">
      <el-form label-width="84px">
        <template v-if="dialogKind === 'honors'">
          <el-form-item label="年份">
            <el-input v-model="form.year" maxlength="16" placeholder="如 2026" />
          </el-form-item>
          <el-form-item label="内容">
            <el-input v-model="form.text" maxlength="255" placeholder="荣誉描述" />
          </el-form-item>
        </template>

        <template v-else-if="dialogKind === 'works'">
          <el-form-item label="名称">
            <el-input v-model="form.name" maxlength="64" placeholder="作品名" />
          </el-form-item>
          <el-form-item label="标签">
            <el-input v-model="form.tag" maxlength="64" placeholder="可空，如 Electron 28 + Vue 3" />
          </el-form-item>
          <el-form-item label="描述">
            <el-input v-model="form.description" type="textarea" :rows="3" maxlength="1024" placeholder="可空，一句话说明" />
          </el-form-item>
          <el-form-item label="地址">
            <el-input v-model="form.href" maxlength="512" placeholder="https://… 或 /path" />
          </el-form-item>
        </template>

        <template v-else>
          <el-form-item label="标题">
            <el-input v-model="form.title" maxlength="64" placeholder="如 GitHub" />
          </el-form-item>
          <el-form-item label="图片说明">
            <el-input v-model="form.alt" maxlength="64" placeholder="图片的 alt 文本" />
          </el-form-item>
          <el-form-item label="图标路径">
            <el-input v-model="form.iconUrl" maxlength="512" placeholder="/logos/github.svg 或完整 URL" />
          </el-form-item>
          <el-form-item label="地址">
            <el-input v-model="form.href" maxlength="512" placeholder="https://… 或 /path" />
          </el-form-item>
        </template>

        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" />
          <span class="dialog-hint inline">数字越小越靠前</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDialog">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createAbout, deleteAbout, listAbout, patchAbout, updateAbout } from '@/api/aboutAdmin'

const SECTIONS = [
  { kind: 'honors', label: '荣誉', hint: '按年份与内容展示在关于屏左栏' },
  { kind: 'works', label: '做过的事', hint: '作品列表，整条可点击跳转' },
  { kind: 'socials', label: '在别处找到我', hint: '三个圆形图标链接，图标走本地 /logos/' },
]

const rows = reactive({ honors: [], works: [], socials: [] })
const loading = reactive({ honors: false, works: false, socials: false })
const saving = ref(false)
const dialogOpen = ref(false)
const dialogKind = ref('honors')
const currentSection = ref(null)
const editingId = ref(null)

const emptyForm = () => ({
  year: '', text: '', name: '', tag: '', href: '', description: '',
  title: '', alt: '', iconUrl: '', sortOrder: 0,
})
const form = reactive(emptyForm())

const dialogTitle = ref('新增')

async function load(kind) {
  loading[kind] = true
  try {
    rows[kind] = (await listAbout(kind)) || []
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading[kind] = false
  }
}

function nextOrder(kind) {
  const max = rows[kind].reduce((acc, r) => Math.max(acc, r.sortOrder || 0), 0)
  return max + 10
}

function openCreate(section) {
  dialogKind.value = section.kind
  currentSection.value = section
  editingId.value = null
  dialogTitle.value = '新增'
  Object.assign(form, emptyForm(), { sortOrder: nextOrder(section.kind) })
  dialogOpen.value = true
}

function openEdit(kind, row) {
  dialogKind.value = kind
  currentSection.value = SECTIONS.find((s) => s.kind === kind)
  editingId.value = row.id
  dialogTitle.value = '编辑'
  Object.assign(form, emptyForm(), {
    year: row.year || '',
    text: row.text || '',
    name: row.name || '',
    tag: row.tag || '',
    href: row.href || '',
    description: row.description || '',
    title: row.title || '',
    alt: row.alt || '',
    iconUrl: row.iconUrl || '',
    sortOrder: row.sortOrder ?? 0,
  })
  dialogOpen.value = true
}

function payloadFor(kind) {
  const common = { sortOrder: form.sortOrder }
  if (kind === 'honors') return { ...common, year: form.year.trim(), text: form.text.trim() }
  if (kind === 'works') return {
    ...common,
    name: form.name.trim(),
    tag: form.tag.trim() || null,
    href: form.href.trim(),
    description: form.description.trim() || null,
  }
  return {
    ...common,
    title: form.title.trim(),
    alt: form.alt.trim(),
    iconUrl: form.iconUrl.trim(),
    href: form.href.trim(),
  }
}

async function submitDialog() {
  saving.value = true
  try {
    const kind = dialogKind.value
    const payload = payloadFor(kind)
    if (editingId.value == null) {
      await createAbout(kind, payload)
      ElMessage.success('已新增')
    } else {
      await updateAbout(kind, editingId.value, payload)
      ElMessage.success('已保存')
    }
    dialogOpen.value = false
    await load(kind)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function toggleVisible(kind, row, value) {
  try {
    await patchAbout(kind, row.id, { visible: value ? 1 : 0 })
    row.visible = value ? 1 : 0
  } catch (error) {
    ElMessage.error(error.message)
  }
}

/**
 * 上移 / 下移：把当前行与目标行的 sort_order 互换。
 * 若两行排序值相同（编辑后可能出现），改为按相邻序号重排整个列表，确保位置真的变化。
 */
async function move(kind, row, delta) {
  const list = rows[kind]
  const index = list.findIndex((r) => r.id === row.id)
  const target = index + delta
  if (index < 0 || target < 0 || target >= list.length) return
  const other = list[target]
  try {
    if (row.sortOrder !== other.sortOrder) {
      await Promise.all([
        patchAbout(kind, row.id, { sortOrder: other.sortOrder }),
        patchAbout(kind, other.id, { sortOrder: row.sortOrder }),
      ])
    } else {
      // 排序值相同：用当前顺序重排为 10/20/30…，并把目标行换到前面
      const ordered = [...list]
      ;[ordered[index], ordered[target]] = [ordered[target], ordered[index]]
      await Promise.all(ordered.map((item, i) => patchAbout(kind, item.id, { sortOrder: (i + 1) * 10 })))
    }
    await load(kind)
  } catch (error) {
    ElMessage.error(error.message)
  }
}

async function remove(kind, row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.name || row.title || row.text}」？此操作不可撤销。`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await deleteAbout(kind, row.id)
    ElMessage.success('已删除')
    await load(kind)
  } catch (error) {
    ElMessage.error(error.message)
  }
}

onMounted(() => SECTIONS.forEach((s) => load(s.kind)))
</script>

<style scoped lang="less">
.about-panel {
  padding: 20px 24px 40px;
  min-height: 100%;
  box-sizing: border-box;
  background: linear-gradient(135deg, #fffbf8 0%, #fff8e8 100%);
}

.panel-header {
  margin-bottom: 22px;
}

.panel-title {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 600;
  color: #3e2e22;
  letter-spacing: 0.04em;
}

.panel-subtitle {
  margin: 0;
  font-size: 13px;
  color: #a39484;
  line-height: 1.6;
}

.section {
  margin-bottom: 28px;
  padding: 18px 20px 20px;
  background: #fffdf9;
  border: 1px solid rgba(195, 39, 43, 0.08);
  border-radius: 16px;
  box-shadow: 0 2px 10px rgba(255, 167, 103, 0.1);
}

.section-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.section-title {
  margin: 0 0 4px;
  font-size: 16px;
  font-weight: 600;
  color: #5a4a42;
}

.section-hint {
  margin: 0;
  font-size: 12px;
  color: #a39484;
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  letter-spacing: 0.04em;
}

.url {
  font-size: 12px;
  color: #6d5c4c;
}

.empty {
  font-size: 13px;
  color: #a39484;
}

.dialog-hint {
  margin: 0;
  font-size: 12px;
  color: #a39484;
}

.dialog-hint.inline {
  margin-left: 10px;
}
</style>
