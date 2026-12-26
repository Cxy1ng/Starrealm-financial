import test from 'node:test'
import assert from 'node:assert/strict'
import { formatSessionTime, getSessionStatusMeta } from '../src/utils/sessionFormat.js'

test('getSessionStatusMeta 准确区分本机有效、其他有效会话、已退出、已过期与已撤销状态', () => {
  assert.deepEqual(getSessionStatusMeta({ status: 'ACTIVE', current: true }), {
    label: '本机有效',
    tagType: 'primary',
    effect: 'dark',
  })
  assert.deepEqual(getSessionStatusMeta({ status: 'ACTIVE', current: false }), {
    label: '有效会话',
    tagType: 'success',
    effect: 'light',
  })
  assert.equal(getSessionStatusMeta({ status: 'LOGGED_OUT' }).label, '已退出')
  assert.equal(getSessionStatusMeta({ status: 'EXPIRED' }).label, '已过期')
  assert.equal(getSessionStatusMeta({ status: 'REVOKED' }).label, '已撤销')
})

test('formatSessionTime 兼容空值、时间戳及标准日期字符串', () => {
  assert.equal(formatSessionTime(null), '-')
  const ts = new Date(2026, 11, 24, 1, 5, 9).getTime()
  assert.equal(formatSessionTime(ts), '2026-12-24 01:05:09')
})
