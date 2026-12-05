<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import HandWave from '@/components/HandWave.vue'
import AppButton from '@/components/ui/AppButton.vue'
import logoUrl from '@/assets/brand/logo.svg'
import { logout as logoutRequest } from '@/api/auth'
import { ApiError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

const loading = ref(false)
const signingOut = ref(false)
const loadError = ref('')

const IDENTITY_LABELS = {
  ADMIN: '管理员',
  FRIEND: '朋友',
  ENGINEER: '工程师',
  GUEST: '访客',
}

const displayName = computed(() => auth.user?.username || '朋友')

const identityText = computed(() => {
  const list = auth.user?.identities
  if (!Array.isArray(list) || list.length === 0) return '访客'
  return list.map((item) => IDENTITY_LABELS[item] || item).join(' / ')
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

async function loadMe() {
  loading.value = true
  loadError.value = ''
  try {
    await auth.fetchMe()
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      auth.logout()
      toast.push('登录状态已失效，请重新登录。', 'error')
      router.replace({ name: 'login', query: { redirect: '/home' } })
      return
    }
    loadError.value = error?.message || '没能取到你的信息，稍后再试。'
  } finally {
    loading.value = false
  }
}

async function handleLogout() {
  if (signingOut.value) return
  signingOut.value = true
  try {
    await logoutRequest()
  } catch {
    // 服务端会话清理失败也照常退出本机，不把用户困在页面上。
  } finally {
    auth.logout()
    toast.push('已退出登录。', 'info')
    signingOut.value = false
    router.replace({ name: 'login' })
  }
}

onMounted(loadMe)
</script>

<template>
  <div class="home">
    <header class="home-bar">
      <RouterLink class="home-bar__brand" :to="{ name: 'home' }" aria-label="Hundun Server 首页">
        <img :src="logoUrl" alt="Hundun Server" width="80" height="40" />
      </RouterLink>

      <div class="home-bar__right">
        <span class="home-bar__user" :title="displayName">{{ displayName }}</span>
        <span class="home-bar__sep" aria-hidden="true">·</span>
        <AppButton
          class="home-bar__logout"
          variant="text"
          :loading="signingOut"
          @click="handleLogout"
        >
          {{ signingOut ? '正在退出…' : '退出' }}
        </AppButton>
      </div>
    </header>

    <main class="home-main">
      <section class="hero" aria-labelledby="hero-title">
        <p class="hero__kicker">Hundun Server</p>
        <h1 id="hero-title" class="hero__title">{{ greeting }}，{{ displayName }}。</h1>

        <div class="hero__meta">
          <span class="hero__tag">{{ loading ? '正在确认身份…' : `身份 · ${identityText}` }}</span>
          <span class="hero__note">这里只显示你这个身份能看的服务。</span>
        </div>

        <HandWave class="hero__wave" :width="156" />

        <p v-if="loadError" class="hero__alert" role="alert">
          <span>{{ loadError }}</span>
          <button class="hero__retry" type="button" @click="loadMe">重试</button>
        </p>
      </section>

      <section class="grid" aria-labelledby="grid-title">
        <header class="grid__head">
          <div>
            <h2 id="grid-title" class="grid__title">你的服务</h2>
            <p class="grid__sub">按身份归置，各就各位。</p>
          </div>
          <span class="grid__badge">服务网格 · M6</span>
        </header>

        <div class="grid__ghosts" aria-hidden="true">
          <div v-for="n in 6" :key="n" class="ghost" :style="{ '--i': n - 1 }">
            <span class="ghost__badge">{{ String(n).padStart(2, '0') }}</span>
            <span class="ghost__line" />
            <span class="ghost__line ghost__line--short" />
          </div>
        </div>

        <p class="grid__note">
          服务网格 M6 建设中。现在先把门、座位和灯光备好，等清单挂上来。
        </p>
      </section>
    </main>

    <footer class="home-foot">
      <span class="home-foot__rule" aria-hidden="true" />
      共 0 个服务 · 按身份显示
    </footer>
  </div>
</template>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  min-height: 100dvh;
  padding: 0 clamp(16px, 5vw, 56px);
}

.home-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  padding: 20px 0 16px;
  border-bottom: 1px dashed var(--c-line);
  animation: rise 0.5s var(--ease-out) both;
}

.home-bar__brand {
  display: block;
  line-height: 0;
}

.home-bar__brand img {
  display: block;
  width: auto;
  height: 40px;
}

