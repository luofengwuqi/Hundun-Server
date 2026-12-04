import { defineStore } from 'pinia'
import { ref } from 'vue'

let seed = 0

export const useToastStore = defineStore('toast', () => {
  const items = ref([])

  function push(message, type = 'info') {
    const id = ++seed
    items.value.push({ id, message, type })
    window.setTimeout(() => remove(id), 2800)
  }

  function remove(id) {
    items.value = items.value.filter((item) => item.id !== id)
  }

  return { items, push, remove }
})
