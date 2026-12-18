<template>
  <!-- 管理端：直接搬老项目 Hundun-Bone 的 AdminLayout（左菜单 + 顶栏 + 内容区） -->
  <el-config-provider :locale="zhCn">
    <AdminLayout />
  </el-config-provider>
</template>

<script setup>
import 'element-plus/es/components/loading/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import AdminLayout from '@/views/admin/AdminLayout.vue'
import '@/styles/admin.css'
</script>
