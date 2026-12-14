<template>
  <div class="panel">
    <h1 class="title">Hundun Server</h1>

    <form class="form" novalidate @submit.prevent="submit">
      <div class="tabs" role="tablist" aria-label="登录方式">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          role="tab"
          class="tab"
          :class="{ 'is-on': mode === tab.key }"
          :aria-selected="mode === tab.key"
          :tabindex="mode === tab.key ? 0 : -1"
          @click="switchMode(tab.key)"
        >
          {{ tab.label }}
        </button>
      </div>

      <p v-if="formError" class="error" role="alert">{{ formError }}</p>

      <div v-if="mode === 'username'" class="field">
        <label class="field__label" for="login-username">用户名</label>
        <input
          id="login-username"
          v-model.trim="form.username"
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

      <div v-if="mode === 'code'" class="field">
        <label class="field__label" for="login-code">验证码</label>
        <span class="field__row">
          <input
            id="login-code"
            v-model.trim="form.code"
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
            :disabled="countdown > 0 || sending"
            @click="sendCode"
          >
            <template v-if="countdown > 0">{{ countdown }}s</template>
            <template v-else>{{ form.codeSent ? '重发' : '发送' }}</template>
          </button>
        </span>
        <span v-if="codeHint" class="field__hint">{{ codeHint }}</span>
      </div>

      <div class="actions">
        <button type="submit" class="submit" :disabled="auth.pending">
          {{ auth.pending ? '正在进入…' : '登录' }}
        </button>
        <!-- 不登录也能看门厅：走站内路由，不写死域名 -->
        <button type="button" class="guest" @click="enterAsGuest">
          <span class="guest__text">以游客身份进入</span>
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
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { useRoute, useRouter } from 'vue-router'
import { sendEmailCode } from '@/api/auth'
import { getCapabilities } from '@/api/system'
import { smtpEnabled } from '@/config'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

// 构建期开关只是兜底；运行时问后端一句，它说能发才渲染「验证码」Tab
const smtpAvailable = ref(smtpEnabled)
onMounted(async () => {
  try {
    const caps = await getCapabilities()
    smtpAvailable.value = Boolean(caps?.smtp)
  } catch {
    /* 探测失败就沿用构建期开关 */
  }
})

const tabs = computed(() => {
  const list = [
    { key: 'username', label: '用户名' },
    { key: 'phone', label: '手机' },
    { key: 'email', label: '邮箱' },
  ]
  // D011：SMTP 未配置时不渲染验证码登录
  if (smtpAvailable.value) list.push({ key: 'code', label: '验证码' })
  return list
})

const mode = ref('username')

const form = reactive({ username: '', phone: '', email: '', password: '', code: '', codeSent: false })
const showPassword = ref(false)
const formError = ref('')
const codeHint = ref('')
const countdown = ref(0)
const sending = ref(false)
let timer = null

function switchMode(key) {
  mode.value = key
  formError.value = ''
}

// 切换登录方式时清掉上一次的错误提示，避免"邮箱登录的报错挂在用户名登录下面"
watch(mode, () => {
  formError.value = ''
})

function validate() {
  if (mode.value === 'username' && !form.username) return '请填写用户名。'
  if (mode.value === 'phone' && !/^1[3-9]\d{9}$/.test(form.phone.replace(/[\s-]/g, ''))) return '请填写正确的手机号。'
  if (mode.value === 'email' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) return '请填写正确的邮箱。'
  if (mode.value === 'code' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) return '请填写正确的邮箱。'
  if (mode.value !== 'code' && !form.password) return '请填写密码。'
  if (mode.value === 'code' && !/^\d{6}$/.test(form.code)) return '验证码是 6 位数字。'
  return ''
}

function payload() {
  if (mode.value === 'username') return { username: form.username, password: form.password }
  if (mode.value === 'phone') return { phone: form.phone, password: form.password }
  if (mode.value === 'email') return { email: form.email, password: form.password }
  return { email: form.email, code: form.code }
}

async function submit() {
  formError.value = ''
  const problem = validate()
  if (problem) {
    formError.value = problem
    return
  }
  try {
    await auth.login(mode.value, payload())
    const target =
      typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
        ? route.query.redirect
        : '/'
    router.replace(target)
  } catch (error) {
    formError.value = error.message
  }
}

// 游客入口只回首页：即使带着 redirect=/admin 也不去，避免被守卫弹回后来回跳
function enterAsGuest() {
  router.replace('/')
}

async function sendCode() {
  codeHint.value = ''
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
    formError.value = '先填写正确的邮箱，再发送验证码。'
    return
  }
  sending.value = true
  try {
    await sendEmailCode({ email: form.email })
    form.codeSent = true
    codeHint.value = '验证码已发出，5 分钟内有效；收不到的话看看垃圾邮件。'
    countdown.value = 60
    timer = window.setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) window.clearInterval(timer)
    }, 1000)
  } catch (error) {
    // 503：SMTP 未配置（D011 降级）
    if (error.status === 503) codeHint.value = '验证码登录暂未开启，请改用密码登录。'
    else if (error.status === 429) codeHint.value = '发送太频繁了，一分钟后再试。'
    else codeHint.value = error.message
  } finally {
    sending.value = false
  }
}
</script>

<style scoped>
.panel {
  display: flex;
  flex-direction: column;
  gap: clamp(26px, 3.6vh, 44px);
}

.title {
  margin: 0;
  font-size: clamp(26px, 3.1vw, 42px);
  font-weight: 300;
  line-height: 1.2;
  letter-spacing: 0.02em;
  white-space: nowrap;
}

