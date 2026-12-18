import { ref } from 'vue'

export function useAdminQuery(request, initialValue, fallback) {
  const data = ref(initialValue)
  const loading = ref(false)
  const error = ref('')
  let sequence = 0

  async function load(...args) {
    const current = ++sequence
    loading.value = true
    error.value = ''
    try {
      const result = await request(...args)
      if (current === sequence) data.value = result
    } catch (cause) {
      if (current === sequence) error.value = cause.message || fallback
    } finally {
      if (current === sequence) loading.value = false
    }
  }

  return { data, loading, error, load }
}
