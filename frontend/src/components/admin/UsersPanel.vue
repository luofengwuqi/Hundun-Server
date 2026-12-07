<template>
  <section class="users">
    <div class="list-col">
      <div class="toolbar">
        <div class="search">
          <svg width="16" height="16" viewBox="0 0 18 18" fill="none" aria-hidden="true">
            <circle cx="8" cy="8" r="5" stroke="currentColor" stroke-width="1.8" />
            <path d="m12 12 3.5 3.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
          </svg>
          <input
            v-model="keyword"
            class="input"
            type="search"
            placeholder="按用户名或邮箱找人"
            aria-label="按用户名或邮箱搜索"
          />
        </div>
        <span class="text-faint">共 {{ total }} 人</span>
      </div>

      <div v-if="error" class="alert" role="alert">{{ error }}</div>

      <div class="card table-wrap" :aria-busy="loading">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">用户</th>
              <th scope="col">身份</th>
              <th scope="col">单独授权</th>
              <th scope="col">状态</th>
              <th scope="col"><span class="sr-only">操作</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="user in items" :key="user.id" :class="{ selected: selected?.id === user.id }">
              <td data-label="用户">
                <div class="who">
                  <span class="who-name">{{ user.username }}</span>
                  <span v-if="user.id === auth.user?.id" class="pill">我</span>
                </div>
                <span class="who-mail">{{ user.email }}</span>
              </td>
              <td data-label="身份">
                <span class="pills">
                  <span v-for="type in user.identities" :key="type" class="pill" :class="`pill-id-${type}`">{{ identityLabel(type) }}</span>
                </span>
              </td>
              <td data-label="单独授权">
                <span v-if="grantSummary(user)" class="grants">{{ grantSummary(user) }}</span>
                <span v-else class="text-faint">跟随身份默认</span>
              </td>
              <td data-label="状态">
                <span class="status" :class="user.status === 1 ? 'status-on' : 'status-off'">
                  <span class="dot" :class="user.status === 1 ? 'dot-ok' : 'dot-off'"></span>
                  {{ user.status === 1 ? '正常' : '已禁用' }}
                </span>
              </td>
              <td class="actions">
                <button type="button" class="btn btn-secondary btn-sm" @click="select(user)">调整</button>
              </td>
            </tr>
            <tr v-if="!loading && items.length === 0 && !error">
              <td colspan="5" class="blank">没找到这样的人。</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="pager">
        <button type="button" class="btn btn-ghost btn-sm" :disabled="page <= 1 || loading" @click="page -= 1">上一页</button>
        <span>第 {{ page }} 页<template v-if="pages > 1"> / 共 {{ pages }} 页</template></span>
        <button type="button" class="btn btn-ghost btn-sm" :disabled="page >= pages || loading" @click="page += 1">下一页</button>
      </div>
    </div>

    <!-- 右侧：选中用户的调整面板 -->
    <aside v-if="selected" class="card detail" aria-label="调整用户">
      <header class="detail-head">
        <div>
          <h2 class="title-section">{{ selected.username }}</h2>
          <p class="text-faint">{{ selected.email }}</p>
        </div>
        <button type="button" class="btn btn-ghost btn-sm" aria-label="关闭" @click="selected = null">关闭</button>
      </header>

      <section class="block">
        <h3 class="block-title">身份</h3>
        <p class="block-note">身份决定默认能进哪些房间；一个人可以同时有好几个身份。</p>
        <div class="checks" role="group" aria-label="身份">
          <label v-for="type in IDENTITY_ORDER" :key="type" class="check" :class="{ on: draft.includes(type) }">
            <input v-model="draft" type="checkbox" :value="type" :disabled="type === 'ADMIN' && isSelf" />
            <span class="pill" :class="`pill-id-${type}`">{{ identityLabel(type) }}</span>
          </label>
        </div>
        <p v-if="isSelf" class="field-hint">为了避免管理处没人能进，不能撤销自己的管理员身份。</p>
        <button type="button" class="btn btn-primary btn-sm" :disabled="!dirtyIdentities || saving" @click="saveIdentities">
          {{ saving ? '保存中…' : '保存身份' }}
        </button>
      </section>

      <section class="block">
        <h3 class="block-title">单独授权</h3>
        <p class="block-note">对这个人单独开通或关闭某个服务，优先级高于身份默认。管理类（A）只对管理员有效。</p>
        <ul class="services">
          <li v-for="service in services" :key="service.code" class="service">
            <span class="service-name">
              <span class="mono service-code" :class="`badge-${service.category}`">{{ service.code }}</span>
              {{ service.name }}
            </span>
            <span class="service-ops">
              <button
                type="button"
                class="chip"
                :class="{ on: grantOf(service)?.allow === true }"
                :disabled="grantBusy === service.code"
                @click="setGrant(service, true)"
              >
                开通
              </button>
              <button
                type="button"
                class="chip"
                :class="{ on: grantOf(service)?.allow === false }"
                :disabled="grantBusy === service.code"
                @click="setGrant(service, false)"
              >
                关闭
              </button>
            </span>
          </li>
        </ul>
        <p class="text-faint">「取消单独授权、恢复默认」的接口契约尚未确定，暂不提供。</p>
      </section>
    </aside>

    <div v-else class="detail-placeholder card">
      <p class="display">点一行右侧的「调整」，<br />在这里改身份和单独授权。</p>
    </div>
  </section>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { getServices } from '@/api/services'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { IDENTITY_ORDER, identityLabel } from '@/utils/labels'
