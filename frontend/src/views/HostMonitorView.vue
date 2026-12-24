<template>
  <main class="monitor">
    <header class="monitor__masthead">
      <RouterLink class="monitor__back" :to="{ name: 'home', query: { screen: 'services' } }">
        <span aria-hidden="true">←</span> 返回第二屏
      </RouterLink>

      <div class="monitor__masthead-row">
        <div class="monitor__heading">
          <p class="monitor__eyebrow">
            <span class="monitor__seal" aria-hidden="true">巡</span>
            <span>HUNDUN · 巡检笺</span>
          </p>
          <h1 ref="heading" class="monitor__title display" tabindex="-1">主机监控</h1>
          <p class="monitor__subtitle">把服务器的呼吸、脉搏与余量，写在一张巡检笺上。</p>
        </div>

        <div class="monitor__actions">
          <button
            type="button"
            class="btn btn-secondary monitor__action"
            :disabled="loading || blocked"
            @click="load({ manual: true })"
          >
            {{ loading ? '采集中…' : '重新采样' }}
          </button>
          <button
            v-if="auth.isAdmin"
            type="button"
            class="monitor__panel-link"
            :disabled="netdataBusy"
            @click="openNetdata"
          >
            {{ netdataBusy ? '核验中…' : '打开 Netdata 原面板' }} <span aria-hidden="true">↗</span>
          </button>
        </div>
      </div>

      <p class="monitor__status" aria-live="polite">
        <span
          class="monitor__pulse"
          :class="{
            'is-live': overview && !failure && !blocked,
            'is-loading': loading,
            'is-warn': failure || partial,
            'is-error': blocked,
          }"
          aria-hidden="true"
        ></span>
        <span v-if="blocked">当前账号无法查看主机监控</span>
        <span v-else-if="loading && overview">正在刷新，当前为 {{ sampledText }} 的采样</span>
        <span v-else-if="loading">正在读取 Netdata 主机指标…</span>
        <span v-else-if="failure && overview">刷新失败，保留 {{ sampledText }} 的采样</span>
        <span v-else-if="partial">采样于 {{ sampledText }}（北京时间）· 部分指标暂缺</span>
        <span v-else-if="overview">采样于 {{ sampledText }}（北京时间）· 每 10 秒刷新</span>
        <span v-else>等待读取主机指标</span>
      </p>
    </header>

    <section v-if="!overview && loading" class="monitor__state" aria-live="polite">
      <span class="monitor__loader" aria-hidden="true"></span>
      <p>正在向 Netdata 取样，请稍候……</p>
    </section>

    <section v-else-if="!overview && failure" class="monitor__state monitor__state--error" role="alert">
      <p class="monitor__state-title">这次巡检没能取到数据</p>
      <p>{{ failure.message }}</p>
      <button
        v-if="failure.retryable"
        type="button"
        class="btn btn-secondary"
        :disabled="loading"
        @click="load({ manual: true })"
      >
        再试一次
      </button>
    </section>

    <div v-else-if="overview" class="monitor__dashboard">
      <div v-if="failure" class="monitor__notice" role="alert">
        <span>{{ failure.message }}</span>
        <button
          v-if="failure.retryable"
          type="button"
          class="monitor__notice-action"
          :disabled="loading"
          @click="load({ manual: true })"
        >
          立即重试
        </button>
      </div>

      <section class="monitor__grid" aria-label="主机关键指标">
        <article class="metric metric--cpu">
          <header class="metric__head">
            <span class="metric__index">01</span>
            <h2 class="metric__title">CPU 使用率</h2>
          </header>
          <template v-if="overview.cpu.percent !== null">
            <div class="metric__hero">
              <span class="metric__reading metric__reading--hero">{{ formatPercentValue(overview.cpu.percent) }}</span>
              <span class="metric__hero-unit">%</span>
            </div>
            <div
              class="meter"
              :class="`meter--${cpuLevel}`"
              role="progressbar"
              aria-label="CPU 使用率"
              aria-valuemin="0"
              aria-valuemax="100"
              :aria-valuenow="overview.cpu.percent.toFixed(1)"
            >
              <span class="meter__fill" :style="{ width: widthOf(overview.cpu.percent) }"></span>
            </div>
            <dl class="metric__facts">
              <div class="metric__fact">
                <dt>I/O 等待</dt>
                <dd>{{ formatPercent(overview.cpu.iowait) }}</dd>
              </div>
              <div class="metric__fact">
                <dt>1 分钟负载</dt>
                <dd>{{ formatLoad(overview.load.one) }}</dd>
              </div>
            </dl>
            <p class="metric__note">使用率汇总所有 CPU 状态；I/O 等待是其中等待磁盘的部分。</p>
          </template>
          <p v-else class="metric__unavailable">CPU 指标暂未返回，请稍后重新采样。</p>
        </article>

        <article class="metric metric--memory">
          <header class="metric__head">
            <span class="metric__index">02</span>
            <h2 class="metric__title">内存用量</h2>
          </header>
          <template v-if="overview.memory.usedMiB !== null && overview.memory.totalMiB !== null">
            <div class="metric__reading-row">
              <span class="metric__reading">{{ formatSizeFromMiB(overview.memory.usedMiB) }}</span>
              <span class="metric__reading-total">/ {{ formatSizeFromMiB(overview.memory.totalMiB) }}</span>
            </div>
            <div
              class="meter"
              :class="`meter--${memoryLevel}`"
              role="progressbar"
              aria-label="内存使用比例"
              aria-valuemin="0"
              aria-valuemax="100"
              :aria-valuenow="(overview.memory.percent ?? 0).toFixed(1)"
            >
              <span
                class="meter__fill"
                :style="{ width: widthOf(overview.memory.percent) }"
              ></span>
            </div>
            <dl class="metric__facts">
              <div class="metric__fact">
                <dt>当前可用</dt>
                <dd>{{ formatSizeFromMiB(overview.memory.availableMiB) }}</dd>
              </div>
              <div class="metric__fact">
                <dt>Swap 用量</dt>
                <dd>{{ swapSummary }}</dd>
              </div>
            </dl>
            <p class="metric__note">{{ memoryNote }}</p>
          </template>
          <p v-else class="metric__unavailable">内存指标暂未返回，请稍后重新采样。</p>
        </article>

        <article class="metric metric--disk">
          <header class="metric__head">
            <span class="metric__index">03</span>
            <h2 class="metric__title">根分区容量</h2>
            <span class="metric__mount">/</span>
          </header>
          <template v-if="overview.disk.totalGiB !== null">
            <div class="metric__reading-row">
              <span class="metric__reading">{{ formatGiB(overview.disk.totalGiB) }}</span>
              <span class="metric__reading-total">总容量</span>
            </div>
            <div
              class="meter meter--stacked"
              :class="`meter--${diskLevel}`"
              role="progressbar"
              aria-label="根分区已用与系统保留比例"
              aria-valuemin="0"
              aria-valuemax="100"
              :aria-valuenow="diskOccupied"
            >
              <span
                class="meter__fill"
                :style="{ width: widthOf(overview.disk.usedPercent) }"
              ></span>
              <span
                class="meter__reserved"
                :style="{ width: widthOf(overview.disk.reservedPercent) }"
              ></span>
            </div>
            <dl class="metric__facts metric__facts--three">
              <div class="metric__fact">
                <dt>已用</dt>
                <dd>{{ formatGiB(overview.disk.usedGiB) }}</dd>
              </div>
              <div class="metric__fact">
                <dt>可用</dt>
                <dd>{{ formatGiB(overview.disk.availableGiB) }}</dd>
              </div>
              <div class="metric__fact">
                <dt>系统保留</dt>
                <dd>{{ formatGiB(overview.disk.reservedGiB) }}</dd>
              </div>
            </dl>
            <p class="metric__note">{{ diskNote }}</p>
          </template>
          <p v-else class="metric__unavailable">未取得根分区容量，不能用容器存储或零值代替。</p>
        </article>

        <article class="metric metric--io">
          <header class="metric__head">
            <span class="metric__index">04</span>
            <h2 class="metric__title">磁盘读写</h2>
          </header>
          <template v-if="hasDiskIo">
            <dl class="rate-list">
              <div class="rate">
                <dt><span class="rate__arrow" aria-hidden="true">↓</span> 读取</dt>
                <dd>{{ formatDiskRate(overview.diskIo.readKiBps) }}</dd>
              </div>
              <div class="rate">
                <dt><span class="rate__arrow" aria-hidden="true">↑</span> 写入</dt>
                <dd>{{ formatDiskRate(overview.diskIo.writeKiBps) }}</dd>
              </div>
            </dl>
            <p class="metric__note">当前磁盘吞吐速率；界面按绝对值展示。</p>
          </template>
          <p v-else class="metric__unavailable">磁盘读写速率暂未返回。</p>
        </article>

        <article class="metric metric--net">
          <header class="metric__head">
            <span class="metric__index">05</span>
            <h2 class="metric__title">网络收发</h2>
          </header>
          <template v-if="hasNetwork">
            <dl class="rate-list rate-list--wide">
              <div class="rate">
                <dt><span class="rate__arrow" aria-hidden="true">↓</span> 接收 RX</dt>
                <dd>{{ formatNetworkRate(overview.network.receivedKbps) }}</dd>
              </div>
              <div class="rate">
                <dt><span class="rate__arrow" aria-hidden="true">↑</span> 发送 TX</dt>
                <dd>{{ formatNetworkRate(overview.network.sentKbps) }}</dd>
              </div>
            </dl>
            <p class="metric__note">速率按比特计量（1 Mbit/s = 1000 kbit/s）；界面按绝对值展示。</p>
          </template>
          <p v-else class="metric__unavailable">网络收发速率暂未返回。</p>
        </article>

        <article class="metric metric--pulse">
          <header class="metric__head">
            <span class="metric__index">06</span>
            <h2 class="metric__title">主机状态</h2>
          </header>
          <template v-if="hasPulse">
            <dl class="pulse-list">
              <div class="pulse-list__row">
                <dt>运行时长</dt>
                <dd>{{ formatUptime(overview.uptimeSeconds) }}</dd>
              </div>
              <div class="pulse-list__row">
                <dt>系统负载 <span>1 / 5 / 15 分钟</span></dt>
                <dd>
                  {{ formatLoad(overview.load.one) }} / {{ formatLoad(overview.load.five) }} /
                  {{ formatLoad(overview.load.fifteen) }}
                </dd>
              </div>
            </dl>
            <p class="metric__note">数据取自本机 Netdata，不额外暴露采集端口。</p>
          </template>
          <p v-else class="metric__unavailable">运行时长与系统负载暂未返回。</p>
        </article>
      </section>

      <footer class="monitor__colophon">
        <span>HUNDUN SERVER / 主机巡检笺</span>
        <span>页面隐藏时暂停刷新 · 恢复可见时立即采样</span>
      </footer>
    </div>
  </main>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createAdminAppSession } from '@/api/admin'
