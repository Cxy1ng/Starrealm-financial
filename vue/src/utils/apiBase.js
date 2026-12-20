export const DEFAULT_API_BASE_URL = 'http://127.0.0.1:8080'

/**
 * 解析并规范化后端接口基础地址（优先读取环境变量，默认回落本地 8080，去除末尾多余斜杠）
 * @param {Record<string, any>} [env] 运行时环境变量对象
 * @returns {string}
 */
export function resolveApiBaseUrl(env = (typeof import.meta !== 'undefined' && import.meta.env ? import.meta.env : {})) {
  const raw = env && typeof env.VITE_API_BASE_URL === 'string' ? env.VITE_API_BASE_URL.trim() : ''
  const chosen = raw || DEFAULT_API_BASE_URL
  return chosen.replace(/\/+$/, '')
}

export const API_BASE_URL = resolveApiBaseUrl()

/**
 * 基于统一接口基址拼接完整请求或文件上传下载 URL
 * @param {string} [path=''] 接口相对路径（如 '/files/upload'）
 * @param {string} [baseUrl=API_BASE_URL] 可选自定义基址
 * @returns {string}
 */
export function buildApiUrl(path = '', baseUrl = API_BASE_URL) {
  const normalizedBase = String(baseUrl || DEFAULT_API_BASE_URL).trim().replace(/\/+$/, '')
  const normalizedPath = String(path || '').trim()
  if (!normalizedPath) return normalizedBase
  if (/^https?:\/\//i.test(normalizedPath)) return normalizedPath
  const leadingSlashPath = normalizedPath.startsWith('/') ? normalizedPath : `/${normalizedPath}`
  return `${normalizedBase}${leadingSlashPath}`
}
