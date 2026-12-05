<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import BrandPanel from '@/components/BrandPanel.vue'
import SealStamp from '@/components/SealStamp.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppField from '@/components/ui/AppField.vue'
import { ApiError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

const form = reactive({
  inviteCode: '',
  username: '',
  email: '',
  password: '',
  confirm: '',
})

const errors = reactive({
  inviteCode: '',
  username: '',
  email: '',
  password: '',
  confirm: '',
})

const formError = ref('')
const showPassword = ref(false)
const showConfirm = ref(false)

const fieldIds = {
  inviteCode: 'register-invite',
  username: 'register-username',
  email: 'register-email',
  password: 'register-password',
  confirm: 'register-confirm',
}

const isEmail = (value) => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim())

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

function validate() {
  clearErrors()
  const username = form.username.trim()

  if (!username) errors.username = '先给自己起个用户名。'
  else if (username.length > 32) errors.username = '用户名最多 32 个字符。'

  if (!form.email.trim()) errors.email = '填一个邮箱，以后收验证码要用。'
  else if (!isEmail(form.email)) errors.email = '这个邮箱格式不太对，检查一下。'
  else if (form.email.trim().length > 128) errors.email = '邮箱太长了。'

  if (!form.password) errors.password = '设置一个密码。'
  else if (form.password.length < 6) errors.password = '密码至少 6 位。'
  else if (form.password.length > 20) errors.password = '密码最多 20 位。'

  if (!form.confirm) errors.confirm = '再输入一次密码。'
  else if (form.confirm !== form.password) errors.confirm = '两次输入的密码不一致。'

  if (form.inviteCode.trim().length > 32) errors.inviteCode = '邀请码最多 32 个字符。'

  return !Object.values(errors).some(Boolean)
}

function focusFirstError() {
  const key = Object.keys(errors).find((name) => errors[name])
  if (key) document.getElementById(fieldIds[key])?.focus()
}

function applyApiError(error) {
  if (!(error instanceof ApiError)) {
    formError.value = '连不上服务器，请确认网络后再试。'
    return
  }

  if (error.status === 409) {
    const message = error.message || ''
    if (message.includes('用户名')) errors.username = `${message}，换一个试试。`
    else if (message.includes('邮箱')) errors.email = `${message}，换一个，或直接去登录。`
    else if (message.includes('邀请码')) {
      errors.inviteCode = `${message}。没有邀请码可以留空，注册为访客。`
    } else formError.value = message
    focusFirstError()
    return
  }

  if (error.status === 429) {
    formError.value = '尝试太频繁，歇一会儿再试。'
  } else if (error.status === 503) {
    formError.value = '注册服务暂未开启，请稍后再试。'
  } else {
    formError.value = error.message || '注册失败，请稍后再试。'
  }
}

async function handleSubmit() {
  formError.value = ''
  if (!validate()) {
    focusFirstError()
    return
  }

  try {
    const user = await auth.register({
      username: form.username.trim(),
      email: form.email.trim(),
      password: form.password,
      inviteCode: form.inviteCode.trim() || null,
    })
    toast.push(`注册成功，欢迎你，${user?.username || '新朋友'}。`, 'success')
    router.replace({ name: 'home' })
  } catch (error) {
    applyApiError(error)
  }
}
</script>

