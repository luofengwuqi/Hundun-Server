<template>
  <div class="home">
    <AppHeader />

    <main class="content">
      <!-- 问候：按时段 + 身份 -->
      <section class="hello">
        <h1 class="title-page display hello-title reveal">
          {{ greeting() }}，{{ auth.user?.username }}。
        </h1>
        <HandWave :width="140" />
        <p class="hello-sub reveal" style="--i: 1">
          按你的身份
          <span class="hello-pills" aria-label="我的身份">
            <span v-for="type in auth.identities" :key="type" class="pill" :class="`pill-id-${type}`">{{ identityLabel(type) }}</span>
          </span>
          今天能进下面这些房间。
        </p>
      </section>

      <!-- 加载中 -->
      <div v-if="loading" class="grid" aria-busy="true" aria-label="正在加载服务">
        <div v-for="n in 6" :key="n" class="skeleton"></div>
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

      <!-- 房间：O → S → F → A -->
      <template v-else>
        <div class="rooms">
          <CategorySection
            v-for="(group, index) in groups"
            :key="group.key"
            :group="group"
            :index="index * 2"
            @open="open"
          />
        </div>

        <footer class="foot">
          <span>共 {{ services.length }} 个服务 · 按身份显示</span>
          <span class="mono text-faint">{{ buildLabel }}</span>
        </footer>
      </template>
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppHeader from '@/components/AppHeader.vue'
import CategorySection from '@/components/CategorySection.vue'
import EmptyState from '@/components/EmptyState.vue'
import HandWave from '@/components/HandWave.vue'
import { getServiceEntry, getServices } from '@/api/services'
import { buildLabel } from '@/config'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { greeting, groupByCategory, identityLabel } from '@/utils/labels'

const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()

const services = ref([])
const loading = ref(true)
const loadError = ref('')
let opening = null

const groups = computed(() => groupByCategory(services.value))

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

onMounted(load)
</script>

<style scoped>
.home {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.content {
  width: min(100%, 1120px);
  margin: 0 auto;
  padding: var(--sp-8) var(--sp-6) var(--sp-12);
  flex: 1;
}

.hello {
  display: grid;
  gap: var(--sp-2);
  margin-bottom: var(--sp-8);
}

.hello-title {
  font-size: clamp(24px, 2.6vw, 30px);
}

.hello-sub {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  color: var(--c-text-2);
}

.hello-pills {
  display: inline-flex;
  gap: 6px;
  margin: 0 4px;
}

.rooms {
  display: grid;
  gap: var(--sp-8);
}

.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--sp-4);
}

.skeleton {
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
  margin-top: var(--sp-12);
  padding-top: var(--sp-4);
  border-top: 1px dashed var(--c-border);
  font-size: 13px;
  color: var(--c-text-2);
}

@media (max-width: 1023px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 639px) {
  .content {
    padding: var(--sp-6) var(--sp-4);
  }

  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