import { SEED_SERVICES } from '@/demo/adminDemo'

const props = defineProps({ admin: { type: Object, required: true } })
const emit = defineEmits(['not-ready'])

const auth = useAuthStore()
const toast = useToastStore()

const keyword = ref('')
const page = ref(1)
const size = 20
const total = ref(0)
const items = ref([])
const loading = ref(false)
const error = ref('')
const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))

const selected = ref(null)
const draft = ref([])
const saving = ref(false)
const grantBusy = ref('')
const services = ref([])

const isSelf = computed(() => selected.value?.id === auth.user?.id)
const dirtyIdentities = computed(() => [...draft.value].sort().join() !== [...(selected.value?.identities || [])].sort().join())

function fail(error_) {
  if (error_.status === 404) emit('not-ready', '用户管理接口（GET /api/admin/users）还没有实现，等后端 M7 完成后这里会自动接上。')
  else error.value = error_.message
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await props.admin.listUsers({ page: page.value, size, keyword: keyword.value })
    items.value = data?.items || []
    total.value = data?.total ?? items.value.length
    // 当前页因搜索变空时退回第一页
    if (items.value.length === 0 && page.value > 1) page.value = 1
    if (selected.value) {
      const fresh = items.value.find((user) => user.id === selected.value.id)
      if (fresh) select(fresh)
    }
  } catch (error_) {
    fail(error_)
  } finally {
    loading.value = false
  }
}

async function loadServices() {
  try {
    services.value = (await getServices()) || []
  } catch {
    // 演示模式下没有后端：退回规格里的种子清单
    services.value = SEED_SERVICES
  }
}

let searchTimer = null
watch(keyword, () => {
  window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(() => {
    page.value = 1
    load()
  }, 250)
})
watch(page, load)

function select(user) {
  selected.value = reactive({ ...user, grants: [...(user.grants || [])] })
  draft.value = [...user.identities]
}

async function saveIdentities() {
  if (!selected.value) return
  saving.value = true
  try {
    const fresh = await props.admin.setIdentities(selected.value.id, draft.value)
    if (fresh) {
      selected.value.identities = fresh.identities
      patch(fresh)
    }
    toast.push(`已更新 ${selected.value.username} 的身份。`, 'success')
  } catch (error_) {
    fail(error_)
  } finally {
    saving.value = false
  }
}

function grantOf(service) {
  return selected.value?.grants?.find((grant) => grant.serviceCode === service.code || grant.serviceId === service.id)
}

async function setGrant(service, allow) {
  if (!selected.value) return
  const serviceId = service.id ?? grantOf(service)?.serviceId
  if (serviceId === undefined) {
    toast.push('接口契约还没给出服务 ID，暂时无法单独授权（待裁决）。', 'warn')
    return
  }
  grantBusy.value = service.code
  try {
    const fresh = await props.admin.setServiceGrant(selected.value.id, serviceId, allow)
    if (fresh) {
      selected.value.grants = fresh.grants || []
      patch(fresh)
    }
    toast.push(`${allow ? '已开通' : '已关闭'} ${selected.value.username} 对「${service.name}」的访问。`, 'success')
  } catch (error_) {
    fail(error_)
  } finally {
    grantBusy.value = ''
  }
}

function patch(fresh) {
  const index = items.value.findIndex((user) => user.id === fresh.id)
  if (index >= 0) items.value[index] = { ...items.value[index], ...fresh }
}

function grantSummary(user) {
  const on = user.grants?.filter((grant) => grant.allow).length || 0
  const off = user.grants?.length - on || 0
  return [on && `开通 ${on}`, off && `关闭 ${off}`].filter(Boolean).join(' · ')
}

load()
loadServices()
defineExpose({ reload: load })
</script>

<style scoped>
.users {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 380px;
  gap: var(--sp-6);
  align-items: start;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-4);
  margin-bottom: var(--sp-4);
}

.search {
  position: relative;
  flex: 1;
  max-width: 360px;
  color: var(--c-text-3);
}

