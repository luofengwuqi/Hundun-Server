<template>
  <main class="login">
    <SnowFall active />

    <section class="pane">
      <p class="wordmark">HUNDUN SERVER</p>

      <div class="head">
        <h1 class="title">推门进来。</h1>
        <p class="lead">门后是几间屋子，按你的身份开着。</p>
      </div>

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

        <div v-if="mode !== 'username'" class="field">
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

        <button type="submit" class="submit" :disabled="auth.pending">
          {{ auth.pending ? '正在进入…' : '登录' }}
        </button>
      </form>

      <p class="foot">注册入口暂未开放；需要账号，找管理员开通。</p>
    </section>

    <img class="art" :src="snow" alt="" aria-hidden="true" />
  </main>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SnowFall from '@/components/SnowFall.vue'
import snow from '@/assets/images/snowfield-dusk.jpg'
import { sendEmailCode } from '@/api/auth'
import { smtpEnabled } from '@/config'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const tabs = computed(() => {
  const list = [
    { key: 'username', label: '用户名' },
    { key: 'email', label: '邮箱' },
  ]
  // D011：SMTP 未配置时不渲染验证码登录
  if (smtpEnabled) list.push({ key: 'code', label: '验证码' })
  return list
})

const mode = ref('username')

const form = reactive({ username: '', email: '', password: '', code: '', codeSent: false })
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
  if (mode.value === 'email' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) return '请填写正确的邮箱。'
  if (mode.value === 'code' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) return '请填写正确的邮箱。'
  if (mode.value !== 'code' && !form.password) return '请填写密码。'
  if (mode.value === 'code' && !/^\d{6}$/.test(form.code)) return '验证码是 6 位数字。'
  return ''
}

function payload() {
  if (mode.value === 'username') return { username: form.username, password: form.password }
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
.login {
  --paper: #fbf2df;
  --ink: #3e2e22;
  --line: rgba(62, 46, 34, 0.18);
  --rust: #8c4a31;

  position: relative;
  min-height: 100vh;
  min-height: 100svh;
  overflow: hidden;
  background: var(--paper);
  color: var(--ink);
  font-family: 'Noto Serif CJK SC', 'Songti SC', 'Noto Serif', serif;
}

/* ---------- 表单区 ---------- */

.pane {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  gap: clamp(28px, 4vh, 48px);
  width: min(46vw, 560px);
  padding: clamp(40px, 9vh, 96px) clamp(24px, 8vw, 128px) clamp(32px, 8vh, 72px);
}

.wordmark {
  margin: 0;
  font-size: 12px;
  font-weight: 300;
  letter-spacing: 0.5em;
  text-indent: 0.5em;
  text-transform: uppercase;
  color: rgba(62, 46, 34, 0.6);
}

.title {
  margin: 0 0 14px;
  font-size: clamp(34px, 4.6vw, 62px);
  font-weight: 300;
  line-height: 1.2;
  letter-spacing: 0.04em;
}

.lead {
  margin: 0;
  font-size: 14px;
  font-weight: 300;
  line-height: 1.9;
  letter-spacing: 0.14em;
  color: rgba(62, 46, 34, 0.56);
}

/* ---------- 表单 ---------- */

.form {
  display: grid;
  gap: clamp(20px, 2.6vh, 28px);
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
  color: rgba(62, 46, 34, 0.44);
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
  color: rgba(62, 46, 34, 0.28);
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
  color: rgba(62, 46, 34, 0.28);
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

.submit {
  justify-self: start;
  margin-top: 4px;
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

.foot {
  margin: 0;
  font-size: 12px;
  font-weight: 300;
  letter-spacing: 0.14em;
  color: rgba(62, 46, 34, 0.4);
}

/* ---------- 右下那张雪原 ---------- */

.art {
  position: absolute;
  right: -2%;
  bottom: 0;
  z-index: 1;
  width: 58%;
  /* 让盒子就是图片本身的比例，遮罩才会贴着画面边缘淡出 */
  aspect-ratio: 16 / 9;
  height: auto;
  object-fit: contain;
  object-position: 100% 100%;
  opacity: 1;
  pointer-events: none;
  mix-blend-mode: multiply;
  /* 径向遮罩管左右与下缘，再加一道纵向渐隐，掐掉图片上边那条硬边 */
  /* 左缘与上缘各拉一道长渐隐，让画面从纸里"长"出来，而不是贴上去一个矩形 */
  mask-image:
    linear-gradient(to right, transparent 0%, #000 46%),
    linear-gradient(to bottom, transparent 0%, #000 42%);
  mask-composite: intersect;
  -webkit-mask-image:
    linear-gradient(to right, transparent 0%, #000 46%),
    linear-gradient(to bottom, transparent 0%, #000 42%);
  -webkit-mask-composite: source-in;
}

/* 键盘用户也要看得见焦点 */
.tab:focus-visible,
.field__input:focus-visible,
.field__toggle:focus-visible,
.submit:focus-visible {
  outline: 1px solid rgba(62, 46, 34, 0.4);
  outline-offset: 4px;
}

/* ---------- 窄屏：表单独占，画压到底部 ---------- */

@media (max-width: 720px) {
  .pane {
    width: 100%;
    padding: 12vh 24px 12vh;
  }

  .title {
    font-size: clamp(30px, 9vw, 44px);
  }

  .art {
    right: -10%;
    width: 108%;
    aspect-ratio: 16 / 9;
    height: auto;
    object-position: 88% 100%;
    mask-image: radial-gradient(120% 120% at 90% 100%, #000 52%, transparent 82%);
    -webkit-mask-image: radial-gradient(120% 120% at 90% 100%, #000 52%, transparent 82%);
  }

  .submit {
    justify-self: stretch;
  }
}

@media (prefers-reduced-motion: reduce) {
  .tab::after,
  .submit {
    transition: none;
  }
}
</style>
