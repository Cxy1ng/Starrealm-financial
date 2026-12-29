import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DEFAULT_EXPENSE_PALETTE,
  DEFAULT_INCOME_PALETTE,
  buildAdminDualTrendOption,
  buildAdminGovernanceOption,
  buildAdminMatrixOption,
  buildBrokenTrendOption,
  buildCalendarActivityOption,
  buildCategoryComparisonOption,
  buildChannelChordOption,
  buildHabitMatrixOption,
  buildModernDonutOption,
  buildProfileActivityHeatmap,
  formatChartCount,
  formatChartMoney,
  formatChartPercent,
  normalizeDonutItems,
  resolveChartThemeTokens,
  resolveDonutCenterReadout,
  resolveThemeHeatmapScale,
  resolveThemeMatrixScale
} from '../src/utils/chartFormat.js'

const MOCK_TOKENS = {
  isDark: true,
  fontScale: 1,
  primary: '#2f6feb',
  secondary: '#06b6d4',
  text: '#f1f5f9',
  subText: '#94a3b8',
  gridLine: 'rgba(148, 163, 184, 0.14)',
  cellBorder: '#1e293b',
  tooltipBg: 'rgba(15, 23, 42, 0.94)',
  tooltipBorder: 'rgba(148, 163, 184, 0.25)',
  cardBg: '#0c1322'
}

