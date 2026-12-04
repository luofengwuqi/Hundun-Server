<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppField from '@/components/ui/AppField.vue'
import { sendEmailCode } from '@/api/auth'
import { ApiError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const props = defineProps({
  smtpEnabled: { type: Boolean, default: false },
})

const emit = defineEmits(['success'])

const auth = useAuthStore()
const toast = useToastStore()

const tabs = computed(() => [
  { key: 'username', label: '用户名' },
  { key: 'email', label: '邮箱' },
  { key: 'code', label: '验证码', disabled: !props.smtpEnabled },
])

const active = ref('username')
const activeIndex = computed(() => {
  const index = tabs.value.findIndex((tab) => tab.key === active.value)
  return index < 0 ? 0 : index
})
const form = reactive({ username: '', email: '', password: '', code: '' })
const errors = reactive({ username: '', email: '', password: '', code: '' })
const formError = ref('')
const showPassword = ref(false)
const sending = ref(false)
const countdown = ref(0)

const fieldIds = {
  username: 'login-username',
  email: 'login-email',
  password: 'login-password',
  code: 'login-code',
}

let countdownTimer = null

const isEmail = (value) => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim())

watch(
  () => props.smtpEnabled,
  (enabled) => {
    if (!enabled && active.value === 'code') active.value = 'username'
  },
)

function clearErrors() {
  Object.keys(errors).forEach((key) => {
    errors[key] = ''
  })
  formError.value = ''
}

function clearError(key) {
  errors[key] = ''
  formError.value = ''
}

function selectTab(tab) {
  if (tab.disabled) return
  active.value = tab.key
  formError.value = ''
}

function onTabKeydown(event) {
  if (!['ArrowRight', 'ArrowLeft', 'Home', 'End'].includes(event.key)) return
  const enabled = tabs.value.filter((tab) => !tab.disabled)
  if (enabled.length < 2) return
  event.preventDefault()

  const current = enabled.findIndex((tab) => tab.key === active.value)
  let next
  if (event.key === 'Home') next = enabled[0]
  else if (event.key === 'End') next = enabled[enabled.length - 1]
  else if (event.key === 'ArrowRight') next = enabled[(current + 1) % enabled.length]
  else next = enabled[(current - 1 + enabled.length) % enabled.length]

  active.value = next.key
  formError.value = ''
  nextTick(() => document.getElementById(`tab-${next.key}`)?.focus())
}

function validate() {
  clearErrors()

  if (active.value === 'username') {
    if (!form.username.trim()) errors.username = '请输入用户名。'
    else if (form.username.trim().length > 32) errors.username = '用户名不超过 32 个字符。'
    if (!form.password) errors.password = '请输入密码。'
  } else if (active.value === 'email') {
    if (!isEmail(form.email)) errors.email = '请输入有效的邮箱地址。'
    if (!form.password) errors.password = '请输入密码。'
  } else {
    if (!isEmail(form.email)) errors.email = '请输入有效的邮箱地址。'
    if (!/^\d{6}$/.test(form.code.trim())) errors.code = '请输入 6 位验证码。'
  }

  return !Object.values(errors).some(Boolean)
}

function focusFirstError() {
  const key = Object.keys(errors).find((name) => errors[name])
  if (key) document.getElementById(fieldIds[key])?.focus()
}

function buildPayload() {
  if (active.value === 'username') {
    return { username: form.username.trim(), password: form.password }
  }
  if (active.value === 'email') {
    return { email: form.email.trim(), password: form.password }
  }
  return { email: form.email.trim(), code: form.code.trim() }
}

async function handleSubmit() {
  formError.value = ''
  if (!validate()) {
    focusFirstError()
    return
  }

  try {
    const user = await auth.login(active.value, buildPayload())
    toast.push(`欢迎回来，${user?.username || '朋友'}。`, 'success')
    emit('success', user)
  } catch (error) {
    if (error instanceof ApiError) {
      if (error.status === 401) {
        formError.value =
          active.value === 'code' ? '验证码不对或已过期，重新获取一个试试。' : '账号或密码不对，再试一次。'
      } else if (error.status === 503) {
        formError.value = '邮件服务暂未开启，请改用密码登录。'
      } else if (error.status === 429) {
        formError.value = '尝试太频繁，歇一会儿再试。'
      } else {
        formError.value = error.message
      }
    } else {
      formError.value = '登录失败，请稍后再试。'
    }
  }
}

function startCountdown() {
  countdown.value = 60
  window.clearInterval(countdownTimer)
  countdownTimer = window.setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) window.clearInterval(countdownTimer)
  }, 1000)
}

