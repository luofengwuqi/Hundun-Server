<template>
  <div class="operation-panel">
    <div class="panel-header">
      <p class="panel-subtitle">谁在后台改了什么——改身份、服务授权、发码、内容增删改都在这里</p>
    </div>

    <el-form :inline="true" class="op-filter">
      <el-form-item label="动作">
        <el-select v-model="action" clearable placeholder="全部" style="width: 160px" @change="load">
          <el-option label="改身份" value="USER_IDENTITIES" />
          <el-option label="服务授权" value="SERVICE_GRANT" />
          <el-option label="发邀请码" value="INVITE_CREATE" />
          <el-option label="新建内容" value="POST_CREATE" />
          <el-option label="修改内容" value="POST_UPDATE" />
          <el-option label="删除内容" value="POST_DELETE" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="loading" @click="load">刷新</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" v-loading="loading" border style="width: 100%">
      <el-table-column label="时间" width="160">
        <template #default="{ row }">{{ fmtTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column prop="actorName" label="操作人" width="180" show-overflow-tooltip />
      <el-table-column label="动作" width="110">
        <template #default="{ row }">
          <el-tag size="small" effect="light">{{ actionLabel(row.action) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="target" label="对象" min-width="150" show-overflow-tooltip />
      <el-table-column prop="detail" label="变更" min-width="240" show-overflow-tooltip />
      <el-table-column prop="ip" label="IP" width="130" />
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { listLogs } from '@/api/admin'
import { actionLabel } from '@/composables/useAdmin'

/*
 * 沿用老项目 admin/component/OperationPanel.vue 的页面外壳与标题样式；
 * 内容从"操作面板卡片"换成本项目的管理日志表（字段见 admin_logs）。
 */
const rows = ref([])
const loading = ref(false)
const action = ref('')

const fmtTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 16) : '—')

async function load() {
  loading.value = true
  try {
    const data = await listLogs({ page: 1, size: 50, action: action.value || undefined })
    rows.value = data.items
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped lang="less">
.operation-panel {
  padding: 24px;
  min-height: 100%;
  background: linear-gradient(135deg, #FFFBF8 0%, #FFF8E8 100%);
}

.panel-header {
  margin-bottom: 18px;
}

.panel-subtitle {
  margin: 0;
  font-size: 13px;
  color: #8a7a6a;
}

.op-filter {
  margin-bottom: 6px;
}
</style>
