import { onBeforeUnmount, ref } from 'vue'

/**
 * 断点判定：桌面与手机各用一套界面时，用它决定挂哪个组件。
 * 用 matchMedia 而不是 resize + innerWidth，省掉一堆无谓的监听。
 */
export function useViewport(query = '(max-width: 899px)') {
  const media = window.matchMedia(query)
  const isMobile = ref(media.matches)

  function sync(event) {
    isMobile.value = event.matches
  }

  media.addEventListener('change', sync)
  onBeforeUnmount(() => {
    media.removeEventListener('change', sync)
  })

  return { isMobile }
}
