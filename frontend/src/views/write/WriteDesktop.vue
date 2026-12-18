<template>
  <main class="write-desk">
    <header class="write-desk__top">
      <button class="write-desk__back" type="button" @click="goBack">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 18-6-6 6-6" /></svg>
        <span>回到门厅</span>
      </button>
      <span class="write-desk__brand">HUNDUN <i>/</i> A3</span>
      <span class="write-desk__access">ADMIN ONLY</span>
    </header>

    <section class="write-desk__layout">
      <aside class="write-desk__intro">
        <p class="write-desk__eyebrow">A SMALL NOTE, TODAY</p>
        <h1>有些事，<br />适合轻轻说。</h1>
        <p class="write-desk__copy">不用标题，只留下此刻想说的话。</p>
        <div class="write-desk__rule"><span>THOUGHT</span><span>01 — ∞</span></div>
      </aside>

      <div class="write-desk__paper">
        <div class="write-desk__paper-head">
          <div>
            <span class="write-desk__paper-label">碎碎念</span>
            <p>{{ today }}</p>
          </div>
          <span class="write-desk__pill">公开</span>
        </div>
        <label class="sr-only" for="thought-content">碎碎念正文</label>
        <textarea
          id="thought-content"
          v-model="content"
          class="write-desk__textarea"
          placeholder="此刻在想什么？写下几句就好。"
          autocomplete="off"
          spellcheck="true"
          :disabled="publishing"
          :aria-invalid="Boolean(contentError)"
          :aria-describedby="contentError ? 'thought-content-error' : undefined"
        ></textarea>
        <p v-if="contentError" id="thought-content-error" class="field-error" role="alert">{{ contentError }}</p>
        <div class="write-desk__photos" aria-label="添加图片">
          <figure v-for="image in images" :key="image.id" class="write-desk__photo">
            <img :src="image.previewUrl" alt="待发布图片预览" />
            <span v-if="image.status === 'queued' || image.status === 'uploading'" class="write-desk__photo-status">
              {{ image.status === 'queued' ? '等待上传' : '上传中' }}
            </span>
            <button
              v-if="image.status === 'failed'"
              class="write-desk__photo-retry"
              type="button"
              :disabled="publishing"
              @click="retryImage(image.id)"
            >
              重试上传
            </button>
            <button
              class="write-desk__photo-remove"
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
            class="write-desk__photo-add"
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
        <div class="write-desk__foot">
          <span>{{ uploadingImages ? '图片正在上传…' : `公开可见 · ${characterCount} 字 · ${images.length}/${maxImages} 图` }}</span>
          <button class="write-desk__publish" type="button" :disabled="!canPublish" @click="publish">
            {{ publishing ? '正在发布…' : '发表碎碎念' }}
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h13m-5-5 5 5-5 5" /></svg>
          </button>
        </div>
        <p v-if="publishError" class="field-error" role="alert">{{ publishError }} 可以在此重新发表。</p>
        <p class="write-desk__notice">发布后会出现在门厅「碎碎念」，访客也可以阅读。</p>
      </div>
    </section>

    <span class="write-desk__folio" aria-hidden="true">A3</span>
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
.write-desk {
  --write-paper: var(--c-bg);
  --write-sheet: var(--c-card);
  --write-ink: var(--c-text);
  --write-muted: var(--c-text-2);
  --write-line: var(--c-border);
  --write-accent: var(--c-primary);

  position: relative;
  display: flex;
  min-height: 100vh;
  min-height: 100svh;
  flex-direction: column;
  overflow-x: hidden;
  overflow-y: auto;
  padding: 18px clamp(34px, 6vw, 96px) 42px;
  background: var(--write-paper);
  color: var(--write-ink);
  font-family: var(--font-body, sans-serif);
}

.write-desk__top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 52px;
  border-bottom: 1px solid var(--write-line);
}

.write-desk__back {
  display: inline-flex;
  min-height: 44px;
  align-items: center;
  gap: 8px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--write-ink);
  cursor: pointer;
  font-size: 13px;
}

.write-desk__back svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 1.7;
}

.write-desk__brand,
.write-desk__access,
.write-desk__eyebrow,
.write-desk__rule,
.write-desk__paper-head p,
.write-desk__foot > span,
.write-desk__folio {
  font-family: var(--font-mono, monospace);
  letter-spacing: 0.08em;
}

.write-desk__brand {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  font-size: 11px;
  font-weight: 600;
}

.write-desk__brand i {
  padding: 0 7px;
  color: var(--write-accent);
  font-style: normal;
}

.write-desk__access {
  color: var(--write-muted);
  font-size: 10px;
}

.write-desk__layout {
  position: relative;
  z-index: 1;
  display: grid;
  width: min(1120px, 100%);
  flex: 1;
  grid-template-columns: minmax(280px, 0.9fr) minmax(520px, 1.1fr);
  align-items: center;
  gap: clamp(56px, 8vw, 128px);
  margin: 0 auto;
  padding: 54px 0;
}

.write-desk__intro {
  padding-bottom: 35px;
}

.write-desk__eyebrow {
  margin: 0 0 23px;
  color: var(--write-accent);
  font-size: 10px;
}