test('formatChartMoney / formatChartCount / formatChartPercent 正确格式化数值与边界', () => {
  assert.equal(formatChartMoney(2293.71), '¥2,293.71')
  assert.equal(formatChartMoney(0), '¥0.00')
  assert.equal(formatChartMoney(null), '¥0.00')
  assert.equal(formatChartMoney('abc', ''), '0.00')

  assert.equal(formatChartCount(1209), '1,209 笔')
  assert.equal(formatChartCount(null, '条'), '0 条')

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

test('resolveDonutCenterReadout 支持金额与笔数两种口径并正确处理激活与空状态', () => {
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

  const countDonut = normalizeDonutItems([{ category: '微信支付', amount: 46 }])
  const countCenter = resolveDonutCenterReadout(countDonut, null, {
    summaryLabel: '总采集笔数',
    valueType: 'count',
    unitLabel: '笔'
  })
  assert.equal(countCenter.valueText, '46 笔')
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

test('GOAL-16 各 ECharts 6 专业图表配置构建正确并兼顾窄屏退让', () => {
  const brokenOpt = buildBrokenTrendOption({
    dates: ['12-01', '12-02', '12-03'],
    income: [100, 8500, 120],
    expense: [200, 300, 250],
    net: [-100, 8200, -130],
    breakSuggestion: { enabled: true, start: 400, end: 7200 },
    tokens: MOCK_TOKENS
  })
  assert.equal(brokenOpt.yAxis.breaks[0].start, 400)
  assert.equal(brokenOpt.yAxis.breakArea.expandOnClick, true)

  const chordOpt = buildChannelChordOption({
    nodes: [{ name: '微信支付', kind: 'channel' }, { name: '餐饮美食', kind: 'category' }],
    links: [{ source: '微信支付', target: '餐饮美食', value: 260 }],
    isNarrow: true,
    tokens: MOCK_TOKENS
  })
  assert.equal(chordOpt.series[0].type, 'chord')
  assert.deepEqual(chordOpt.series[0].radius, ['36%', '44%'])
  assert.equal(chordOpt.series[0].minAngle, 8)
  assert.equal(chordOpt.series[0].label.rotate, 'radial')
  assert.equal(chordOpt.series[0].labelLayout.hideOverlap, true)

  const habitOpt = buildHabitMatrixOption({
    weekdays: ['周一', '周二'],
    categories: ['餐饮美食'],
    cells: [{ weekday: '周一', category: '餐饮美食', amount: 120, count: 2 }],
    maxAmount: 120,
    isNarrow: false,
    tokens: MOCK_TOKENS
  })
  assert.equal(habitOpt.matrix.y.data[0], '餐饮美食')
  assert.equal(habitOpt.matrix.left, 12)
  assert.ok(habitOpt.matrix.y.levelSize >= 90)
  assert.equal(habitOpt.matrix.backgroundStyle.borderColor, 'rgba(148, 163, 184, 0.12)')
  assert.equal(habitOpt.series[0].coordinateSystem, 'matrix')
  assert.equal(habitOpt.series[0].itemStyle.borderRadius, 4)
  assert.equal(typeof habitOpt.series[0].label.color, 'string')
  assert.equal(habitOpt.series[0].data[0].label.color, MOCK_TOKENS.text)

  const cmpOpt = buildCategoryComparisonOption({
    categories: ['餐饮美食'],
    current: [300],
    previous: [200],
    changeRates: [50],
    tokens: MOCK_TOKENS
  })
  assert.equal(cmpOpt.series.length, 2)

  const calOpt = buildCalendarActivityOption({
    rangeStart: '2026-07-01',
    rangeEnd: '2026-12-30',
    days: [{ date: '2026-12-30', total: 3, billCount: 2, planCount: 1, blogCount: 0 }],
    tokens: MOCK_TOKENS
  })
  assert.equal(calOpt.series[0].coordinateSystem, 'calendar')

  const adminMatrixOpt = buildAdminMatrixOption({
    weekdays: ['周一'],
    modules: ['SITE_CONFIG'],
    cells: [{ weekday: '周一', module: 'SITE_CONFIG', count: 5 }],
    maxCount: 5,
    isNarrow: true,
    tokens: MOCK_TOKENS
  })
  assert.equal(adminMatrixOpt.matrix.y.data[0], '配置')

  const adminMatrixDesktopOpt = buildAdminMatrixOption({
    weekdays: ['周一'],
    modules: ['SITE_CONFIG', 'BILL'],
    cells: [{ weekday: '周一', module: 'SITE_CONFIG', count: 5 }],
    maxCount: 5,
    isNarrow: false,
    tokens: MOCK_TOKENS
  })
  assert.deepEqual(adminMatrixDesktopOpt.matrix.y.data, ['站点配置', '收支账单'])
  assert.equal(adminMatrixDesktopOpt.matrix.left, 12)
  assert.ok(adminMatrixDesktopOpt.matrix.y.levelSize >= 80)

  const dualOpt = buildAdminDualTrendOption({
    dates: ['12-29'],
    activeUsers: [12],
    billWrites: [30],
    planAndBlogWrites: [4],
    tokens: MOCK_TOKENS
  })
  assert.equal(dualOpt.yAxis.length, 2)

  const govOpt = buildAdminGovernanceOption({
    items: [{ label: '正常流转记录', value: 18, color: '#10b981' }],
    tokens: MOCK_TOKENS
  })
  assert.equal(govOpt.yAxis.inverse, true)
})

test('四套主题渐变色阶与类 GitHub 活跃热力图构建正确', () => {
  for (const key of ['blue', 'teal', 'violet', 'amber']) {
    const darkScale = resolveThemeHeatmapScale(key, true)
    const lightScale = resolveThemeHeatmapScale(key, false)
    assert.equal(darkScale.length, 5)
    assert.equal(lightScale.length, 5)
    assert.notEqual(darkScale[4], lightScale[4])

    const tokens = resolveChartThemeTokens(true, 1, key)
    assert.equal(tokens.themeKey, key)
    assert.deepEqual(tokens.matrixRamp, resolveThemeMatrixScale(key, true))
    assert.equal(tokens.matrixOuterBorder, 'rgba(148, 163, 184, 0.12)')
  }

  const heatmap = buildProfileActivityHeatmap(
    [
      { date: '2026-12-28', total: 1, billCount: 1, planCount: 0, blogCount: 0 },
      { date: '2026-12-29', total: 4, billCount: 2, planCount: 1, blogCount: 1 },
      { date: '2026-12-30', total: 0, billCount: 0, planCount: 0, blogCount: 0 }
    ],
    '2026-12-28',
    '2026-12-30'
  )
  assert.equal(heatmap.activeDays, 2)
  assert.equal(heatmap.totalActivities, 5)
  assert.ok(heatmap.weeks.length >= 1)
  const inRangeCells = heatmap.weeks.flat().filter((c) => c.inRange)
  assert.equal(inRangeCells.length, 3)
  assert.equal(inRangeCells.find((c) => c.date === '2026-12-28').level, 1)
  assert.equal(inRangeCells.find((c) => c.date === '2026-12-29').level, 4)
  assert.equal(inRangeCells.find((c) => c.date === '2026-12-30').level, 0)
})
