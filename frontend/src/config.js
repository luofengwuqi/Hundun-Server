function readBool(value, fallback = false) {
  if (value === undefined || value === null || value === '') return fallback
  return ['1', 'true', 'yes', 'on'].includes(String(value).toLowerCase())
}

/** 后端接口前缀；开发期由 Vite 代理到 5757（docs/RUNBOOK.md）。 */
export const apiBase = import.meta.env.VITE_API_BASE || '/api'

/**
 * 邮件服务是否可用（D011 降级）：false 时登录页不渲染「验证码」Tab。
 * 后端契约里目前没有"能力探测"接口，只能先靠构建期变量；
 * 运行期若发送接口返回 503，页面同样会提示「暂未开启」。
 */
export const smtpEnabled = readBool(import.meta.env.VITE_SMTP_ENABLED, false)

/** 展示用构建标签：可在构建时用 VITE_BUILD_LABEL 覆盖，默认对齐 package.version。 */
export const buildLabel = import.meta.env.VITE_BUILD_LABEL || 'v0.1'
