export const ADMIN_APP_PATH_PREFIX = '/admin/apps/'

export function isAdminAppPath(value) {
  if (typeof value !== 'string' || !value) return false
  try {
    const url = new URL(value, window.location.origin)
    return url.origin === window.location.origin && url.pathname.startsWith(ADMIN_APP_PATH_PREFIX)
  } catch {
    return false
  }
}
