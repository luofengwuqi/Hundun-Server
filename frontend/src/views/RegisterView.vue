<template>
  <!-- 注册页与登录页同构：两端各一套（D021） -->
  <RegisterDesktop v-if="!isMobile" />
  <RegisterMobile v-else />
</template>

<script setup>
import RegisterDesktop from '@/views/register/RegisterDesktop.vue'
import RegisterMobile from '@/views/register/RegisterMobile.vue'
import { useViewport } from '@/composables/useViewport'
import '@/styles/auth.css'

const { isMobile } = useViewport()
</script>
