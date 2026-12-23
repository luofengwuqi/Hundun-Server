<template>
  <div class="invite-page admin-surface">
    <el-form :inline="true" class="invite-form" :disabled="generating" @submit.prevent>
      <el-form-item label="预设身份">
        <el-checkbox-group v-model="presetIdentities">
          <el-checkbox value="FRIEND">朋友</el-checkbox>
          <el-checkbox value="ENGINEER">工程师</el-checkbox>
          <el-checkbox value="GUEST">游客</el-checkbox>
        </el-checkbox-group>
      </el-form-item>
      <el-form-item label="可用次数">
        <el-input-number v-model="maxUses" :min="1" :max="100" />
      </el-form-item>
      <el-form-item label="过期">
        <el-date-picker v-model="expiresAt" type="date" value-format="YYYY-MM-DD" placeholder="永久" />
      </el-form-item>
    </el-form>

    <div v-if="inviteCode" class="charge-button charged">
      <div class="charged-content">
        <p class="success-text" role="status">邀请码生成成功！(*´∀`)~♥</p>
        <p class="invite-code mono">{{ inviteCode }}</p>
        <p class="tip-text">请复制邀请码并发给受邀人注册。</p>
        <button type="button" class="btn btn-secondary" @click="reset">再生成一个</button>
      </div>
    </div>
    <div v-else>
      <button
        ref="chargeButton"
        type="button"
        class="charge-button"
        :class="{ pressing: isPressing }"
        :disabled="generating"
        :aria-busy="generating"
        aria-describedby="invite-charge-help"
        @pointerdown="startCharge"
        @pointerup="stopCharge"
        @pointerleave="stopCharge"
        @pointercancel="stopCharge"
        @blur="stopCharge"
        @click="activateCharge"
        @contextmenu.prevent
      >
        <span v-if="isPressing || generating" class="fill-progress" :style="{ width: `${chargeProgress}%` }" aria-hidden="true"></span>
        <span class="button-text">{{ generating ? '正在生成…' : '长按以生成邀请码' }}</span>
      </button>
      <p id="invite-charge-help" class="sr-only">也可按 Enter 或空格生成邀请码。</p>
      <div v-if="generationError" class="generation-error">
        <p role="alert">{{ generationError }}</p>
        <el-button @click="generate">重试生成</el-button>
      </div>
    </div>

    <el-card class="code-list" shadow="never">
      <template #header>已发出的邀请码</template>
      <AdminLoadError :message="listError" @retry="loadCodes" />
      <el-table :data="codes.items" row-key="id" v-loading="listLoading" empty-text="暂无邀请码" scrollbar-always-on :scrollbar-tabindex="0" size="small" border>
        <el-table-column prop="code" label="邀请码" width="140" />
        <el-table-column prop="presetIdentities" label="预设身份" min-width="160" />
        <el-table-column label="已用 / 上限" width="120">
          <template #default="{ row }">{{ row.usedCount }} / {{ row.maxUses }}</template>
        </el-table-column>
        <el-table-column label="过期" width="130">
          <template #default="{ row }">{{ row.expiresAt ? row.expiresAt.slice(0, 10) : '永久' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              link
              type="danger"
              :loading="deletingId === row.id"
              :disabled="deletingId !== null || listLoading"
              @click="removeCode(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-if="codes.total > PAGE_SIZE || page > 1"
        class="code-pagination"
        small
        layout="prev, pager, next"
        :current-page="page"
        :page-size="PAGE_SIZE"
        :total="codes.total"
        :disabled="listLoading || deletingId !== null"
        @current-change="loadCodes"
      />
    </el-card>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createInviteCode, deleteInviteCode, listInviteCodes } from '@/api/admin'
import { useAdminQuery } from '@/composables/useAdminQuery'
import AdminLoadError from './AdminLoadError.vue'

const HOLD_DURATION = 800
const PAGE_SIZE = 20
const presetIdentities = ref(['GUEST'])
const maxUses = ref(1)
const expiresAt = ref('')
const chargeButton = ref(null)
const isPressing = ref(false)
const chargeProgress = ref(0)
const generating = ref(false)
const inviteCode = ref('')
const generationError = ref('')
const deletingId = ref(null)
const page = ref(1)
let frame = 0

const { data: codes, loading: listLoading, error: listError, load: loadPage } = useAdminQuery(
  (currentPage) => listInviteCodes({ page: currentPage, size: PAGE_SIZE }),
  { items: [], total: 0 },
  '暂时取不到邀请码列表。',
)

function loadCodes(currentPage = page.value) {
  page.value = currentPage
  return loadPage(currentPage)
}

function startCharge(event) {
  if (!event.isPrimary || event.button !== 0 || isPressing.value || generating.value) return
  isPressing.value = true
  chargeProgress.value = 0
  const start = performance.now()

  function animate(now) {
    chargeProgress.value = Math.max(0, Math.min(100, ((now - start) / HOLD_DURATION) * 100))
    if (chargeProgress.value < 100) frame = requestAnimationFrame(animate)
    else {
      isPressing.value = false
      void generate()
    }
  }
  frame = requestAnimationFrame(animate)
}

function stopCharge() {
  cancelAnimationFrame(frame)
  isPressing.value = false
}

function activateCharge(event) {
  if (event.detail === 0) void generate()
}

async function generate() {
  if (generating.value || inviteCode.value) return
  generationError.value = ''
  if (!presetIdentities.value.length) {
    generationError.value = '请先选择至少一个预设身份。'
    return
  }

  generating.value = true
  try {
    const result = await createInviteCode({
      presetIdentities: presetIdentities.value,
      maxUses: Number(maxUses.value) || 1,
      expiresAt: expiresAt.value ? `${expiresAt.value}T23:59:59` : null,
    })
    if (!result?.code) throw new Error('没有收到邀请码，请先刷新下方列表核对。')
    inviteCode.value = result.code
    await loadCodes(1)
  } catch (error) {
    generationError.value = error.message || '生成失败，请重试。'
  } finally {
    chargeProgress.value = 0
    generating.value = false
  }
}

async function removeCode(row) {
  if (deletingId.value !== null) return
  deletingId.value = row.id
  try {
    await ElMessageBox.confirm(`删除「${row.code}」后，该邀请码立即失效，已注册账号和使用记录会保留。`, '删除邀请码', {
      customClass: 'admin-confirm',
      type: 'warning',
      confirmButtonType: 'danger',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      autofocus: false,
      showClose: false,
      closeOnClickModal: false,
    })
    await deleteInviteCode(row.id)
    if (inviteCode.value === row.code) inviteCode.value = ''
    ElMessage.success('已删除邀请码')
    const lastPage = Math.max(1, Math.ceil((codes.value.total - 1) / PAGE_SIZE))
    await loadCodes(Math.min(page.value, lastPage))
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message || '没能删除邀请码，请重试。')
  } finally {
    deletingId.value = null
  }
}

async function reset() {
  inviteCode.value = ''
  await nextTick()
  chargeButton.value?.focus()
}

onMounted(loadCodes)
onBeforeUnmount(stopCharge)
</script>

<style scoped>
.invite-page {
  display: grid;
  gap: var(--sp-4);
}

.invite-form {
  padding: var(--sp-3) var(--sp-4) 0;
  background: var(--c-bg);
  border-radius: var(--r-card);
}

.charge-button {
  position: relative;
  display: grid;
  place-items: center;
  width: 100%;
  min-height: clamp(140px, 34svh, 340px);
  padding: var(--sp-4);
  overflow: hidden;
  border: 0;
  border-radius: var(--r-card);
  background: linear-gradient(135deg, #fff, #f5f5f5);
  box-shadow: var(--shadow-card-hover);
  text-align: center;
  transition: transform var(--dur-fast) var(--ease-out);
}

button.charge-button {
  touch-action: pan-y;
  user-select: none;
}

button.charge-button:hover:not(:disabled) {
  transform: translateY(-2px);
}

button.charge-button.pressing {
  transform: scale(0.98);
}

.button-text {
  position: relative;
  font-size: clamp(20px, 4vw, 36px);
  font-weight: 700;
  letter-spacing: 0.06em;
}

.fill-progress {
  position: absolute;
  inset: 0 auto 0 0;
  background: linear-gradient(90deg, #fbeae8, #f3c7c8);
  pointer-events: none;
}

.charge-button.charged {
  background: linear-gradient(135deg, var(--c-primary), #d63a3f);
  color: #fff;
}

.charged-content {
  display: grid;
  justify-items: center;
  gap: var(--sp-3);
  min-width: 0;
}

.success-text {
  font-size: clamp(18px, 3vw, 28px);
  font-weight: 600;
}

.invite-code {
  padding: var(--sp-2) var(--sp-4);
  border-radius: var(--r-ctl);
  background: rgb(255 255 255 / 0.25);
  font-size: clamp(22px, 5vw, 48px);
  font-weight: 700;
  overflow-wrap: anywhere;
  user-select: all;
}

.tip-text {
  font-size: 14px;
}

.generation-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-3);
  margin-top: var(--sp-3);
  color: var(--c-error);
}

.code-list {
  min-width: 0;
  border-radius: var(--r-card);
}

.code-pagination {
  justify-content: center;
  margin-top: var(--sp-3);
}

@media (max-width: 899px) {
  .code-list :deep(.el-card__body) {
    padding: var(--sp-2);
  }
}
</style>
