/**
 * 将后端返回的登录会话时间格式化为 YYYY-MM-DD HH:mm:ss
 * @param {string|number|Date|null|undefined} raw
 * @returns {string}
 */
export function formatSessionTime(raw) {
  if (!raw) return '-'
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
export function getSessionStatusMeta(session) {
  const status = String(session?.status || '').toUpperCase()
  if (status === 'ACTIVE') {
    if (session?.current) {
      return { label: '本机有效', tagType: 'primary', effect: 'dark' }
    }
    return { label: '有效会话', tagType: 'success', effect: 'light' }
  }
  if (status === 'LOGGED_OUT') {
    return { label: '已退出', tagType: 'info', effect: 'light' }
  }
  if (status === 'EXPIRED') {
    return { label: '已过期', tagType: 'warning', effect: 'plain' }
  }
  if (status === 'REVOKED') {
    return { label: '已撤销', tagType: 'danger', effect: 'plain' }
  }
  return { label: status || '未知', tagType: 'info', effect: 'plain' }
}
