import { nextTick, ref } from 'vue'

export const isEmail = (value) => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)
export const isPhone = (value) => /^1[3-9]\d{9}$/.test(value.replace(/[\s-]/g, ''))

export function useAuthFormFeedback(errorId) {
  const formError = ref('')
  const invalidField = ref('')

  function clearError() {
    formError.value = ''
    invalidField.value = ''
  }

  function showError(message, field = '') {
    formError.value = message
    invalidField.value = field
    if (field) void nextTick(() => document.getElementById(field)?.focus())
  }

  function fieldFeedback(field, hint) {
    const invalid = invalidField.value === field
    return {
      'aria-invalid': invalid || undefined,
      'aria-describedby': [hint, invalid ? errorId : ''].filter(Boolean).join(' ') || undefined,
    }
  }

  return { formError, clearError, showError, fieldFeedback }
}