.home-bar__right {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.home-bar__user {
  overflow: hidden;
  max-width: 42vw;
  color: var(--c-ink);
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.home-bar__sep {
  color: var(--c-ink-3);
}

.home-bar__logout {
  font-size: var(--fs-small);
}

.home-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: clamp(28px, 4vw, 44px);
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  padding: clamp(32px, 6vw, 64px) 0 48px;
}

.hero {
  padding-left: 22px;
}

.hero__kicker {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--c-ink-2);
  font-family: var(--font-mono);
  font-size: var(--fs-label);
  letter-spacing: 0.26em;
  text-transform: uppercase;
  animation: rise 0.5s 0.04s var(--ease-out) both;
}

.hero__kicker::before {
  content: "";
  width: 24px;
  height: 1px;
  background: var(--c-primary);
}

.hero__title {
  margin-top: 12px;
  color: var(--c-ink);
  font-family: var(--font-hand);
  font-size: var(--fs-display);
  font-weight: 400;
  line-height: 1.4;
  letter-spacing: 0.02em;
  animation: rise 0.58s 0.1s var(--ease-out) both;
}

.hero__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 14px;
  margin-top: 14px;
  animation: rise 0.58s 0.18s var(--ease-out) both;
}

.hero__tag {
  display: inline-flex;
  align-items: center;
  padding: 4px 12px;
  border: 1px solid rgba(195, 39, 43, 0.22);
  border-radius: var(--r-pill);
  background: var(--c-primary-soft);
  color: var(--c-primary-deep);
  font-size: var(--fs-micro);
  letter-spacing: 0.02em;
  white-space: nowrap;
}

.hero__note {
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.hero__wave {
  width: 156px;
  max-width: 100%;
  margin: 14px 0 0 2px;
  animation: rise 0.5s 0.26s var(--ease-out) both;
}

.hero__alert {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  max-width: 560px;
  margin-top: 18px;
  padding: 10px 12px;
  border: 1px solid rgba(161, 29, 32, 0.28);
  border-radius: var(--r-input);
  background: var(--c-primary-soft);
  color: var(--c-error);
  font-size: var(--fs-small);
  line-height: 1.5;
}

.hero__retry {
  padding: 0;
  border: 0;
  background: none;
  color: var(--c-error);
  font-size: var(--fs-small);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.grid {
  padding: clamp(20px, 3vw, 28px);
  border: 1px solid var(--c-line);
  border-radius: var(--r-card);
  background-color: var(--c-card);
  background-image: var(--texture-grain);
  box-shadow: var(--shadow-card);
  animation: rise 0.62s 0.22s var(--ease-out) both;
}

.grid__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.grid__title {
  color: var(--c-ink);
  font-size: 20px;
  font-weight: 500;
  letter-spacing: 0.01em;
}

.grid__sub {
  margin-top: 2px;
  color: var(--c-ink-2);
  font-size: var(--fs-small);
}

.grid__badge {
  flex: none;
  padding: 4px 10px;
  border: 1px solid rgba(181, 118, 42, 0.35);
  border-radius: var(--r-pill);
  background: var(--c-f-bg);
  color: var(--c-f-ink);
  font-size: var(--fs-label);
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.grid__ghosts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 22px;
}

.ghost {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 112px;
  padding: 16px 14px;
  border: 1px dashed var(--c-line);
  border-radius: 12px;
  background: var(--c-bg);
  opacity: 0;
  animation: ghost-in 0.5s calc(0.28s + var(--i) * 0.06s) var(--ease-out) forwards;
}

.ghost__badge {
  width: max-content;
  padding: 2px 6px;
  border: 1px solid var(--c-line);
  border-radius: 5px;
  color: var(--c-ink-3);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.ghost__line {
  width: 100%;
  height: 8px;
  border-radius: var(--r-pill);
  background: var(--c-line);
  opacity: 0.7;
}

.ghost__line--short {
  width: 58%;
}

.grid__note {
  margin-top: 20px;
  padding-top: 14px;
  border-top: 1px dashed var(--c-line);
  color: var(--c-ink-2);
  font-size: var(--fs-small);
  line-height: 1.7;
}

.home-foot {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  padding: 18px 0 28px;
  border-top: 1px dashed var(--c-line);
  color: var(--c-ink-3);
  font-size: var(--fs-micro);
}

.home-foot__rule {
  width: 18px;
  height: 1px;
  background: var(--c-primary);
  opacity: 0.6;
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes ghost-in {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@media (max-width: 1023px) {
  .grid__ghosts {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 639px) {
  .home-bar {
    padding: 14px 0 12px;
  }

  .home-bar__brand img {
    height: 34px;
  }

  .home-main {
    padding-top: 30px;
  }

  .hero {
    padding-left: 16px;
  }

  .hero__title {
    font-size: 26px;
  }

  .grid__head {
    flex-direction: column;
    gap: 10px;
  }

  .grid__ghosts {
    grid-template-columns: minmax(0, 1fr);
    margin-top: 18px;
  }

  .ghost:nth-child(n + 4) {
    display: none;
  }
}
</style>
