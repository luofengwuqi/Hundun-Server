<template>
  <main class="adm">
    <header class="bar">
      <RouterLink class="bar__back" to="/">←</RouterLink>
      <h1 class="bar__title">管理</h1>
      <span class="bar__meta mono">{{ admin.userTotal.value }}</span>
    </header>

    <nav class="tabs">
      <button
        v-for="item in TABS"
        :key="item.key"
        type="button"
        class="tabs__item"
        :class="{ 'is-on': admin.tab.value === item.key }"
        @click="admin.selectTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <p v-if="admin.error.value" class="err">{{ admin.error.value }}</p>

    <!-- 用户 -->
    <section v-if="admin.tab.value === 'users'" class="stack">
      <div class="row">
        <input
          v-model="admin.keyword.value"
          class="input"
          type="search"
          placeholder="用户名或邮箱"
          @keyup.enter="admin.loadUsers(1)"
        />
        <button type="button" class="btn" @click="admin.loadUsers(1)">查找</button>
      </div>

      <ul class="cards">
        <li v-for="user in admin.users.value" :key="user.id" class="card" @click="admin.openUser(user.id)">
          <div class="card__top">
            <span class="card__name">{{ user.username }}</span>
            <span class="card__dim mono">{{ fmtDate(user.createdAt) }}</span>
          </div>
          <p class="card__dim">{{ user.email }}</p>
          <p class="card__tags">
            <span v-for="type in user.identities" :key="type" class="tag">{{ label(type) }}</span>
          </p>
        </li>
      </ul>
      <p v-if="!admin.users.value.length" class="empty">没有用户。</p>
    </section>

    <!-- 邀请码 -->
    <section v-else-if="admin.tab.value === 'invites'" class="stack">
      <div class="card">
        <p class="card__label">预设身份</p>
        <div class="chips">
          <label v-for="item in IDENTITIES" :key="item.key" class="chip">
            <input
              v-model="admin.inviteDraft.presets"
              type="checkbox"
              :value="item.key"
              :disabled="item.key === 'ADMIN'"
            />
            <span>{{ item.label }}</span>
          </label>
        </div>
        <div class="row">
          <input v-model.number="admin.inviteDraft.maxUses" class="input" type="number" min="1" max="100" />
          <input v-model="admin.inviteDraft.expiresAt" class="input" type="date" />
        </div>
        <button type="button" class="btn btn--wide" @click="admin.createInvite()">生成邀请码</button>
      </div>

      <ul class="cards">
        <li v-for="code in admin.invites.value" :key="code.id" class="card">
          <div class="card__top">
            <span class="card__code mono">{{ code.code }}</span>
            <span class="card__dim mono">{{ code.usedCount }} / {{ code.maxUses }}</span>
          </div>
          <p class="card__dim">{{ code.presetIdentities }} · {{ code.expiresAt ? fmtDate(code.expiresAt) : '永久' }}</p>
        </li>
      </ul>
      <p v-if="!admin.invites.value.length" class="empty">还没有邀请码。</p>
    </section>

    <!-- 内容 -->
    <section v-else-if="admin.tab.value === 'posts'" class="stack">
      <div class="row">
        <select v-model="admin.postFilter.type" class="input" @change="admin.loadPosts()">
          <option value="">全部类型</option>
          <option v-for="t in POST_TYPES" :key="t.key" :value="t.key">{{ t.label }}</option>
        </select>
        <select v-model="admin.postFilter.status" class="input" @change="admin.loadPosts()">
          <option value="">全部状态</option>
          <option value="published">已发布</option>
          <option value="draft">草稿</option>
        </select>
      </div>

      <ul class="cards">
        <li
          v-for="post in admin.posts.value"
          :key="post.id"
          class="card"
          :class="{ 'is-on': admin.postDraft.id === post.id }"
          @click="admin.editPost(post)"
        >
          <div class="card__top">
            <span class="card__name">{{ post.title || '（无标题）' }}</span>
            <span class="card__dim mono">{{ typeLabel(post.type) }}</span>
          </div>
          <p class="card__dim">{{ post.status === 'draft' ? '草稿' : fmtDate(post.publishedAt) }}</p>
        </li>
      </ul>

      <div class="card editor">
        <p class="card__label">{{ admin.postDraft.id ? '编辑内容' : '写一条' }}</p>
        <select v-model="admin.postDraft.type" class="input" :disabled="!!admin.postDraft.id">
          <option v-for="t in POST_TYPES" :key="t.key" :value="t.key">{{ t.label }}</option>
        </select>
        <input
          v-if="admin.postDraft.type !== 'THOUGHT'"
          v-model="admin.postDraft.title"
          class="input"
          placeholder="标题"
        />
        <textarea v-model="admin.postDraft.content" class="input area" rows="5" placeholder="正文"></textarea>
        <select v-model="admin.postDraft.status" class="input">
          <option value="published">已发布</option>
          <option value="draft">草稿</option>
        </select>
        <label v-if="admin.postDraft.type === 'ANNOUNCEMENT'" class="chip">
          <input v-model="admin.postDraft.pinned" type="checkbox" />
          <span>置顶</span>
        </label>
        <div class="row">
          <label class="btn btn--ghost">
            上传配图
            <input
              type="file"
              accept="image/jpeg,image/png,image/webp"
              hidden
              @change="admin.uploadCover($event.target.files[0])"
            />
          </label>
          <button type="button" class="btn" @click="admin.savePost()">
            {{ admin.postDraft.id ? '保存' : '发布' }}
          </button>
        </div>
        <button
          v-if="admin.postDraft.id"
          type="button"
          class="btn btn--ghost btn--wide"
          @click="admin.removePost({ id: admin.postDraft.id })"
        >
          删除这条
        </button>
      </div>
    </section>

    <!-- 记录 -->
    <section v-else class="stack">
      <select v-model="admin.logAction.value" class="input" @change="admin.loadLogs()">
        <option value="">全部动作</option>
        <option value="USER_IDENTITIES">改身份</option>
        <option value="SERVICE_GRANT">服务授权</option>
        <option value="INVITE_CREATE">发邀请码</option>
        <option value="POST_CREATE">新建内容</option>
        <option value="POST_UPDATE">修改内容</option>
        <option value="POST_DELETE">删除内容</option>
      </select>

      <ul class="cards">
        <li v-for="log in admin.logs.value" :key="log.id" class="card">
          <div class="card__top">
            <span class="card__name">{{ actionLabel(log.action) }}</span>
            <span class="card__dim mono">{{ fmtTime(log.createdAt) }}</span>
          </div>
          <p class="card__dim">{{ log.actorName }} · {{ log.target }}</p>
          <p class="card__detail">{{ log.detail }}</p>
        </li>
      </ul>
      <p v-if="!admin.logs.value.length" class="empty">还没有记录。</p>
    </section>

    <!-- 用户详情 -->
    <div v-if="admin.detail.value" class="sheet">
      <header class="sheet__head">
        <div>
          <p class="sheet__name">{{ admin.detail.value.user.username }}</p>
          <p class="card__dim">{{ admin.detail.value.user.email }}</p>
        </div>
        <button type="button" class="btn btn--ghost" @click="admin.closeUser()">关闭</button>
      </header>

      <p class="card__label">身份</p>
      <div class="chips">
        <button
          v-for="item in IDENTITIES"
          :key="item.key"
          type="button"
          class="tag tag--btn"
          :class="{ 'is-on': admin.detail.value.user.identities.includes(item.key) }"
          @click="admin.toggleIdentity(item.key)"
        >
          {{ item.label }}
        </button>
      </div>

      <p class="card__label">服务覆盖</p>
      <ul class="grants">
        <li v-for="svc in admin.services.value" :key="svc.id" class="grants__row">
          <span class="card__dim mono">{{ svc.code }}</span>
          <span class="grants__name">{{ svc.name }}</span>
          <button
            type="button"
            class="mini"
            :class="{ 'is-on': admin.grantMap.value[svc.id] === 1 }"
            @click="admin.toggleGrant(svc.id, true)"
          >
            开
          </button>
          <button
            type="button"
            class="mini"
            :class="{ 'is-on': admin.grantMap.value[svc.id] === 0 }"
            @click="admin.toggleGrant(svc.id, false)"
          >
            关
          </button>
        </li>
      </ul>
      <p class="card__dim">都不亮就是跟随身份默认。</p>
    </div>
  </main>