async function handleSendCode() {
  if (!props.smtpEnabled || sending.value || countdown.value > 0) return
  if (!isEmail(form.email)) {
    errors.email = '先填一个有效的邮箱地址。'
    document.getElementById(fieldIds.email)?.focus()
    return
  }

  sending.value = true
  formError.value = ''
  try {
    await sendEmailCode({ email: form.email.trim() })
    toast.push('验证码已发出，5 分钟内有效。', 'success')
    startCountdown()
  } catch (error) {
    formError.value =
      error instanceof ApiError && error.status === 503
        ? '邮件服务暂未开启。'
        : error?.message || '验证码发送失败，请稍后再试。'
  } finally {
    sending.value = false
  }
}

function handleForgot() {
  toast.push('本站暂不支持自助找回，请联系管理员重置密码。', 'info')
}

onBeforeUnmount(() => window.clearInterval(countdownTimer))
</script>

<template>
  <form class="login-form" novalidate @submit.prevent="handleSubmit">
    <div
      class="tabs"
      role="tablist"
      aria-label="登录方式"
      :style="{ '--tab-index': activeIndex }"
    >
      <span class="tabs__indicator" aria-hidden="true" />
      <button
        v-for="tab in tabs"
        :id="`tab-${tab.key}`"
        :key="tab.key"
        class="tab"
        type="button"
        role="tab"
        :aria-selected="active === tab.key"
        :aria-controls="`panel-${tab.key}`"
        :tabindex="active === tab.key ? 0 : -1"
        :disabled="tab.disabled"
        :aria-describedby="tab.disabled ? 'smtp-note' : null"
        :title="tab.disabled ? '邮件服务未配置' : null"
        @click="selectTab(tab)"
        @keydown="onTabKeydown"
      >
        <span class="tab__label">{{ tab.label }}</span>
        <span v-if="tab.disabled" class="tab__badge">暂未开启</span>
      </button>
    </div>

    <p v-if="!smtpEnabled" id="smtp-note" class="tabs__note">
      <span class="tabs__note-dot" aria-hidden="true" />
      邮件服务未配置，验证码登录暂未开启。
    </p>

    <Transition name="panel" mode="out-in">
      <div
        :id="`panel-${active}`"
        :key="active"
        class="panel"
        role="tabpanel"
        :aria-labelledby="`tab-${active}`"
      >
        <template v-if="active === 'username'">
          <AppField
            id="login-username"
            v-model="form.username"
            label="用户名"
            placeholder="你的用户名"
            autocomplete="username"
            :maxlength="32"
            :error="errors.username"
            @update:model-value="clearError('username')"
          />
        </template>

        <AppField
          v-if="active !== 'username'"
          id="login-email"
          v-model="form.email"
          label="邮箱"
          type="email"
          placeholder="you@example.com"
          autocomplete="email"
          inputmode="email"
          :error="errors.email"
          @update:model-value="clearError('email')"
        />

        <div v-if="active === 'code'" class="code-row">
          <AppField
            id="login-code"
            v-model="form.code"
            label="验证码"
            placeholder="6 位数字"
            autocomplete="one-time-code"
            inputmode="numeric"
            :maxlength="6"
            :error="errors.code"
            @update:model-value="clearError('code')"
          />
          <AppButton
            class="code-row__btn"
            variant="secondary"
            :disabled="countdown > 0 || !smtpEnabled"
            :loading="sending"
            @click="handleSendCode"
          >
            {{ countdown > 0 ? `${countdown}s 后重发` : '获取验证码' }}
          </AppButton>
        </div>

        <div v-if="active !== 'code'" class="password-block">
          <AppField
            id="login-password"
            v-model="form.password"
            label="密码"
            :type="showPassword ? 'text' : 'password'"
            placeholder="请输入密码"
            autocomplete="current-password"
            :error="errors.password"
            @update:model-value="clearError('password')"
          >
            <template #suffix>
              <button
                class="field__suffix"
                :class="{ 'is-revealed': showPassword }"
                type="button"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                :aria-pressed="showPassword"
                @click="showPassword = !showPassword"
              >
                <svg
                  class="field__eye"
                  viewBox="0 0 20 20"
                  fill="none"
                  aria-hidden="true"
                  focusable="false"
                >
                  <path
                    d="M2.2 10S5 5.2 10 5.2 17.8 10 17.8 10 15 14.8 10 14.8 2.2 10 2.2 10Z"
                    stroke="currentColor"
                    stroke-width="1.4"
                    stroke-linejoin="round"
                  />
                  <circle cx="10" cy="10" r="2.4" stroke="currentColor" stroke-width="1.4" />
                  <path
                    class="field__eye-slash"
                    pathLength="1"
                    d="M3.4 3.4 16.6 16.6"
                    stroke="currentColor"
                    stroke-width="1.4"
                    stroke-linecap="round"
                  />
                </svg>
              </button>
            </template>
          </AppField>
          <button class="field-link field-link--corner" type="button" @click="handleForgot">
            忘记密码
          </button>
        </div>
      </div>
    </Transition>

    <p v-if="formError" class="form-alert" role="alert">{{ formError }}</p>

    <AppButton class="login-form__submit" type="submit" block :loading="auth.pending">
      {{ auth.pending ? '正在登录…' : '登录' }}
    </AppButton>

    <p class="login-form__hint">登录后，只显示你这个身份能看的服务。</p>
  </form>
