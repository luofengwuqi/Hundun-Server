<template>
  <div v-if="message" class="load-error">
    <p role="alert">{{ message }}</p>
    <el-button plain size="small" @click="$emit('retry')">重试</el-button>
  </div>
</template>

<script setup>
defineProps({ message: { type: String, default: '' } })
defineEmits(['retry'])
</script>

<style scoped>
.load-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-2) var(--sp-3);
  margin-bottom: var(--sp-3);
  color: var(--c-error);
  overflow-wrap: anywhere;
}
</style>
