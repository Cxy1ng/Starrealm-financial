import test from 'node:test'
import assert from 'node:assert/strict'
import {
  MAX_REPUBLISH_COUNT,
  USER_SHORT_REVOKE_MS,
  getRemainingRepublishes,
  canAdminHideItem,
  formatAuditModuleLabel,
  formatAuditActionLabel,
  formatRollbackStatusLabel,
  canClientShowRollback,
} from '../src/utils/governanceRules.js'

test('小黑屋剩余整改重发次数与管理员再隐藏拦截边界正确', () => {
  assert.equal(MAX_REPUBLISH_COUNT, 2)
  assert.equal(USER_SHORT_REVOKE_MS, 5 * 60 * 1000)

  const freshItem = { id: 1, isHidden: 0, republishCount: 0 }
  assert.equal(getRemainingRepublishes(freshItem), 2)
  assert.equal(canAdminHideItem(freshItem), true)

  const onceRepublished = { id: 2, isHidden: 0, republishCount: 1 }
  assert.equal(getRemainingRepublishes(onceRepublished), 1)
  assert.equal(canAdminHideItem(onceRepublished), true)

  const exhausted = { id: 3, isHidden: 0, republishCount: 2 }
  assert.equal(getRemainingRepublishes(exhausted), 0)
  assert.equal(canAdminHideItem(exhausted), false)

  const alreadyHidden = { id: 4, isHidden: 1, republishCount: 0 }
  assert.equal(canAdminHideItem(alreadyHidden), false)
})

test('陶片放逐模块/动作中文标签与前端 5 分钟/30 天回滚权限判定正确', () => {
  assert.equal(formatAuditModuleLabel('BILL'), '账单流水')
  assert.equal(formatAuditModuleLabel('AUTH'), '登录会话')
  assert.equal(formatAuditModuleLabel('SITE_CONFIG'), '站点配置')
  assert.equal(formatAuditActionLabel('HIDE'), '移入小黑屋')
  assert.equal(formatAuditActionLabel('BATCH_CREATE'), '批量入账')
  assert.equal(formatAuditActionLabel('REVOKE_SESSION'), '下线设备')
  assert.equal(formatAuditActionLabel('REVOKE_OTHER_SESSIONS'), '下线其他设备')
  assert.equal(formatAuditActionLabel('DEREGISTER_PURGED'), '到期注销清理')
  assert.equal(formatAuditActionLabel('REPORT'), '内容举报')
  assert.equal(formatRollbackStatusLabel('ROLLED_BACK'), '已回滚')

  const now = 1_700_000_000_000
  const user = { id: 10, perm: 1 }
  const admin = { id: 2, perm: 10 }
  const superAdmin = { id: 1, perm: 15 }

  const selfBillLog = {
    operatorType: 'USER',
    operatorId: 10,
    targetUserId: 10,
    module: 'BILL',
    reversible: 1,
    rollbackStatus: 'NONE',
    userRollbackDeadline: new Date(now + 120_000).toISOString(),
    adminRollbackDeadline: new Date(now + 30 * 86400 * 1000).toISOString(),
  }
  assert.equal(canClientShowRollback(selfBillLog, user, now), true)
  assert.equal(canClientShowRollback(selfBillLog, user, now + 300_000), false)
  assert.equal(canClientShowRollback(selfBillLog, admin, now), false)
  assert.equal(canClientShowRollback(selfBillLog, superAdmin, now), true)

  const adminHideLog = {
    ...selfBillLog,
    operatorType: 'ADMIN',
    operatorId: 2,
    module: 'PLAN',
  }
  assert.equal(canClientShowRollback(adminHideLog, user, now), false)
  assert.equal(canClientShowRollback(adminHideLog, superAdmin, now), true)
})