</template>

<style scoped>
.login-form {
  margin-top: 22px;
}

.tabs {
  position: relative;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  padding: 4px;
  border: 1px solid var(--c-line);
  border-radius: 12px;
  background: var(--c-bg);
}

/* 滑动指示条：只动 transform，整块不重绘 */
.tabs__indicator {
  position: absolute;
  top: 4px;
  left: 4px;
  width: calc((100% - 8px) / 3);
  height: calc(100% - 8px);
  border-radius: 9px;
  background: var(--c-card);
  box-shadow: var(--shadow-tab);
  transform: translateX(calc(var(--tab-index, 0) * 100%));
  transition: transform 0.28s var(--ease-out);
  pointer-events: none;
}

.tab {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  height: 38px;
  padding: 0 6px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--c-ink-2);
  font-size: 14px;
  transition: background-color 0.18s var(--ease-out), color 0.18s var(--ease-out);
}

.tab:hover:not(:disabled):not([aria-selected="true"]) {
  background: rgba(235, 223, 201, 0.45);
  color: var(--c-ink);
}

.tab[aria-selected="true"] {
  color: var(--c-primary);
  font-weight: 500;
}

.tab:disabled {
  color: var(--c-ink-3);
  cursor: not-allowed;
}

.tab:focus-visible {
  outline: 2px solid var(--c-primary);
  outline-offset: -2px;
}

.tab__label {
  white-space: nowrap;
}

.tab__badge {
  padding: 3px 5px;
  border: 1px solid rgba(181, 118, 42, 0.35);
  border-radius: var(--r-pill);
  background: var(--c-f-bg);
  color: var(--c-f-ink);
  font-size: var(--fs-label);
  font-weight: 400;
  line-height: 1;
  white-space: nowrap;
}

.tabs__note {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 8px 2px 0;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  line-height: 1.5;
}

.tabs__note-dot {
  flex: none;
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--c-warn);
}

.panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 18px;
}

.panel-enter-active,
.panel-leave-active {
  transition: opacity 0.18s var(--ease-out), transform 0.18s var(--ease-out);
}

.panel-enter-from {
  opacity: 0;
  transform: translateY(4px);
}

.panel-leave-to {
  opacity: 0;
  transform: translateY(-2px);
}

.field-link {
  padding: 0;
  border: 0;
  background: none;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  text-decoration: underline;
  text-decoration-style: dotted;
  text-underline-offset: 3px;
  transition: color 0.16s ease;
}

.field-link:hover {
  color: var(--c-primary);
}

.password-block {
  position: relative;
}

.field-link--corner {
  position: absolute;
  top: 1px;
  right: 0;
}

.field__suffix {
  position: absolute;
  top: 50%;
  right: 6px;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--c-ink-2);
  transform: translateY(-50%);
  transition: color 0.18s var(--ease-out), background-color 0.18s var(--ease-out);
}

.field__suffix:hover {
  background: var(--c-primary-soft);
  color: var(--c-primary);
}

.field__suffix:focus-visible {
  outline: 2px solid var(--c-primary);
  outline-offset: 1px;
}

.field__eye {
  width: 18px;
  height: 18px;
}

/* 斜线用描边收缩代替文字切换，避免布局跳动 */
.field__eye-slash {
  stroke-dasharray: 1;
  stroke-dashoffset: 0;
  opacity: 0.9;
  transition: stroke-dashoffset 0.22s var(--ease-out), opacity 0.22s var(--ease-out);
}

.field__suffix.is-revealed .field__eye-slash {
  stroke-dashoffset: 1;
  opacity: 0;
}

.code-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  align-items: start;
}

.code-row__btn {
  margin-top: 26px;
  padding: 0 12px;
  font-size: 14px;
}

.form-alert {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 14px;
  padding: 10px 12px;
  border: 1px solid rgba(161, 29, 32, 0.28);
  border-radius: var(--r-input);
  background: var(--c-primary-soft);
  color: var(--c-error);
  font-size: var(--fs-small);
  line-height: 1.5;
}

.form-alert::before {
  content: "!";
  display: grid;
  flex: none;
  place-items: center;
  width: 16px;
  height: 16px;
  margin-top: 2px;
  border-radius: 50%;
  background: var(--c-error);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}

.login-form__submit {
  margin-top: 16px;
}

.login-form__hint {
  margin-top: 12px;
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  text-align: center;
}

@media (max-width: 639px) {
  .login-form {
    margin-top: 18px;
  }

  .tab__badge {
    display: none;
  }

  .code-row {
    grid-template-columns: minmax(0, 1fr) auto;
  }
}
</style>
