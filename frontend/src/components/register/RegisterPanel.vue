<template>
  <div class="auth-panel">
    <h1 class="title">Hundun Server</h1>

    <form class="form" novalidate :aria-busy="auth.pending" @input="clearError" @submit.prevent="submit">
      <div class="field">
        <label class="field__label" for="reg-username">用户名</label>
        <input
          id="reg-username"
          v-model.trim="form.username"
          v-bind="fieldFeedback('reg-username')"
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
          v-bind="fieldFeedback('reg-email')"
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
          v-bind="fieldFeedback('reg-phone')"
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
            v-bind="fieldFeedback('reg-password')"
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
          v-bind="fieldFeedback('reg-confirm')"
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
          v-bind="fieldFeedback('reg-invite', 'reg-invite-hint')"
          class="field__input"
          type="text"
          maxlength="32"
          placeholder="有就填，没有就注册为访客"
        />
        <span id="reg-invite-hint" class="field__hint">邀请码决定你注册后默认能进哪些服务。</span>
      </div>

      <p v-if="formError" id="register-error" class="error" role="alert">{{ formError }}</p>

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
import { reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthFormFeedback, isEmail, isPhone } from '@/composables/useAuthFormFeedback'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()
const { formError, clearError, showError, fieldFeedback } = useAuthFormFeedback('register-error')
const form = reactive({ username: '', email: '', phone: '', password: '', confirm: '', inviteCode: '' })
const showPassword = ref(false)

function validate() {
  if (!form.username) return ['请填写用户名。', 'reg-username']
  if (form.username.length > 32) return ['用户名最多 32 位。', 'reg-username']
  if (!isEmail(form.email)) return ['请填写正确的邮箱。', 'reg-email']
  if (form.phone && !isPhone(form.phone)) return ['手机号格式不对，或者留空。', 'reg-phone']
  if (form.password.length < 6 || form.password.length > 20) return ['密码需要 6–20 位。', 'reg-password']
  if (form.password !== form.confirm) return ['两次输入的密码不一致。', 'reg-confirm']
  return null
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
    await auth.register({
      username: form.username,
      email: form.email,
      phone: form.phone || null,
      password: form.password,
      inviteCode: form.inviteCode || null,
    })
    toast.push('注册成功，已登录。', 'success')
    await router.replace('/')
  } catch (error) {
    showError(error.message || '注册失败，请稍后再试。')
  }
}
</script>

<style scoped>
@media (max-width: 720px) {
  .submit {
    justify-self: stretch;
  }
}
</style>
