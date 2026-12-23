<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { POST_TYPE, POST_TYPE_LABEL, listPosts } from '@/api/posts'
import { formatDateTime } from '@/utils/labels'

const emit = defineEmits(['preview-change'])
const TABS = [POST_TYPE.ANNOUNCEMENT, POST_TYPE.THOUGHT, POST_TYPE.LOG]

// 碎碎念只有 admin 在写，先当作「芜柒」的朋友圈；没有头像素材，用首字圆形头像占位
const AUTHOR_NAME = '芜柒'
const THOUGHT_PREVIEW_CHARS = 150
const DOCUMENT_PREVIEW_CHARS = 260

const readingPane = ref(null)
const active = ref(POST_TYPE.ANNOUNCEMENT)
const items = ref({ [POST_TYPE.ANNOUNCEMENT]: [], [POST_TYPE.THOUGHT]: [], [POST_TYPE.LOG]: [] })
const loading = ref(Object.fromEntries(TABS.map((type) => [type, false])))
const failed = ref(Object.fromEntries(TABS.map((type) => [type, ''])))
const expandedPosts = ref(new Set())
const loaded = new Set()
const previewDialog = ref(null)
const previewImages = ref([])
const previewIndex = ref(0)
const previewFailed = ref(false)
const currentImage = computed(() => previewImages.value[previewIndex.value])
let previewTrigger = null

const isThought = computed(() => active.value === POST_TYPE.THOUGHT)
const isDense = computed(() => items.value[active.value].length > 3)
const documents = computed(() =>
  items.value[active.value].map(({ post, html, preview }) => {
    const date = post.publishedAt ?? post.published_at
    return {
      post,
      date,
      time: date && (isThought.value ? relativeTime(date) : formatDateTime(date)),
      html,
      preview,
      images: isThought.value ? imagesOf(post) : [],
    }
  }),
)

async function loadType(type) {
  if (loading.value[type]) return
  loading.value[type] = true
  failed.value[type] = ''
  try {
    const posts = await listPosts(type)
    if (posts.length) {
      const { renderJournalMarkdown } = await import('@/utils/journalMarkdown').catch(() => {
        throw new Error('正文渲染组件加载失败，请刷新页面后重试。')
      })
      const previewLimit = type === POST_TYPE.THOUGHT
        ? THOUGHT_PREVIEW_CHARS
        : posts.length > 3 ? DOCUMENT_PREVIEW_CHARS : 0
      items.value[type] = posts.map((post) => ({
        post,
        ...renderJournalMarkdown(String(post.content ?? ''), previewLimit),
      }))
    }
    loaded.add(type)
  } catch (error) {
    failed.value[type] = error.message || `${POST_TYPE_LABEL[type]}加载失败，请重试。`
  } finally {
    loading.value[type] = false
  }
}

watch(active, (type) => {
  if (readingPane.value) readingPane.value.scrollTop = 0
  if (!loaded.has(type) && !failed.value[type]) void loadType(type)
}, { immediate: true })

function retryActive() {
  readingPane.value?.querySelector('.tabs__btn[aria-current="true"]')?.focus({ preventScroll: true })
  void loadType(active.value)
}

async function togglePost(id, event) {
  const button = event.currentTarget
  const wasExpanded = expandedPosts.value.delete(id)
  if (!wasExpanded) expandedPosts.value.add(id)
  await nextTick()
  const target = wasExpanded ? button : document.getElementById(`journal-body-${id}`)
  target?.focus({ preventScroll: true })
  target?.scrollIntoView({ block: wasExpanded ? 'nearest' : 'start' })
}

function imagesOf(post) {
  const images = post.imageUrls || post.image_urls
  if (Array.isArray(images) && images.length) return images
  const cover = post.coverUrl || post.cover_url
  return cover ? [cover] : []
}

/** 朋友圈式的配图排法：1 张放大看，2/4 张两列，其余三列。 */
function gridClass(count) {
  if (count === 1) return 'thoughts__images--single'
  if (count === 2 || count === 4) return 'thoughts__images--pair'
  return 'thoughts__images--grid'
}

