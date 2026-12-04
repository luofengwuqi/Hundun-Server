<script setup>
defineOptions({ inheritAttrs: false })

defineProps({
  id: { type: String, required: true },
  label: { type: String, required: true },
  modelValue: { type: [String, Number], default: '' },
  type: { type: String, default: 'text' },
  placeholder: { type: String, default: '' },
  autocomplete: { type: String, default: 'off' },
  error: { type: String, default: '' },
  maxlength: { type: [String, Number], default: undefined },
  inputmode: { type: String, default: undefined },
  disabled: { type: Boolean, default: false },
})

defineEmits(['update:modelValue'])
</script>

<template>
  <div class="field" :class="{ 'has-suffix': !!$slots.suffix, 'is-error': !!error }">
    <div class="field__head">
      <label class="field__label" :for="id">{{ label }}</label>
      <slot name="label-extra" />
    </div>

    <div class="field__control">
      <input
        :id="id"
        v-bind="$attrs"
        class="field__input"
        :type="type"
        :value="modelValue"
        :placeholder="placeholder"
        :autocomplete="autocomplete"
        :maxlength="maxlength"
        :inputmode="inputmode"
        :disabled="disabled"
        :aria-invalid="error ? 'true' : null"
        :aria-describedby="error ? `${id}-error` : null"
        @input="$emit('update:modelValue', $event.target.value)"
      />
      <slot name="suffix" />
    </div>

    <p v-if="error" :id="`${id}-error`" class="field__error">{{ error }}</p>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.field__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  min-height: 20px;
}

.field__label {
  font-size: var(--fs-small);
  font-weight: 500;
  letter-spacing: 0.01em;
  color: var(--c-ink);
  transform-origin: left bottom;
  transition: color 0.18s var(--ease-out), transform 0.18s var(--ease-out);
}

/* 聚焦时标签轻轻抬起并转主红，呼应输入框描边 */
.field:focus-within .field__label {
  color: var(--c-primary);
  transform: translateY(-1px);
}

.field__control {
  position: relative;
  display: flex;
  align-items: center;
}

.field__input {
  width: 100%;
  height: 44px;
  padding: 0 12px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-input);
  background: var(--c-card);
  color: var(--c-ink);
  font-size: var(--fs-body);
  caret-color: var(--c-primary);
  transition: border-color 0.18s var(--ease-out), box-shadow 0.18s var(--ease-out);
  appearance: none;
}

.field__input::placeholder {
  color: var(--c-ink-3);
}

.field__input:hover:not(:disabled) {
  border-color: #d9c9ad;
}

.field__input:focus,
.field__input:focus-visible {
  outline: none;
  border-color: var(--c-primary);
  box-shadow: var(--ring);
}

.field.has-suffix .field__input {
  padding-right: 60px;
}

.field.is-error .field__input {
  border-color: var(--c-error);
  box-shadow: var(--ring-error);
}

.field__error {
  color: var(--c-error);
  font-size: var(--fs-micro);
  line-height: 1.5;
}
</style>
