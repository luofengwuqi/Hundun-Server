<template>
  <main class="gateway">
    <section class="gateway__paper" aria-live="polite">
      <p class="gateway__kicker mono">ADMIN APP GATEWAY</p>
      <h1 class="gateway__title display">{{ failed ? '管理入口没有打开' : '正在核验管理权限' }}</h1>
      <p class="gateway__note">{{ message }}</p>
      <div v-if="failed" class="gateway__actions">
        <button v-if="target" type="button" class="gateway__retry" @click="open">重试</button>
        <RouterLink class="gateway__back" to="/">回到门厅</RouterLink>
      </div>
      <p v-else class="gateway__hint">核验通过后会进入目标应用；本站不会把登录凭据写入地址栏。</p>
    </section>
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createAdminAppSession } from '@/api/admin'
import { isAdminAppPath } from '@/utils/adminApps'

const route = useRoute()
const router = useRouter()
const pending = ref(false)
const failed = ref(false)
const message = ref('正在用现有登录态核验管理员身份……')

const target = computed(() => {
  const value = route.query.to
  return typeof value === 'string' && isAdminAppPath(value) ? value : ''
})

function fail(text) {
  failed.value = true
  message.value = text
}

async function open() {
  if (pending.value) return
  failed.value = false
  message.value = '正在用现有登录态核验管理员身份……'
  if (!target.value) {
    fail('管理入口地址无效，请从门厅重新打开服务。')
    return
  }

  pending.value = true
  try {
    await createAdminAppSession()
    window.location.replace(target.value)
  } catch (error) {
    pending.value = false
    if (error?.status === 401) {
      await router.replace({ name: 'login', query: { redirect: target.value } })
      return
    }
    fail(error?.status === 403
      ? '当前账号没有访问管理入口的权限。'
      : error?.message || '管理入口暂时打不开，请稍后再试。')
  }
}

onMounted(open)
</script>

<style scoped>
.gateway {
  display: grid;
  place-items: center;
  min-height: 100vh;
  min-height: 100svh;
  padding: max(var(--sp-6), var(--safe-top)) max(var(--sp-6), var(--safe-right))
    max(var(--sp-6), calc(var(--safe-bottom) + var(--sp-3))) max(var(--sp-6), var(--safe-left));
  background:
    radial-gradient(circle at 18% 16%, rgba(195, 39, 43, 0.06), transparent 34%),
    var(--c-bg);
}

.gateway__paper {
  width: min(100%, 520px);
  padding: clamp(28px, 6vw, 48px);
  border: 1px solid var(--c-border);
  border-radius: var(--r-card);
  background: var(--c-card);
  box-shadow: var(--shadow-card);
  text-align: center;
}

.gateway__kicker {
  margin: 0 0 var(--sp-4);
  color: var(--c-primary);
  font-size: 11px;
  letter-spacing: 0.16em;
}

.gateway__title {
  margin: 0;
  font-size: clamp(24px, 5vw, 34px);
  font-weight: 500;
}

.gateway__note {
  margin: var(--sp-4) 0 0;
  color: var(--c-text-2);
}

.gateway__hint {
  margin: var(--sp-6) 0 0;
  color: var(--c-text-3);
  font-size: 12px;
}

.gateway__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  align-items: center;
  gap: var(--sp-4);
  margin-top: var(--sp-6);
}

.gateway__retry {
  min-height: var(--touch-target);
  padding: 0 var(--sp-6);
  border: 0;
  border-radius: var(--r-pill);
  background: var(--c-primary);
  color: #fffaf0;
}

.gateway__back {
  display: inline-flex;
  min-width: var(--touch-target);
  min-height: var(--touch-target);
  align-items: center;
  justify-content: center;
  color: var(--c-text-2);
  text-decoration: none;
}

.gateway__back:is(:hover, :focus-visible) {
  text-decoration: underline;
  text-underline-offset: 4px;
}

.mono {
  font-family: var(--font-mono);
}
</style>
