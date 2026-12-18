<template>
  <WriteDesktop v-if="!isMobile" :composer="composer" />
  <WriteMobile v-else :composer="composer" />
</template>

<script setup>
import { useViewport } from '@/composables/useViewport'
import { useThoughtComposer } from '@/composables/useThoughtComposer'
import WriteDesktop from '@/views/write/WriteDesktop.vue'
import WriteMobile from '@/views/write/WriteMobile.vue'

const { isMobile } = useViewport()
const composer = useThoughtComposer()
</script>
