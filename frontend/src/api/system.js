import { request } from './http'

/** 能力探测（公开）：后端告诉你它现在能不能发邮件验证码。 */
export function getCapabilities() {
  return request('/capabilities')
}
