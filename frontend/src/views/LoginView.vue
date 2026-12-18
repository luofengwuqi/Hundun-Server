<template>
  <!-- 桌面与手机各一套界面，按断点挂载，不再用一套 DOM 加媒体查询去迁就两端 -->
  <LoginDesktop v-if="!isMobile" />
  <LoginMobile v-else />
</template>

<script setup>
import LoginDesktop from '@/views/login/LoginDesktop.vue'
import LoginMobile from '@/views/login/LoginMobile.vue'
import { useViewport } from '@/composables/useViewport'
import '@/styles/auth.css'

const { isMobile } = useViewport()
</script>
