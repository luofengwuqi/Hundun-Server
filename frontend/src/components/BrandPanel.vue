<script setup>
import HandWave from '@/components/HandWave.vue'
import logoUrl from '@/assets/brand/logo.svg'
</script>

<template>
  <div class="brand">
    <p class="brand__kicker">Hundun Server</p>
    <img class="brand__logo" :src="logoUrl" alt="Hundun Server" width="112" height="56" />
    <h1 class="brand__title">
      <span class="brand__line">推门进来，</span>
      <span class="brand__line brand__line--second">服务都在该在的地方。</span>
    </h1>
    <HandWave class="brand__wave" :width="188" />
    <p class="brand__copy">按身份认领服务，一处登录，各归各位。</p>
  </div>
</template>

<style scoped>
.brand {
  max-width: 420px;
}

.brand__kicker {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: var(--fs-label);
  letter-spacing: 0.26em;
  text-transform: uppercase;
  animation: brand-rise 0.5s 0.02s var(--ease-out) both;
}

.brand__kicker::before {
  content: "";
  width: 24px;
  height: 1px;
  background: var(--c-primary);
}

.brand__logo {
  display: block;
  width: auto;
  height: 56px;
  margin: 20px 0 26px;
  animation: brand-rise 0.55s 0.1s var(--ease-out) both;
}

.brand__title {
  color: var(--c-ink);
  font-family: var(--font-hand);
  font-size: var(--fs-display);
  font-weight: 400;
  line-height: 1.5;
  letter-spacing: 0.02em;
}

.brand__line {
  display: block;
  animation: brand-rise 0.62s 0.16s var(--ease-out) both;
}

.brand__line--second {
  animation-delay: 0.23s;
}

.brand__wave {
  width: 188px;
  max-width: 100%;
  margin: 10px 0 0 2px;
  animation: brand-rise 0.5s 0.34s var(--ease-out) both;
}

.brand__copy {
  margin-top: 20px;
  color: var(--c-ink-2);
  font-size: var(--fs-body);
  letter-spacing: 0.01em;
  animation: brand-rise 0.6s 0.42s var(--ease-out) both;
}

@keyframes brand-rise {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@media (max-width: 1023px) {
  .brand {
    max-width: none;
  }
}

@media (max-width: 639px) {
  .brand__kicker {
    display: none;
  }

  .brand__logo {
    height: 40px;
    margin: 0 0 18px;
    animation-delay: 0.02s;
  }

  .brand__title {
    font-size: 22px;
    line-height: 1.5;
  }

  .brand__wave {
    width: 132px;
    margin-top: 8px;
  }

  .brand__copy {
    margin-top: 14px;
    font-size: var(--fs-small);
  }
}
</style>
