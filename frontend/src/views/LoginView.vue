<template>
  <main class="login">
    <!-- 品牌区：告诉来人"这是什么地方、里面有哪些房间" -->
    <section class="stage">
      <BrandMark :size="40" />
      <hgroup class="stage-copy">
        <h1 class="display stage-title">
          推门进来，<br />
          服务都在该在的地方。
        </h1>
        <HandWave :width="160" />
        <p class="stage-sub">
          这里是服务器的大门。登录之后，你会按自己的身份看到能用的服务——不多不少。
        </p>
      </hgroup>

      <ul class="stage-rooms" aria-label="站内服务分区">
        <li v-for="key in CATEGORY_ORDER" :key="key" class="room-tag" :class="`room-tag-${key}`">
          <span class="mono">{{ key }}</span>
          <span>{{ CATEGORY_META[key].label }}</span>
        </li>
      </ul>
    </section>

    <!-- 登录卡片 -->
    <section class="panel">
      <div class="card form-card reveal" :style="{ '--i': 3 }">
        <h2 class="title-page">登录</h2>
        <p class="text-muted form-lead">选一种方式进入。</p>

        <div class="tabs" role="tablist" aria-label="登录方式">
          <button
            v-for="tab in tabs"
            :key="tab.key"
            type="button"
            role="tab"
            class="tab"
            :class="{ active: mode === tab.key }"
            :aria-selected="mode === tab.key"
            :tabindex="mode === tab.key ? 0 : -1"
            @click="switchMode(tab.key)"
          >
            {{ tab.label }}
          </button>
          <span class="tab-ink" :style="{ transform: `translateX(${activeIndex * 100}%)`, width: `${100 / tabs.length}%` }" aria-hidden="true"></span>
        </div>

        <form class="form" novalidate @submit.prevent="submit">
          <div v-if="formError" class="alert" role="alert">{{ formError }}</div>

          <div v-if="mode === 'username'" class="field reveal" style="--i: 1">
            <label class="field-label" for="login-username">用户名</label>
            <input
              id="login-username"
              v-model.trim="form.username"
              class="input"
              type="text"
              autocomplete="username"
              maxlength="32"
              placeholder="注册时填的用户名"
            />
          </div>

          <div v-if="mode !== 'username'" class="field">
            <label class="field-label" for="login-email">邮箱</label>
            <input
              id="login-email"
              v-model.trim="form.email"
              class="input"
              type="email"
              autocomplete="email"
              maxlength="128"
              placeholder="you@example.com"
            />
          </div>

          <div v-if="mode !== 'code'" class="field">
            <label class="field-label" for="login-password">密码</label>
            <div class="input-group">
              <input
                id="login-password"
                v-model="form.password"
                class="input"
                :type="showPassword ? 'text' : 'password'"
                :autocomplete="mode === 'username' ? 'current-password' : 'current-password'"
                maxlength="20"
                placeholder="6–20 位"
              />
              <button type="button" class="btn btn-ghost btn-sm" :aria-pressed="showPassword" @click="showPassword = !showPassword">
                {{ showPassword ? '隐藏' : '显示' }}
              </button>
            </div>
          </div>

          <template v-if="mode === 'code'">
            <div class="field">
              <label class="field-label" for="login-code">验证码</label>
              <div class="input-group">
                <input
                  id="login-code"
                  v-model.trim="form.code"
                  class="input"
                  type="text"
                  inputmode="numeric"
                  autocomplete="one-time-code"
                  maxlength="6"
                  placeholder="6 位数字，5 分钟内有效"
                />
                <button type="button" class="btn btn-secondary btn-sm code-send" :disabled="countdown > 0 || sending" @click="sendCode">
                  <template v-if="countdown > 0">{{ countdown }}s 后重发</template>
                  <template v-else>{{ form.codeSent ? '重新发送' : '发送验证码' }}</template>
                </button>
              </div>
              <span v-if="codeHint" class="field-hint">{{ codeHint }}</span>
            </div>
          </template>

          <button type="submit" class="btn btn-primary btn-block submit" :disabled="auth.pending">
            <span v-if="auth.pending" class="spinner" aria-hidden="true"></span>
            {{ auth.pending ? '正在进入…' : '登录' }}
          </button>
        </form>

        <p class="form-foot text-faint">
          注册入口随首页一起重建中；需要账号请先找管理员开通。
        </p>
      </div>
    </section>
  </main>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BrandMark from '@/components/BrandMark.vue'
import HandWave from '@/components/HandWave.vue'
import { sendEmailCode } from '@/api/auth'
import { smtpEnabled } from '@/config'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { CATEGORY_META, CATEGORY_ORDER } from '@/utils/labels'

const auth = useAuthStore()
const toast = useToastStore()
const route = useRoute()
const router = useRouter()

