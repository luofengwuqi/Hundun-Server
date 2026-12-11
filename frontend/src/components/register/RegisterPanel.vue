<template>
  <div class="panel">
    <h1 class="title">Hundun Server</h1>

    <form class="form" novalidate @submit.prevent="submit">
      <div class="field">
        <label class="field__label" for="reg-username">用户名</label>
        <input
          id="reg-username"
          v-model.trim="form.username"
          class="field__input"
          type="text"
          autocomplete="username"
          maxlength="32"
          placeholder="登录时用它，1–32 位"
        />
      </div>

      <div class="field">
        <label class="field__label" for="reg-email">邮箱</label>
        <input
          id="reg-email"
          v-model.trim="form.email"
          class="field__input"
          type="email"
          autocomplete="email"
          maxlength="128"
          placeholder="you@example.com"
        />
      </div>

      <div class="field">
        <label class="field__label" for="reg-phone">手机号（选填）</label>
        <input
          id="reg-phone"
          v-model.trim="form.phone"
          class="field__input"
          type="tel"
          inputmode="numeric"
          autocomplete="tel"
          maxlength="20"
          placeholder="填了就能用手机号 + 密码登录"
        />
      </div>

      <div class="field">
        <label class="field__label" for="reg-password">密码</label>
        <span class="field__row">
          <input
            id="reg-password"
            v-model="form.password"
            class="field__input"
            :type="showPassword ? 'text' : 'password'"
            autocomplete="new-password"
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

      <div class="field">
        <label class="field__label" for="reg-confirm">确认密码</label>
        <input
          id="reg-confirm"
          v-model="form.confirm"
          class="field__input"
          :type="showPassword ? 'text' : 'password'"
          autocomplete="new-password"
          maxlength="20"
          placeholder="再输一次"
        />
      </div>

      <div class="field">
        <label class="field__label" for="reg-invite">邀请码（选填）</label>
        <input
          id="reg-invite"
          v-model.trim="form.inviteCode"
          class="field__input"
          type="text"
          maxlength="32"
          placeholder="有就填，没有就注册为访客"
        />
        <span class="field__hint">邀请码决定你注册后默认能进哪些服务。</span>
      </div>

      <p v-if="formError" class="error" role="alert">{{ formError }}</p>

      <button type="submit" class="submit" :disabled="auth.pending">
        {{ auth.pending ? '正在注册…' : '注册' }}
      </button>
    </form>

    <p class="foot">
      已经有账号？
      <RouterLink class="foot__link" to="/login">去登录</RouterLink>
    </p>
  </div>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

const form = reactive({ username: '', email: '', phone: '', password: '', confirm: '', inviteCode: '' })
const showPassword = ref(false)
const formError = ref('')

// 用户一开始改，就把上一条报错收掉，别让它挂在底下晃
watch(
  () => [form.username, form.email, form.phone, form.password, form.confirm, form.inviteCode],
  () => {
    if (formError.value) formError.value = ''
  },
)

// 用户一开始改，就把上一条报错收掉，别让它挂在底下晃
watch(
  () => [form.username, form.email, form.phone, form.password, form.confirm, form.inviteCode],
  () => {
    if (formError.value) formError.value = ''
  },
)

function validate() {
  if (!form.username) return '请填写用户名。'
  if (form.username.length > 32) return '用户名最多 32 位。'
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) return '请填写正确的邮箱。'
  if (form.phone && !/^1[3-9]\d{9}$/.test(form.phone.replace(/[\s-]/g, ''))) {
    return '手机号格式不对，或者留空。'
  }
  if (form.password.length < 6 || form.password.length > 20) return '密码需要 6–20 位。'
  if (form.password !== form.confirm) return '两次输入的密码不一致。'
  return ''
}

async function submit() {
  formError.value = ''
  const problem = validate()
  if (problem) {
    formError.value = problem
    return
  }

  try {
    await auth.register({
      username: form.username,
      email: form.email,
      phone: form.phone || null,
      password: form.password,
      inviteCode: form.inviteCode || null,
    })
    router.replace('/')
  } catch (error) {
    formError.value = error.message || '注册失败，请稍后再试。'
  }
}
</script>

<style scoped>
.panel {
  display: flex;
  flex-direction: column;
  gap: clamp(24px, 3.2vh, 40px);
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
  gap: clamp(16px, 2.2vh, 24px);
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
}

.field__toggle:hover {
  color: var(--ink);
}

.field__hint {
  font-size: 12px;
  font-weight: 300;
  letter-spacing: 0.06em;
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
  color: rgba(62, 46, 34, 0.5);
}

.foot__link {
  color: var(--ink);
  text-decoration: none;
  border-bottom: 1px solid rgba(62, 46, 34, 0.35);
  padding-bottom: 2px;
}

.field__toggle:focus-visible,
.submit:focus-visible,
.foot__link:focus-visible {
  outline: 1px solid rgba(62, 46, 34, 0.4);
  outline-offset: 4px;
}

@media (max-width: 720px) {
  .title {
    font-size: clamp(24px, 7.5vw, 34px);
  }

  .submit {
    justify-self: stretch;
  }
}
</style>
