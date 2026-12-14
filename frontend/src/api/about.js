import { request } from './http'

/** GET /api/about：公开屏三段内容，只含 visible 项，按 sort_order/id 升序。 */
export function getAbout() {
  return request('/about')
}
