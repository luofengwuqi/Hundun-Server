<template>
  <main class="adm">
    <nav class="rail">
      <div class="rail__brand">
        <p class="rail__mark">HUNDUN SERVER</p>
        <h1 class="rail__title">管理</h1>
      </div>

      <ul class="rail__list">
        <li v-for="item in TABS" :key="item.key">
          <button
            type="button"
            class="rail__item"
            :class="{ 'is-on': admin.tab.value === item.key }"
            @click="admin.selectTab(item.key)"
          >
            <span class="rail__no mono">{{ item.no }}</span>
            {{ item.label }}
            <span v-if="item.key === 'users'" class="rail__count mono">{{ admin.userTotal.value }}</span>
          </button>
        </li>
      </ul>

      <div class="rail__foot">
        <RouterLink class="rail__back" to="/">← 回门厅</RouterLink>
        <p v-if="admin.error.value" class="rail__err">{{ admin.error.value }}</p>
      </div>
    </nav>

    <section class="pane">
      <!-- 用户 -->
      <template v-if="admin.tab.value === 'users'">
        <header class="pane__head">
          <h2 class="pane__h">用户</h2>
          <form class="search" @submit.prevent="admin.loadUsers(1)">
            <input
              v-model="admin.keyword.value"
              class="search__input"
              type="search"
              placeholder="用户名或邮箱"
            />
            <button type="submit" class="btn btn--ghost">查找</button>
          </form>
        </header>

        <table class="tbl">
          <thead>
            <tr>
              <th>用户名</th>
              <th>邮箱</th>
              <th>身份</th>
              <th>注册</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="user in admin.users.value"
              :key="user.id"
              class="tbl__row"
              :class="{ 'is-on': admin.detail.value?.user.id === user.id }"
              @click="admin.openUser(user.id)"
            >
              <td class="tbl__name">{{ user.username }}</td>
              <td class="tbl__dim">{{ user.email }}</td>
              <td>
                <span v-for="type in user.identities" :key="type" class="tag">{{ label(type) }}</span>
                <span v-if="!user.identities.length" class="tbl__dim">—</span>
              </td>
              <td class="tbl__dim mono">{{ fmtDate(user.createdAt) }}</td>
            </tr>
          </tbody>
        </table>
        <p v-if="!admin.users.value.length" class="empty">没有用户。</p>
      </template>

      <!-- 邀请码 -->
      <template v-else-if="admin.tab.value === 'invites'">
        <header class="pane__head">
          <h2 class="pane__h">邀请码</h2>
          <span class="pane__meta mono">{{ admin.inviteTotal.value }}</span>
        </header>

        <form class="maker" @submit.prevent="admin.createInvite()">
          <div class="maker__row">
            <span class="maker__label">预设身份</span>
            <label v-for="item in IDENTITIES" :key="item.key" class="chk">
              <input
                type="checkbox"
                :value="item.key"
                v-model="admin.inviteDraft.presets"
                :disabled="item.key === 'ADMIN'"
              />
              <span>{{ item.label }}</span>
            </label>
          </div>
          <div class="maker__row">
            <span class="maker__label">可用次数</span>
            <input v-model.number="admin.inviteDraft.maxUses" class="maker__input mono" type="number" min="1" max="100" />
            <span class="maker__label">过期</span>
            <input v-model="admin.inviteDraft.expiresAt" class="maker__input" type="date" />
            <button type="submit" class="btn">生成</button>
          </div>
          <p class="maker__hint">管理员身份不能靠邀请码扩散，只能直接授予。</p>
        </form>

        <table class="tbl">
          <thead>
            <tr>
              <th>码</th>
              <th>预设身份</th>
              <th>已用 / 上限</th>
              <th>过期</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="code in admin.invites.value" :key="code.id">
              <td class="mono tbl__code">{{ code.code }}</td>
              <td>{{ code.presetIdentities }}</td>
              <td class="mono">{{ code.usedCount }} / {{ code.maxUses }}</td>
              <td class="tbl__dim">{{ code.expiresAt ? fmtDate(code.expiresAt) : '永久' }}</td>
            </tr>
          </tbody>
        </table>
        <p v-if="!admin.invites.value.length" class="empty">还没有邀请码。</p>
      </template>

      <!-- 内容 -->
      <template v-else-if="admin.tab.value === 'posts'">
        <header class="pane__head">
          <h2 class="pane__h">第五屏内容</h2>
          <div class="filters">
            <select v-model="admin.postFilter.type" class="maker__input" @change="admin.loadPosts()">
              <option value="">全部类型</option>
              <option v-for="t in POST_TYPES" :key="t.key" :value="t.key">{{ t.label }}</option>
            </select>
            <select v-model="admin.postFilter.status" class="maker__input" @change="admin.loadPosts()">
              <option value="">全部状态</option>
              <option value="published">已发布</option>
              <option value="draft">草稿</option>
            </select>
            <button type="button" class="btn btn--ghost" @click="admin.resetPost()">写新的</button>
          </div>
        </header>

        <div class="split">
          <ul class="posts">
            <li
              v-for="post in admin.posts.value"
              :key="post.id"
              class="posts__row"
              :class="{ 'is-on': admin.postDraft.id === post.id }"
              @click="admin.editPost(post)"
            >
              <span class="tag tag--type">{{ typeLabel(post.type) }}</span>
              <span class="posts__title">{{ post.title || '（无标题）' }}</span>
              <span class="posts__meta mono">
                {{ post.status === 'draft' ? '草稿' : fmtDate(post.publishedAt) }}
                <template v-if="post.pinned"> · 置顶</template>
              </span>
            </li>
          </ul>
          <p v-if="!admin.posts.value.length" class="empty">还没有内容。</p>

          <form class="editor" @submit.prevent="admin.savePost()">
            <div class="editor__row">
              <select v-model="admin.postDraft.type" class="maker__input" :disabled="!!admin.postDraft.id">
                <option v-for="t in POST_TYPES" :key="t.key" :value="t.key">{{ t.label }}</option>
              </select>
              <select v-model="admin.postDraft.status" class="maker__input">
                <option value="published">已发布</option>
                <option value="draft">草稿</option>
              </select>
            </div>

            <input
              v-if="admin.postDraft.type !== 'THOUGHT'"
              v-model="admin.postDraft.title"
              class="maker__input"
              placeholder="标题（公告与日志必填）"
            />

            <textarea
              v-model="admin.postDraft.content"
              class="editor__area"
              rows="6"
              placeholder="正文"
            ></textarea>

            <label class="chk" v-if="admin.postDraft.type === 'ANNOUNCEMENT'">
              <input v-model="admin.postDraft.pinned" type="checkbox" />
              <span>置顶</span>
            </label>

            <div class="editor__cover">
              <input
                class="maker__input"
                :value="admin.postDraft.coverUrl"
                placeholder="配图地址（可上传）"
                readonly
              />
              <label class="btn btn--ghost">
                上传
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  hidden
                  @change="admin.uploadCover($event.target.files[0])"
                />
              </label>
              <img v-if="admin.postDraft.coverUrl" :src="admin.postDraft.coverUrl" class="editor__thumb" alt="" />
            </div>

            <div class="editor__row">
              <button type="submit" class="btn">{{ admin.postDraft.id ? '保存修改' : '发布' }}</button>
              <button
                v-if="admin.postDraft.id"
                type="button"
                class="btn btn--ghost"
                @click="admin.removePost({ id: admin.postDraft.id })"
              >
                删除
              </button>
            </div>
          </form>
        </div>
      </template>

      <!-- 记录 -->
      <template v-else>
        <header class="pane__head">
          <h2 class="pane__h">操作记录</h2>
          <select v-model="admin.logAction.value" class="maker__input" @change="admin.loadLogs()">
            <option value="">全部</option>
            <option value="USER_IDENTITIES">改身份</option>
            <option value="SERVICE_GRANT">服务授权</option>
            <option value="INVITE_CREATE">发邀请码</option>
            <option value="POST_CREATE">新建内容</option>
            <option value="POST_UPDATE">修改内容</option>
            <option value="POST_DELETE">删除内容</option>
          </select>
        </header>

        <ul class="logs">
          <li v-for="log in admin.logs.value" :key="log.id" class="logs__row">
            <span class="logs__at mono">{{ fmtTime(log.createdAt) }}</span>
            <span class="logs__who">{{ log.actorName }}</span>
            <span class="tag">{{ actionLabel(log.action) }}</span>
            <span class="logs__target">{{ log.target }}</span>
            <span class="logs__detail">{{ log.detail }}</span>
          </li>
        </ul>
        <p v-if="!admin.logs.value.length" class="empty">还没有记录。</p>
      </template>
    </section>

    <!-- 用户详情抽屉 -->
    <aside v-if="admin.detail.value" class="drawer">
      <header class="drawer__head">
        <div>
          <p class="drawer__name">{{ admin.detail.value.user.username }}</p>
          <p class="drawer__mail">{{ admin.detail.value.user.email }}</p>
        </div>
        <button type="button" class="drawer__close" @click="admin.closeUser()">关闭</button>
      </header>

      <section class="drawer__block">
        <p class="drawer__label">身份</p>
        <div class="drawer__tags">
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
      </section>

      <section class="drawer__block">
        <p class="drawer__label">服务覆盖</p>
        <ul class="grants">
          <li v-for="svc in admin.services.value" :key="svc.id" class="grants__row">
            <span class="grants__code mono">{{ svc.code }}</span>
            <span class="grants__name">{{ svc.name }}</span>
            <span class="grants__ops">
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
            </span>
          </li>
        </ul>
        <p class="drawer__hint">「开」= 单独开通，「关」= 单独关闭；都不亮就是跟随身份默认。</p>
      </section>
    </aside>
  </main>