.write-desk__intro h1 {
  margin: 0;
  font-family: var(--font-display, serif);
  font-size: clamp(43px, 5.2vw, 72px);
  font-weight: 500;
  letter-spacing: -0.04em;
  line-height: 1.2;
}

.write-desk__copy {
  margin: 25px 0 0;
  color: var(--write-muted);
  font-size: 15px;
}

.write-desk__rule {
  display: flex;
  justify-content: space-between;
  width: min(330px, 100%);
  margin-top: 85px;
  padding-top: 12px;
  border-top: 1px solid var(--write-line);
  color: var(--write-muted);
  font-size: 10px;
}

.write-desk__paper {
  position: relative;
  display: flex;
  min-height: 620px;
  flex-direction: column;
  padding: 32px 38px 23px;
  border: 1px solid var(--write-line);
  border-radius: var(--r-card);
  background: var(--write-sheet);
  box-shadow: var(--shadow-card);
}

.write-desk__paper::before {
  position: absolute;
  inset: 0 auto 0 0;
  width: 3px;
  background: var(--write-accent);
  border-radius: var(--r-card) 0 0 var(--r-card);
  content: '';
  opacity: 0.7;
}

.write-desk__paper-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 19px;
  border-bottom: 1px solid var(--write-line);
}

.write-desk__paper-label {
  display: block;
  font-family: var(--font-display, serif);
  font-size: 21px;
}

.write-desk__paper-head p {
  margin: 5px 0 0;
  color: var(--write-muted);
  font-size: 9px;
  letter-spacing: 0.03em;
}

.write-desk__pill {
  padding: 6px 10px;
  border: 1px solid var(--write-line);
  border-radius: var(--r-badge);
  color: var(--write-muted);
  font-size: 11px;
}

.write-desk__textarea {
  width: 100%;
  min-height: 210px;
  flex: 1;
  margin: 20px 0;
  padding: 0;
  resize: vertical;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--write-ink);
  font: inherit;
  font-size: 17px;
  line-height: 2;
}

.write-desk__textarea::placeholder {
  color: var(--c-text-3);
}

.write-desk__textarea:focus-visible {
  outline: none;
}

.write-desk__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--write-line);
}

.write-desk__photos {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin: 0 0 20px;
}

.write-desk__photo,
.write-desk__photo-add {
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

.write-desk__photo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.write-desk__photo-status {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: rgba(43, 38, 34, 0.5);
  color: white;
  font-size: 12px;
}

.write-desk__photo-remove,
.write-desk__photo-retry {
  position: absolute;
  display: grid;
  min-width: 32px;
  min-height: 32px;
  place-items: center;
  border: 0;
  border-radius: var(--r-pill);
  background: rgba(43, 38, 34, 0.68);
  color: white;
}

@media (pointer: coarse) {
  .write-desk__photo-remove,
  .write-desk__photo-retry {
    min-width: var(--touch-target);
    min-height: var(--touch-target);
  }

  .write-desk__photo-retry {
    inset: auto auto 2px 2px;
    transform: none;
  }
}

.write-desk__photo-remove {
  top: 6px;
  right: 6px;
  font-size: 20px;
  line-height: 1;
}

.write-desk__photo-retry {
  inset: 50% auto auto 50%;
  transform: translate(-50%, -50%);
  padding: 0 12px;
  font-size: 11px;
}

.write-desk__photo-add {
  align-content: center;
  justify-items: center;
  gap: 8px;
  border: 1px dashed var(--write-line);
  color: var(--write-muted);
  cursor: pointer;
  font-size: 12px;
}

.write-desk__photo-add:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.write-desk__photo-add svg {
  width: 30px;
  height: 30px;
  fill: none;
  stroke: currentColor;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 1.4;
}

.write-desk__foot > span {
  color: var(--write-muted);
  font-size: 10px;
}

.write-desk__publish {
  display: inline-flex;
  min-height: 48px;
  align-items: center;
  gap: 14px;
  padding: 0 18px;
  border: 0;
  border-radius: var(--r-ctl);
  background: var(--write-accent);
  color: #fffdf7;
  cursor: pointer;
  font-size: 13px;
  font-weight: 600;
  transition: opacity 160ms ease, transform 160ms ease;
}

.write-desk__publish:disabled {
  cursor: not-allowed;
  opacity: 0.38;
}

.write-desk__publish:not(:disabled):hover {
  transform: translateY(-2px);
}

.write-desk__publish svg {
  width: 17px;
  height: 17px;
  fill: none;
  stroke: currentColor;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 1.5;
}

.write-desk__notice {
  margin: 17px 0 0;
  color: var(--write-muted);
  font-size: 11px;
}

.write-desk__folio {
  position: absolute;
  right: 5vw;
  bottom: -54px;
  color: color-mix(in srgb, var(--write-ink) 5%, transparent);
  font-size: clamp(160px, 23vw, 360px);
  font-weight: 700;
  line-height: 1;
  pointer-events: none;
}

@media (max-width: 1100px) {
  .write-desk__layout {
    grid-template-columns: minmax(200px, 0.75fr) minmax(420px, 1.25fr);
    gap: 44px;
  }

  .write-desk__paper {
    padding-right: 28px;
    padding-left: 28px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .write-desk__publish {
    transition: none;
  }
}
</style>
