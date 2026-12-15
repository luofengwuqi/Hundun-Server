<script setup>
import { computed, onMounted, ref } from 'vue'
import { POST_TYPE, POST_TYPE_LABEL, listPosts } from '@/api/posts'
import { formatDateTime } from '@/utils/labels'

const TABS = [POST_TYPE.ANNOUNCEMENT, POST_TYPE.THOUGHT, POST_TYPE.LOG]

const active = ref(POST_TYPE.ANNOUNCEMENT)
const items = ref({ [POST_TYPE.ANNOUNCEMENT]: [], [POST_TYPE.THOUGHT]: [], [POST_TYPE.LOG]: [] })
const loading = ref(true)
const failed = ref('')

const current = computed(() => items.value[active.value] || [])

async function loadAll() {
  loading.value = true
  failed.value = ''
  try {
    const [announcements, thoughts, logs] = await Promise.all(
      TABS.map((type) => listPosts(type).catch(() => [])),
    )
    items.value = {
      [POST_TYPE.ANNOUNCEMENT]: announcements || [],
      [POST_TYPE.THOUGHT]: thoughts || [],
      [POST_TYPE.LOG]: logs || [],
    }
    // 三类都空且至少一次请求失败时，给出"取不到"的说明，而不是假装没有内容
    if (!announcements?.length && !thoughts?.length && !logs?.length) {
      const probe = await listPosts(POST_TYPE.ANNOUNCEMENT).catch(() => null)
      if (probe === null) failed.value = '内容暂时取不到。'
    }
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)

function isEmpty(type) {
  return !(items.value[type] || []).length
}
</script>

<template>
  <div class="pane" data-scroll>
    <div class="journal">
      <header class="head">
        <hr class="rule" />
        <p class="eyebrow">第四屏</p>
        <h2 class="title">乱七八糟的随笔...</h2>
      </header>

      <nav class="tabs" aria-label="内容分区">
        <button
          v-for="type in TABS"
          :key="type"
          type="button"
          class="tabs__btn"
          :class="{ 'is-on': active === type }"
          :aria-current="active === type ? 'true' : undefined"
          @click="active = type"
        >
          {{ POST_TYPE_LABEL[type] }}
          <span v-if="items[type].length" class="tabs__n mono">{{ items[type].length }}</span>
        </button>
      </nav>

      <p v-if="loading" class="note">正在翻页……</p>

      <template v-else>
        <!-- 公告：有标题、可置顶，读起来像通知 -->
        <ul v-if="active === POST_TYPE.ANNOUNCEMENT && !isEmpty(active)" class="posts">
          <li v-for="post in current" :key="post.id" class="posts__li">
            <p class="posts__meta">
              <span v-if="post.pinned" class="pin mono">置顶</span>
              <time class="mono">{{ formatDateTime(post.publishedAt ?? post.published_at) }}</time>
            </p>
            <h3 class="posts__h">{{ post.title }}</h3>
            <p class="posts__body">{{ post.content }}</p>
          </li>
        </ul>

        <!-- 碎碎念：没有标题，就是一句话 -->
        <ul v-else-if="active === POST_TYPE.THOUGHT && !isEmpty(active)" class="thoughts">
          <li v-for="post in current" :key="post.id" class="thoughts__li">
            <time class="thoughts__time mono">{{
              formatDateTime(post.publishedAt ?? post.published_at)
            }}</time>
            <p class="thoughts__body">{{ post.content }}</p>
          </li>
        </ul>

        <!-- 日志：日期 + 标题 + 正文，可带一张图 -->
        <ul v-else-if="active === POST_TYPE.LOG && !isEmpty(active)" class="logs">
          <li v-for="post in current" :key="post.id" class="logs__li">
            <p class="logs__meta mono">{{ formatDateTime(post.publishedAt ?? post.published_at) }}</p>
            <h3 class="logs__h">{{ post.title }}</h3>
            <figure v-if="post.coverUrl || post.cover_url" class="logs__fig">
              <img :src="post.coverUrl || post.cover_url" :alt="post.title" loading="lazy" />
            </figure>
            <p class="logs__body">{{ post.content }}</p>
          </li>
        </ul>

        <p v-else class="note">
          {{ failed || '还没有写。' }}
          <span class="note__sub">这里的字都在后台内容管理里发。</span>
        </p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.pane {
  position: relative;
  z-index: 1;
  height: 100%;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-width: thin;
  scrollbar-color: rgba(62, 46, 34, 0.2) transparent;
  touch-action: pan-y;
}

.pane::-webkit-scrollbar {
  width: 5px;
}

.pane::-webkit-scrollbar-thumb {
  background: rgba(62, 46, 34, 0.18);
  border-radius: 3px;
}

.journal {
  display: grid;
  gap: clamp(22px, 3.4vh, 36px);
  max-width: min(760px, 100%);
  padding: 4vh 0 8vh;
}

.head {
  display: grid;
  gap: 12px;
  justify-items: start;
}

.rule {
  width: clamp(60px, 9vw, 120px);
  height: 1px;
  margin: 0;
  border: 0;
  background: rgba(62, 46, 34, 0.16);
}

.eyebrow {
  margin: 0;
  font-size: 11px;
  letter-spacing: 0.28em;
  color: rgba(62, 46, 34, 0.42);
}

.title {
  margin: 0;
  font-size: clamp(26px, 2.6vw, 40px);
  font-weight: 300;
  letter-spacing: 0.12em;
  line-height: 1.3;
}

/* 分区切换：像翻三种不同的本子 */
.tabs {
  display: flex;
  gap: clamp(18px, 3vw, 34px);
  border-bottom: 1px solid rgba(62, 46, 34, 0.14);
}

.tabs__btn {
  position: relative;
  padding: 0 0 12px;
  border: 0;
  background: none;
  font: inherit;
  font-size: 13.5px;
  letter-spacing: 0.2em;
  color: rgba(62, 46, 34, 0.4);
  transition: color 240ms ease;
}

.tabs__btn::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 1px;
  background: rgba(62, 46, 34, 0.8);
  transform: scaleX(0);
  transform-origin: left;
  transition: transform 320ms cubic-bezier(0.65, 0, 0.35, 1);
}

