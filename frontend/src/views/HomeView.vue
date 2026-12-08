<template>
  <div class="home">
    <AppHeader />

    <main id="top">
      <HeroHall
        :username="auth.user?.username || ''"
        :identities="auth.identities"
        :groups="groups"
        :service-count="services.length"
        :online-count="onlineCount"
        :first-door="firstDoor"
        :greeting="greeting()"
      />

      <!-- 房间：O → S → F → A -->
      <section id="rooms" class="rooms" aria-label="你能进的房间">
        <!-- 加载中 -->
        <div v-if="loading" class="wrap" aria-busy="true" aria-label="正在加载服务">
          <div class="skeleton-row">
            <div v-for="n in 3" :key="n" class="skeleton"></div>
          </div>
        </div>

        <!-- 加载失败 -->
        <EmptyState v-else-if="loadError" text="服务列表没拿回来。" :hint="loadError">
          <button type="button" class="btn btn-secondary" @click="load">再试一次</button>
        </EmptyState>

        <!-- 没有任何可见服务（F02 异常流程） -->
        <EmptyState
          v-else-if="groups.length === 0"
          text="这里还没有你能进的服务。"
          hint="找管理员要个邀请码，或者请管理员单独给你开一个。"
        />

        <template v-else>
          <CategorySection
            v-for="group in groups"
            :key="group.key"
            :group="group"
            @open="open"
          />
        </template>
      </section>

      <AccessChapters :username="auth.user?.username || ''" />

      <footer v-if="!loading && !loadError && groups.length" class="foot wrap">
        <span>共 {{ services.length }} 个服务 · 按身份显示</span>
        <span class="mono text-faint">{{ buildLabel }}</span>
      </footer>
    </main>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppHeader from '@/components/AppHeader.vue'
import CategorySection from '@/components/CategorySection.vue'
import EmptyState from '@/components/EmptyState.vue'
import HeroHall from '@/components/home/HeroHall.vue'
import AccessChapters from '@/components/home/AccessChapters.vue'
import { getServiceEntry, getServices } from '@/api/services'
import { buildLabel } from '@/config'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { greeting, groupByCategory } from '@/utils/labels'

const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()

const services = ref([])
const loading = ref(true)
const loadError = ref('')
let opening = null

const groups = computed(() => groupByCategory(services.value))
const onlineCount = computed(() => services.value.filter((service) => service.status === 'online').length)
/** 拼贴里那扇"门"：第一个在线的服务 */
const firstDoor = computed(() => services.value.find((service) => service.status === 'online') || services.value[0] || null)

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    services.value = (await getServices()) || []
  } catch (error) {
    loadError.value = error.message
  } finally {
    loading.value = false
  }
}

/**
 * 点卡片 = 向后端申请这个服务的入口（D018）。
 * 后端按当下的身份与个人授权实时判定：可见 → 给地址；不可见 → 403。
 */
async function open(service) {
  if (service.status === 'preparing') {
    toast.push(`「${service.name}」还在筹备中，再等等。`, 'warn')
    return
  }
  if (service.status !== 'online') {
    toast.push(`「${service.name}」暂时离线。`, 'warn')
    return
  }
  if (opening) return
  opening = service.code
  try {
    const entry = await getServiceEntry(service.code)
    const url = entry?.url || ''
    if (url.startsWith('/')) {
      router.push(url) // 站内路由，如 A2 → /admin
    } else if (/^https?:\/\//i.test(url)) {
      window.open(url, '_blank', 'noopener,noreferrer') // 外链，新标签（D013）
    } else {
      toast.push(`「${service.name}」的入口地址还没有配置。`, 'warn')
    }
  } catch (error) {
    if (error.status === 403) {
      toast.push('你对这个服务的访问权限变了，列表已刷新。', 'warn')
      await load()
    } else {
      toast.push(error.message, 'error')
    }
  } finally {
    opening = null
  }
}

let moments = null

/** 按需插入一个原生 module script，等 moments 运行时挂到 window 上。 */
function loadKit(name, src) {
  const key = `__taste${name[0].toUpperCase()}${name.slice(1)}`
  if (window[key]) return Promise.resolve(window[key])
  return new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.type = 'module'
    script.src = src
    script.onload = () => (window[key] ? resolve(window[key]) : reject(new Error(`${src} 没有挂上 ${key}`)))
    script.onerror = () => reject(new Error(`${src} 加载失败`))
    document.head.append(script)
  })
}

onMounted(async () => {
  await load()
  // 发到的 moment（pinned-chapters）在 DOM 就位后再挂；手机、减少动态时它自己会退回静态
  window.__momentsManual = true
  try {
    moments = await loadKit('moments', `${import.meta.env.BASE_URL}taste/moments/loader.js`)
    await moments.mountAll(document.getElementById('top'))
  } catch (error) {
    console.warn('moment 没挂上，保持静态排法。', error)
  }
})

onBeforeUnmount(() => {
  moments?.unmountAll(document.getElementById('top'))
})
</script>

<style scoped>
.home {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.wrap {
  width: min(100% - 2 * var(--pad), var(--container));
  margin-inline: auto;
}

.rooms {
  width: min(100% - 2 * var(--pad), var(--container));
  margin-inline: auto;
  padding: var(--sp-12) 0 var(--sp-8);
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 480px), 1fr));
  column-gap: var(--sp-8);
  row-gap: var(--sp-12);
  align-items: start;
}

.skeleton-row {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-4);
}

.skeleton {
  flex: 0 1 300px;
  height: 168px;
  border-radius: var(--r-card);
  border: 1px solid var(--c-border);
  background: rgba(255, 253, 247, 0.9);
  animation: pulse 1.4s ease-in-out infinite;
}

@keyframes pulse {
  50% {
    opacity: 0.55;
  }
}

.foot {
  display: flex;
  justify-content: space-between;
  gap: var(--sp-4);
  padding: var(--sp-4) 0 var(--sp-12);
  font-size: 13px;
  color: var(--c-text-2);
}

@media (max-width: 639px) {
  .rooms {
    padding: var(--sp-8) 0;
    gap: var(--sp-8);
  }

  .foot {
    padding-bottom: var(--sp-8);
  }
}
</style>