</template>

<script setup>
import { onMounted } from 'vue'
import { RouterLink } from 'vue-router'
import { IDENTITIES, POST_TYPES, actionLabel, useAdmin } from '@/composables/useAdmin'

const TABS = [
  { key: 'users', label: '用户' },
  { key: 'invites', label: '邀请码' },
  { key: 'posts', label: '内容' },
  { key: 'logs', label: '记录' },
]

const admin = useAdmin()

const label = (key) => IDENTITIES.find((i) => i.key === key)?.label || key
const typeLabel = (key) => POST_TYPES.find((t) => t.key === key)?.label || key

function fmtDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}
function fmtTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

onMounted(() => admin.loadUsers(1))
</script>

<style scoped>
.adm {
  --paper: #fbf2df;
  --ink: #3e2e22;
  --line: rgba(62, 46, 34, 0.16);
  --soft: rgba(62, 46, 34, 0.55);

  min-height: 100vh;
  min-height: 100svh;
  padding: 0 16px 48px;
  background: var(--paper);
  color: var(--ink);
  font-family: 'Noto Serif CJK SC', 'Songti SC', 'Noto Serif', serif;
}

.bar {
  display: flex;
  align-items: baseline;
  gap: 12px;
  padding: 18px 0 12px;
}

.bar__back {
  font-size: 18px;
  color: var(--soft);
  text-decoration: none;
}