function openImage(event) {
  const trigger = event.target.closest('button.image-trigger')
  if (!trigger || previewDialog.value.open) return
  const images = Array.from(event.currentTarget.querySelectorAll('button.image-trigger img'))
  const index = images.indexOf(trigger.querySelector('img'))
  if (index < 0) return
  previewImages.value = images.map((image) => ({
    src: image.currentSrc || image.src,
    alt: image.alt,
  }))
  previewIndex.value = index
  previewFailed.value = false
  previewTrigger = trigger
  previewDialog.value.showModal()
  emit('preview-change', true)
}

function stepImage(direction) {
  const next = previewIndex.value + direction
  if (next < 0 || next >= previewImages.value.length) return
  previewIndex.value = next
  previewFailed.value = false
}

function closePreview() {
  previewDialog.value.close()
}

function onPreviewClosed() {
  emit('preview-change', false)
  previewImages.value = []
  previewTrigger?.focus({ preventScroll: true })
  previewTrigger = null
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
  <div ref="readingPane" class="reading-pane" data-scroll tabindex="0" aria-label="公告、碎碎念和日志正文">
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
          :aria-current="active === type ? 'true' : undefined"
          @click="active = type"
        >
          {{ POST_TYPE_LABEL[type] }}
          <span v-if="items[type].length" class="tabs__n mono">{{ items[type].length }}</span>
        </button>
      </nav>

      <p v-if="loading[active]" class="note" role="status">正在翻页……</p>

      <div v-else-if="failed[active]" class="failure">
        <p class="note" role="alert">{{ failed[active] }}</p>
        <button type="button" class="paper-action" @click="retryActive">重试</button>
      </div>

      <ul v-else-if="documents.length" class="entries" :class="{ 'entries--dense': isDense }">
        <li v-for="{ post, date, time, html, preview, images } in documents" :key="post.id">
          <article
            class="entry"
            :class="{ 'entry--pinned': active === POST_TYPE.ANNOUNCEMENT && post.pinned }"
            :aria-labelledby="post.title ? `journal-title-${post.id}` : undefined"
            @click="openImage"
          >
            <header v-if="post.title || isThought || time || post.pinned" class="entry__header">
              <span v-if="isThought" class="thoughts__avatar" aria-hidden="true">{{ AUTHOR_NAME.charAt(0) }}</span>
              <div class="entry__heading">
                <h3 v-if="post.title" :id="`journal-title-${post.id}`" class="entry__title">{{ post.title }}</h3>
                <p v-if="isThought || time || post.pinned" class="entry__meta">
                  <strong v-if="isThought" class="entry__author">{{ AUTHOR_NAME }}</strong>
                  <span v-if="active === POST_TYPE.ANNOUNCEMENT && post.pinned" class="entry__pin">置顶</span>
                  <time v-if="time" class="mono" :datetime="date">{{ time }}</time>
                </p>
              </div>
            </header>

            <figure v-if="active === POST_TYPE.LOG && (post.coverUrl || post.cover_url)" class="logs__fig">
              <button type="button" class="image-trigger" aria-haspopup="dialog" :aria-label="`查看大图：${post.title || '日志封面'}`">
                <img :src="post.coverUrl || post.cover_url" :alt="post.title || '日志封面'" loading="lazy" decoding="async" />
              </button>
            </figure>

            <template v-if="html">
              <div :id="`journal-body-${post.id}`" class="entry__body" tabindex="-1">
                <template v-if="preview && !expandedPosts.has(post.id)">
                  <p v-for="(paragraph, index) in preview" :key="index" class="entry__excerpt">{{ paragraph }}</p>
                </template>
                <div v-else class="entry__markdown" v-html="html"></div>
              </div>
              <button
                v-if="preview"
                type="button"
                class="entry__more"
                :aria-controls="`journal-body-${post.id}`"
                :aria-expanded="expandedPosts.has(post.id)"
                @click="togglePost(post.id, $event)"
              >
                {{ expandedPosts.has(post.id) ? '收起' : '展开全文' }}
              </button>
            </template>

            <div v-if="images.length" class="thoughts__images" :class="gridClass(images.length)" aria-label="碎碎念配图">
              <button
                v-for="(imageUrl, index) in images"
                :key="index"
                type="button"
                class="image-trigger"
                aria-haspopup="dialog"
                :aria-label="`查看大图：碎碎念配图 ${index + 1}`"
              >
                <img :src="imageUrl" :alt="`碎碎念配图 ${index + 1}`" loading="lazy" decoding="async" />
              </button>
            </div>
          </article>
        </li>
      </ul>

      <p v-else class="note" role="status">还没有写。</p>
    </div>
  </div>
  <dialog
    ref="previewDialog"
    class="image-preview"
    aria-label="图片预览"
    @click.self="closePreview"
    @close="onPreviewClosed"
    @keydown.left.prevent="stepImage(-1)"
    @keydown.right.prevent="stepImage(1)"
    @wheel.stop
    @touchstart.stop.passive
    @touchend.stop.passive
    @touchcancel.stop.passive
  >
    <header class="image-preview__bar">
      <span v-if="previewImages.length > 1" class="image-preview__count" aria-live="polite">
        {{ previewIndex + 1 }} / {{ previewImages.length }}
      </span>
      <button type="button" class="image-preview__close" aria-label="关闭图片预览" autofocus @click="closePreview">×</button>
    </header>
    <div class="image-preview__stage" @click.self="closePreview">
      <p v-if="previewFailed" role="status">图片暂时无法加载</p>
      <img
        v-else-if="currentImage"
        :key="previewIndex"
        :src="currentImage.src"
        :alt="currentImage.alt"
        referrerpolicy="no-referrer"
        @error="previewFailed = true"
      />
    </div>
    <footer v-if="previewImages.length > 1" class="image-preview__controls">
      <button type="button" aria-label="上一张" :disabled="previewIndex === 0" @click="stepImage(-1)">‹</button>
      <button type="button" aria-label="下一张" :disabled="previewIndex === previewImages.length - 1" @click="stepImage(1)">›</button>
    </footer>
  </dialog>
</template>

<style scoped>
.reading-pane {
  scroll-padding-block: calc(var(--touch-target) + var(--sp-4)) var(--sp-3);
}

.journal {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: clamp(16px, 2.8vh, 26px);
  width: min(720px, 100%);
  padding-block: clamp(12px, 3vh, 28px) clamp(24px, 6vh, 56px);
  color: var(--ink);
}

.head {
  display: grid;
  gap: var(--sp-3);
  justify-items: start;
}

.rule {
  width: clamp(60px, 9vw, 120px);
  height: 1px;
  margin: 0;
  border: 0;
  background: var(--line);
}

.eyebrow,
.tabs__btn,
.note,
.entry__meta,
.entry__more,
.journal .paper-action {
  font-family: var(--font-body);
  font-size: 14px;
  font-weight: 400;
  line-height: 1.5;
}

.eyebrow {
  letter-spacing: 0.16em;
}

.title {
  font-size: clamp(26px, 2.6vw, 40px);
  font-weight: 500;
  letter-spacing: 0.09em;
  line-height: 1.3;
}

.tabs {
  position: sticky;
  z-index: 1;
  top: 0;
  display: flex;
  flex-wrap: wrap;
  column-gap: clamp(8px, 2.5vw, 28px);
  border-bottom: 1px solid var(--line);
  background: var(--paper);
}

.tabs__btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: var(--sp-2);
  min-width: var(--touch-target);
  min-height: var(--touch-target);
  padding: 0 var(--sp-2);
  border: 0;
  border-bottom: 2px solid transparent;
  background: none;
  color: var(--c-text-2);
}

