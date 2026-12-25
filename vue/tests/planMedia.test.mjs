import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DEFAULT_PLAN_COVER_TOKEN,
  buildSavingsHeatmap,
  canSwitchPlanMode,
  computePlanMetrics,
  formatSignedMoney,
  groupDetailsByDate,
  isValidPlanCover,
} from '../src/utils/planMedia.js'

test('存钱计划封面校验与共攒单向不可逆切换规则', () => {
  assert.equal(isValidPlanCover(DEFAULT_PLAN_COVER_TOKEN), true)
  assert.equal(isValidPlanCover('gradient:neon-aurora'), true)
  assert.equal(isValidPlanCover('/files/123-demo.png'), true)
  assert.equal(isValidPlanCover('https://example.com/cover.jpg'), true)
  assert.equal(isValidPlanCover(''), false)
  assert.equal(isValidPlanCover('javascript:alert(1)'), false)

  assert.equal(canSwitchPlanMode('SOLO', 'SHARED'), true)
  assert.equal(canSwitchPlanMode('SOLO', 'SOLO'), true)
  assert.equal(canSwitchPlanMode('SHARED', 'SHARED'), true)
  assert.equal(canSwitchPlanMode('SHARED', 'SOLO'), false)
})

test('computePlanMetrics 准确计算累计余额、剩余缺口与超额及逾期状态', () => {
  const refToday = new Date(2026, 11, 24)
  const plan = { money: 1000, start: '2026-12-01', end: '2026-12-30' }
  const m1 = computePlanMetrics(plan, [{ money: 600 }, { money: -150 }], refToday)
  assert.equal(m1.saved, 450)
  assert.equal(m1.percent, 45)
  assert.equal(m1.remaining, 550)
  assert.equal(m1.exceeded, 0)
  assert.equal(m1.isExpired, false)
  assert.equal(m1.remainingDays, 6)

  const m2 = computePlanMetrics(plan, 1350, refToday)
  assert.equal(m2.percent, 135)
  assert.equal(m2.remaining, 0)
  assert.equal(m2.exceeded, 350)
  assert.equal(m2.isCompleted, true)
})

test('groupDetailsByDate 按手机照片墙格式按日归组并汇总每日收支净额', () => {
  const refToday = new Date(2026, 11, 24)
  const groups = groupDetailsByDate(
    [
      { id: 1, date: '2026-12-24', money: 500 },
      { id: 2, date: '2026-12-24', money: -120.5 },
      { id: 3, date: '2026-12-23', money: 200 },
      { id: 4, date: '2026-12-20', money: 80 },
    ],
    refToday
  )

  assert.equal(groups.length, 3)
  assert.equal(groups[0].title, '今天 · 2026-12-24')
  assert.equal(groups[0].count, 2)
  assert.equal(groups[0].grossDeposit, 500)
  assert.equal(groups[0].grossDeduction, 120.5)
  assert.equal(groups[0].netAmount, 379.5)

  assert.equal(groups[1].title, '昨天 · 2026-12-23')
  assert.equal(groups[2].title, '2026-12-20 · 周日')
  assert.equal(formatSignedMoney(-120.5), '-¥120.50')
})

test('buildSavingsHeatmap 按日净攒钱量计算亮暗绿色阶并支持负净额识别', () => {
  const refToday = new Date(2026, 11, 24)
  const heatmap = buildSavingsHeatmap(
    [
      { id: 1, date: '2026-12-20', money: 100 },
      { id: 2, date: '2026-12-22', money: 400 },
      { id: 3, date: '2026-12-24', money: -50 },
    ],
    { referenceDate: refToday, weeks: 26 }
  )

  const allDays = heatmap.weeks.flat()
  const day1 = allDays.find((d) => d.date === '2026-12-20')
  const day2 = allDays.find((d) => d.date === '2026-12-22')
  const day3 = allDays.find((d) => d.date === '2026-12-24')

  assert.ok(day1 && day2 && day3)
  assert.equal(day1.level, 1) // 100 / 400 = 25% -> level 1
  assert.equal(day2.level, 4) // 400 / 400 = 100% -> level 4
  assert.equal(day3.level, 0) // -50 <= 0 -> 不亮绿格，标注净扣减
  assert.equal(day3.hasNetDeduction, true)
  assert.equal(heatmap.activeDepositDays, 2)
  assert.equal(heatmap.totalWindowNet, 450)
})