</template>

<script setup>
import { onMounted } from 'vue'
import { RouterLink } from 'vue-router'
import { IDENTITIES, POST_TYPES, actionLabel, useAdmin } from '@/composables/useAdmin'

const TABS = [
  { key: 'users', no: '01', label: '用户' },
  { key: 'invites', no: '02', label: '邀请码' },
  { key: 'posts', no: '03', label: '内容' },
  { key: 'logs', no: '04', label: '记录' },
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

  display: grid;
  grid-template-columns: 232px minmax(0, 1fr);
  /* 只做桌面：窄屏不重排，整页横向滚动，免得表格被挤成一团 */
  min-width: 1080px;
  min-height: 100vh;
  min-height: 100svh;
  background: var(--paper);
  color: var(--ink);
  font-family: 'Noto Serif CJK SC', 'Songti SC', 'Noto Serif', serif;
}

/* ---------- 左侧栏 ---------- */
.rail {
  display: flex;
  flex-direction: column;
  gap: 28px;
  padding: 40px 24px 32px;
  border-right: 1px solid var(--line);
}

.rail__mark {
  margin: 0 0 8px;
  font-size: 10px;
  letter-spacing: 0.42em;
  color: var(--soft);
}

.rail__title {
  margin: 0;
  font-size: 26px;
  font-weight: 300;
  letter-spacing: 0.12em;
}