import { getHostMonitor } from '@/api/hostMonitor'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import {
  buildHostOverview,
  formatBeijingTime,
  formatDiskRate,
  formatGiB,
  formatLoad,
  formatNetworkRate,
  formatPercent,
  formatPercentValue,
  formatSizeFromMiB,
  formatUptime,
  hasHostMetrics,
  meterLevel,
} from '@/utils/hostMetrics'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

const heading = ref(null)
const overview = ref(null)
const failure = ref(null)
const loading = ref(false)
const blocked = ref(false)
const netdataBusy = ref(false)

let active = true
let controller = null
let refreshTimer = null

const sampledText = computed(() => formatBeijingTime(overview.value?.sampledAt))
const cpuLevel = computed(() => meterLevel(overview.value?.cpu.percent))
const memoryLevel = computed(() => meterLevel(overview.value?.memory.percent))
const diskPressure = computed(() => {
  const disk = overview.value?.disk
  if (!disk || disk.usedPercent === null || disk.reservedPercent === null) return null
  return disk.usedPercent + disk.reservedPercent
})
const diskLevel = computed(() => meterLevel(diskPressure.value))
const diskOccupied = computed(() => (Number.isFinite(diskPressure.value) ? Math.round(diskPressure.value) : 0))
const hasDiskIo = computed(
  () => overview.value?.diskIo.readKiBps !== null || overview.value?.diskIo.writeKiBps !== null,
)
const hasNetwork = computed(
  () => overview.value?.network.receivedKbps !== null || overview.value?.network.sentKbps !== null,
)
const hasPulse = computed(() => {
  const current = overview.value
  return Boolean(
    current &&
      (current.uptimeSeconds !== null ||
        current.load.one !== null ||
        current.load.five !== null ||
        current.load.fifteen !== null),
  )
})
const partial = computed(() => {
  const current = overview.value
  if (!current) return false
  return [
    current.cpu.percent,
    current.cpu.iowait,
    current.memory.usedMiB,
    current.memory.totalMiB,
    current.memory.availableMiB,
    current.swap.totalMiB,
    current.disk.totalGiB,
    current.diskIo.readKiBps,
    current.diskIo.writeKiBps,
    current.network.receivedKbps,
    current.network.sentKbps,
    current.load.one,
    current.load.five,
    current.load.fifteen,
    current.uptimeSeconds,
  ].some((value) => value === null)
})
const swapSummary = computed(() => {
  const swap = overview.value?.swap
  if (!swap || swap.usedMiB === null || swap.totalMiB === null) return '—'
  return `${formatSizeFromMiB(swap.usedMiB)} / ${formatSizeFromMiB(swap.totalMiB)}`
})
const memoryNote = computed(() => {
  if (overview.value?.memory.basis === 'available') return '已用 = 总内存 − 可用内存；可用内存更适合判断压力。'
  if (overview.value?.memory.basis === 'netdata') return '可用内存缺失，已用暂取 Netdata 原值。'
  return '内存用量暂未采集。'
})
const diskNote = computed(() => {
  if (overview.value?.disk.totalGiB === null) return ''
  return '仅统计挂载点 /（不含 NAS）；系统保留空间单列，不计入已用。'
})

