<template>
  <span class="seal" aria-hidden="true">馄饨</span>
</template>

<style scoped>
.seal {
  position: relative;
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  padding: 5px 0;
  border: 1.5px solid var(--c-primary);
  border-radius: 6px;
  background: var(--c-card);
  color: var(--c-primary);
  font-family: var(--font-hand);
  font-size: 12px;
  font-weight: 400;
  letter-spacing: 3px;
  line-height: 1;
  writing-mode: vertical-rl;
  text-orientation: upright;
  transform: rotate(-6deg);
  opacity: 0.92;
  user-select: none;
  transition: transform 0.34s var(--ease-spring), opacity 0.2s var(--ease-out);
}

/* 克制的抬升与按压回弹：不改变尺寸，不挡输入区 */
@media (hover: hover) {
  .seal:hover {
    transform: translateY(-2px) rotate(-3deg);
    opacity: 1;
  }
}

.seal:active {
  transform: translateY(0) scale(0.97) rotate(-6deg);
  transition-duration: 0.14s;
}

.seal::after {
  content: "";
  position: absolute;
  inset: 3px;
  border: 1px solid currentColor;
  border-radius: 3px;
  opacity: 0.5;
}
</style>
