<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import HomeDesktop from '@/components/home/HomeDesktop.vue'
import HomeMobile from '@/components/home/HomeMobile.vue'
import { useHomeData } from '@/composables/useHomeData'

/**
 * 首页壳：桌面与手机使用两套独立组件树，共享 useHomeData 的数据与打开逻辑。
 * 断点 900px：1024 走桌面左右结构，390 走手机品牌首屏。
 */
const {
  buildLabel,
  displayName,
  identityCodes,
  identityLabels,
  identityText,
  greeting,
  loading,
  loadError,
  signingOut,
  servicesLoading,
  servicesError,
  opening,
  groups,
  totalServices,
  onlineCount,
  preparingCount,
  footerCount,
  year,
  loadMe,
  loadServices,
  openService,
  handleLogout,
} = useHomeData()

const desktop = ref(
  typeof window === 'undefined' ? true : window.matchMedia('(min-width: 900px)').matches,
)
let query = null

function syncViewport(event) {
  desktop.value = event.matches
}

onMounted(() => {
  query = window.matchMedia('(min-width: 900px)')
  desktop.value = query.matches
  query.addEventListener('change', syncViewport)
})

onBeforeUnmount(() => {
  query?.removeEventListener('change', syncViewport)
})
</script>

<template>
  <HomeDesktop
    v-if="desktop"
    :build-label="buildLabel"
    :display-name="displayName"
    :identity-codes="identityCodes"
    :identity-labels="identityLabels"
    :identity-text="identityText"
    :greeting="greeting"
    :loading="loading"
    :load-error="loadError"
    :services-loading="servicesLoading"
    :services-error="servicesError"
    :opening="opening"
    :groups="groups"
    :total="totalServices"
    :online-count="onlineCount"
    :preparing-count="preparingCount"
    :footer-count="footerCount"
    :year="year"
    :signing-out="signingOut"
    @open="openService"
    @retry-me="loadMe"
    @retry-services="loadServices"
    @logout="handleLogout"
  />

  <HomeMobile
    v-else
    :build-label="buildLabel"
    :display-name="displayName"
    :identity-labels="identityLabels"
    :identity-text="identityText"
    :greeting="greeting"
    :loading="loading"
    :load-error="loadError"
    :services-loading="servicesLoading"
    :services-error="servicesError"
    :opening="opening"
    :groups="groups"
    :total="totalServices"
    :online-count="onlineCount"
    :preparing-count="preparingCount"
    :footer-count="footerCount"
    :year="year"
    :signing-out="signingOut"
    @open="openService"
    @retry-me="loadMe"
    @retry-services="loadServices"
    @logout="handleLogout"
  />
</template>
