import test from 'node:test'
import assert from 'node:assert/strict'
import {
  formatDateYmd,
  parseStrictYmdDate,
  isBillDateDisabled,
  groupCategoriesByType,
  validateBillDateRange,
  resolveDateChangeGuard,
  buildBillQueryParams,
  buildBillRangeShortcuts,
} from '../src/utils/billFilter.js'

test('groupCategoriesByType 正确拆分支出与收入两列并保留同名跨列分类', () => {
  const rows = [
    { id: 1, name: '交通出行', type: '支出' },
    { id: 6, name: '餐饮美食', type: '支出' },
    { id: 7, name: '工资', type: '收入' },
    { id: 10, name: '其他', type: '收入' },
    { id: 11, name: '其他', type: '支出' },
    { id: 12, name: '餐饮美食', type: '支出' }, // 同列重复应去重
    { id: 13, name: ' ', type: '支出' }, // 空名称应过滤
    { id: 14, name: '未知分类', type: '其他类型' },
  ]

  const grouped = groupCategoriesByType(rows)
  assert.deepEqual(
    grouped.expense.map((item) => item.name),
    ['交通出行', '餐饮美食', '其他']
  )
  assert.deepEqual(
    grouped.income.map((item) => item.name),
    ['工资', '其他']
  )
  assert.equal(grouped.expense[2].id, 11)
  assert.equal(grouped.income[1].id, 10)
})

test('parseStrictYmdDate 严格校验真实日历日期并拦截闰年及大小月越界', () => {
  assert.ok(parseStrictYmdDate('2024-02-29') instanceof Date)
  assert.ok(parseStrictYmdDate('2026-12-06') instanceof Date)

  assert.equal(parseStrictYmdDate('2025-02-29'), null)
  assert.equal(parseStrictYmdDate('2026-02-30'), null)
  assert.equal(parseStrictYmdDate('2026-04-31'), null)
  assert.equal(parseStrictYmdDate('2026-13-01'), null)
  assert.equal(parseStrictYmdDate('2026/12/06'), null)
  assert.equal(parseStrictYmdDate('not-a-date'), null)
})

test('validateBillDateRange 支持清空放行与起止时分秒补齐', () => {
  const emptyResult = validateBillDateRange({
    modelRange: null,
    today: '2026-12-06',
  })
  assert.deepEqual(emptyResult, {
    valid: true,
    startDate: '',
    endDate: '',
    startTime: null,
    endTime: null,
  })

  const validResult = validateBillDateRange({
    modelRange: ['2026-12-01', '2026-12-06'],
    today: '2026-12-06',
  })
  assert.deepEqual(validResult, {
    valid: true,
    startDate: '2026-12-01',
    endDate: '2026-12-06',
    startTime: '2026-12-01 00:00:00',
    endTime: '2026-12-06 23:59:59',
  })
})

test('validateBillDateRange 拦截非法手输、半边缺失、起止倒置与未来日期', () => {
  const invalidFormat = validateBillDateRange({
    rawStart: '2026-02-30',
    rawEnd: '2026-12-06',
    today: '2026-12-06',
  })
  assert.equal(invalidFormat.valid, false)
  assert.match(invalidFormat.message, /有效的日期/)

  const halfMissing = validateBillDateRange({
    rawStart: '2026-12-01',
    rawEnd: '',
    today: '2026-12-06',
  })
  assert.equal(halfMissing.valid, false)
  assert.match(halfMissing.message, /完整的开始日期和结束日期/)

  const inverted = validateBillDateRange({
    modelRange: ['2026-12-06', '2026-12-01'],
    today: '2026-12-06',
  })
  assert.equal(inverted.valid, false)
  assert.match(inverted.message, /不能晚于结束日期/)

  const futureDate = validateBillDateRange({
    rawStart: '2026-12-01',
    rawEnd: '2026-12-07',
    today: '2026-12-06',
  })
  assert.equal(futureDate.valid, false)
  assert.match(futureDate.message, /晚于今天/)
})

test('isBillDateDisabled 与 buildBillRangeShortcuts 日期边界正确', () => {
  const today = new Date(2026, 11, 6, 18, 0, 0)
  assert.equal(isBillDateDisabled(new Date(2026, 11, 6, 0, 0, 0), today), false)
  assert.equal(isBillDateDisabled(new Date(2026, 11, 7, 0, 0, 0), today), true)

  const shortcuts = buildBillRangeShortcuts(today)
  assert.deepEqual(
    shortcuts.map((s) => s.text),
    ['今天', '近 7 天', '本月', '上月', '近 3 个月']
  )

  const lastMonth = shortcuts.find((s) => s.text === '上月').value()
  assert.equal(formatDateYmd(lastMonth[0]), '2026-11-01')
  assert.equal(formatDateYmd(lastMonth[1]), '2026-11-30')

  const recent7 = shortcuts.find((s) => s.text === '近 7 天').value()
  assert.equal(formatDateYmd(recent7[0]), '2026-11-30')
  assert.equal(formatDateYmd(recent7[1]), '2026-12-06')
})

test('buildBillQueryParams 剔除空白条件并生成一致的查询与导出参数', () => {
  const params = buildBillQueryParams({
    keyword: '  星巴克  ',
    category: '餐饮美食',
    type: '支出',
    startTime: '2026-12-01 00:00:00',
    endTime: '2026-12-06 23:59:59',
    ids: ' ',
  })
  assert.deepEqual(params, {
    keyword: '星巴克',
    category: '餐饮美食',
    type: '支出',
    start: '2026-12-01 00:00:00',
    end: '2026-12-06 23:59:59',
  })
})

test('resolveDateChangeGuard 拦截 2026-02-30 进位为 2026-03-02 并回滚区间', () => {
  const rejected = resolveDateChangeGuard({
    pendingRaw: ['2026-02-30', '2026-02-30'],
    nextModelRange: ['2026-03-02', '2026-03-02'],
    lastValidRange: ['2026-12-01', '2026-12-05'],
    today: '2026-12-06',
  })
  assert.equal(rejected.accepted, false)
  assert.deepEqual(rejected.rollbackRange, ['2026-12-01', '2026-12-05'])
  assert.match(rejected.message, /有效的日期/)

  const cleared = resolveDateChangeGuard({
    pendingRaw: ['2026-02-30', ''],
    nextModelRange: [],
    lastValidRange: ['2026-12-01', '2026-12-05'],
    clearedByIcon: true,
    today: '2026-12-06',
  })
  assert.equal(cleared.accepted, true)
  assert.deepEqual(cleared.validRange, [])

  const accepted = resolveDateChangeGuard({
    pendingRaw: ['2026-12-01', '2026-12-06'],
    nextModelRange: ['2026-12-01', '2026-12-06'],
    lastValidRange: [],
    today: '2026-12-06',
  })
  assert.equal(accepted.accepted, true)
  assert.deepEqual(accepted.validRange, ['2026-12-01', '2026-12-06'])
})
