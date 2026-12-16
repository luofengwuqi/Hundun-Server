<template>
  <WriteDesktop v-if="!isMobile" />
  <WriteMobile v-else />
</template>

<script setup>
import { useViewport } from '@/composables/useViewport'
import WriteDesktop from '@/views/write/WriteDesktop.vue'
import WriteMobile from '@/views/write/WriteMobile.vue'

const { isMobile } = useViewport()
</script>
