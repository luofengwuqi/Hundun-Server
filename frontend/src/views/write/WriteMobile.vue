<template>
  <main class="write-mobile">
    <header class="write-mobile__bar">
      <button class="write-mobile__back" type="button" aria-label="返回门厅" @click="goBack">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="write-mobile__heading">
        <span class="write-mobile__kicker">A3 · 碎碎念</span>
        <strong>写一条</strong>
      </div>
      <button class="write-mobile__publish" type="button" :disabled="!canPublish" @click="publish">
        {{ publishing ? '发布中' : '发表' }}
      </button>
    </header>

    <section class="write-mobile__sheet" aria-label="碎碎念编辑器">
      <div class="write-mobile__meta">
        <span class="write-mobile__date">{{ today }}</span>
        <span class="write-mobile__no-title">无标题</span>
      </div>
      <label class="sr-only" for="thought-content">碎碎念正文</label>
      <textarea
        id="thought-content"
        v-model="content"
        class="write-mobile__textarea"
        placeholder="此刻在想什么？&#10;&#10;写下几句就好。"
        autocomplete="off"
        spellcheck="true"
        :disabled="publishing"
        :aria-invalid="Boolean(contentError)"
        :aria-describedby="contentError ? 'thought-content-error' : undefined"
      ></textarea>
      <p v-if="contentError" id="thought-content-error" class="field-error" role="alert">{{ contentError }}</p>
      <div class="write-mobile__photos" aria-label="添加图片">
        <figure v-for="image in images" :key="image.id" class="write-mobile__photo">
          <img :src="image.previewUrl" alt="待发布图片预览" />
          <span v-if="image.status === 'queued' || image.status === 'uploading'" class="write-mobile__photo-status">
            {{ image.status === 'queued' ? '等待上传' : '上传中' }}
          </span>
          <button
            v-if="image.status === 'failed'"
            class="write-mobile__photo-retry"
            type="button"
            :disabled="publishing"
            @click="retryImage(image.id)"
          >
            重试
          </button>
          <button
            class="write-mobile__photo-remove"
            type="button"
            :disabled="publishing"
            :aria-label="`移除第 ${images.indexOf(image) + 1} 张图片`"
            @click="removeImage(image.id)"
          >
            ×
          </button>
        </figure>
        <button
          v-if="canAddImages"
          class="write-mobile__photo-add"
          type="button"
          :disabled="publishing"
          @click="choosePhotos"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 7.5h3l1.5-2h7l1.5 2h3v11H4z" />
            <circle cx="12" cy="13" r="3.5" />
            <path d="M18 10h.01" />
          </svg>
          <span>添加照片</span>
        </button>
      </div>
      <input
        ref="photoInput"
        hidden
        type="file"
        accept="image/jpeg,image/png,image/webp"
        multiple
        :disabled="publishing"
        @change="selectImages"
      />
      <p v-if="imageSelectionError" class="field-error" role="alert">{{ imageSelectionError }}</p>
      <p v-if="publishError" class="field-error" role="alert">{{ publishError }} 可以在此重新发表。</p>
      <div class="write-mobile__count" aria-live="polite">
        <span>{{ uploadingImages ? '图片正在上传…' : '公开发布 · 访客可见' }}</span>
        <span>{{ characterCount }} 字 · {{ images.length }}/{{ maxImages }} 图</span>
      </div>
    </section>

  </main>
</template>

<script setup>
import { ref } from 'vue'

const props = defineProps({ composer: { type: Object, required: true } })
const photoInput = ref(null)
const {
  content,
  images,
  publishing,
  publishError,
  imageSelectionError,
  contentError,
  canAddImages,
  uploadingImages,
  canPublish,
  characterCount,
  today,
  maxImages,
  selectImages,
  retryImage,
  removeImage,
  publish,
  goBack,
} = props.composer

function choosePhotos() {
  photoInput.value?.click()
}
</script>

<style scoped>
.write-mobile {
  --write-paper: var(--c-bg);
  --write-sheet: var(--c-card);
  --write-ink: var(--c-text);
  --write-muted: var(--c-text-2);
  --write-line: var(--c-border);
  --write-accent: var(--c-primary);

  display: flex;
  flex-direction: column;
  min-height: 100vh;
  min-height: 100svh;
  padding: var(--safe-top) max(18px, var(--safe-right)) max(22px, var(--safe-bottom)) max(18px, var(--safe-left));
  background: var(--write-paper);
  color: var(--write-ink);
  font-family: var(--font-body, sans-serif);
}

.write-mobile__bar {
  display: grid;
  grid-template-columns: 44px 1fr auto;
  align-items: center;
  gap: 10px;
  min-height: 68px;
}