function widthOf(percent) {
  if (!Number.isFinite(percent)) return '0%'
  return `${Math.min(100, Math.max(0, percent))}%`
}

function stopAutoRefresh() {
  if (refreshTimer) window.clearInterval(refreshTimer)
  refreshTimer = null
}

function startAutoRefresh() {
  stopAutoRefresh()
  if (blocked.value || document.visibilityState !== 'visible') return
  refreshTimer = window.setInterval(() => {
    if (!loading.value) load()
  }, 10000)
}

async function load() {
  if (loading.value || blocked.value || document.visibilityState !== 'visible' || !active) return
  const request = new AbortController()
  controller = request
  loading.value = true
  try {
    const payload = await getHostMonitor({ signal: request.signal })
    if (!active || controller !== request) return
    const next = buildHostOverview(payload)
    if (!hasHostMetrics(next)) throw new Error('Netdata 暂未返回可用指标，请稍后再试。')
    overview.value = next
    failure.value = null
  } catch (error) {
    if (!active || controller !== request || error?.name === 'AbortError') return
    if (error?.status === 401) {
      overview.value = null
      stopAutoRefresh()
      auth.clearSession()
      await router.replace({ name: 'login', query: { redirect: route.fullPath } })
      return
    }
    if ([403, 404, 409].includes(error?.status)) {
      overview.value = null
      blocked.value = true
      stopAutoRefresh()
      failure.value = {
        message: error.status === 403 ? '当前账号没有查看主机监控的权限。' : error.message,
        retryable: false,
      }
      return
    }
    failure.value = overview.value
      ? { message: '本次刷新失败，下面保留上一次成功采样。', retryable: true }
      : { message: error?.message || '暂时取不到主机指标，请稍后重试。', retryable: true }
  } finally {
    if (controller === request) {
      controller = null
      loading.value = false
    }
  }
}