.search svg {
  position: absolute;
  left: 14px;
  top: 50%;
  transform: translateY(-50%);
  pointer-events: none;
}

.search .input {
  padding-left: 40px;
  min-height: 40px;
}

.alert {
  margin-bottom: var(--sp-4);
  padding: 10px 14px;
  border: 1px solid #e8c4c5;
  border-radius: var(--r-ctl);
  background: #fbecec;
  color: var(--c-error);
  font-size: 13px;
}

.table-wrap {
  overflow: hidden;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.table th {
  text-align: left;
  padding: 12px 16px;
  font-size: 12px;
  font-weight: 500;
  color: var(--c-text-3);
  border-bottom: 1px solid var(--c-border);
}

.table td {
  padding: 14px 16px;
  border-bottom: 1px solid var(--c-border);
  vertical-align: middle;
}

.table tbody tr {
  cursor: pointer;
  transition: background-color var(--dur-fast) ease;
}

.table tbody tr:hover {
  background: rgba(255, 248, 232, 0.7);
}

.table tbody tr.selected {
  background: var(--c-primary-soft);
}

.table tbody tr:last-child td {
  border-bottom: 0;
}

.who {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 500;
}

.who-mail {
  display: block;
  font-size: 12px;
  color: var(--c-text-3);
}

.pills {
  display: inline-flex;
  flex-wrap: wrap;
  gap: 4px;
}

.grants {
  font-size: 13px;
  color: var(--c-warn);
}

.status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--c-text-2);
}

.actions {
  text-align: right;
}

.blank {
  text-align: center;
  padding: var(--sp-8) !important;
  color: var(--c-text-3);
}

.pager {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--sp-3);
  margin-top: var(--sp-4);
  font-size: 13px;
  color: var(--c-text-2);
}

/* ---------- 调整面板 ---------- */

.detail {
  position: sticky;
  top: 80px;
  padding: var(--sp-6);
  display: grid;
  gap: var(--sp-6);
}

.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--sp-3);
}

.block {
  display: grid;
  gap: var(--sp-3);
}

.block-title {
  font-size: 15px;
  font-weight: 600;
}

.block-note {
  font-size: 13px;
  color: var(--c-text-2);
}

.checks {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
}

.check {
  position: relative;
  cursor: pointer;
}

.check input {
  position: absolute;
  inset: 0;
  opacity: 0;
  cursor: pointer;
}

.check .pill {
  opacity: 0.45;
  padding: 4px 14px;
  font-size: 13px;
  transition: opacity var(--dur-fast) ease, transform var(--dur-fast) var(--ease-out);
}

.check.on .pill {
  opacity: 1;
}

.check:has(input:focus-visible) .pill {
  outline: 2px solid var(--c-primary);
  outline-offset: 2px;
}

.check input:disabled + .pill {
  cursor: not-allowed;
}

.block .btn {
  justify-self: start;
}

.services {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 6px;
  max-height: 320px;
  overflow: auto;
}

.service {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-3);
  padding: 8px 10px;
  border-radius: var(--r-ctl);
  background: rgba(255, 248, 232, 0.6);
}

.service-name {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}

.service-code {
  color: var(--c-text-2);
}

.badge-A {
  color: var(--cat-a-text);
}

.badge-S {
  color: var(--cat-s-text);
}

.badge-O {
  color: var(--cat-o-text);
}

.badge-F {
  color: var(--cat-f-text);
}

.service-ops {
  display: inline-flex;
  gap: 4px;
}

.chip {
  padding: 2px 10px;
  border: 1px solid var(--c-border);
  border-radius: var(--r-pill);
  background: var(--c-card);
  font-size: 12px;
  color: var(--c-text-2);
  transition: all var(--dur-fast) ease;
}

.chip:hover:not(:disabled) {
  border-color: var(--c-text-3);
  color: var(--c-text);
}

.chip.on {
  border-color: var(--c-primary);
  background: var(--c-primary);
  color: #fff;
}

.detail-placeholder {
  padding: var(--sp-8) var(--sp-6);
  text-align: center;
  color: var(--c-text-3);
  font-size: 16px;
  line-height: 1.6;
}

@media (max-width: 1023px) {
  .users {
    grid-template-columns: 1fr;
  }

  .detail {
    position: static;
  }
}

@media (max-width: 639px) {
  .table,
  .table tbody,
  .table tr,
  .table td {
    display: block;
  }

  .table thead {
    display: none;
  }

  .table tr {
    padding: var(--sp-3) var(--sp-4);
    border-bottom: 1px solid var(--c-border);
  }

  .table td {
    padding: 4px 0;
    border: 0;
  }

  .table td[data-label]::before {
    content: attr(data-label);
    margin-right: 8px;
    font-size: 12px;
    color: var(--c-text-3);
  }
}
</style>
