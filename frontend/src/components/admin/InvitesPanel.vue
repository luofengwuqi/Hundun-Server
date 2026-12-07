<template>
  <section class="invites">
    <form class="card form" @submit.prevent="issue">
      <h2 class="title-section">签发邀请码</h2>
      <p class="text-muted form-note">注册时填了这张码的人，会按下面选的身份注册。</p>

      <div class="field">
        <span class="field-label">预设身份</span>
        <div class="checks" role="group" aria-label="预设身份">
          <label v-for="type in ISSUABLE" :key="type" class="check" :class="{ on: form.preset.includes(type) }">
            <input v-model="form.preset" type="checkbox" :value="type" />
            <span class="pill" :class="`pill-id-${type}`">{{ identityLabel(type) }}</span>
          </label>
        </div>
        <span v-if="tried && form.preset.length === 0" class="field-error">至少选一个身份。</span>
      </div>

      <div class="row">
        <div class="field">
          <label class="field-label" for="inv-max">可用次数</label>
          <input id="inv-max" v-model.number="form.maxUses" class="input" type="number" min="1" max="100" />
        </div>
        <div class="field">
          <label class="field-label" for="inv-expire">有效期至 <span class="text-faint">选填</span></label>
          <input id="inv-expire" v-model="form.expiresAt" class="input" type="date" :min="today" />
        </div>
      </div>

      <div v-if="error" class="alert" role="alert">{{ error }}</div>

      <button type="submit" class="btn btn-primary" :disabled="issuing">
        {{ issuing ? '正在签发…' : '签发邀请码' }}
      </button>
    </form>

    <div class="card list">
      <h2 class="title-section">已签发</h2>

      <div v-if="loading" class="text-faint">加载中…</div>
      <ul v-else class="codes">
        <li v-for="code in codes" :key="code.id" class="code" :class="{ fresh: code.id === freshId }">
          <div class="code-main">
            <button type="button" class="code-value mono" title="复制" @click="copy(code)">
              {{ code.code }}
              <svg width="14" height="14" viewBox="0 0 16 16" fill="none" aria-hidden="true">
                <rect x="5" y="5" width="9" height="9" rx="1.5" stroke="currentColor" stroke-width="1.5" />
                <path d="M11 5V3.5A1.5 1.5 0 0 0 9.5 2h-6A1.5 1.5 0 0 0 2 3.5v6A1.5 1.5 0 0 0 3.5 11H5" stroke="currentColor" stroke-width="1.5" />
              </svg>
            </button>
            <span class="pills">
              <span v-for="type in code.presetIdentities" :key="type" class="pill" :class="`pill-id-${type}`">{{ identityLabel(type) }}</span>
            </span>
          </div>
          <div class="code-meta">
            <span class="usage" :class="{ done: code.usedCount >= code.maxUses }">
              已用 {{ code.usedCount }} / {{ code.maxUses }}
              <span class="bar"><span :style="{ width: `${Math.min(100, (code.usedCount / Math.max(1, code.maxUses)) * 100)}%` }"></span></span>
            </span>
            <span>{{ code.expiresAt ? `${formatDateTime(code.expiresAt)} 到期` : '长期有效' }}</span>
            <span class="state" :class="stateOf(code).tone">{{ stateOf(code).label }}</span>
          </div>
        </li>
      </ul>
      <p v-if="!loading && codes.length === 0 && !error" class="text-faint">还没有签发过邀请码。</p>
    </div>
  </section>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useToastStore } from '@/stores/toast'
import { formatDateTime, identityLabel } from '@/utils/labels'

const props = defineProps({ admin: { type: Object, required: true } })
const emit = defineEmits(['not-ready'])

const toast = useToastStore()

// 一期不提供预设 ADMIN 的码（IMPLEMENTATION §7.5），管理员由已有管理员直接设置
const ISSUABLE = ['FRIEND', 'ENGINEER']

const form = reactive({ preset: ['FRIEND'], maxUses: 1, expiresAt: '' })
const tried = ref(false)
const issuing = ref(false)
const error = ref('')
const codes = ref([])
const loading = ref(true)
const freshId = ref(null)

const today = computed(() => formatDateTime(new Date()))