.bar__title {
  margin: 0;
  font-size: 20px;
  font-weight: 300;
  letter-spacing: 0.14em;
}

.bar__meta {
  margin-left: auto;
  font-size: 11px;
  color: var(--soft);
}

.tabs {
  display: flex;
  gap: 18px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line);
}

.tabs__item {
  border: 0;
  background: none;
  font: inherit;
  font-size: 13px;
  letter-spacing: 0.14em;
  color: var(--soft);
  padding: 4px 0;
}

.tabs__item.is-on {
  color: var(--ink);
  border-bottom: 1px solid var(--ink);
}

.stack {
  display: grid;
  gap: 14px;
  padding-top: 16px;
}

.row {
  display: flex;
  gap: 8px;
}

.input {
  flex: 1;
  min-width: 0;
  padding: 9px 10px;
  border: 1px solid var(--line);
  border-radius: 0;
  background: rgba(255, 255, 255, 0.35);
  font: inherit;
  font-size: 14px;
  color: var(--ink);
}

.area {
  line-height: 1.8;
}

.btn {
  padding: 9px 16px;
  border: 1px solid rgba(62, 46, 34, 0.4);
  border-radius: 0;
  background: none;
  font: inherit;
  font-size: 13px;
  color: var(--ink);
  white-space: nowrap;
}

.btn--ghost {
  border-color: var(--line);
  color: var(--soft);
}

.btn--wide {
  width: 100%;
}

.cards {
  display: grid;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.card {
  display: grid;
  gap: 6px;
  padding: 14px 14px 16px;
  border: 1px solid var(--line);
}

.card.is-on {
  background: rgba(62, 46, 34, 0.05);
}

.card__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.card__name {
  font-size: 15px;
  letter-spacing: 0.04em;
}

.card__code {
  font-size: 15px;
  letter-spacing: 0.18em;
}

.card__dim {
  margin: 0;
  font-size: 12px;
  color: var(--soft);
}

.card__label {
  margin: 0;
  font-size: 11px;
  letter-spacing: 0.24em;
  color: var(--soft);
}

.card__tags {
  margin: 0;
}

.card__detail {
  margin: 0;
  font-size: 12px;
  color: var(--soft);
}

.tag {
  display: inline-block;
  margin-right: 6px;
  padding: 1px 8px;
  border: 1px solid var(--line);
  font-size: 11px;
  color: var(--soft);
}

.tag--btn {
  padding: 5px 12px;
  background: none;
  font: inherit;
  font-size: 12px;
}

.tag--btn.is-on {
  border-color: rgba(62, 46, 34, 0.45);
  background: rgba(62, 46, 34, 0.08);
  color: var(--ink);
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}

.editor {
  margin-top: 4px;
}

.grants {
  display: grid;
  gap: 0;
  margin: 0;
  padding: 0;
  list-style: none;
}

.grants__row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px solid var(--line);
  font-size: 13px;
}

.grants__name {
  flex: 1;
}

.mini {
  padding: 3px 10px;
  border: 1px solid var(--line);
  background: none;
  font: inherit;
  font-size: 12px;
  color: var(--soft);
}

.mini.is-on {
  border-color: rgba(62, 46, 34, 0.45);
  background: rgba(62, 46, 34, 0.1);
  color: var(--ink);
}

.empty,
.err {
  margin: 12px 0;
  font-size: 13px;
  color: var(--soft);
}

.err {
  color: #8c4a31;
}

/* 详情：整屏盖上来 */
.sheet {
  position: fixed;
  inset: 0;
  z-index: 30;
  display: grid;
  align-content: start;
  gap: 12px;
  padding: 18px 16px 40px;
  background: var(--paper);
  overflow-y: auto;
}

.sheet__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}

.sheet__name {
  margin: 0 0 4px;
  font-size: 18px;
  font-weight: 300;
}
</style>