.tabs__btn:is(:hover, :active),
.tabs__btn[aria-current='true'] {
  color: var(--ink);
}

.tabs__btn[aria-current='true'] {
  border-bottom-color: var(--c-primary-deep);
  font-weight: 600;
}

.tabs__btn:focus-visible {
  outline-offset: -2px;
}

.tabs__n,
.entry__meta .mono {
  font-size: inherit;
}

.note {
  padding: var(--sp-3) var(--sp-4);
  border: 1px solid var(--line);
  border-radius: 2px;
  background: rgba(255, 253, 247, 0.42);
  color: var(--c-text-2);
}

.failure {
  display: grid;
  justify-items: start;
  gap: var(--sp-3);
}

.journal .paper-action {
  background: transparent;
  color: var(--ink);
}

.entries {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 0;
  margin: 0;
  padding: 0;
  list-style: none;
}

.entry {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: var(--sp-3);
  padding-block: clamp(20px, 3vh, 28px) clamp(24px, 4vh, 36px);
  border: 0;
  border-radius: 0;
  background: transparent;
  overflow-wrap: anywhere;
}

.entries > li:first-child .entry {
  padding-block-start: 2px;
}

.entries > li + li .entry {
  border-block-start: 1px solid var(--line);
}

.entries--dense .entry {
  gap: var(--sp-2);
  padding-block: clamp(14px, 2.2vh, 20px) clamp(16px, 2.6vh, 24px);
}