.write-mobile__back,
.write-mobile__publish {
  min-width: 44px;
  min-height: 44px;
  border: 0;
  cursor: pointer;
}

.write-mobile__back {
  display: grid;
  place-items: center;
  padding: 0;
  border-radius: 50%;
  background: transparent;
  color: var(--write-ink);
}

.write-mobile__back svg {
  width: 23px;
  height: 23px;
  fill: none;
  stroke: currentColor;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 1.7;
}

.write-mobile__heading {
  display: grid;
  justify-items: center;
  line-height: 1.2;
}

.write-mobile__kicker {
  color: var(--write-muted);
  font-family: var(--font-mono, monospace);
  font-size: 10px;
  letter-spacing: 0.11em;
  text-transform: uppercase;
}

.write-mobile__heading strong {
  margin-top: 4px;
  font-size: 16px;
  font-weight: 600;
}

.write-mobile__publish {
  min-width: 68px;
  padding: 0 16px;
  border-radius: 999px;
  background: var(--write-accent);
  color: #fffdf7;
  font-size: 14px;
  font-weight: 600;
  transition: opacity 160ms ease, transform 160ms ease;
}

.write-mobile__publish:disabled {
  cursor: not-allowed;
  opacity: 0.38;
}

.write-mobile__publish:not(:disabled):active {
  transform: scale(0.96);
}

.write-mobile__sheet {
  position: relative;
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 480px;
  margin-top: 14px;
  padding: 22px 20px 16px;
  border: 1px solid var(--write-line);
  border-radius: var(--r-card);
  background: var(--write-sheet);
  box-shadow: var(--shadow-card);
}

.write-mobile__sheet::before {
  position: absolute;
  inset: 0 auto 0 0;
  width: 3px;
  background: var(--write-accent);
  border-radius: var(--r-card) 0 0 var(--r-card);
  content: '';
  opacity: 0.7;
}

.write-mobile__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 17px;
  border-bottom: 1px solid var(--write-line);
}

.write-mobile__date {
  color: var(--write-muted);
  font-size: 12px;
}

.write-mobile__no-title {
  padding: 4px 8px;
  border: 1px solid var(--write-line);
  border-radius: var(--r-badge);
  color: var(--write-muted);
  font-size: 11px;
}

.write-mobile__textarea {
  flex: 1 1 auto;
  width: 100%;
  min-height: 220px;
  margin: 16px 0;
  padding: 0;
  resize: none;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--write-ink);
  font: inherit;
  font-size: 17px;
  line-height: 1.9;
}

.write-mobile__textarea::placeholder {
  color: var(--c-text-3);
}

.write-mobile__textarea:focus-visible {
  outline: none;
}

.write-mobile__count {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--write-line);
  color: var(--write-muted);
  font-size: 11px;
}

.write-mobile__photos {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin: auto 0 18px;
}

.write-mobile__photo,
.write-mobile__photo-add {
  position: relative;
  display: grid;
  width: 100%;
  min-width: 0;
  max-width: 100%;
  aspect-ratio: 1;
  margin: 0;
  overflow: hidden;
  border: 0;
  border-radius: var(--r-ctl);
  background: var(--write-paper);
}

.write-mobile__photo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.write-mobile__photo-status {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: rgba(43, 38, 34, 0.5);
  color: white;
  font-size: 12px;
}

.write-mobile__photo-remove,
.write-mobile__photo-retry {
  position: absolute;
  display: grid;
  min-width: var(--touch-target);
  min-height: var(--touch-target);
  place-items: center;
  border: 0;
  border-radius: var(--r-pill);
  background: rgba(43, 38, 34, 0.68);
  color: white;
}

.write-mobile__photo-remove {
  top: 5px;
  right: 5px;
  font-size: 20px;
  line-height: 1;
}

.write-mobile__photo-retry {
  inset: auto auto 2px 2px;
  padding: 0 var(--sp-2);
  font-size: 11px;
}

.write-mobile__photo-add {
  align-content: center;
  justify-items: center;
  gap: 7px;
  border: 1px dashed var(--write-line);
  color: var(--write-muted);
  cursor: pointer;
  font-size: 11px;
}

.write-mobile__photo-add:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.write-mobile__photo-add svg {
  width: 27px;
  height: 27px;
  fill: none;
  stroke: currentColor;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 1.4;
}

@media (max-height: 700px) {
  .write-mobile__sheet {
    min-height: 400px;
  }

  .write-mobile__textarea {
    min-height: 180px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .write-mobile__publish {
    transition: none;
  }
}
</style>
