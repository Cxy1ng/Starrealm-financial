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
  getCategoryPillClass,
  shouldShowCategoryTooltip,
  resolveBillLayoutMode,
  createDebouncedTask,
  BILL_PAYMENT_PRESETS,
  BILL_STATUS_PRESETS,
  extractCleanPaymentsFromHistory,
  resolvePaymentPlatformKey,
  groupBillPaymentOptions,
  mergeSelectableOptions,
  formatBillDateTimeInput,
  toIsoDateTimeForApi,
  buildBillSavePayload,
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

test('getCategoryPillClass 覆盖现库全部已有标签且仅将其他/未分类/扫二维码付款标灰', () => {
  assert.equal(getCategoryPillClass('扫二维码付款'), 'tag-cat')
  assert.equal(getCategoryPillClass('其他'), 'tag-cat')
  assert.equal(getCategoryPillClass('未分类'), 'tag-cat')
  assert.equal(getCategoryPillClass(''), 'tag-cat')

  // 现库高频与字典分类必须各自着色，不得再 fallback 为 tag-cat
  const coloredExisting = [
    '商户消费',
    '文化休闲',
    '生活服务',
    '餐饮美食',
    '交通出行',
    '工资',
    '微信红包',
    '转账',
    '转账红包',
    '群收款',
    '退款',
    '美团平台商户-退款',
    '收入',
    '数码科技',
    '医疗健康',
    '二手闲置',
  ]
  for (const name of coloredExisting) {
    assert.notEqual(getCategoryPillClass(name), 'tag-cat', `${name} 不应退化为灰色`)
  }
  assert.equal(getCategoryPillClass('商户消费'), 'cat-shopping')
  assert.equal(getCategoryPillClass('文化休闲'), 'cat-culture')
  assert.equal(getCategoryPillClass('收入'), 'cat-finance')
  assert.equal(getCategoryPillClass('群收款'), 'cat-transfer')

  // 自定义未知新分类应稳定哈希到彩色扩展类，且两次调用一致
  const customA1 = getCategoryPillClass('房租水电网')
  const customA2 = getCategoryPillClass('房租水电网')
  assert.equal(customA1, customA2)
  assert.match(customA1, /^cat-ext-\d+$/)
})

test('resolveBillLayoutMode 按容器净宽与字体缩放自动切换单/双行并带迟滞防抖', () => {
  // 1440px 展开侧栏 (~1149px) 及 1366px 收起侧栏 (~1248px) 均保持单行
  assert.equal(resolveBillLayoutMode({ containerWidth: 1149, fontScale: 1, currentMode: 'single' }), 'single')
  assert.equal(resolveBillLayoutMode({ containerWidth: 1149, fontScale: 1, currentMode: 'double' }), 'single')
  assert.equal(resolveBillLayoutMode({ containerWidth: 1248, fontScale: 1, currentMode: 'double' }), 'single')

  // 1366px 展开侧栏 (1080px)、1100px 窄屏 (814px) 及 1.25x 大字体下切换双行
  assert.equal(resolveBillLayoutMode({ containerWidth: 1080, fontScale: 1, currentMode: 'single' }), 'double')
  assert.equal(resolveBillLayoutMode({ containerWidth: 814, fontScale: 1, currentMode: 'single' }), 'double')
  assert.equal(resolveBillLayoutMode({ containerWidth: 1200, fontScale: 1.25, currentMode: 'single' }), 'double')

  // 迟滞区间 (1110 ~ 1135) 内维持当前模式，避免临界抖动
  assert.equal(resolveBillLayoutMode({ containerWidth: 1122, fontScale: 1, currentMode: 'single' }), 'single')
  assert.equal(resolveBillLayoutMode({ containerWidth: 1122, fontScale: 1, currentMode: 'double' }), 'double')
})

test('createDebouncedTask 支持防抖合并及取消', async () => {
  let count = 0
  const task = createDebouncedTask(() => {
    count += 1
  }, 40)

  task.trigger()
  task.trigger()
  assert.equal(task.isPending(), true)
  await new Promise((r) => setTimeout(r, 70))
  assert.equal(count, 1)
  assert.equal(task.isPending(), false)

  task.trigger()
  task.cancel()
  await new Promise((r) => setTimeout(r, 70))
  assert.equal(count, 1)
})

test('shouldShowCategoryTooltip 按单双行模式区分悬浮全称阈值', () => {
  // 大屏单行模式：5 字以内不打扰，6 字及以上开启悬浮全称
  assert.equal(shouldShowCategoryTooltip('', 'single'), false)
  assert.equal(shouldShowCategoryTooltip('餐饮美食', 'single'), false)
  assert.equal(shouldShowCategoryTooltip('扫二维码付款', 'single'), false)
  assert.equal(shouldShowCategoryTooltip('美团平台商户-退款', 'single'), true)

  // 小屏双行模式：常规长分类通过胶囊内双行完整展现，超 2 行容量才开启悬浮兜底
  assert.equal(shouldShowCategoryTooltip('美团平台商户-退款', 'double'), false)
  assert.equal(shouldShowCategoryTooltip('房租物业水电代扣总账', 'double'), false)
  assert.equal(shouldShowCategoryTooltip('超级无敌长自定义业务测试分类名称', 'double'), true)
})

