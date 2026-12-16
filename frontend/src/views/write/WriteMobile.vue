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
        placeholder="此刻在想什么？\n\n写下几句就好。"
        autocomplete="off"
        spellcheck="true"
        :disabled="publishing"
      ></textarea>
      <div class="write-mobile__count" aria-live="polite">
        <span>只写正文</span>
        <span>{{ characterCount }} 字</span>
      </div>
    </section>

    <aside class="write-mobile__visibility">
      <span class="write-mobile__globe" aria-hidden="true">
        <svg viewBox="0 0 24 24">
          <circle cx="12" cy="12" r="8.5" />
          <path d="M3.8 12h16.4M12 3.5c2.1 2.3 3.2 5.1 3.2 8.5s-1.1 6.2-3.2 8.5C9.9 18.2 8.8 15.4 8.8 12s1.1-6.2 3.2-8.5Z" />
        </svg>
      </span>
      <span><strong>公开可见</strong> · 发布后访客也能阅读</span>
    </aside>

    <footer class="write-mobile__footer">
      <span>一段话，不需要标题。</span>
      <span class="write-mobile__mark">HUNDUN / NOTES</span>
    </footer>
  </main>
</template>

<script setup>
import { useThoughtComposer } from '@/composables/useThoughtComposer'

const { content, publishing, canPublish, characterCount, today, publish, goBack } = useThoughtComposer()
</script>

<style scoped>
.write-mobile {
  --write-paper: #f0ede4;
  --write-sheet: #fffdf7;
  --write-ink: #1e3330;
  --write-muted: #7f8880;
  --write-line: #dedbd1;
  --write-accent: #b64b36;

  display: flex;
  flex-direction: column;
  min-height: 100vh;
  min-height: 100svh;
  padding: env(safe-area-inset-top) 18px max(22px, env(safe-area-inset-bottom));
  background:
    radial-gradient(ellipse at 86% 0%, rgba(186, 75, 54, 0.08), transparent 38%),
    var(--write-paper);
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
  min-height: 420px;
  margin-top: 16px;
  padding: 22px 20px 16px;
  border: 1px solid rgba(30, 51, 48, 0.08);
  border-radius: 3px;
  background: var(--write-sheet);
  box-shadow: 0 15px 36px rgba(54, 57, 47, 0.08), 0 2px 5px rgba(54, 57, 47, 0.04);
}

.write-mobile__sheet::before {
  position: absolute;
  inset: 0 auto 0 0;
  width: 3px;
  background: var(--write-accent);
  content: '';
  opacity: 0.76;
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
  border-radius: 2px;
  color: var(--write-muted);
  font-size: 11px;
}

.write-mobile__textarea {
  flex: 1;
  width: 100%;
  min-height: 300px;
  margin: 16px 0;
  padding: 0;
  resize: vertical;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--write-ink);
  font: inherit;
  font-size: 17px;
  line-height: 1.9;
}

.write-mobile__textarea::placeholder {
  color: #a1a69e;
}

.write-mobile__textarea:focus-visible {
  outline: none;
}

.write-mobile__count {
  display: flex;
  justify-content: space-between;
  padding-top: 12px;
  border-top: 1px dashed var(--write-line);
  color: var(--write-muted);
  font-size: 11px;
}

.write-mobile__visibility {
  display: flex;
  align-items: center;
  gap: 11px;
  margin: 16px 2px 0;
  color: var(--write-muted);
  font-size: 12px;
}

.write-mobile__visibility strong {
  color: var(--write-ink);
  font-weight: 600;
}

.write-mobile__globe {
  display: grid;
  width: 34px;
  height: 34px;
  flex: none;
  place-items: center;
  border: 1px solid rgba(30, 51, 48, 0.14);
  border-radius: 50%;
}

.write-mobile__globe svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: currentColor;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 1.3;
}

.write-mobile__footer {
  display: flex;
  justify-content: space-between;
  margin: auto 2px 0;
  padding-top: 27px;
  color: var(--write-muted);
  font-size: 11px;
}

.write-mobile__mark {
  font-family: var(--font-mono, monospace);
  font-size: 9px;
  letter-spacing: 0.08em;
}

@media (max-height: 700px) {
  .write-mobile__sheet {
    min-height: 340px;
  }

  .write-mobile__textarea {
    min-height: 230px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .write-mobile__publish {
    transition: none;
  }
}
</style>
