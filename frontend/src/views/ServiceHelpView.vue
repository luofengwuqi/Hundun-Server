<template>
  <main class="service-help">
    <header class="service-help__header">
      <RouterLink class="service-help__back" :to="{ name: 'home', query: { screen: 'services' } }">
        <span aria-hidden="true">←</span> 返回服务列表
      </RouterLink>
      <h1 ref="heading" class="display" tabindex="-1">{{ help?.name || '服务帮助' }}</h1>
    </header>

    <iframe
      v-if="help"
      class="service-help__document"
      sandbox=""
      referrerpolicy="no-referrer"
      :title="`${help.name}的使用帮助`"
      :srcdoc="helpDocument"
    />
    <div v-else class="service-help__state">
      <p v-if="!failure" role="status">正在读取帮助文档……</p>
      <template v-else>
        <p role="alert">{{ failure.message }}</p>
        <button v-if="failure.retryable" type="button" class="btn btn-secondary" @click="retryCount++">重试</button>
      </template>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getServiceHelp } from '@/api/services'
import { buildServiceHelpDocument } from '@/utils/serviceHelpDocument'

const route = useRoute()
const heading = ref(null)
const help = ref(null)
const failure = ref(null)
const retryCount = ref(0)
const helpDocument = computed(() => buildServiceHelpDocument(help.value.html))

watch([() => route.params.code, retryCount], async ([code], _previous, onCleanup) => {
  if (!code) return
  const request = new AbortController()
  const timer = window.setTimeout(() => request.abort(new DOMException('帮助文档读取超时', 'TimeoutError')), 15000)
  let active = true
  onCleanup(() => {
    active = false
    window.clearTimeout(timer)
    request.abort()
  })
  help.value = null
  failure.value = null
  try {
    const result = await getServiceHelp(code, { signal: request.signal })
    if (typeof result?.html !== 'string' || !result.html) throw new Error('没有收到帮助文档，请重试。')
    if (active) help.value = result
  } catch (error) {
    if (!active) return
    const message = {
      403: '当前账号无权阅读此服务的帮助。',
      404: '帮助文档未配置或已关闭，请返回服务列表。',
    }[error.status]
    failure.value = {
      message: message || error.message || '暂时取不到帮助文档，请重试。',
      retryable: !message,
    }
  } finally {
    window.clearTimeout(timer)
  }
}, { immediate: true })

onMounted(() => heading.value?.focus())
</script>

<style scoped>
.service-help {
  display: grid;
  grid-template-rows: auto minmax(220px, 1fr);
  gap: var(--sp-4);
  width: min(100%, 1024px);
  height: 100vh;
  height: 100dvh;
  margin-inline: auto;
  padding: max(var(--sp-3), var(--safe-top)) max(clamp(16px, 4vw, 48px), var(--safe-right))
    max(var(--sp-4), calc(var(--safe-bottom) + var(--sp-3))) max(clamp(16px, 4vw, 48px), var(--safe-left));
}

.service-help__header {
  display: grid;
  justify-items: start;
  gap: var(--sp-2);
}

.service-help__back {
  display: inline-flex;
  min-height: var(--touch-target);
  align-items: center;
  gap: var(--sp-2);
  color: var(--c-text-2);
  text-underline-offset: 4px;
}

.service-help__back:hover {
  color: var(--c-text);
}

.service-help h1 {
  font-size: clamp(26px, 4vw, 40px);
  overflow-wrap: anywhere;
}

.service-help__document,
.service-help__state {
  width: 100%;
  min-width: 0;
  min-height: 0;
  height: 100%;
  border: 1px solid var(--c-border);
  border-radius: var(--r-card);
  background: var(--c-card);
}

.service-help__state {
  display: grid;
  place-content: center;
  justify-items: center;
  gap: var(--sp-4);
  padding: var(--sp-6);
  color: var(--c-text-2);
  text-align: center;
}
</style>