function onVisibilityChange() {
  if (document.visibilityState === 'hidden') {
    stopAutoRefresh()
    controller?.abort()
    return
  }
  if (!blocked.value) {
    load()
    startAutoRefresh()
  }
}

async function openNetdata() {
  if (netdataBusy.value) return
  let popup = null
  try {
    popup = window.open('about:blank', '_blank')
    if (popup) {
      popup.opener = null
      popup.document.title = '正在核验管理入口'
      popup.document.body.textContent = '正在核验管理入口，请稍候……'
    }
  } catch {
    popup?.close()
    popup = null
  }
  if (!popup) {
    toast.push('新标签页未能打开，请允许本站弹窗后重试。', 'error')
    return
  }
  netdataBusy.value = true
  try {
    await createAdminAppSession()
    if (popup.closed) throw new Error('新标签页已关闭，请重试。')
    popup.location.replace('/admin/apps/netdata/v3/')
    popup = null
  } catch (error) {
    popup?.close()
    if (error?.status === 401) {
      if (active) await router.replace({ name: 'login', query: { redirect: route.fullPath } })
    } else if (error?.status === 403) {
      toast.push('当前账号没有管理员权限。', 'error')
    } else {
      toast.push(error?.message || 'Netdata 原面板暂时打不开，请重试。', 'error')
    }
  } finally {
    netdataBusy.value = false
  }
}

