<script setup>
import { computed, onMounted, ref } from 'vue'
import { POST_TYPE, POST_TYPE_LABEL, listPosts } from '@/api/posts'
import { formatDateTime } from '@/utils/labels'

const TABS = [POST_TYPE.ANNOUNCEMENT, POST_TYPE.THOUGHT, POST_TYPE.LOG]

// 碎碎念只有 admin 在写，先当作「芜柒」的朋友圈；没有头像素材，用首字圆形头像占位
const AUTHOR_NAME = '芜柒'
const THOUGHT_COLLAPSE_CHARS = 150

const active = ref(POST_TYPE.ANNOUNCEMENT)
const items = ref({ [POST_TYPE.ANNOUNCEMENT]: [], [POST_TYPE.THOUGHT]: [], [POST_TYPE.LOG]: [] })
const loading = ref(Object.fromEntries(TABS.map((type) => [type, false])))
const failed = ref(Object.fromEntries(TABS.map((type) => [type, ''])))
const expandedThoughts = ref(new Set())

const current = computed(() => items.value[active.value] || [])

async function loadType(type) {
  if (loading.value[type]) return
  loading.value[type] = true
  failed.value[type] = ''
  try {
    items.value[type] = await listPosts(type)
    failed.value[type] = ''
  } catch {
    failed.value[type] = `${POST_TYPE_LABEL[type]}暂时取不到。`
  } finally {
    loading.value[type] = false
  }
}

onMounted(() => {
  TABS.forEach(loadType)
})

function isEmpty(type) {
  return !(items.value[type] || []).length
}

function imagesOf(post) {
  const images = post.imageUrls || post.image_urls
  if (Array.isArray(images) && images.length) return images
  const cover = post.coverUrl || post.cover_url
  return cover ? [cover] : []
}

function isLongThought(post) {
  return String(post.content ?? '').length > THOUGHT_COLLAPSE_CHARS
}

function isThoughtExpanded(post) {
  return expandedThoughts.value.has(post.id)
}

function toggleThought(post) {
  const next = new Set(expandedThoughts.value)
  if (next.has(post.id)) next.delete(post.id)
  else next.add(post.id)
  expandedThoughts.value = next
}

/** 朋友圈式的配图排法：1 张放大看，2/4 张两列，其余三列。 */
function gridClass(count) {
  if (count === 1) return 'thoughts__images--single'
  if (count === 2 || count === 4) return 'thoughts__images--pair'
  return 'thoughts__images--grid'
}

const MINUTE = 60_000
const HOUR = 60 * MINUTE
const DAY = 24 * HOUR

/** 时间像朋友圈：刚发的说「几分钟前」，久了再落到日期。 */
function relativeTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const diff = Date.now() - date.getTime()
  if (diff < MINUTE) return '刚刚'
  if (diff < HOUR) return `${Math.floor(diff / MINUTE)}分钟前`
  if (diff < DAY) return `${Math.floor(diff / HOUR)}小时前`
  if (diff < 7 * DAY) return `${Math.floor(diff / DAY)}天前`
  return formatDateTime(value)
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

      <p v-if="loading[active]" class="note" role="status">正在翻页……</p>

      <div v-else-if="failed[active]" class="failure" role="alert">
        <p class="note">{{ failed[active] }}</p>
        <button type="button" class="retry" @click="loadType(active)">重试</button>
      </div>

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

        <!-- 碎碎念：像朋友圈，头像在左，昵称、正文、配图在右 -->
        <ul v-else-if="active === POST_TYPE.THOUGHT && !isEmpty(active)" class="thoughts">
          <li v-for="post in current" :key="post.id" class="thoughts__li">
            <span class="thoughts__avatar" aria-hidden="true">{{ AUTHOR_NAME.charAt(0) }}</span>
            <div class="thoughts__main">
              <p class="thoughts__meta">
                <strong class="thoughts__name">{{ AUTHOR_NAME }}</strong>
              </p>
              <p
                class="thoughts__body"
                :class="{ 'is-clamped': isLongThought(post) && !isThoughtExpanded(post) }"
              >
                {{ post.content }}
              </p>
              <button
                v-if="isLongThought(post)"
                type="button"
                class="thoughts__more"
                :aria-expanded="isThoughtExpanded(post) ? 'true' : 'false'"
                @click="toggleThought(post)"
              >
                {{ isThoughtExpanded(post) ? '收起' : '展开全文' }}
              </button>
              <div
                v-if="imagesOf(post).length"
                class="thoughts__images"
                :class="gridClass(imagesOf(post).length)"
                aria-label="碎碎念配图"
              >
                <img
                  v-for="(imageUrl, index) in imagesOf(post)"
                  :key="`${post.id}-${index}`"
                  :src="imageUrl"
                  :alt="`碎碎念配图 ${index + 1}`"
                  loading="lazy"
                />
              </div>
              <time class="thoughts__time mono" :datetime="post.publishedAt ?? post.published_at">
                {{ relativeTime(post.publishedAt ?? post.published_at) }}
              </time>
            </div>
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
          还没有写。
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