.entry__header {
  display: flex;
  align-items: center;
  gap: var(--sp-3);
}

.entry__heading {
  display: grid;
  gap: var(--sp-2);
  min-width: 0;
}

.entry__title {
  font-size: clamp(20px, 2.3vw, 24px);
  font-weight: 600;
  line-height: 1.35;
  letter-spacing: 0.04em;
}

.entry__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--sp-1) var(--sp-3);
  color: var(--c-text-2);
}

.entry__pin {
  padding: 1px 7px;
  border: 1px solid rgba(158, 31, 34, 0.24);
  border-radius: 2px;
  background: rgba(195, 39, 43, 0.06);
  color: var(--c-primary-deep);
  font-weight: 500;
  letter-spacing: 0.06em;
}

.entry__author {
  color: var(--ink);
  font-size: 16px;
  font-weight: 600;
}

.thoughts__avatar {
  display: grid;
  flex: none;
  place-items: center;
  width: var(--touch-target);
  height: var(--touch-target);
  border-radius: 50%;
  background: linear-gradient(145deg, var(--c-primary), var(--c-primary-deep));
  box-shadow: 0 0 0 3px rgba(62, 46, 34, 0.06);
  color: var(--c-bg);
  font-family: var(--font-display);
  font-size: 20px;
  line-height: 1;
}

.entry__body,
.entry__markdown {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 10px;
}

.entry__body {
  min-width: 0;
  max-inline-size: 39em;
  color: var(--ink);
  font-family: inherit;
  font-size: clamp(16px, 1.35vw, 18px);
  font-weight: 400;
  line-height: 1.7;
}

.entry__excerpt,
.entry__markdown :deep(pre) {
  white-space: pre-wrap;
}

.entry__markdown :deep(:is(h1, h2, h3, h4, h5, h6)) {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.03em;
  line-height: 1.4;
}

.entry__markdown :deep(h1) {
  font-size: 24px;
}

.entry__markdown :deep(h2) {
  font-size: 22px;
}

.entry__markdown :deep(:is(ul, ol, blockquote, pre, hr)) {
  margin: 0;
}

.entry__markdown :deep(:is(ul, ol)) {
  padding-inline-start: 1.5em;
}

.entry__markdown :deep(li + li) {
  margin-block-start: var(--sp-1);
}

.entry__markdown :deep(:is(li, blockquote) > * + *) {
  margin-block-start: 10px;
}

.entry__markdown :deep(blockquote) {
  padding: var(--sp-2) var(--sp-3);
  border-inline-start: 3px solid var(--c-border);
  color: var(--c-text-2);
}

.entry__markdown :deep(small) {
  color: var(--c-text-2);
  font-size: 14px;
}

.entry__markdown :deep(a) {
  color: var(--c-primary-deep);
  text-underline-offset: 0.18em;
}