function fail(error_) {
  if (error_.status === 404) emit('not-ready', '邀请码接口（GET/POST /api/admin/invite-codes）还没有实现，等后端 M7 完成后这里会自动接上。')
  else error.value = error_.message
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    codes.value = (await props.admin.listInviteCodes()) || []
  } catch (error_) {
    fail(error_)
  } finally {
    loading.value = false
  }
}

async function issue() {
  tried.value = true
  error.value = ''
  if (form.preset.length === 0) return
  if (!form.maxUses || form.maxUses < 1) {
    error.value = '可用次数至少为 1。'
    return
  }
  issuing.value = true
  try {
    const created = await props.admin.createInviteCode({
      presetIdentities: form.preset,
      maxUses: form.maxUses,
      expiresAt: form.expiresAt ? `${form.expiresAt}T23:59:59` : null,
    })
    codes.value.unshift(created)
    freshId.value = created.id
    toast.push('邀请码已签发，点码值即可复制。', 'success')
    form.maxUses = 1
    form.expiresAt = ''
  } catch (error_) {
    fail(error_)
  } finally {
    issuing.value = false
  }
}

function stateOf(code) {
  if (code.usedCount >= code.maxUses) return { label: '已用尽', tone: 'off' }
  if (code.expiresAt && new Date(code.expiresAt).getTime() < Date.now()) return { label: '已过期', tone: 'off' }
  return { label: '可使用', tone: 'ok' }
}

async function copy(code) {
  try {
    await navigator.clipboard.writeText(code.code)
    toast.push('邀请码已复制。', 'success')
  } catch {
    toast.push('浏览器不允许自动复制，请手动选中复制。', 'error')
  }
}

load()
</script>

<style scoped>
.invites {
  display: grid;
  grid-template-columns: 380px minmax(0, 1fr);
  gap: var(--sp-6);
  align-items: start;
}

.form {
  padding: var(--sp-6);
  display: grid;
  gap: var(--sp-4);
}

.form-note {
  font-size: 13px;
  margin-top: calc(var(--sp-2) * -1);
}

.row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--sp-4);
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
  transition: opacity var(--dur-fast) ease;
}

.check.on .pill {
  opacity: 1;
}

.check:has(input:focus-visible) .pill {
  outline: 2px solid var(--c-primary);
  outline-offset: 2px;
}

.alert {
  padding: 10px 14px;
  border: 1px solid #e8c4c5;
  border-radius: var(--r-ctl);
  background: #fbecec;
  color: var(--c-error);
  font-size: 13px;
}

.form .btn {
  justify-self: start;
}

.list {
  padding: var(--sp-6);
}

.codes {
  list-style: none;
  margin: var(--sp-4) 0 0;
  padding: 0;
  display: grid;
  gap: var(--sp-2);
}

.code {
  display: grid;
  gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-4);
  border: 1px solid var(--c-border);
  border-radius: var(--r-ctl);
  background: rgba(255, 248, 232, 0.5);
}

.code.fresh {
  border-color: var(--c-primary);
  background: var(--c-primary-soft);
}

.code-main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-3);
}

.code-value {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0;
  border: 0;
  background: transparent;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--c-text);
}

.code-value:hover {
  color: var(--c-primary);
}

.pills {
  display: inline-flex;
  gap: 4px;
}

.code-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-4);
  font-size: 12px;
  color: var(--c-text-2);
}

.usage {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.usage.done {
  color: var(--c-text-3);
}

.bar {
  width: 80px;
  height: 4px;
  border-radius: 2px;
  background: var(--c-border);
  overflow: hidden;
}

.bar span {
  display: block;
  height: 100%;
  background: var(--c-primary);
  transition: width var(--dur-base) var(--ease-out);
}

.state {
  margin-left: auto;
  padding: 0 8px;
  border-radius: var(--r-pill);
  font-weight: 500;
}

.state.ok {
  color: var(--c-success);
  background: #eaf3dc;
}

.state.off {
  color: var(--c-text-3);
  background: #f1ece2;
}

@media (max-width: 1023px) {
  .invites {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 639px) {
  .row {
    grid-template-columns: 1fr;
  }
}
</style>