.tabs__btn:hover {
  color: rgba(62, 46, 34, 0.66);
}

.tabs__btn.is-on {
  color: rgba(62, 46, 34, 0.9);
}

.tabs__btn.is-on::after {
  transform: scaleX(1);
}

.tabs__n {
  margin-left: 7px;
  font-size: 9px;
  color: rgba(62, 46, 34, 0.32);
}

.note {
  margin: 0;
  font-size: 13.5px;
  font-weight: 300;
  letter-spacing: 0.1em;
  line-height: 2;
  color: rgba(62, 46, 34, 0.42);
}

.note__sub {
  display: block;
  font-size: 11.5px;
  color: rgba(62, 46, 34, 0.28);
}

.posts,
.thoughts,
.logs {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
}

/* 公告 */
.posts__li {
  display: grid;
  gap: 10px;
  padding: 22px 0;
  border-top: 1px solid rgba(62, 46, 34, 0.12);
}

.posts__li:first-child {
  border-top: 0;
  padding-top: 4px;
}

.posts__meta {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin: 0;
  font-size: 10px;
  letter-spacing: 0.08em;
  color: rgba(62, 46, 34, 0.34);
}

.pin {
  font-size: 9px;
  letter-spacing: 0.14em;
  color: rgba(62, 46, 34, 0.55);
  border-bottom: 1px solid rgba(62, 46, 34, 0.3);
}

.posts__h {
  margin: 0;
  font-size: clamp(17px, 1.4vw, 20px);
  font-weight: 300;
  letter-spacing: 0.1em;
  color: rgba(62, 46, 34, 0.92);
}

.posts__body,
.logs__body {
  margin: 0;
  max-width: 62ch;
  font-size: 14px;
  font-weight: 300;
  line-height: 2.05;
  letter-spacing: 0.03em;
  color: rgba(62, 46, 34, 0.62);
  white-space: pre-wrap;
}

/* 碎碎念：左边时间，右边一句话 */
.thoughts__li {
  display: grid;
  grid-template-columns: 84px minmax(0, 1fr);
  gap: 16px;
  align-items: baseline;
  padding: 18px 0;
  border-top: 1px solid rgba(62, 46, 34, 0.1);
}

.thoughts__li:first-child {
  border-top: 0;
  padding-top: 4px;
}

.thoughts__time {
  font-size: 10px;
  letter-spacing: 0.04em;
  color: rgba(62, 46, 34, 0.3);
}

.thoughts__body {
  margin: 0;
  font-size: 14.5px;
  font-weight: 300;
  line-height: 1.95;
  letter-spacing: 0.06em;
  color: rgba(62, 46, 34, 0.7);
  white-space: pre-wrap;
}

/* 日志 */
.logs__li {
  display: grid;
  gap: 12px;
  padding: 26px 0;
  border-top: 1px solid rgba(62, 46, 34, 0.12);
}

.logs__li:first-child {
  border-top: 0;
  padding-top: 4px;
}

.logs__meta {
  margin: 0;
  font-size: 10px;
  letter-spacing: 0.1em;
  color: rgba(62, 46, 34, 0.32);
}

.logs__h {
  margin: 0;
  font-size: clamp(18px, 1.5vw, 22px);
  font-weight: 300;
  letter-spacing: 0.1em;
  color: rgba(62, 46, 34, 0.9);
}

.logs__fig {
  margin: 4px 0 2px;
  max-width: 460px;
}

.logs__fig img {
  width: 100%;
  height: auto;
  border-radius: 2px;
  filter: saturate(0.86) contrast(0.98);
}

@media (max-width: 720px) {
  .thoughts__li {
    grid-template-columns: minmax(0, 1fr);
    gap: 6px;
  }
}
</style>