.entry__markdown :deep(img) {
  display: inline-block;
  max-inline-size: 100%;
  height: auto;
  border-radius: 4px;
  vertical-align: middle;
}

.image-trigger,
.entry__markdown :deep(.image-trigger) {
  display: inline-block;
  max-inline-size: 100%;
  padding: 0;
  border: 0;
  background: none;
  vertical-align: middle;
  cursor: zoom-in;
}

.entry__markdown :deep(:is(pre, code)) {
  border-radius: var(--r-badge);
  background: rgba(62, 46, 34, 0.055);
  font-family: var(--font-mono);
  font-size: max(14px, 0.9em);
}

.entry__markdown :deep(pre) {
  padding: var(--sp-3);
  border: 1px solid var(--line);
}

.entry__markdown :deep(code) {
  padding: 2px var(--sp-1);
}

.entry__markdown :deep(pre code) {
  padding: 0;
  font-size: inherit;
}

.entry__markdown :deep(hr) {
  border: 0;
  border-block-start: 1px solid var(--c-border);
}

.entry__markdown :deep(.markdown-table) {
  overflow-x: auto;
  overscroll-behavior-inline: contain;
}

.entry__markdown :deep(table) {
  inline-size: 100%;
  border-collapse: collapse;
}

.entry__markdown :deep(:is(th, td)) {
  min-inline-size: 6em;
  padding: var(--sp-2);
  border: 1px solid var(--line);
  text-align: start;
}

.entry__markdown :deep(th) {
  background: rgba(62, 46, 34, 0.045);
  font-weight: 600;
}

.entry__more {
  justify-self: start;
  min-width: var(--touch-target);
  min-height: var(--touch-target);
  padding: 0;
  border: 0;
  background: none;
  color: var(--c-primary-deep);
  font-weight: 500;
}

.entry__more:is(:hover, :focus-visible, :active) {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.thoughts__images {
  display: grid;
  gap: var(--sp-2);
  width: min(100%, 420px);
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

.logs__fig {
  margin: 0;
  max-inline-size: 460px;
}

.logs__fig img {
  width: 100%;
  height: auto;
  border-radius: 2px;
  filter: saturate(0.86) contrast(0.98);
}

.image-preview {
  position: fixed;
  inset: 0;
  width: min(calc(100% - 24px), 1100px);
  height: calc(100% - 24px);
  margin: auto;
  padding: 12px;
  overflow: hidden;
  border: 1px solid rgba(251, 242, 223, 0.25);
  border-radius: 6px;
  background: #29211c;
  color: var(--paper);
  cursor: auto;
}

.image-preview[open] {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  gap: 8px;
}

.image-preview::backdrop {
  background: rgba(31, 24, 19, 0.85);
}

.image-preview__bar,
.image-preview__controls {
  display: flex;
  align-items: center;
  gap: 8px;
}

.image-preview__controls {
  justify-content: center;
}

.image-preview__count {
  padding-inline-start: 6px;
  font-family: var(--font-mono);
  font-size: 14px;
}

.image-preview button {
  display: grid;
  place-items: center;
  min-width: var(--touch-target);
  min-height: var(--touch-target);
  padding: 0;
  border: 1px solid rgba(251, 242, 223, 0.36);
  border-radius: 4px;
  background: transparent;
  font-size: 26px;
  line-height: 1;
}

.image-preview button:focus-visible {
  outline-color: var(--paper);
}

.image-preview button:disabled {
  opacity: 0.4;
}

.image-preview__close {
  margin-inline-start: auto;
}

.image-preview__stage {
  display: grid;
  grid-template: minmax(0, 1fr) / minmax(0, 1fr);
  place-items: center;
}

.image-preview__stage img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

@media (max-width: 720px) {
  .journal {
    padding-block-start: var(--sp-3);
  }

  .entries--dense .entry {
    padding-block: 14px 16px;
  }

  .thoughts__avatar {
    width: 40px;
    height: 40px;
    font-size: 19px;
  }
}
</style>
