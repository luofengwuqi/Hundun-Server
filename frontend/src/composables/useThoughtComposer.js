import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createPost, POST_TYPE } from '@/api/posts'
import { useToastStore } from '@/stores/toast'

export function useThoughtComposer() {
  const router = useRouter()
  const toast = useToastStore()
  const content = ref('')
  const publishing = ref(false)
  const canPublish = computed(() => Boolean(content.value.trim()) && !publishing.value)
  const characterCount = computed(() => content.value.length)
  const today = new Date().toLocaleDateString('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'long',
  })

  async function publish() {
    const text = content.value.trim()
    if (!text || publishing.value) return

    publishing.value = true
    try {
      await createPost({
        type: POST_TYPE.THOUGHT,
        title: null,
        content: text,
        pinned: 0,
        status: 'published',
      })
      content.value = ''
      toast.push('已发布到碎碎念', 'success')
    } catch (error) {
      toast.push(error.message || '发布失败，请稍后重试。', 'error')
    } finally {
      publishing.value = false
    }
  }

  function goBack() {
    router.push({ name: 'home' })
  }

  return { content, publishing, canPublish, characterCount, today, publish, goBack }
}
