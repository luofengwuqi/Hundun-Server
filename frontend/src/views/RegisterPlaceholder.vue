<script setup>
import logoUrl from '@/assets/brand/logo.svg'
</script>

<template>
  <div class="placeholder-page">
    <section class="placeholder-card" aria-labelledby="placeholder-title">
      <img class="placeholder-card__logo" :src="logoUrl" alt="Hundun Server" width="88" height="44" />
      <span class="placeholder-card__badge">待开放</span>
      <h1 id="placeholder-title" class="placeholder-card__title">注册还没开门</h1>
      <p class="placeholder-card__copy">
        本轮先把登录页搭好。需要账号的话，先找管理员要一个邀请码；注册页上线后，邀请码就填在这里。
      </p>
      <RouterLink class="placeholder-card__back" to="/login">← 回到登录</RouterLink>
    </section>
  </div>
</template>

<style scoped>
.placeholder-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100dvh;
  padding: 32px 20px;
}

.placeholder-card {
  width: 100%;
  max-width: 420px;
  padding: 32px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background: var(--c-card);
  box-shadow: var(--shadow-card);
}

.placeholder-card__logo {
  display: block;
  width: auto;
  height: 44px;
  margin-bottom: 22px;
}

.placeholder-card__badge {
  display: inline-block;
  padding: 3px 8px;
  border: 1px solid rgba(181, 118, 42, 0.35);
  border-radius: var(--r-pill);
  background: var(--c-f-bg);
  color: var(--c-f-ink);
  font-size: var(--fs-label);
  letter-spacing: 0.04em;
}

.placeholder-card__title {
  margin-top: 12px;
  color: var(--c-ink);
  font-size: var(--fs-title);
  font-weight: 500;
}

.placeholder-card__copy {
  margin-top: 10px;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.7;
}

.placeholder-card__back {
  display: inline-block;
  margin-top: 22px;
  font-size: var(--fs-small);
}
</style>
