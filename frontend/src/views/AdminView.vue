<template>
  <!-- 管理端：两端各一套（D021），左导航 + 表格照老项目 Hundun-Bone 的用法 -->
  <AdminDesktop v-if="!isMobile" />
  <AdminMobile v-else />
</template>

<script setup>
import AdminDesktop from '@/views/admin/AdminDesktop.vue'
import AdminMobile from '@/views/admin/AdminMobile.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
</script>
