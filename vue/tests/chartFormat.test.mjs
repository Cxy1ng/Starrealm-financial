import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DEFAULT_EXPENSE_PALETTE,
  DEFAULT_INCOME_PALETTE,
  buildModernDonutOption,
  formatChartMoney,
  formatChartPercent,
  normalizeDonutItems,
  resolveDonutCenterReadout
} from '../src/utils/chartFormat.js'

test('formatChartMoney 与 formatChartPercent 正确格式化数值与边界', () => {
  assert.equal(formatChartMoney(2293.71), '¥2,293.71')
  assert.equal(formatChartMoney(0), '¥0.00')
  assert.equal(formatChartMoney(null), '¥0.00')
  assert.equal(formatChartMoney('abc', ''), '0.00')

  assert.equal(formatChartPercent(0.6423), '64.2%')
  assert.equal(formatChartPercent(0.0004), '<0.1%')
  assert.equal(formatChartPercent(0), '0.0%')
})

test('normalizeDonutItems 过滤非正值、合并同名分类并按金额降序分配色板', () => {
  const result = normalizeDonutItems(
    [
      { category: '餐饮美食', amount: 120 },
      { category: '交通出行', amount: 300 },
      { category: ' 餐饮美食 ', amount: 80 },
      { category: '无效零元', amount: 0 },
      { category: '无效负值', amount: -50 },
      { category: '', amount: 99 }
    ],
    { palette: DEFAULT_INCOME_PALETTE }
  )

  assert.equal(result.total, 500)
  assert.equal(result.items.length, 2)
  assert.deepEqual(result.items[0], {
    index: 0,
    name: '交通出行',
    value: 300,
    pct: 0.6,
    pctText: '60.0%',
    color: DEFAULT_INCOME_PALETTE[0]
  })
  assert.deepEqual(result.items[1], {
    index: 1,
    name: '餐饮美食',
    value: 200,
    pct: 0.4,
    pctText: '40.0%',
    color: DEFAULT_INCOME_PALETTE[1]
  })
})

test('resolveDonutCenterReadout 在默认/激活/空数据状态下返回预期读数', () => {
  const empty = normalizeDonutItems([])
  assert.deepEqual(resolveDonutCenterReadout(empty, null, { summaryLabel: '累计支出' }), {
    label: '暂无数据',
    valueText: '¥0.00',
    subText: '记入账单后自动统计',
    accentColor: null,
    isEmpty: true
  })

  const normalized = normalizeDonutItems(
    [
      { category: '工资薪金', amount: 3200 },
      { category: '投资理财', amount: 800 }
    ],
    { palette: DEFAULT_EXPENSE_PALETTE }
  )

  assert.deepEqual(resolveDonutCenterReadout(normalized, null, { summaryLabel: '累计收入' }), {
    label: '累计收入',
    valueText: '¥4,000.00',
    subText: '共 2 个维度',
    accentColor: null,
    isEmpty: false
  })

  assert.deepEqual(resolveDonutCenterReadout(normalized, 1, { summaryLabel: '累计收入' }), {
    label: '投资理财',
    valueText: '¥800.00',
    subText: '占比 20.0%',
    accentColor: DEFAULT_EXPENSE_PALETTE[1],
    isEmpty: false
  })
})

test('buildModernDonutOption 正确生成 ECharts 6 圆角间隙饼图配置', () => {
  const normalized = normalizeDonutItems([
    { category: '餐饮美食', amount: 500 },
    { category: '日常购物', amount: 500 }
  ])
  const opt = buildModernDonutOption({
    items: normalized.items,
    isDark: true,
    fontScale: 1.25
  })

  assert.equal(opt.series[0].type, 'pie')
  assert.equal(opt.series[0].padAngle, 2.5)
  assert.equal(opt.series[0].itemStyle.borderRadius, 6)
  assert.equal(opt.series[0].showEmptyCircle, true)
  assert.equal(opt.tooltip.confine, true)
  assert.equal(opt.tooltip.textStyle.fontSize, 16)
  assert.equal(opt.series[0].data.length, 2)

  const singleOpt = buildModernDonutOption({
    items: normalized.items.slice(0, 1),
    isDark: false
  })
  assert.equal(singleOpt.series[0].padAngle, 0)
})
