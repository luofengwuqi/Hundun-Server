import { ref } from 'vue'
import { defineStore } from 'pinia'

/**
 * 路由过渡状态。守卫在异步 chunk 解析与 ensureUser() 的整个等待期持有 pending，
 * afterEach 收尾，onError 切失败态；覆盖层拦住连点，重试只能由这里的按钮发起。
 */
export const useNavigationStore = defineStore('navigation', () => {
  const pending = ref(false)
  const error = ref('')
  // 失败态保留最后一次目标，只让「重试一次」按钮放行这一条导航
  const retryTo = ref(null)
  // 一次点击可能触发多次导航（守卫重定向会另起一轮）；只有最新一轮有权收尾
  let attempt = 0

  function start() {
    attempt += 1
    pending.value = true
    error.value = ''
    retryTo.value = null
    return attempt
  }

  function isCurrent(id) {
    return id === attempt
  }

  function finish() {
    pending.value = false
    error.value = ''
    retryTo.value = null
  }

  function fail(message, to = null, id = attempt) {
    if (!isCurrent(id)) return
    pending.value = false
    error.value = message || '没铺开，稍后再试。'
    retryTo.value = to
  }

  function consumeRetry() {
    const to = retryTo.value
    retryTo.value = null
    error.value = ''
    return to
  }

  return { pending, error, retryTo, start, isCurrent, finish, fail, consumeRetry }
})
