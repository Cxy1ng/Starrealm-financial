export const MAX_REPUBLISH_COUNT = 2
export const USER_SHORT_REVOKE_MS = 5 * 60 * 1000

/**
 * 计算「小黑屋」条目剩余可由用户修改重发的次数（上限 2 次）
 * @param {Object} item 计划或日记对象
 * @returns {number}
 */
export function getRemainingRepublishes(item) {
  const count = Number(item?.republishCount || 0)
  return Math.max(0, MAX_REPUBLISH_COUNT - count)
}

/**
 * 判断管理员当前是否还允许对该条目执行「隐藏至小黑屋」操作（重发满 2 次后只能直接删除）
 * @param {Object} item 计划或日记对象
 * @returns {boolean}
 */
export function canAdminHideItem(item) {
  if (!item) return false
  if (Number(item.isHidden || 0) === 1) return false
  return Number(item.republishCount || 0) < MAX_REPUBLISH_COUNT
}

const MODULE_LABELS = {
  BILL: '账单流水',
  PLAN: '存钱计划',
  PLAN_DETAIL: '存钱明细',
  NOTEBOOK: '理财日记',
  USER: '普通用户',
  ADMIN: '管理员',
  SYSTEM: '系统',
}

const ACTION_LABELS = {
  CREATE: '新建',
  CREATE_ON_BEHALF: '代建记录',
  IMPORT: '批量导入',
  IMPORT_ON_BEHALF: '代为导入',
  UPDATE: '编辑修改',
  DELETE: '删除',
  BATCH_DELETE: '批量删除',
  HIDE: '移入小黑屋',
  RESTORE: '审核恢复',
  REPUBLISH: '整改重发',
  ROLLBACK: '撤回/回滚',
  BAN: '账号封禁',
  UNBAN: '解除封禁',
  AI_BAN: 'AI权限限制',
  AI_DOWNGRADE: 'AI档位降级',
  AI_UNBAN: 'AI解封',
  DEREGISTER_REQUEST: '申请注销',
  DEREGISTER_CANCEL: '取消注销',
  EXPORT: '导出数据',
}

const STATUS_LABELS = {
  NONE: '生效中',
  ROLLED_BACK: '已回滚',
  EXPIRED_PURGED: '已物理清理',
}

export function formatAuditModuleLabel(module) {
  return MODULE_LABELS[module] || module || '-'
}

export function formatAuditActionLabel(action) {
  return ACTION_LABELS[action] || action || '-'
}

export function formatRollbackStatusLabel(status) {
  return STATUS_LABELS[status] || status || '-'
}

/**
 * 判断前端「陶片放逐」列表中当前用户是否有权展示撤回/回滚按钮（与后端 AuditLogService.canActorRollback 规则一致）
 * @param {Object} log 审计日志行
 * @param {Object} currentUser 当前登录用户
 * @param {number} [nowMs=Date.now()] 当前毫秒时间戳
 * @returns {boolean}
 */
export function canClientShowRollback(log, currentUser, nowMs = Date.now()) {
  if (!log || !currentUser) return false
  if (typeof log.canRollback === 'boolean') {
    return log.canRollback
  }
  if (Number(log.reversible) !== 1 || log.rollbackStatus !== 'NONE') {
    return false
  }
  const perm = Number(currentUser.perm || 0)
  if (perm === 15) {
    const adminDeadline = log.adminRollbackDeadline ? new Date(log.adminRollbackDeadline).getTime() : 0
    return adminDeadline > nowMs
  }
  if (perm >= 10) {
    return false
  }
  if (log.operatorType !== 'USER') return false
  if (Number(log.operatorId) !== Number(currentUser.id) || Number(log.targetUserId) !== Number(currentUser.id)) {
    return false
  }
  if (!['BILL', 'PLAN', 'PLAN_DETAIL', 'NOTEBOOK'].includes(log.module)) {
    return false
  }
  const userDeadline = log.userRollbackDeadline ? new Date(log.userRollbackDeadline).getTime() : 0
  return userDeadline >= nowMs
}
