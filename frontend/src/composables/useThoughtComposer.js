import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { checkPostText, createPost, POST_TYPE } from '@/api/posts'
import { checkImage, uploadImage } from '@/api/uploads'
import { useToastStore } from '@/stores/toast'

const MAX_IMAGES = 9

export function useThoughtComposer() {
  const router = useRouter()
  const toast = useToastStore()
  const content = ref('')
  const images = ref([])
  const publishing = ref(false)
  const publishError = ref('')
  const imageSelectionError = ref('')
  const contentError = computed(() => checkPostText(content.value, true))
  const canAddImages = computed(() => images.value.length < MAX_IMAGES)
  const uploadingImages = computed(() => images.value.some((image) => image.status === 'queued' || image.status === 'uploading'))
  const canPublish = computed(() => {
    const hasContent = Boolean(content.value.trim()) || images.value.length > 0
    const imagesReady = images.value.every((image) => image.status === 'ready')
    return hasContent && imagesReady && !publishing.value && !contentError.value
  })
  const characterCount = computed(() => content.value.length)
  let nextImageId = 0
  let processingQueue = false
  let disposed = false
  const today = new Date().toLocaleDateString('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'long',
  })

  function selectImages(event) {
    const files = Array.from(event.target.files || [])
    event.target.value = ''
    imageSelectionError.value = ''
    publishError.value = ''

    for (const file of files) {
      const invalid = checkImage(file)
      if (invalid) {
        imageSelectionError.value = invalid
        continue
      }
      if (images.value.length >= MAX_IMAGES) {
        imageSelectionError.value = `一条碎碎念最多添加 ${MAX_IMAGES} 张图片。`
        break
      }
      images.value.push({
        id: ++nextImageId,
        file,
        url: '',
        previewUrl: URL.createObjectURL(file),
        status: 'queued',
        error: '',
      })
    }

    void uploadQueuedImages()
  }

  async function uploadQueuedImages() {
    if (processingQueue) return
    processingQueue = true
    try {
      while (true) {
        const image = images.value.find((item) => item.status === 'queued')
        if (!image) break
        image.status = 'uploading'
        image.error = ''
        try {
          image.url = await uploadImage(image.file)
          image.file = null
          image.status = 'ready'
        } catch (error) {
          if (disposed || !images.value.includes(image)) continue
          image.status = 'failed'
          image.error = error.message || '上传失败，请重试。'
          toast.push(image.error, 'error')
        }
      }
    } finally {
      processingQueue = false
      if (images.value.some((image) => image.status === 'queued')) void uploadQueuedImages()
    }
  }

  function retryImage(imageId) {
    const image = images.value.find((item) => item.id === imageId)
    if (!image || image.status !== 'failed' || !image.file) return
    image.status = 'queued'
    image.error = ''
    void uploadQueuedImages()
  }

  function removeImage(imageId) {
    const index = images.value.findIndex((image) => image.id === imageId)
    if (index < 0) return
    const [image] = images.value.splice(index, 1)
    publishError.value = ''
    if (image.previewUrl.startsWith('blob:')) URL.revokeObjectURL(image.previewUrl)
  }

  function clearImages() {
    for (const image of images.value) {
      if (image.previewUrl.startsWith('blob:')) URL.revokeObjectURL(image.previewUrl)
    }
    images.value = []
  }

  async function publish() {
    const text = content.value.trim()
    const imageUrls = images.value.map((image) => image.url)
    if (!canPublish.value || publishing.value) return

    publishing.value = true
    publishError.value = ''
    try {
      await createPost({
        type: POST_TYPE.THOUGHT,
        title: null,
        content: text,
        imageUrls,
        pinned: 0,
        status: 'published',
      })
      content.value = ''
      clearImages()
      toast.push('已发布到碎碎念', 'success')
    } catch (error) {
      if (!disposed) publishError.value = error.message || '发布失败，请稍后重试。'
    } finally {
      publishing.value = false
    }
  }

  function goBack() {
    router.push({ name: 'home' })
  }

  watch(content, () => { publishError.value = '' })
  onBeforeUnmount(() => {
    disposed = true
    clearImages()
  })

  return {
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
    maxImages: MAX_IMAGES,
    selectImages,
    retryImage,
    removeImage,
    publish,
    goBack,
  }
}