.rail__list {
  display: grid;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.rail__item {
  display: flex;
  align-items: baseline;
  gap: 10px;
  width: 100%;
  padding: 10px 8px;
  border: 0;
  background: none;
  font: inherit;
  font-size: 14px;
  color: var(--soft);
  text-align: left;
  transition: color 200ms ease, background-color 200ms ease;
}

.rail__item:hover {
  color: var(--ink);
  background: rgba(62, 46, 34, 0.04);
}

.rail__item.is-on {
  color: var(--ink);
  background: rgba(62, 46, 34, 0.06);
}

.rail__no {
  font-size: 10px;
  opacity: 0.6;
}

.rail__count {
  margin-left: auto;
  font-size: 10px;
  opacity: 0.5;
}

.rail__foot {
  margin-top: auto;
  display: grid;
  gap: 12px;
}

.rail__back {
  font-size: 12px;
  letter-spacing: 0.2em;
  color: var(--soft);
  text-decoration: none;
}

.rail__back:hover {
  color: var(--ink);
}

.rail__err {
  margin: 0;
  font-size: 12px;
  color: #8c4a31;
}

/* ---------- 右侧内容 ---------- */
.pane {
  padding: 40px clamp(24px, 4vw, 56px) 64px;
  min-width: 0;
}

.pane__head {
  display: flex;
  align-items: baseline;
  gap: 20px;
  margin-bottom: 24px;
}

.pane__h {
  margin: 0;
  font-size: 22px;
  font-weight: 300;
  letter-spacing: 0.1em;
}

.pane__meta {
  font-size: 11px;
  color: var(--soft);
}

.search,
.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-left: auto;
}

.search__input,
.maker__input {
  padding: 7px 10px;
  border: 1px solid var(--line);
  border-radius: 0;
  background: rgba(255, 255, 255, 0.35);
  font: inherit;
  font-size: 13px;
  color: var(--ink);
}

.search__input {
  width: 200px;
}

.btn {
  padding: 7px 18px;
  border: 1px solid rgba(62, 46, 34, 0.4);
  border-radius: 0;
  background: none;
  font: inherit;
  font-size: 12px;
  letter-spacing: 0.16em;
  color: var(--ink);
  transition: background-color 200ms ease;
}

.btn:hover {
  background: rgba(62, 46, 34, 0.06);
}

.btn--ghost {
  border-color: var(--line);
  color: var(--soft);
}

