function readBool(value, fallback = false) {
  if (value === undefined || value === null || value === '') return fallback
  return ['1', 'true', 'yes', 'on'].includes(String(value).toLowerCase())
}

/** 后端接口前缀；开发期由 Vite 代理到 5757。 */
export const apiBase = import.meta.env.VITE_API_BASE || '/api'

/** 展示用构建标签：可在构建时用 VITE_BUILD_LABEL 覆盖，默认对齐 package.version。 */
export const buildLabel = import.meta.env.VITE_BUILD_LABEL || 'v0.1'

/**
 * 邮件服务是否可用。
 * 后端就绪后应改为从服务端能力接口读取（SMTP 未配置必须优雅降级），
 * 当前骨架阶段先用环境变量表达。
 */
export const smtpEnabled = readBool(import.meta.env.VITE_SMTP_ENABLED, false)