onMounted(() => {
  document.addEventListener('visibilitychange', onVisibilityChange)
  heading.value?.focus()
  load()
  startAutoRefresh()
})

onBeforeUnmount(() => {
  active = false
  stopAutoRefresh()
  controller?.abort()
  document.removeEventListener('visibilitychange', onVisibilityChange)
})
</script>

<style scoped>
.monitor {
  --ink: #2c2620;
  --muted: #766a5b;
  --paper: #fbf4e5;
  --paper-deep: #f5ead4;
  --line: rgba(70, 55, 38, 0.17);
  --rule: #b8372c;
  width: min(100%, 1180px);
  margin-inline: auto;
  padding: max(clamp(18px, 3vw, 40px), var(--safe-top))
    max(clamp(16px, 4vw, 44px), var(--safe-right))
    max(40px, calc(var(--safe-bottom) + 24px))
    max(clamp(16px, 4vw, 44px), var(--safe-left));
  color: var(--ink);
}

.monitor__masthead {
  display: grid;
  gap: 16px;
  padding-bottom: 18px;
  border-bottom: 3px double var(--line);
  margin-bottom: 22px;
}

.monitor__back {
  justify-self: start;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-height: 36px;
  color: var(--muted);
  font-size: 13px;
  text-decoration: underline;
  text-decoration-color: transparent;
  text-underline-offset: 5px;
  transition: color 160ms ease, text-decoration-color 160ms ease;
}

.monitor__back:hover {
  color: var(--rule);
  text-decoration-color: currentColor;
}

.monitor__masthead-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
}

.monitor__heading {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.monitor__eyebrow {
  display: flex;
  align-items: center;
  gap: 9px;
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.14em;
}

.monitor__seal {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border: 1px solid var(--rule);
  color: var(--rule);
  font-family: var(--font-display);
  font-size: 15px;
  line-height: 1;
  letter-spacing: 0;
  transform: rotate(-3deg);
}

.monitor__title {
  font-size: clamp(34px, 5.2vw, 56px);
  line-height: 1.15;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.monitor__title:focus {
  outline: none;
}

.monitor__subtitle {
  color: var(--muted);
  font-size: 14px;
}

.monitor__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  align-items: center;
  gap: 10px 16px;
  padding-bottom: 3px;
}

.monitor__action {
  min-height: 38px;
  padding-inline: 16px;
  font-size: 13px;
}

.monitor__panel-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 38px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--rule);
  font-size: 13px;
  font-weight: 600;
  text-decoration: underline;
  text-decoration-color: rgba(184, 55, 44, 0.35);
  text-underline-offset: 5px;
  transition: text-decoration-color 160ms ease, opacity 160ms ease;
}

.monitor__panel-link:hover:not(:disabled) {
  text-decoration-color: currentColor;
}

.monitor__panel-link:disabled {
  opacity: 0.55;
}