test('mergeSelectableOptions 保留自定义银行卡与状态且自动去重及过滤占位斜杠', () => {
  const withCard = mergeSelectableOptions(BILL_PAYMENT_PRESETS, '农业银行储蓄卡(6276)')
  assert.equal(withCard[0], '农业银行储蓄卡(6276)')
  assert.ok(withCard.includes('零钱'))

  const withExistingPreset = mergeSelectableOptions(BILL_STATUS_PRESETS, '支付成功')
  assert.equal(withExistingPreset.filter((x) => x === '支付成功').length, 1)

  const withSlash = mergeSelectableOptions(BILL_PAYMENT_PRESETS, '/')
  assert.equal(withSlash.includes('/'), false)
})

test('formatBillDateTimeInput 与 buildBillSavePayload 支持日期双向稳定转换并剔除冗余字段', () => {
  const nowSample = new Date(2026, 11, 20, 17, 5, 9)
  const inputText = formatBillDateTimeInput(nowSample)
  assert.equal(inputText, '2026-12-20 17:05:09')

  const iso = toIsoDateTimeForApi(inputText)
  assert.ok(typeof iso === 'string' && iso.endsWith('Z'))
  assert.equal(formatBillDateTimeInput(iso), '2026-12-20 17:05:09')

  const payload = buildBillSavePayload({
    id: 105,
    userId: 1,
    type: '支出',
    category: '商户消费',
    payee: ' 美团平台商户 ',
    detail: '双人餐',
    payment: '农业银行储蓄卡(6276)',
    amount: '28.50',
    status: '支付成功',
    comment: ' 已核销 ',
    time: '2026-12-20 17:05:09',
    keyword: '无关筛选字段',
    rawPayee: '原始商户',
  })
  assert.equal(payload.id, 105)
  assert.equal(payload.payee, '美团平台商户')
  assert.equal(payload.comment, '已核销')
  assert.equal(payload.time, iso)
  assert.equal('keyword' in payload, false)
  assert.equal('rawPayee' in payload, false)
})

test('extractCleanPaymentsFromHistory 拆解组合优惠拼串并剔除噪点保留银行卡', () => {
  assert.deepEqual(extractCleanPaymentsFromHistory('/'), [])
  assert.deepEqual(extractCleanPaymentsFromHistory('余额宝&碰一下餐饮立减优惠'), ['余额宝'])
  assert.deepEqual(
    extractCleanPaymentsFromHistory('农业银行储蓄卡(1078)&余额宝&红包'),
    ['农业银行储蓄卡(1078)', '余额宝']
  )
})

test('groupBillPaymentOptions 并入已导入带尾号银行卡并按总平台分组排序', () => {
  const dbHistory = [
    '农业银行储蓄卡(6276)',
    '工商银行储蓄卡(9525)',
    '农业银行储蓄卡(1078)&余额宝&红包',
    '账户余额',
    '余额宝&碰一下餐饮立减优惠',
    '/',
  ]
  const groups = groupBillPaymentOptions(dbHistory, '招商银行储蓄卡(8888)')
  assert.deepEqual(groups.map((g) => g.label), ['微信', '支付宝', '银行卡', '其他渠道'])

  const wechat = groups.find((g) => g.key === 'wechat')
  assert.deepEqual(wechat.options, ['微信支付', '零钱', '零钱通'])

  const alipay = groups.find((g) => g.key === 'alipay')
  assert.deepEqual(alipay.options, ['支付宝', '账户余额', '余额宝', '花呗'])

  const bank = groups.find((g) => g.key === 'bank')
  assert.equal(bank.options[0], '银行卡支付')
  assert.ok(bank.options.includes('农业银行储蓄卡(1078)'))
  assert.ok(bank.options.includes('农业银行储蓄卡(6276)'))
  assert.ok(bank.options.includes('工商银行储蓄卡(9525)'))
  assert.ok(bank.options.includes('招商银行储蓄卡(8888)'))
  // 同一银行的多张卡号相邻排列
  const idx1078 = bank.options.indexOf('农业银行储蓄卡(1078)')
  const idx6276 = bank.options.indexOf('农业银行储蓄卡(6276)')
  assert.equal(Math.abs(idx6276 - idx1078), 1)

  const other = groups.find((g) => g.key === 'other')
  assert.deepEqual(other.options, ['PayPal', '现金支付'])
  assert.equal(resolvePaymentPlatformKey('账户余额'), 'alipay')
})
