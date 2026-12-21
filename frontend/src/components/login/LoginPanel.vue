<template>
  <div class="auth-panel">
    <h1 class="title">Hundun Server</h1>

    <form class="form" novalidate :aria-busy="auth.pending" @input="clearError" @submit.prevent="submit">
      <div class="tabs" role="tablist" aria-label="登录方式" @keydown="onTabKey">
        <button
          v-for="tab in tabs"
          :id="`login-method-${tab.key}`"
          :key="tab.key"
          type="button"
          role="tab"
          class="tab"
          :class="{ 'is-on': mode === tab.key }"
          :aria-selected="mode === tab.key"
          :tabindex="mode === tab.key ? 0 : -1"
          :disabled="auth.pending"
          aria-controls="login-fields"
          @click="switchMode(tab.key)"
        >
          {{ tab.label }}
        </button>
      </div>

      <div id="login-fields" class="auth-fields" role="tabpanel" :aria-labelledby="`login-method-${mode}`">
        <p v-if="formError" id="login-error" class="error" role="alert">{{ formError }}</p>

        <div v-if="mode === 'username'" class="field">
          <label class="field__label" for="login-username">用户名</label>
          <input
            id="login-username"
            v-model.trim="form.username"
            v-bind="fieldFeedback('login-username')"
            class="field__input"
            type="text"
            autocomplete="username"
            maxlength="32"
            placeholder="注册时填的用户名"
          />
        </div>

        <div v-if="mode === 'phone'" class="field">
          <label class="field__label" for="login-phone">手机号</label>
          <input
            id="login-phone"
            v-model.trim="form.phone"
            v-bind="fieldFeedback('login-phone')"
            class="field__input"
            type="tel"
            inputmode="numeric"
            autocomplete="tel"
            maxlength="20"
            placeholder="11 位手机号"
          />
        </div>

        <div v-if="mode === 'email' || mode === 'code'" class="field">
          <label class="field__label" for="login-email">邮箱</label>
          <input
            id="login-email"
            v-model.trim="form.email"
            v-bind="fieldFeedback('login-email')"
            class="field__input"
            type="email"
            autocomplete="email"
            maxlength="128"
            placeholder="you@example.com"
          />
        </div>

        <div v-if="mode !== 'code'" class="field">
          <label class="field__label" for="login-password">密码</label>
          <span class="field__row">
            <input
              id="login-password"
              v-model="form.password"
              v-bind="fieldFeedback('login-password')"
              class="field__input"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="current-password"
              maxlength="20"
              placeholder="6–20 位"
            />
            <button
              type="button"
              class="field__toggle"
              :aria-pressed="showPassword"
              @click="showPassword = !showPassword"
            >
              {{ showPassword ? '隐藏' : '显示' }}
            </button>
          </span>
        </div>

        <div v-else class="field">
          <label class="field__label" for="login-code">验证码</label>
          <span class="field__row">
            <input
              id="login-code"
              v-model.trim="form.code"
              v-bind="fieldFeedback('login-code', codeHint ? 'login-code-hint' : undefined)"
              class="field__input"
              type="text"
              inputmode="numeric"
              autocomplete="one-time-code"
              maxlength="6"
              placeholder="6 位数字"
            />
            <button
              type="button"
              class="field__toggle"
              :disabled="countdown > 0 || sending || auth.pending"
              @click="sendCode"
            >
              <template v-if="sending">发送中…</template>
              <template v-else-if="countdown > 0">{{ countdown }}s</template>
              <template v-else>{{ sentEmail === form.email && sentEmail ? '重发' : '发送' }}</template>
            </button>
          </span>
          <p v-if="codeHint" id="login-code-hint" class="field__hint" role="status">{{ codeHint }}</p>
          <p v-if="codeError" class="error" role="alert">{{ codeError }}</p>
        </div>
      </div>

      <div class="actions">
        <button type="submit" class="submit" :disabled="auth.pending">
          {{ auth.pending ? '正在进入…' : '登录' }}
        </button>
        <button type="button" class="guest" :disabled="auth.pending" @click="router.replace('/')">
          <span>以游客身份进入</span>
          <span class="guest__arrow" aria-hidden="true">→</span>
        </button>
      </div>
    </form>

    <p class="foot">
      还没有账号？
      <RouterLink class="foot__link" to="/register">注册</RouterLink>
    </p>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { sendEmailCode } from '@/api/auth'
import { createAdminAppSession } from '@/api/admin'
import { getCapabilities } from '@/api/system'
import { useAuthFormFeedback, isEmail, isPhone } from '@/composables/useAuthFormFeedback'
import { smtpEnabled } from '@/config'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { isAdminAppPath } from '@/utils/adminApps'

const auth = useAuthStore()
const toast = useToastStore()
const route = useRoute()
const router = useRouter()
const { formError, clearError, showError, fieldFeedback } = useAuthFormFeedback('login-error')
const smtpAvailable = ref(smtpEnabled)
const mode = ref('username')
const form = reactive({ username: '', phone: '', email: '', password: '', code: '' })
const showPassword = ref(false)
const codeHint = ref('')
const codeError = ref('')
const sentEmail = ref('')
const countdown = ref(0)
const sending = ref(false)
let timer = 0
let disposed = false

const tabs = computed(() => {
  const list = [
    { key: 'username', label: '用户名' },
    { key: 'phone', label: '手机' },
    { key: 'email', label: '邮箱' },
  ]
  if (smtpAvailable.value) list.push({ key: 'code', label: '验证码' })
  return list
})

