<template>
  <main class="register">
    <div class="card form-card reveal">
      <RouterLink to="/login" class="back">
        <svg width="16" height="16" viewBox="0 0 18 18" fill="none" aria-hidden="true">
          <path d="M15 9H4M8 4.5 3.5 9 8 13.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
        回去登录
      </RouterLink>

      <hgroup class="head">
        <h1 class="title-page">注册</h1>
        <HandWave :width="72" />
      </hgroup>
      <p class="text-muted lead">
        填个用户名、邮箱和密码就行。邀请码可以不填——不填就是<span class="pill pill-id-GUEST">游客</span>，只能进开放区。
      </p>

      <form class="form" novalidate @submit.prevent="submit">
        <div v-if="formError && !inviteError" class="alert" role="alert">{{ formError }}</div>

        <div class="field">
          <label class="field-label" for="reg-username">用户名</label>
          <input
            id="reg-username"
            v-model.trim="form.username"
            class="input"
            type="text"
            autocomplete="username"
            maxlength="32"
            placeholder="1–32 个字符，登录时用"
            :aria-invalid="errors.username ? 'true' : 'false'"
            @blur="touch('username')"
          />
          <span v-if="errors.username" class="field-error">{{ errors.username }}</span>
        </div>

        <div class="field">
          <label class="field-label" for="reg-email">邮箱</label>
          <input
            id="reg-email"
            v-model.trim="form.email"
            class="input"
            type="email"
            autocomplete="email"
            maxlength="128"
            placeholder="用于邮箱登录和接收验证码"
            :aria-invalid="errors.email ? 'true' : 'false'"
            @blur="touch('email')"
          />
          <span v-if="errors.email" class="field-error">{{ errors.email }}</span>
        </div>

        <div class="two">
          <div class="field">
            <label class="field-label" for="reg-password">密码</label>
            <div class="input-group">
              <input
                id="reg-password"
                v-model="form.password"
                class="input"
                :type="showPassword ? 'text' : 'password'"
                autocomplete="new-password"
                maxlength="20"
                placeholder="6–20 位"
                :aria-invalid="errors.password ? 'true' : 'false'"
                @blur="touch('password')"
              />
              <button type="button" class="btn btn-ghost btn-sm" :aria-pressed="showPassword" @click="showPassword = !showPassword">
                {{ showPassword ? '隐藏' : '显示' }}
              </button>
            </div>
            <span v-if="errors.password" class="field-error">{{ errors.password }}</span>
          </div>

          <div class="field">
            <label class="field-label" for="reg-confirm">再输一遍</label>
            <input
              id="reg-confirm"
              v-model="form.confirm"
              class="input"
              type="password"
              autocomplete="new-password"
              maxlength="20"
              placeholder="确认密码"
              :aria-invalid="errors.confirm ? 'true' : 'false'"
              @blur="touch('confirm')"
            />
            <span v-if="errors.confirm" class="field-error">{{ errors.confirm }}</span>
          </div>
        </div>

        <div class="field invite" :class="{ 'invite-bad': inviteError }">
          <label class="field-label" for="reg-invite">
            邀请码
            <span class="text-faint">选填</span>
          </label>
          <input
            id="reg-invite"
            v-model.trim="form.inviteCode"
            class="input"
            type="text"
            maxlength="32"
            placeholder="有的话填上，会按码预设的身份注册"
            autocomplete="off"
            :aria-invalid="inviteError ? 'true' : 'false'"
          />
          <!-- A09：邀请码无效 / 过期 / 用尽 → 提示，并可一键改为无码注册（游客） -->
          <div v-if="inviteError" class="invite-help" role="alert">
            <span class="field-error">{{ inviteError }}</span>
            <button type="button" class="btn btn-ghost btn-sm" @click="dropInvite">不填了，直接注册为游客</button>
          </div>
          <span v-else class="field-hint">没有邀请码？留空即可。</span>
        </div>

        <button type="submit" class="btn btn-primary btn-block" :disabled="auth.pending">
          <span v-if="auth.pending" class="spinner" aria-hidden="true"></span>
          {{ auth.pending ? '正在注册…' : form.inviteCode ? '用邀请码注册' : '注册为游客' }}
        </button>
      </form>
    </div>
  </main>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import HandWave from '@/components/HandWave.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

const form = reactive({ username: '', email: '', password: '', confirm: '', inviteCode: '' })
const errors = reactive({ username: '', email: '', password: '', confirm: '' })
const formError = ref('')
const inviteError = ref('')
const showPassword = ref(false)

const RULES = {
  username: (value) => {
    if (!value) return '请填写用户名。'
    if (value.length > 32) return '用户名最多 32 个字符。'
    return ''
  },
  email: (value) => {
    if (!value) return '请填写邮箱。'
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) return '邮箱格式不太对。'
    return ''
  },
  password: (value) => {
    if (!value) return '请填写密码。'
    if (value.length < 6 || value.length > 20) return '密码长度需在 6–20 位之间。'
    return ''
  },
  confirm: (value) => {
    if (value !== form.password) return '两次输入的密码不一样。'
    return ''
  },
}

function touch(key) {
  errors[key] = RULES[key](form[key])
}

function validateAll() {
  let ok = true
  Object.keys(RULES).forEach((key) => {
    touch(key)
    if (errors[key]) ok = false
  })
  return ok
}

function dropInvite() {
  form.inviteCode = ''
  inviteError.value = ''
}

async function submit() {
  formError.value = ''
  inviteError.value = ''
  if (!validateAll()) return

  const payload = { username: form.username, email: form.email, password: form.password }
  if (form.inviteCode) payload.inviteCode = form.inviteCode

  try {
    await auth.register(payload)
    router.replace('/')
  } catch (error) {
    // 409：邀请码无效 / 过期 / 已用尽（IMPLEMENTATION §7.4）
    if (error.status === 409 && form.inviteCode) inviteError.value = error.message
    else formError.value = error.message
  }
}
</script>

<style scoped>
.register {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: var(--sp-8) var(--sp-4);
}

.form-card {
  width: min(100%, 520px);
  padding: var(--sp-8);
  display: grid;
  gap: var(--sp-4);
}

.back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--c-text-2);
  text-decoration: none;
  width: fit-content;
}

.back:hover {
  color: var(--c-primary);
}

.head {
  display: grid;
  gap: var(--sp-2);
}

.lead {
  font-size: 14px;
}

.lead .pill {
  vertical-align: 1px;
  margin: 0 2px;
}

.form {
  display: grid;
  gap: var(--sp-4);
}

.two {
  display: grid;
  grid-template-columns: 1fr 1fr;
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

.invite {
  padding: var(--sp-4);
  border: 1px dashed var(--c-border);
  border-radius: var(--r-card);
  background: rgba(255, 248, 232, 0.72);
  transition: border-color var(--dur-base) ease;
}

.invite:focus-within {
  border-color: var(--c-warn);
}

.invite-bad {
  border-color: var(--c-error);
}

.invite-help {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-2);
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

@media (max-width: 639px) {
  .form-card {
    padding: var(--sp-6) var(--sp-4);
  }

  .two {
    grid-template-columns: 1fr;
  }
}
</style>
