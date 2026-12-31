import { formatLocalizedDate, getLocalePrefs, normalizeLocaleCode } from './localePrefs.js'

const SESSION_STATUS_LABELS = {
  activeCurrent: { 'zh-CN': '本机有效', 'en-US': 'Current', 'ja-JP': 'この端末', 'de-DE': 'Dieses Gerät' },
  activeOther: { 'zh-CN': '有效会话', 'en-US': 'Active', 'ja-JP': '有効', 'de-DE': 'Aktiv' },
  loggedOut: { 'zh-CN': '已退出', 'en-US': 'Signed Out', 'ja-JP': 'ログアウト済', 'de-DE': 'Abgemeldet' },
  expired: { 'zh-CN': '已过期', 'en-US': 'Expired', 'ja-JP': '期限切れ', 'de-DE': 'Abgelaufen' },
  revoked: { 'zh-CN': '已撤销', 'en-US': 'Revoked', 'ja-JP': '強制解除', 'de-DE': 'Widerrufen' },
  unknown: { 'zh-CN': '未知', 'en-US': 'Unknown', 'ja-JP': '不明', 'de-DE': 'Unbekannt' }
}

/**
 * 将后端返回的登录会话时间格式化为本地化日期时间串（不传 prefsOverride 时默认输出 YYYY-MM-DD HH:mm:ss）
 * @param {string|number|Date|null|undefined} raw
 * @param {{ locale?: string, dateFormat?: string }} [prefsOverride]
 * @returns {string}
 */
export function formatSessionTime(raw, prefsOverride) {
  if (!raw) return '-'
  if (prefsOverride) {
    return formatLocalizedDate(raw, { ...prefsOverride, withTime: true })
  }
  const dt = raw instanceof Date ? raw : new Date(raw)
  if (Number.isNaN(dt.getTime())) {
    return String(raw)
  }
  const pad = (n) => String(n).padStart(2, '0')
  return `${dt.getFullYear()}-${pad(dt.getMonth() + 1)}-${pad(dt.getDate())} ${pad(dt.getHours())}:${pad(dt.getMinutes())}:${pad(dt.getSeconds())}`
}

/**
 * 解析登录设备会话的状态展示标签与配色类型
 * @param {object} session
 * @returns {{ label: string, tagType: 'primary'|'success'|'info'|'warning'|'danger', effect: 'dark'|'light'|'plain' }}
 */
export function getSessionStatusMeta(session, localeOverride) {
  const lang = normalizeLocaleCode(localeOverride || getLocalePrefs().locale)
  const status = String(session?.status || '').toUpperCase()
  if (status === 'ACTIVE') {
    if (session?.current) {
      return { label: SESSION_STATUS_LABELS.activeCurrent[lang], tagType: 'primary', effect: 'dark' }
    }
    return { label: SESSION_STATUS_LABELS.activeOther[lang], tagType: 'success', effect: 'light' }
  }
  if (status === 'LOGGED_OUT') {
    return { label: SESSION_STATUS_LABELS.loggedOut[lang], tagType: 'info', effect: 'light' }
  }
  if (status === 'EXPIRED') {
    return { label: SESSION_STATUS_LABELS.expired[lang], tagType: 'warning', effect: 'plain' }
  }
  if (status === 'REVOKED') {
    return { label: SESSION_STATUS_LABELS.revoked[lang], tagType: 'danger', effect: 'plain' }
  }
  return { label: status || SESSION_STATUS_LABELS.unknown[lang], tagType: 'info', effect: 'plain' }
}