<template>
  <div class="register-page">
    <span class="register-rail" aria-hidden="true">馄饨 · 内部服务导航</span>

    <main class="register-shell">
      <BrandPanel class="register-shell__brand" />

      <section class="register-panel" aria-label="注册">
        <div class="register-card">
          <SealStamp class="register-card__seal" />

          <header class="register-card__head">
            <span class="register-card__rule" aria-hidden="true" />
            <h2 class="register-card__title">注册</h2>
            <p class="register-card__sub">先留个名字，再挑身份进门。</p>
          </header>

          <form class="register-form" novalidate @submit.prevent="handleSubmit">
            <div class="invite">
              <AppField
                id="register-invite"
                v-model="form.inviteCode"
                label="邀请码"
                placeholder="有就填，没有留空"
                autocomplete="off"
                :maxlength="32"
                :error="errors.inviteCode"
                @update:model-value="clearError('inviteCode')"
              >
                <template #label-extra>
                  <span class="invite__tag">选填</span>
                </template>
              </AppField>
              <p class="invite__note">
                没有邀请码可以留空，注册为访客；有邀请码就按邀请码里的身份进门。
              </p>
            </div>

            <AppField
              id="register-username"
              v-model="form.username"
              label="用户名"
              placeholder="你想在这里被怎么称呼"
              autocomplete="username"
              :maxlength="32"
              :error="errors.username"
              @update:model-value="clearError('username')"
            />

            <AppField
              id="register-email"
              v-model="form.email"
              label="邮箱"
              type="email"
              placeholder="you@example.com"
              autocomplete="email"
              inputmode="email"
              :maxlength="128"
              :error="errors.email"
              @update:model-value="clearError('email')"
            />

            <AppField
              id="register-password"
              v-model="form.password"
              label="密码"
              :type="showPassword ? 'text' : 'password'"
              placeholder="6–20 位，别太好猜"
              autocomplete="new-password"
              :maxlength="20"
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

            <AppField
              id="register-confirm"
              v-model="form.confirm"
              label="确认密码"
              :type="showConfirm ? 'text' : 'password'"
              placeholder="再输入一次密码"
              autocomplete="new-password"
              :maxlength="20"
              :error="errors.confirm"
              @update:model-value="clearError('confirm')"
            >
              <template #suffix>
                <button
                  class="field__suffix"
                  :class="{ 'is-revealed': showConfirm }"
                  type="button"
                  :aria-label="showConfirm ? '隐藏确认密码' : '显示确认密码'"
                  :aria-pressed="showConfirm"
                  @click="showConfirm = !showConfirm"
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

            <p v-if="formError" class="form-alert" role="alert">{{ formError }}</p>

            <AppButton class="register-form__submit" type="submit" block :loading="auth.pending">
              {{ auth.pending ? '正在注册…' : '注册并进入' }}
            </AppButton>

            <p class="register-form__hint">注册后，只显示你这个身份能看的服务。</p>
          </form>

          <p class="register-card__foot">
            已经有账号了？
            <RouterLink class="register-card__link" to="/login">直接登录</RouterLink>
          </p>
        </div>

        <p class="register-panel__note">注册即视为你已获得这台服务器的访问许可。</p>
      </section>
    </main>
  </div>
</template>

<style scoped>
.register-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100dvh;
  padding: 56px 24px;
}

.register-rail {
  position: fixed;
  top: 50%;
  left: 28px;
  transform: translateY(-50%);
  color: var(--c-ink-3);
  font-size: var(--fs-label);
  letter-spacing: 0.32em;
  writing-mode: vertical-rl;
  user-select: none;
}

.register-shell {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 456px;
  align-items: center;
  gap: 72px;
  width: 100%;
  max-width: 1000px;
}

.register-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.register-card {
  position: relative;
  padding: 34px 32px 26px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background-color: var(--c-card);
  background-image: var(--texture-grain);
  box-shadow: var(--shadow-card);
  animation: card-in 0.72s 0.3s var(--ease-out) both;
}

.register-card__seal {
  position: absolute;
  top: -18px;
  right: 24px;
}

.register-card__head {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.register-card__rule {
  width: 26px;
  height: 3px;
  margin-bottom: 10px;
  border-radius: var(--r-pill);
  background: var(--c-primary);
  transform-origin: left center;
  animation: rule-grow 0.5s 0.56s var(--ease-out) both;
}

.register-card__title {
  color: var(--c-ink);
  font-size: var(--fs-title);
  font-weight: 500;
  letter-spacing: 0.02em;
}

.register-card__sub {
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.register-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 22px;
}

.invite {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px 14px 13px;
  border: 1px dashed var(--c-line);
  border-radius: 12px;
  background: var(--c-bg);
}

.invite__tag {
  padding: 2px 8px;
  border: 1px solid rgba(181, 118, 42, 0.32);
  border-radius: var(--r-pill);
  background: var(--c-f-bg);
  color: var(--c-f-ink);
  font-size: var(--fs-label);
  font-weight: 400;
  line-height: 1.4;
  white-space: nowrap;
}

.invite__note {
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  line-height: 1.6;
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

.form-alert {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 2px;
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

.register-form__submit {
  margin-top: 4px;
}

.register-form__hint {
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  text-align: center;
}

.register-card__foot {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--c-line);
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  text-align: center;
}

.register-card__link {
  margin-left: 2px;
  font-weight: 500;
  text-decoration: underline;
  text-decoration-color: rgba(195, 39, 43, 0.35);
  text-underline-offset: 3px;
}

.register-card__link:hover {
  text-decoration-color: currentColor;
}

.register-panel__note {
  color: var(--c-ink-2);
  font-size: var(--fs-micro);
  text-align: center;
}

@keyframes card-in {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes rule-grow {
  from {
    opacity: 0;
    transform: scaleX(0.2);
  }
  to {
    opacity: 1;
    transform: scaleX(1);
  }
}

@media (max-width: 1023px) {
  .register-rail {
    display: none;
  }

  .register-shell {
    grid-template-columns: minmax(0, 460px);
    justify-content: center;
    gap: 34px;
  }
}

@media (max-width: 639px) {
  .register-page {
    align-items: flex-start;
    padding: 28px 16px 36px;
  }

  .register-shell {
    gap: 26px;
  }

  .register-card {
    padding: 26px 18px 22px;
  }

  .register-card__seal {
    top: -16px;
    right: 18px;
  }

  .register-form {
    margin-top: 18px;
  }
}
</style>
