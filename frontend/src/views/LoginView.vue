<script setup>
import { useRoute, useRouter } from 'vue-router'
import BrandPanel from '@/components/BrandPanel.vue'
import LoginForm from '@/components/LoginForm.vue'
import SealStamp from '@/components/SealStamp.vue'
import { smtpEnabled } from '@/config'

const route = useRoute()
const router = useRouter()

// 只接受站内路径，避免 redirect 参数被拿去做外跳。
function safeRedirect(value) {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')
    ? value
    : '/home'
}

function handleSuccess() {
  router.replace(safeRedirect(route.query.redirect))
}
</script>

<template>
  <div class="login-page">
    <span class="login-rail" aria-hidden="true">馄饨 · 内部服务导航</span>

    <main class="login-shell">
      <BrandPanel class="login-shell__brand" />

      <section class="login-panel" aria-label="登录">
        <div class="login-card">
          <SealStamp class="login-card__seal" />

          <header class="login-card__head">
            <span class="login-card__rule" aria-hidden="true" />
            <h2 class="login-card__title">登录</h2>
            <p class="login-card__sub">用你惯用的方式进来。</p>
          </header>

          <LoginForm :smtp-enabled="smtpEnabled" @success="handleSuccess" />

          <p class="login-card__foot">
            还没有账号？
            <RouterLink class="login-card__link" to="/register">
              <span class="login-card__link-text">注册</span><span class="login-card__link-note">（可填邀请码）</span>
            </RouterLink>
          </p>
        </div>

        <p class="login-panel__note">登录即视为你已获得这台服务器的访问许可。</p>
      </section>
    </main>
  </div>
</template>

<style scoped>
.login-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100dvh;
  padding: 56px 24px;
}

.login-rail {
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

.login-shell {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 412px;
  align-items: center;
  gap: 72px;
  width: 100%;
  max-width: 960px;
}

.login-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.login-card {
  position: relative;
  padding: 34px 32px 26px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background-color: var(--c-card);
  background-image: var(--texture-grain);
  box-shadow: var(--shadow-card);
  animation: card-in 0.72s 0.3s var(--ease-out) both;
}

.login-card__seal {
  position: absolute;
  top: -18px;
  right: 24px;
}

.login-card__head {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.login-card__rule {
  width: 26px;
  height: 3px;
  margin-bottom: 10px;
  border-radius: var(--r-pill);
  background: var(--c-primary);
  transform-origin: left center;
  animation: rule-grow 0.5s 0.56s var(--ease-out) both;
}

.login-card__title {
  color: var(--c-ink);
  font-size: var(--fs-title);
  font-weight: 500;
  letter-spacing: 0.02em;
}

.login-card__sub {
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.login-card__foot {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--c-line);
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  text-align: center;
}

.login-card__link {
  margin-left: 2px;
}

.login-card__link-text {
  font-weight: 500;
  text-decoration: underline;
  text-decoration-color: rgba(195, 39, 43, 0.35);
  text-underline-offset: 3px;
}

.login-card__link:hover .login-card__link-text {
  text-decoration-color: currentColor;
}

.login-card__link-note {
  color: var(--c-ink-2);
  font-weight: 400;
  text-decoration: none;
}

.login-panel__note {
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
  .login-rail {
    display: none;
  }

  .login-shell {
    grid-template-columns: minmax(0, 440px);
    justify-content: center;
    gap: 34px;
  }
}

@media (max-width: 639px) {
  .login-page {
    align-items: flex-start;
    padding: 28px 16px 36px;
  }

  .login-shell {
    gap: 26px;
  }

  .login-card {
    padding: 26px 18px 22px;
  }

  .login-card__seal {
    top: -16px;
    right: 18px;
  }
}
</style>