const tabs = computed(() => {
  const list = [
    { key: 'username', label: '用户名登录' },
    { key: 'email', label: '邮箱登录' },
  ]
  // D011：SMTP 未配置时不渲染验证码登录
  if (smtpEnabled) list.push({ key: 'code', label: '验证码登录' })
  return list
})

const mode = ref('username')
const activeIndex = computed(() => Math.max(0, tabs.value.findIndex((tab) => tab.key === mode.value)))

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
    // 首页尚未重建（D019）：有明确回跳地址才跳，否则留在登录页并告知
    const target = route.query.redirect
    const canRedirect = typeof target === 'string' && target.startsWith('/') && target !== '/'
    if (canRedirect) {
      router.replace(target)
      return
    }
    toast.push(`登录成功：${auth.user?.username ?? ''}。首页还在重建中。`, 'success')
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
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr);
  min-height: 100vh;
}

/* ---------- 品牌区 ---------- */

.stage {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: var(--sp-8);
  padding: var(--sp-12) clamp(32px, 6vw, 96px);
  background: rgba(251, 234, 232, 0.72);
  border-right: 1px solid var(--c-border);
  position: relative;
  overflow: hidden;
}

/* 墙上一道很淡的"门框"，让品牌区有点空间感 */
.stage::after {
  content: '';
  position: absolute;
  right: -80px;
  bottom: -120px;
  width: 360px;
  height: 420px;
  border: 2px solid rgba(195, 39, 43, 0.12);
  border-radius: 180px 180px 0 0;
  pointer-events: none;
}

.stage-copy {
  display: grid;
  gap: var(--sp-3);
  max-width: 460px;
}

.stage-title {
  font-size: clamp(30px, 3.4vw, 42px);
  animation: reveal-up 520ms var(--ease-out) both;
}

.stage-copy :deep(.wave) {
  animation: reveal-up 520ms var(--ease-out) 120ms both;
}

.stage-sub {
  font-size: 15px;
  color: var(--c-text-2);
  max-width: 400px;
  animation: reveal-up 520ms var(--ease-out) 200ms both;
}

.stage-rooms {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
  animation: reveal-up 520ms var(--ease-out) 280ms both;
}

.room-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border: 1px solid currentColor;
  border-radius: 4px;
  font-size: 13px;
  font-weight: 500;
  background: var(--c-card);
}

.room-tag-A {
  color: var(--cat-a-text);
}

.room-tag-S {
  color: var(--cat-s-text);
}

.room-tag-O {
  color: var(--cat-o-text);
}

.room-tag-F {
  color: var(--cat-f-text);
}

/* ---------- 登录卡片 ---------- */

.panel {
  display: grid;
  place-items: center;
  padding: var(--sp-8) var(--sp-6);
}

.form-card {
  width: min(100%, 440px);
  padding: var(--sp-8) var(--sp-8) var(--sp-6);
  display: grid;
  gap: var(--sp-4);
}

.form-lead {
  font-size: 14px;
  margin-top: calc(var(--sp-2) * -1);
}

.tabs {
  position: relative;
  display: flex;
  border-bottom: 1px solid var(--c-border);
  margin-top: var(--sp-2);
}

.tab {
  flex: 1;
  padding: 10px 0 12px;
  border: 0;
  background: transparent;
  color: var(--c-text-2);
  font-size: 14px;
  font-weight: 500;
  border-radius: var(--r-ctl) var(--r-ctl) 0 0;
  transition: color var(--dur-fast) ease;
}

.tab:hover {
  color: var(--c-text);
}

.tab.active {
  color: var(--c-primary);
}

/* 滑动的红线：跟着当前 Tab 走 */
.tab-ink {
  position: absolute;
  left: 0;
  bottom: -1px;
  height: 2px;
  background: var(--c-primary);
  transition: transform var(--dur-base) var(--ease-out);
}

.form {
  display: grid;
  gap: var(--sp-4);
}

.alert {
  padding: 10px 14px;
  border: 1px solid #e8c4c5;
  border-radius: var(--r-ctl);
  background: #fbecec;
  color: var(--c-error);
  font-size: 13px;
}

.code-send {
  min-width: 112px;
}

.submit {
  margin-top: var(--sp-2);
}

.spinner {
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255, 255, 255, 0.5);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.form-foot {
  text-align: center;
  font-size: 14px;
  color: var(--c-text-2);
  margin-top: var(--sp-2);
}

/* ---------- 响应式 ---------- */

@media (max-width: 1023px) {
  .login {
    grid-template-columns: 1fr;
  }

  .stage {
    flex-direction: row;
    align-items: center;
    gap: var(--sp-4);
    padding: var(--sp-4) var(--sp-4);
    border-right: 0;
    border-bottom: 1px solid var(--c-border);
  }

  .stage-copy,
  .stage-rooms {
    display: none;
  }

  .panel {
    padding: var(--sp-6) var(--sp-4);
    align-items: start;
  }

  .form-card {
    padding: var(--sp-6) var(--sp-4);
  }
}
</style>