.form {
  display: grid;
  gap: clamp(18px, 2.4vh, 26px);
}

.tabs {
  display: flex;
  gap: clamp(18px, 2vw, 30px);
  border-bottom: 1px solid var(--line);
}

.tab {
  position: relative;
  padding: 0 0 12px;
  border: 0;
  background: none;
  font: inherit;
  font-size: 12px;
  letter-spacing: 0.24em;
  color: rgba(62, 46, 34, 0.42);
  transition: color 240ms ease;
}

.tab::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 1px;
  background: currentColor;
  transform: scaleX(0);
  transform-origin: left;
  transition: transform 320ms cubic-bezier(0.65, 0, 0.35, 1);
}

.tab:hover {
  color: rgba(62, 46, 34, 0.7);
}

.tab.is-on {
  color: var(--ink);
}

.tab.is-on::after {
  transform: scaleX(1);
}

.field {
  display: grid;
  gap: 10px;
}

.field__label {
  font-size: 10px;
  font-weight: 300;
  letter-spacing: 0.34em;
  color: rgba(62, 46, 34, 0.52);
}

.field__row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: baseline;
  gap: 14px;
}

.field__input {
  width: 100%;
  padding: 8px 0 10px;
  border: 0;
  border-bottom: 1px solid var(--line);
  border-radius: 0;
  background: none;
  font: inherit;
  font-size: 16px;
  font-weight: 300;
  letter-spacing: 0.06em;
  color: var(--ink);
  transition: border-color 220ms ease;
}

.field__input::placeholder {
  color: rgba(62, 46, 34, 0.34);
}

.field__input:focus {
  outline: none;
  border-bottom-color: rgba(62, 46, 34, 0.55);
}

.field__toggle {
  padding: 0 0 10px;
  border: 0;
  background: none;
  font: inherit;
  font-size: 11px;
  letter-spacing: 0.2em;
  color: rgba(62, 46, 34, 0.5);
  transition: color 200ms ease;
}

.field__toggle:hover:not(:disabled) {
  color: var(--ink);
}

.field__toggle:disabled {
  color: rgba(62, 46, 34, 0.34);
}

.field__hint {
  font-size: 12px;
  font-weight: 300;
  letter-spacing: 0.08em;
  color: rgba(62, 46, 34, 0.5);
}

.error {
  margin: 0;
  font-size: 13px;
  font-weight: 300;
  letter-spacing: 0.08em;
  color: var(--rust);
}

.error::before {
  content: '';
  display: inline-block;
  width: 18px;
  height: 1px;
  margin-right: 10px;
  vertical-align: middle;
  background: currentColor;
  opacity: 0.6;
}

/* 登录与游客入口同一行：主按钮在左，次要出口在右 */
.actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: clamp(14px, 1.6vw, 22px);
  margin-top: 4px;
}

.submit {
  padding: 14px 46px;
  border: 1px solid rgba(62, 46, 34, 0.32);
  border-radius: 0;
  background: none;
  font: inherit;
  font-size: 13px;
  letter-spacing: 0.34em;
  text-indent: 0.34em;
  color: var(--ink);
  transition:
    background-color 240ms ease,
    border-color 240ms ease;
}

.submit:hover:not(:disabled) {
  background: rgba(62, 46, 34, 0.05);
  border-color: rgba(62, 46, 34, 0.55);
}

.submit:disabled {
  color: rgba(62, 46, 34, 0.4);
  border-color: var(--line);
}

/* 游客入口：做成按钮，但比主按钮轻一档——细边框 + 淡文字，不抢登录 */
.guest {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 14px 18px;
  border: 1px solid rgba(62, 46, 34, 0.18);
  border-radius: 0;
  background: none;
  font: inherit;
  font-size: 12px;
  letter-spacing: 0.18em;
  text-indent: 0.18em;
  white-space: nowrap;
  color: rgba(62, 46, 34, 0.58);
  transition:
    color 240ms ease,
    border-color 240ms ease,
    background-color 240ms ease;
}

.guest:hover,
.guest:focus-visible {
  color: var(--ink);
  border-color: rgba(62, 46, 34, 0.45);
  background: rgba(62, 46, 34, 0.03);
}

.guest__arrow {
  font-size: 13px;
  letter-spacing: 0;
  text-indent: 0;
  transition: transform 260ms cubic-bezier(0.65, 0, 0.35, 1);
}

.guest:hover .guest__arrow,
.guest:focus-visible .guest__arrow {
  transform: translateX(5px);
}

.foot__link {
  color: var(--ink);
  text-decoration: none;
  border-bottom: 1px solid rgba(62, 46, 34, 0.35);
  padding-bottom: 2px;
}

.foot__link {
  color: var(--ink);
  text-decoration: none;
  border-bottom: 1px solid rgba(62, 46, 34, 0.35);
  padding-bottom: 2px;
}

.foot {
  margin: 0;
  font-size: 12px;
  font-weight: 300;
  letter-spacing: 0.14em;
  color: rgba(62, 46, 34, 0.4);
}

.tab:focus-visible,
.field__input:focus-visible,
.field__toggle:focus-visible,
.submit:focus-visible,
.guest:focus-visible {
  outline: 1px solid rgba(62, 46, 34, 0.4);
  outline-offset: 4px;
}

/* 窄屏只把字号再收一档，内边距沿用桌面值保证两按钮同高 */
@media (max-width: 720px) {
  .actions {
    gap: 12px;
  }

  .guest {
    font-size: 11px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .tab::after,
  .submit,
  .guest,
  .guest__arrow {
    transition: none;
  }
}
</style>