.failure {
  display: grid;
  justify-items: start;
  gap: 12px;
}

.retry {
  padding: 8px 22px;
  border: 1px solid rgba(62, 46, 34, 0.2);
  background: none;
  font: inherit;
  font-size: 13px;
  letter-spacing: 0.2em;
  color: rgba(62, 46, 34, 0.62);
}

.retry:hover,
.retry:focus-visible {
  color: rgba(62, 46, 34, 0.9);
  border-color: rgba(62, 46, 34, 0.4);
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

/* 碎碎念：像朋友圈，头像在左，昵称、正文、配图在右 */
.thoughts__li {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 14px;
  align-items: start;
  padding: 22px 0;
  border-top: 1px solid rgba(62, 46, 34, 0.1);
}

.thoughts__li:first-child {
  border-top: 0;
  padding-top: 4px;
}

.thoughts__avatar {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: linear-gradient(145deg, var(--c-primary), var(--c-primary-deep));
  box-shadow: 0 0 0 3px rgba(62, 46, 34, 0.06);
  color: #fff8e8;
  font-family: var(--font-display);
  font-size: 21px;
  line-height: 1;
}

.thoughts__main {
  display: grid;
  gap: 4px;
  min-width: 0;
  max-width: 560px;
}

.thoughts__meta {
  margin: 0;
}

.thoughts__name {
  font-size: 15px;
  font-weight: 500;
  letter-spacing: 0.08em;
  color: var(--c-primary);
}

.thoughts__body {
  margin: 2px 0 0;
  font-size: 15px;
  font-weight: 300;
  line-height: 1.8;
  letter-spacing: 0.05em;
  color: rgba(62, 46, 34, 0.78);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.thoughts__body.is-clamped {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 8;
  line-clamp: 8;
  overflow: hidden;
}

.thoughts__more {
  justify-self: start;
  padding: 0;
  border: 0;
  background: none;
  color: rgba(62, 46, 34, 0.52);
  font: inherit;
  font-size: 12px;
  letter-spacing: 0.08em;
  cursor: pointer;
}

.thoughts__more:hover,
.thoughts__more:focus-visible {
  color: var(--c-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.thoughts__images {
  display: grid;
  gap: 5px;
  width: min(100%, 420px);
  margin-top: 8px;
}

.thoughts__images--pair {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.thoughts__images--grid {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.thoughts__images--single {
  width: min(100%, 320px);
}

.thoughts__images img {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: 4px;
  background: rgba(62, 46, 34, 0.06);
}

.thoughts__images--single img {
  aspect-ratio: auto;
  height: auto;
  max-height: 280px;
  border-radius: 6px;
}

.thoughts__time {
  margin-top: 6px;
  font-size: 10px;
  letter-spacing: 0.04em;
  color: rgba(62, 46, 34, 0.34);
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
    grid-template-columns: 40px minmax(0, 1fr);
    gap: 12px;
    padding: 18px 0;
  }

  .thoughts__avatar {
    width: 40px;
    height: 40px;
    font-size: 19px;
  }
}
</style>