.monitor__status {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 21px;
  color: var(--muted);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.monitor__pulse {
  flex: none;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #a89c8b;
}

.monitor__pulse.is-live {
  background: #3f7d51;
}

.monitor__pulse.is-loading {
  background: #b68033;
  animation: monitor-breathe 1.1s ease-in-out infinite;
}

.monitor__pulse.is-warn {
  background: #b68033;
}

.monitor__pulse.is-error {
  background: var(--c-error);
}

.monitor__dashboard {
  display: grid;
  gap: 16px;
}

.monitor__notice {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  border: 1px solid rgba(181, 118, 42, 0.35);
  background: #f8ecd5;
  color: #704711;
  font-size: 13px;
}

.monitor__notice-action {
  flex: none;
  padding: 3px 0;
  border: 0;
  background: transparent;
  color: inherit;
  font-weight: 600;
  text-decoration: underline;
  text-underline-offset: 4px;
}

.monitor__grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 14px;
}

.metric {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
  padding: clamp(16px, 2vw, 23px);
  border: 1px solid var(--line);
  border-top: 2px solid rgba(44, 38, 32, 0.72);
  background:
    linear-gradient(165deg, rgba(255, 253, 247, 0.95), rgba(248, 237, 217, 0.72)),
    var(--paper);
  box-shadow: 3px 4px 0 rgba(70, 55, 38, 0.055);
  animation: monitor-rise 360ms ease-out both;
}

.metric--cpu {
  grid-column: span 7;
  background:
    linear-gradient(150deg, rgba(255, 253, 247, 0.97) 0%, rgba(252, 239, 213, 0.82) 65%, rgba(247, 231, 202, 0.72) 100%),
    var(--paper);
}

.metric--memory {
  grid-column: span 5;
  animation-delay: 45ms;
}

.metric--disk {
  grid-column: span 7;
  animation-delay: 90ms;
}

.metric--io {
  grid-column: span 5;
  animation-delay: 135ms;
}

.metric--net {
  grid-column: span 8;
  animation-delay: 180ms;
}

.metric--pulse {
  grid-column: span 4;
  background:
    repeating-linear-gradient(0deg, transparent 0 27px, rgba(70, 55, 38, 0.035) 27px 28px),
    var(--paper-deep);
  animation-delay: 225ms;
}

.metric__head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line);
}

