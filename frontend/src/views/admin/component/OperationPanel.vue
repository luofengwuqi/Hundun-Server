<template>
  <div class="admin-surface">
    <div class="panel-header">
      <p class="panel-subtitle">谁在后台改了什么——改身份、服务授权、发码、内容增删改都在这里</p>
    </div>

    <el-form :inline="true" class="op-filter">
      <el-form-item label="动作">
        <el-select v-model="action" clearable placeholder="全部" style="width: 160px" @change="load">
          <el-option label="改身份" value="USER_IDENTITIES" />
          <el-option label="修改用户资料" value="USER_PROFILE_UPDATE" />
          <el-option label="封禁用户" value="USER_BAN" />
          <el-option label="解除封禁" value="USER_UNBAN" />
          <el-option label="删除用户" value="USER_DELETE" />
          <el-option label="服务授权" value="SERVICE_GRANT" />
          <el-option label="服务帮助配置" value="SERVICE_HELP_UPDATE" />
          <el-option label="发邀请码" value="INVITE_CREATE" />
          <el-option label="删除邀请码" value="INVITE_DELETE" />
          <el-option label="生成激活码" value="software_activation_create" />
          <el-option label="停用激活码" value="software_activation_disable" />
          <el-option label="启用激活码" value="software_activation_enable" />
          <el-option label="新建内容" value="POST_CREATE" />
          <el-option label="修改内容" value="POST_UPDATE" />
          <el-option label="删除内容" value="POST_DELETE" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="loading" @click="load">刷新</el-button>
      </el-form-item>
    </el-form>

    <AdminLoadError :message="loadError" @retry="load" />
    <el-table :data="rows" v-loading="loading" empty-text="暂无符合条件的操作记录" scrollbar-always-on :scrollbar-tabindex="0" border>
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
import { useAdminQuery } from '@/composables/useAdminQuery'
import AdminLoadError from './AdminLoadError.vue'

/*
 * 沿用老项目 admin/component/OperationPanel.vue 的页面外壳与标题样式；
 * 内容从"操作面板卡片"换成本项目的管理日志表（字段见 admin_logs）。
 */
const action = ref('')

const fmtTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 16) : '—')

const { data: rows, loading, error: loadError, load } = useAdminQuery(
  async () => (await listLogs({ page: 1, size: 50, action: action.value })).items,
  [],
  '暂时取不到操作记录。',
)

onMounted(load)
</script>

<style scoped lang="less">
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
