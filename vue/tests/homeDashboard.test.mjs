import test from 'node:test'
import assert from 'node:assert/strict'
import {
  FINANCE_WELCOME_POEMS,
  formatPlanCountdownLabel,
  pickWelcomeFinancePoem,
  resolvePlanDisplayStatus,
  selectActiveHomePlans,
  stepNoticeIndex,
} from '../src/utils/homeDashboard.js'

test('selectActiveHomePlans 按 进行中 > 已完成 > 未开始 排序并过滤已结束与隐藏计划', () => {
  const refDate = new Date(2026, 11, 27)
  const plans = [
    { id: 1, name: '已过期老计划', start: '2025-01-01', end: '2025-12-31', money: 1000, savedAmount: 100, status: '已结束' },
    { id: 2, name: '春节旅行准备', start: '2027-01-10', end: '2027-02-15', money: 3000, savedAmount: 0, status: '未开始' },
    { id: 3, name: '备用金满额', start: '2026-01-01', end: '2026-12-30', money: 1000, savedAmount: 1500, status: '已完成' },
    { id: 4, name: '远期显卡预算', start: '2026-10-01', end: '2027-06-01', money: 5000, savedAmount: 2000, status: '进行中' },
    { id: 5, name: '近期房租储备', start: '2026-12-01', end: '2026-12-31', money: 4000, savedAmount: 2500, status: '进行中' },
    { id: 6, name: '小黑屋隐藏计划', start: '2026-12-01', end: '2027-01-31', money: 1000, savedAmount: 0, status: '进行中', hidden: 1 },
  ]

  const result = selectActiveHomePlans(plans, { referenceDate: refDate, limit: 6 })
  assert.equal(result.totalActiveCount, 4)
  assert.deepEqual(result.statusCounts, { inProgress: 2, done: 1, notStarted: 1 })
  assert.deepEqual(
    result.visiblePlans.map((p) => p.name),
    ['近期房租储备', '远期显卡预算', '备用金满额', '春节旅行准备']
  )
  assert.equal(result.visiblePlans[0].countdownText, '剩余 4 天')
  assert.equal(result.visiblePlans[2].countdownText, '已达标 · 剩 3 天')
  assert.equal(result.visiblePlans[3].countdownText, '14 天后开始')
})

test('selectActiveHomePlans 正确执行数量截断与缺省状态回退识别', () => {
  const refDate = new Date(2026, 5, 15)
  const plans = [
    { id: 10, name: '隐式过期', start: '2026-01-01', end: '2026-06-01', money: 500, savedAmount: 0 },
    { id: 11, name: '隐式完成', start: '2026-01-01', end: '2026-07-01', money: 500, savedAmount: 600 },
    { id: 12, name: '隐式未开始', start: '2026-06-20', end: '2026-08-01', money: 500, savedAmount: 0 },
    { id: 13, name: '隐式进行中', start: '2026-06-01', end: '2026-06-15', money: 500, savedAmount: 200 },
  ]

  assert.equal(resolvePlanDisplayStatus(plans[0], refDate), '已结束')
  assert.equal(resolvePlanDisplayStatus(plans[1], refDate), '已完成')
  assert.equal(resolvePlanDisplayStatus(plans[2], refDate), '未开始')
  assert.equal(resolvePlanDisplayStatus(plans[3], refDate), '进行中')

  const res = selectActiveHomePlans(plans, { referenceDate: refDate, limit: 2 })
  assert.equal(res.totalActiveCount, 3)
  assert.equal(res.visiblePlans.length, 2)
  assert.deepEqual(res.visiblePlans.map((p) => p.name), ['隐式进行中', '隐式完成'])
  assert.equal(formatPlanCountdownLabel(plans[3], '进行中', res.visiblePlans[0].metrics, refDate), '今日截止')
})

test('stepNoticeIndex 支持正向、反向环形步进及空列表兜底', () => {
  assert.equal(stepNoticeIndex(0, 0, 1), 0)
  assert.equal(stepNoticeIndex(0, 4, 1), 1)
  assert.equal(stepNoticeIndex(3, 4, 1), 0)
  assert.equal(stepNoticeIndex(0, 4, -1), 3)
  assert.equal(stepNoticeIndex(2, 1, 1), 0)
})

test('pickWelcomeFinancePoem 随机抽取金融与进步主题古诗且处理越界随机值', () => {
  assert.ok(FINANCE_WELCOME_POEMS.length >= 20)
  assert.ok(FINANCE_WELCOME_POEMS.includes('长风破浪会有时，直挂云帆济沧海。'))
  for (const poem of FINANCE_WELCOME_POEMS) {
    assert.equal(poem.includes('——'), false)
    assert.equal(poem.includes('《'), false)
  }
  assert.equal(pickWelcomeFinancePoem(() => 0), FINANCE_WELCOME_POEMS[0])
  assert.equal(pickWelcomeFinancePoem(() => 0.999999), FINANCE_WELCOME_POEMS[FINANCE_WELCOME_POEMS.length - 1])
  assert.equal(pickWelcomeFinancePoem(() => -0.5), FINANCE_WELCOME_POEMS[0])
  assert.equal(pickWelcomeFinancePoem(() => Number.NaN), FINANCE_WELCOME_POEMS[0])
})
