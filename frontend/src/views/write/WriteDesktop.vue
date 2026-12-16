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
        ></textarea>
        <div class="write-desk__foot">
          <span>无标题 · {{ characterCount }} 字</span>
          <button class="write-desk__publish" type="button" :disabled="!canPublish" @click="publish">
            {{ publishing ? '正在发布…' : '发表碎碎念' }}
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h13m-5-5 5 5-5 5" /></svg>
          </button>
        </div>
        <p class="write-desk__notice">发布后会出现在门厅「碎碎念」，访客也可以阅读。</p>
      </div>
    </section>

    <span class="write-desk__folio" aria-hidden="true">A3</span>
  </main>
</template>

<script setup>
import { useThoughtComposer } from '@/composables/useThoughtComposer'

const { content, publishing, canPublish, characterCount, today, publish, goBack } = useThoughtComposer()
</script>

<style scoped>
.write-desk {
  --write-paper: #f0ede4;
  --write-sheet: #fffdf7;
  --write-ink: #1e3330;
  --write-muted: #7f8880;
  --write-line: #dedbd1;
  --write-accent: #b64b36;

  position: relative;
  display: flex;
  min-height: 100vh;
  min-height: 100svh;
  flex-direction: column;
  overflow: hidden;
  padding: 18px clamp(34px, 6vw, 96px) 42px;
  background:
    radial-gradient(ellipse at 72% 64%, rgba(30, 51, 48, 0.06), transparent 42%),
    var(--write-paper);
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
  border-bottom: 1px solid rgba(30, 51, 48, 0.17);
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
  border-top: 1px solid rgba(30, 51, 48, 0.2);
  color: var(--write-muted);
  font-size: 10px;
}

.write-desk__paper {
  position: relative;
  display: flex;
  min-height: 560px;
  flex-direction: column;
  padding: 32px 38px 23px;
  border: 1px solid rgba(30, 51, 48, 0.08);
  border-radius: 3px;
  background: var(--write-sheet);
  box-shadow: 0 28px 70px rgba(54, 57, 47, 0.1), 0 4px 12px rgba(54, 57, 47, 0.04);
}

.write-desk__paper::before {
  position: absolute;
  inset: 0 auto 0 0;
  width: 3px;
  background: var(--write-accent);
  content: '';
  opacity: 0.76;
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
  border-radius: 2px;
  color: var(--write-muted);
  font-size: 11px;
}

.write-desk__textarea {
  width: 100%;
  min-height: 320px;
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
  color: #a1a69e;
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
  border-radius: 2px;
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
  color: rgba(30, 51, 48, 0.045);
  font-size: clamp(160px, 23vw, 360px);
  font-weight: 700;
  line-height: 1;
  pointer-events: none;
}

@media (max-width: 1100px) {
  .write-desk__layout {
    grid-template-columns: minmax(210px, 0.8fr) minmax(430px, 1.2fr);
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