onMounted(async () => {
  try {
    smtpAvailable.value = Boolean((await getCapabilities())?.smtp)
    if (!smtpAvailable.value && mode.value === 'code') switchMode('email')
  } catch {
    /* 探测失败时沿用构建期开关。 */
  }
})

onBeforeUnmount(() => {
  disposed = true
  window.clearInterval(timer)
})

watch(() => form.email, () => {
  codeHint.value = ''
  codeError.value = ''
})

function switchMode(key) {
  mode.value = key
  clearError()
}

function onTabKey(event) {
  if (auth.pending || !['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return
  event.preventDefault()
  const total = tabs.value.length
  const current = tabs.value.findIndex((tab) => tab.key === mode.value)
  const offset = { ArrowLeft: current - 1, ArrowRight: current + 1, Home: 0, End: total - 1 }
  const next = (offset[event.key] + total) % total
  switchMode(tabs.value[next].key)
  event.currentTarget.querySelectorAll('[role="tab"]')[next]?.focus()
}

function validate() {
  if (mode.value === 'username' && !form.username) return ['请填写用户名。', 'login-username']
  if (mode.value === 'phone' && !isPhone(form.phone)) return ['请填写正确的手机号。', 'login-phone']
  if (['email', 'code'].includes(mode.value) && !isEmail(form.email)) return ['请填写正确的邮箱。', 'login-email']
  if (mode.value !== 'code' && !form.password) return ['请填写密码。', 'login-password']
  if (mode.value === 'code' && !/^\d{6}$/.test(form.code)) return ['请填写 6 位数字验证码。', 'login-code']
  return null
}

function payload() {
  if (mode.value === 'code') return { email: form.email, code: form.code }
  return { [mode.value]: form[mode.value], password: form.password }
}

async function submit() {
  if (auth.pending) return
  clearError()
  const problem = validate()
  if (problem) {
    showError(...problem)
    return
  }
  try {
    await auth.login(mode.value, payload())
    const redirect = route.query.redirect
    const target = typeof redirect === 'string' && /^\/(?![\/\\])/.test(redirect) ? redirect : '/'
    if (isAdminAppPath(target)) {
      try {
        await createAdminAppSession()
        window.location.assign(target)
        return
      } catch (error) {
        if (error?.status === 403) {
          toast.push('当前账号没有访问管理入口的权限。', 'error')
          await router.replace('/')
          return
        }
        showError(error.message || '管理入口暂时打不开，请稍后再试。')
        return
      }
    }
    await router.replace(target)
  } catch (error) {
    showError(error.message || '登录失败，请检查填写内容后重试。')
  }
}

async function sendCode() {
  if (sending.value || countdown.value || auth.pending) return
  clearError()
  codeHint.value = ''
  codeError.value = ''
  const email = form.email
  if (!isEmail(email)) {
    showError('先填写正确的邮箱，再发送验证码。', 'login-email')
    return
  }
  sending.value = true
  try {
    await sendEmailCode({ email })
    if (disposed) return
    sentEmail.value = email
    if (form.email === email) codeHint.value = '验证码已发出，5 分钟内有效；收不到的话看看垃圾邮件。'
    countdown.value = 60
    timer = window.setInterval(() => {
      countdown.value -= 1
      if (!countdown.value) window.clearInterval(timer)
    }, 1000)
  } catch (error) {
    if (form.email !== email) return
    if (error.status === 503) codeError.value = '验证码登录暂未开启，请改用密码登录。'
    else if (error.status === 429) codeError.value = '发送太频繁了，一分钟后再试。'
    else codeError.value = error.message || '验证码发送失败，请重试。'
  } finally {
    sending.value = false
  }
}
</script>

<style scoped>
.tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 0 clamp(10px, 2vw, 30px);
  border-bottom: 1px solid var(--line);
}

.tab {
  min-width: var(--touch-target);
  min-height: var(--touch-target);
  padding: 0;
  border: 0;
  border-bottom: 1px solid transparent;
  background: none;
  font-size: 12px;
  letter-spacing: 0.24em;
  color: rgba(62, 46, 34, 0.66);
  transition: color var(--dur-fast) ease, border-color var(--dur-fast) ease;
}

.tab:hover:not(:disabled),
.tab.is-on {
  color: var(--ink);
}

.tab.is-on {
  border-bottom-color: currentColor;
}

.actions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(144px, 100%), 1fr));
  align-items: center;
  gap: clamp(12px, 1.6vw, 22px);
  width: min(100%, 336px);
  margin-top: 4px;
}

.actions .submit {
  justify-self: stretch;
  padding: 14px 16px;
  white-space: nowrap;
}

.guest {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  justify-self: stretch;
  gap: 10px;
  min-height: var(--touch-target);
  padding: 14px 8px;
  border: 1px solid var(--line);
  background: none;
  font: inherit;
  font-size: 12px;
  letter-spacing: 0.18em;
  white-space: nowrap;
  color: rgba(62, 46, 34, 0.66);
  transition: color var(--dur-fast) ease, border-color var(--dur-fast) ease, background-color var(--dur-fast) ease;
}

.guest:hover:not(:disabled),
.guest:focus-visible {
  color: var(--ink);
  border-color: rgba(62, 46, 34, 0.45);
  background: rgba(62, 46, 34, 0.03);
}

.guest:disabled {
  opacity: 0.6;
}

.guest__arrow {
  font-size: 13px;
  letter-spacing: 0;
  transition: transform var(--dur-base) var(--ease-out);
}

.guest:hover:not(:disabled) .guest__arrow,
.guest:focus-visible .guest__arrow {
  transform: translateX(5px);
}
</style>