/* ---------- 表格 ---------- */
.tbl {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.tbl th {
  padding: 10px 8px;
  border-bottom: 1px solid var(--line);
  font-weight: 300;
  font-size: 11px;
  letter-spacing: 0.22em;
  color: var(--soft);
  text-align: left;
}

.tbl td {
  padding: 12px 8px;
  border-bottom: 1px solid var(--line);
  vertical-align: baseline;
}

.tbl__row {
  cursor: pointer;
  transition: background-color 180ms ease;
}

.tbl__row:hover,
.tbl__row.is-on {
  background: rgba(62, 46, 34, 0.05);
}

.tbl__name {
  letter-spacing: 0.04em;
}

.tbl__dim {
  color: var(--soft);
}

.tbl__code {
  letter-spacing: 0.14em;
}

.tag {
  display: inline-block;
  margin-right: 6px;
  padding: 1px 8px;
  border: 1px solid var(--line);
  font-size: 11px;
  letter-spacing: 0.1em;
  color: var(--soft);
}

.tag--type {
  color: var(--ink);
}

.empty {
  margin: 24px 0;
  font-size: 13px;
  color: var(--soft);
}

/* ---------- 邀请码生成 ---------- */
.maker {
  display: grid;
  gap: 14px;
  margin-bottom: 28px;
  padding: 18px 20px;
  border: 1px solid var(--line);
}

.maker__row {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.maker__label {
  font-size: 11px;
  letter-spacing: 0.2em;
  color: var(--soft);
}

.maker__hint {
  margin: 0;
  font-size: 11px;
  color: var(--soft);
}

.chk {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--ink);
}

/* ---------- 内容 ---------- */
.split {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.1fr);
  gap: 32px;
  align-items: start;
}

.posts {
  margin: 0;
  padding: 0;
  list-style: none;
}

.posts__row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  padding: 12px 8px;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.posts__row:hover,
.posts__row.is-on {
  background: rgba(62, 46, 34, 0.05);
}

.posts__title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
}

.posts__meta {
  font-size: 11px;
  color: var(--soft);
  white-space: nowrap;
}

.editor {
  display: grid;
  gap: 14px;
  padding: 18px 20px;
  border: 1px solid var(--line);
}

.editor__row {
  display: flex;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
}

.editor__area {
  width: 100%;
  padding: 10px;
  border: 1px solid var(--line);
  border-radius: 0;
  background: rgba(255, 255, 255, 0.35);
  font: inherit;
  font-size: 14px;
  line-height: 1.8;
  color: var(--ink);
  resize: vertical;
}

.editor__cover {
  display: flex;
  align-items: center;
  gap: 10px;
}

.editor__cover .maker__input {
  flex: 1;
}

.editor__thumb {
  width: 56px;
  height: 40px;
  object-fit: cover;
  border: 1px solid var(--line);
}

/* ---------- 记录 ---------- */
.logs {
  margin: 0;
  padding: 0;
  list-style: none;
}

.logs__row {
  display: grid;
  grid-template-columns: 118px minmax(90px, 150px) 76px minmax(90px, 0.9fr) minmax(140px, 1.3fr);
  gap: 12px;
  padding: 10px 6px;
  border-bottom: 1px solid var(--line);
  font-size: 12px;
  align-items: baseline;
}

.logs__at {
  color: var(--soft);
  white-space: nowrap;
}

.logs__who {
  color: var(--soft);
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logs__target {
  letter-spacing: 0.04em;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logs__detail {
  color: var(--soft);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ---------- 抽屉 ---------- */
.drawer {
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  width: 380px;
  padding: 28px 28px 32px;
  background: var(--paper);
  border-left: 1px solid var(--line);
  overflow-y: auto;
  z-index: 20;
}

.drawer__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--line);
}

.drawer__name {
  margin: 0 0 4px;
  font-size: 20px;
  font-weight: 300;
}

.drawer__mail {
  margin: 0;
  font-size: 12px;
  color: var(--soft);
}

.drawer__close {
  border: 0;
  background: none;
  font: inherit;
  font-size: 11px;
  letter-spacing: 0.2em;
  color: var(--soft);
}

.drawer__block {
  padding-top: 22px;
}

.drawer__label {
  margin: 0 0 10px;
  font-size: 11px;
  letter-spacing: 0.24em;
  color: var(--soft);
}

.drawer__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tag--btn {
  padding: 4px 12px;
  background: none;
  font-size: 12px;
  cursor: pointer;
  transition: all 180ms ease;
}

.tag--btn.is-on {
  border-color: rgba(62, 46, 34, 0.45);
  background: rgba(62, 46, 34, 0.08);
  color: var(--ink);
}

.grants {
  margin: 0;
  padding: 0;
  list-style: none;
}

.grants__row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  padding: 9px 0;
  border-bottom: 1px solid var(--line);
  font-size: 13px;
}

.grants__code {
  width: 26px;
  font-size: 10px;
  color: var(--soft);
}

.grants__name {
  flex: 1;
}

.grants__ops {
  display: flex;
  gap: 6px;
}

.mini {
  padding: 2px 10px;
  border: 1px solid var(--line);
  background: none;
  font: inherit;
  font-size: 11px;
  color: var(--soft);
}

.mini.is-on {
  border-color: rgba(62, 46, 34, 0.45);
  background: rgba(62, 46, 34, 0.1);
  color: var(--ink);
}

.drawer__hint {
  margin: 12px 0 0;
  font-size: 11px;
  line-height: 1.7;
  color: var(--soft);
}
</style>