.metric__index {
  color: var(--rule);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.metric__title {
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.metric__mount {
  margin-left: auto;
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 12px;
}

.metric__hero {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-top: 2px;
}

.metric__reading,
.metric__hero-unit {
  font-family: var(--font-mono);
  font-variant-numeric: tabular-nums;
  color: var(--ink);
}

.metric__reading {
  font-size: clamp(26px, 3.3vw, 38px);
  font-weight: 500;
  line-height: 1.15;
  letter-spacing: -0.045em;
}

.metric__reading--hero {
  font-size: clamp(52px, 8vw, 94px);
  font-weight: 500;
  line-height: 1;
  letter-spacing: -0.065em;
}

.metric__hero-unit {
  color: var(--rule);
  font-size: clamp(22px, 3vw, 34px);
  font-weight: 500;
}

.metric__reading-row {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px 9px;
}

.metric__reading-total {
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.meter {
  --meter-color: #3c5941;
  position: relative;
  width: 100%;
  height: 9px;
  overflow: hidden;
  border: 1px solid rgba(70, 55, 38, 0.2);
  background:
    repeating-linear-gradient(90deg, transparent 0 11px, rgba(70, 55, 38, 0.09) 11px 12px),
    rgba(70, 55, 38, 0.065);
}

.meter--warn {
  --meter-color: #ad7729;
}

.meter--critical {
  --meter-color: #a62e25;
}

.meter__fill {
  display: block;
  height: 100%;
  background: var(--meter-color);
  transition: width 420ms ease;
}

.meter--stacked {
  display: flex;
}

.meter__reserved {
  display: block;
  height: 100%;
  background: repeating-linear-gradient(
    135deg,
    rgba(118, 106, 91, 0.78) 0 2px,
    rgba(118, 106, 91, 0.2) 2px 5px
  );
  transition: width 420ms ease;
}

.metric__facts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 18px;
  margin: auto 0 0;
  padding-top: 2px;
}

.metric__facts--three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px 12px;
}

.metric__fact {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.metric__fact dt,
.rate dt,
.pulse-list dt {
  color: var(--muted);
  font-size: 12px;
  letter-spacing: 0.02em;
}

.metric__fact dd {
  margin: 0;
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 13px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}

.metric__note {
  color: var(--muted);
  font-size: 11.5px;
  line-height: 1.6;
}

.metric__unavailable {
  margin: auto 0;
  padding: 20px 0;
  color: var(--muted);
  font-size: 13px;
}

.rate-list {
  display: grid;
  gap: 13px;
  margin: 3px 0 0;
}

.rate-list--wide {
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 22px;
}

.rate {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.rate dt {
  display: flex;
  align-items: center;
  gap: 5px;
}

.rate__arrow {
  display: inline-grid;
  place-items: center;
  width: 17px;
  height: 17px;
  border: 1px solid var(--line);
  color: var(--rule);
  font-family: var(--font-mono);
  font-size: 10px;
  line-height: 1;
}

.rate dd {
  margin: 0;
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: clamp(22px, 2.8vw, 32px);
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  line-height: 1.25;
  letter-spacing: -0.04em;
  overflow-wrap: anywhere;
}

.metric--io .rate-list {
  margin-bottom: auto;
}

.metric--net .metric__note,
.metric--pulse .metric__note {
  margin-top: auto;
}

.pulse-list {
  display: grid;
  gap: 10px;
  margin: 0;
}

.pulse-list__row {
  display: grid;
  gap: 2px;
  padding-bottom: 10px;
  border-bottom: 1px dashed var(--line);
}

.pulse-list__row dt {
  display: flex;
  justify-content: space-between;
  gap: 8px;
}

.pulse-list__row dt span {
  font-family: var(--font-mono);
  font-size: 10px;
}

.pulse-list__row dd {
  margin: 0;
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 15px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}

.monitor__colophon {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px 20px;
  padding-top: 9px;
  border-top: 1px solid var(--line);
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.06em;
}

.monitor__state {
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 13px;
  min-height: 280px;
  padding: 28px;
  border: 1px solid var(--line);
  background: var(--paper);
  color: var(--muted);
  text-align: center;
  font-size: 14px;
}

.monitor__state--error {
  border-top: 2px solid var(--c-error);
  color: var(--ink);
}

.monitor__state-title {
  font-family: var(--font-display);
  font-size: 21px;
  color: var(--ink);
}

.monitor__loader {
  width: 26px;
  height: 26px;
  border: 2px solid var(--line);
  border-top-color: var(--rule);
  border-radius: 50%;
  animation: monitor-spin 800ms linear infinite;
}

@keyframes monitor-rise {
  from {
    opacity: 0;
    transform: translateY(7px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes monitor-breathe {
  0%,
  100% {
    opacity: 0.55;
  }
  50% {
    opacity: 1;
  }
}

@keyframes monitor-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 900px) {
  .monitor__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .metric {
    grid-column: span 1;
  }

  .metric--net {
    grid-column: span 2;
  }

  .monitor__masthead-row {
    align-items: flex-start;
    flex-direction: column;
    gap: 14px;
  }

  .monitor__actions {
    justify-content: flex-start;
    padding-bottom: 0;
  }
}

@media (max-width: 620px) {
  .monitor__back,
  .monitor__action,
  .monitor__panel-link {
    min-height: var(--touch-target);
  }

  .monitor__grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .metric,
  .metric--net {
    grid-column: span 1;
  }

  .rate-list--wide {
    grid-template-columns: minmax(0, 1fr);
    gap: 15px;
  }

  .metric__facts--three {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .monitor__notice {
    align-items: flex-start;
    flex-direction: column;
  }
}

@media (prefers-reduced-motion: reduce) {
  .metric,
  .monitor__pulse,
  .monitor__loader {
    animation: none;
  }

  .meter__fill,
  .meter__reserved {
    transition: none;
  }
}
</style>
