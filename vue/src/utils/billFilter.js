/**
 * 账单筛选与日期范围校验工具函数。
 * 保持纯函数设计，供 Bill.vue 与单元测试共用。
 */

const STRICT_YMD_RE = /^(\d{4})-(\d{2})-(\d{2})$/
const NEUTRAL_GRAY_CATEGORIES = new Set(['其他', '其它', '未分类', '未知', '扫二维码付款'])
const EXTENDED_CATEGORY_CLASSES = [
  'cat-ext-0',
  'cat-ext-1',
  'cat-ext-2',
  'cat-ext-3',
  'cat-ext-4',
  'cat-ext-5',
  'cat-ext-6',
  'cat-ext-7',
]

const SEMANTIC_CATEGORY_RULES = [
  { pattern: /数码|技术|云端|订阅|科技|软件/, className: 'cat-tech' },
  { pattern: /文化|休闲|娱乐|游戏|影音|电影|旅游|运动/, className: 'cat-culture' },
  { pattern: /餐饮|美食|小吃|外卖|咖啡|奶茶|食品|果蔬|生鲜/, className: 'cat-food' },
  { pattern: /交通|出行|打车|地铁|公交|加油|通行费|停车|火车|机票/, className: 'cat-transport' },
  { pattern: /医疗|健康|保险|药/, className: 'cat-health' },
  { pattern: /生活|缴费|服务|电费|水费|燃气|物业|话费|宽带/, className: 'cat-utility' },
  { pattern: /退款|退还|待确认/, className: 'cat-refund' },
  { pattern: /红包|转账|群收款|礼金/, className: 'cat-transfer' },
  { pattern: /理财|投资|薪资|报酬|奖金|收益|利息|工资|副业|外快|补贴|奖励|^收入$/, className: 'cat-finance' },
  { pattern: /二手|闲置|转卖|回收/, className: 'cat-secondhand' },
  { pattern: /商户消费|购物|百货|超市|服饰|日用/, className: 'cat-shopping' },
]

/**
 * 根据分类名称计算胶囊样式类名：
 * 仅空值、其他/未分类与泛渠道“扫二维码付款”保留中性灰，
 * 已知分类命中语义色板，其余未知或新增自定义分类按确定性哈希稳定上色。
 * @param {string} catName 分类名称
 * @returns {string} 样式类名
 */
export function getCategoryPillClass(catName) {
  const name = String(catName || '').trim()
  if (!name || NEUTRAL_GRAY_CATEGORIES.has(name)) {
    return 'tag-cat'
  }
  for (const rule of SEMANTIC_CATEGORY_RULES) {
    if (rule.pattern.test(name)) {
      return rule.className
    }
  }
  let hash = 2166136261
  for (let i = 0; i < name.length; i += 1) {
    hash ^= name.charCodeAt(i)
    hash = Math.imul(hash, 16777619)
  }
  return EXTENDED_CATEGORY_CLASSES[(hash >>> 0) % EXTENDED_CATEGORY_CLASSES.length]
}

/**
 * 计算中英文混合分类标签的视觉长度（全角字符记 2 单位，ASCII 记 1 单位）。
 * @param {string} catName 分类名称
 * @returns {number}
 */
export function measureCategoryVisualUnits(catName) {
  const name = String(catName || '').trim()
  let units = 0
  for (const ch of name) {
    units += ch.charCodeAt(0) > 0xff ? 2 : 1
  }
  return units
}

/**
 * 判断表格分类胶囊是否启用完整名称悬浮提示：
 * - 单行模式（大屏）：超过 6 个汉字宽度（> 12 单位，即越过“扫二维码付款”宽度）存在省略风险，开启悬浮看全称
 * - 双行模式（小屏）：支持胶囊内部折两行完整展示，仅超出两行容量（> 22 单位）时启用兜底提示
 * @param {string} catName 分类名称
 * @param {'single'|'double'} [layoutMode='single'] 当前布局模式
 * @returns {boolean}
 */
export function shouldShowCategoryTooltip(catName, layoutMode = 'single') {
  const units = measureCategoryVisualUnits(catName)
  if (units === 0) return false
  return layoutMode === 'double' ? units > 22 : units > 12
}

/**
 * 基于表格容器实际净宽与全局字体缩放倍率自动决策单行/双行布局模式（带迟滞防抖阈值）。
 * @param {Object} options 参数
 * @param {number} options.containerWidth 表格容器实测宽度(px)
 * @param {number} [options.fontScale=1] 当前全局字体缩放倍率
 * @param {'single'|'double'} [options.currentMode='single'] 当前模式
 * @returns {'single'|'double'} 目标模式
 */
export function resolveBillLayoutMode({
  containerWidth,
  fontScale = 1,
  currentMode = 'single',
} = {}) {
  if (!Number.isFinite(containerWidth) || containerWidth <= 0) {
    return currentMode === 'double' ? 'double' : 'single'
  }
  const safeScale = Number.isFinite(fontScale) && fontScale > 0 ? fontScale : 1
  const effectiveWidth = containerWidth / safeScale
  if (currentMode === 'double') {
    return effectiveWidth >= 1135 ? 'single' : 'double'
  }
  return effectiveWidth < 1110 ? 'double' : 'single'
}

/**
 * 创建可取消的防抖调度器（用于分类/日期选择后 3s 自动查询与重置时立即取消）。
 * @param {Function} fn 回调函数
 * @param {number} [delayMs=3000] 延迟毫秒数
 */
export function createDebouncedTask(fn, delayMs = 3000) {
  let timerId = null
  const cancel = () => {
    if (timerId !== null) {
      clearTimeout(timerId)
      timerId = null
    }
  }
  const trigger = (...args) => {
    cancel()
    timerId = setTimeout(() => {
      timerId = null
      fn(...args)
    }, delayMs)
  }
  const isPending = () => timerId !== null
  return { trigger, cancel, isPending }
}

/**
 * 将 Date 对象格式化为本地 YYYY-MM-DD 字符串。
 * @param {Date} date 日期对象
 * @returns {string} 格式化后的日期字符串
 */
export function formatDateYmd(date) {
  if (!(date instanceof Date) || Number.isNaN(date.getTime())) {
    return ''
  }
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

/**
 * 严格解析 YYYY-MM-DD 日期字符串并校验真实日历日期（拦截如 2025-02-29、2026-04-31）。
 * @param {string} dateText 日期文本
 * @returns {Date|null} 合法返回本地零点 Date，否则返回 null
 */
export function parseStrictYmdDate(dateText) {
  if (typeof dateText !== 'string') {
    return null
  }
  const trimmed = dateText.trim()
  const match = STRICT_YMD_RE.exec(trimmed)
  if (!match) {
    return null
  }
  const year = Number(match[1])
  const month = Number(match[2])
  const day = Number(match[3])
  if (month < 1 || month > 12 || day < 1 || day > 31) {
    return null
  }
  const parsed = new Date(year, month - 1, day)
  if (
    parsed.getFullYear() !== year ||
    parsed.getMonth() !== month - 1 ||
    parsed.getDate() !== day
  ) {
    return null
  }
  return parsed
}

/**
 * 判断日历面板中的单元格日期是否应禁选（晚于今天则禁选）。
 * @param {Date} cellDate 日历单元格日期
 * @param {Date} [today=new Date()] 当前日期
 * @returns {boolean} 是否禁用
 */
export function isBillDateDisabled(cellDate, today = new Date()) {
  const cellYmd = formatDateYmd(cellDate)
  const todayYmd = typeof today === 'string' ? today : formatDateYmd(today)
  if (!cellYmd || !todayYmd) {
    return false
  }
  return cellYmd > todayYmd
}

/**
 * 将数据库返回的分类列表按收支类型分为两列，各列按分类名称去重且保持相对顺序。
 * @param {Array<{id?: number|string, name?: string, type?: string}>} categories 数据库全部分类
 * @returns {{ expense: Array, income: Array }} 分组结果
 */
export function groupCategoriesByType(categories) {
  const expense = []
  const income = []
  if (!Array.isArray(categories)) {
    return { expense, income }
  }

  const seenExpense = new Set()
  const seenIncome = new Set()

  for (const item of categories) {
    if (!item || typeof item.name !== 'string') {
      continue
    }
    const name = item.name.trim()
    if (!name) {
      continue
    }
    const normalized = { ...item, name }
    if (item.type === '支出' && !seenExpense.has(name)) {
      seenExpense.add(name)
      expense.push(normalized)
    } else if (item.type === '收入' && !seenIncome.has(name)) {
      seenIncome.add(name)
      income.push(normalized)
    }
  }

  return { expense, income }
}

/**
 * 校验并规范化账单筛选时间范围，有效时自动补齐首日 00:00:00 与末日 23:59:59。
 * @param {Object} options 校验参数
 * @param {Array<string>|null|undefined} [options.modelRange] v-model 绑定的范围值
 * @param {string} [options.rawStart] 起始输入框原始文本
 * @param {string} [options.rawEnd] 结束输入框原始文本
 * @param {Date|string} [options.today] 参考“今天”日期（默认当前系统日期）
 * @returns {{ valid: boolean, message?: string, startDate?: string, endDate?: string, startTime?: string|null, endTime?: string|null }}
 */
export function validateBillDateRange({
  modelRange,
  rawStart,
  rawEnd,
  today = new Date(),
} = {}) {
  const hasRawInputs = typeof rawStart === 'string' || typeof rawEnd === 'string'
  let startStr = ''
  let endStr = ''

  if (hasRawInputs) {
    startStr = (rawStart ?? '').trim()
    endStr = (rawEnd ?? '').trim()
  } else if (Array.isArray(modelRange) && modelRange.length > 0) {
    startStr = typeof modelRange[0] === 'string' ? modelRange[0].trim() : ''
    endStr = typeof modelRange[1] === 'string' ? modelRange[1].trim() : ''
  }

  if (!startStr && !endStr) {
    return {
      valid: true,
      startDate: '',
      endDate: '',
      startTime: null,
      endTime: null,
    }
  }

  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const dateErr = {
    incomplete: { 'zh-CN': '请选择完整的开始日期和结束日期', 'en-US': 'Select both start and end dates', 'ja-JP': '開始日と終了日の両方を指定してください', 'de-DE': 'Start- und Enddatum auswählen' },
    invalid: { 'zh-CN': '请输入有效的日期（格式如 2026-12-06）', 'en-US': 'Enter a valid date (e.g. 2026-12-06)', 'ja-JP': '有効な日付を入力してください（例: 2026-12-06）', 'de-DE': 'Gültiges Datum eingeben (z. B. 2026-12-06)' },
    future: { 'zh-CN': '不能选择晚于今天的日期', 'en-US': 'Date cannot be later than today', 'ja-JP': '今日より後の日付は選択できません', 'de-DE': 'Datum darf nicht in der Zukunft liegen' },
    order: { 'zh-CN': '开始日期不能晚于结束日期', 'en-US': 'Start date cannot exceed end date', 'ja-JP': '開始日は終了日以前にしてください', 'de-DE': 'Startdatum darf nicht nach Enddatum liegen' }
  }

  if (!startStr || !endStr) {
    return {
      valid: false,
      message: dateErr.incomplete[lang],
    }
  }

  if (!parseStrictYmdDate(startStr) || !parseStrictYmdDate(endStr)) {
    return {
      valid: false,
      message: dateErr.invalid[lang],
    }
  }

  const todayYmd = typeof today === 'string' ? today.trim() : formatDateYmd(today)
  if (todayYmd && (startStr > todayYmd || endStr > todayYmd)) {
    return {
      valid: false,
      message: dateErr.future[lang],
    }
  }

  if (startStr > endStr) {
    return {
      valid: false,
      message: dateErr.order[lang],
    }
  }

  return {
    valid: true,
    startDate: startStr,
    endDate: endStr,
    startTime: `${startStr} 00:00:00`,
    endTime: `${endStr} 23:59:59`,
  }
}

/**
 * 在日历 @change 触发时校验是否发生手输无效日期（如 2026-02-30 被宽松进位为 2026-03-02），
 * 若非法则阻断查询并回滚到上一个有效日期区间。
 * @param {Object} options 参数对象
 * @param {[string, string]|null} options.pendingRaw 最近一次键盘手输的原始输入对
 * @param {Array<string>|null|undefined} options.nextModelRange 组件 @change 传入的新值
 * @param {Array<string>} [options.lastValidRange=[]] 上一次合法的区间
 * @param {boolean} [options.clearedByIcon=false] 是否通过清除按钮主动清空
 * @param {Date|string} [options.today=new Date()] 当天日期基准
 */
export function resolveDateChangeGuard({
  pendingRaw = null,
  nextModelRange = [],
  lastValidRange = [],
  clearedByIcon = false,
  today = new Date(),
} = {}) {
  const safeRollback = Array.isArray(lastValidRange) ? [...lastValidRange] : []
  const hasModelPair = Array.isArray(nextModelRange) && nextModelRange.length === 2

  if (clearedByIcon || (!hasModelPair && !pendingRaw)) {
    return {
      accepted: true,
      validRange: [],
      validation: validateBillDateRange({ modelRange: [], today }),
    }
  }

  if (pendingRaw) {
    const rawValidation = validateBillDateRange({
      rawStart: pendingRaw[0],
      rawEnd: pendingRaw[1],
      today,
    })
    if (!rawValidation.valid) {
      return {
        accepted: false,
        rollbackRange: safeRollback,
        message: rawValidation.message,
      }
    }
    if (!hasModelPair) {
      return {
        accepted: true,
        validRange: [],
        validation: rawValidation,
      }
    }
  }

  const modelValidation = validateBillDateRange({
    modelRange: nextModelRange,
    today,
  })
  if (!modelValidation.valid) {
    return {
      accepted: false,
      rollbackRange: safeRollback,
      message: modelValidation.message,
    }
  }

  return {
    accepted: true,
    validRange: modelValidation.startDate && modelValidation.endDate
      ? [modelValidation.startDate, modelValidation.endDate]
      : [],
    validation: modelValidation,
  }
}

/**
 * 构建账单分页查询与导出接口共用的请求参数，避免前后过滤口径不一致。
 * @param {Object} filters 筛选条件
 * @returns {Object} 清理后的请求参数对象
 */
export function buildBillQueryParams({
  keyword = '',
  category = '',
  type = '',
  startTime = null,
  endTime = null,
  ids = '',
} = {}) {
  const params = {}
  const trimmedKeyword = typeof keyword === 'string' ? keyword.trim() : ''
  const trimmedCategory = typeof category === 'string' ? category.trim() : ''
  const trimmedType = typeof type === 'string' ? type.trim() : ''
  const trimmedIds = typeof ids === 'string' ? ids.trim() : ''

  if (trimmedKeyword) params.keyword = trimmedKeyword
  if (trimmedCategory) params.category = trimmedCategory
  if (trimmedType) params.type = trimmedType
  if (startTime) params.start = startTime
  if (endTime) params.end = endTime
  if (trimmedIds) params.ids = trimmedIds

  return params
}

/**
 * 生成双日历范围选择器的常用快捷时间段。
 * @param {Date} [anchorToday=new Date()] 当天日期基准
 * @returns {Array<{ text: string, value: () => [Date, Date] }>}
 */
import { getLocalePrefs, normalizeLocaleCode } from './localePrefs.js'

const SHORTCUT_TEXTS = {
  today: { 'zh-CN': '今天', 'en-US': 'Today', 'ja-JP': '今日', 'de-DE': 'Heute' },
  last7: { 'zh-CN': '近 7 天', 'en-US': 'Last 7 Days', 'ja-JP': '過去7日', 'de-DE': '7 Tage' },
  thisMonth: { 'zh-CN': '本月', 'en-US': 'This Month', 'ja-JP': '今月', 'de-DE': 'Dieser Monat' },
  lastMonth: { 'zh-CN': '上月', 'en-US': 'Last Month', 'ja-JP': '先月', 'de-DE': 'Letzter Monat' },
  last3Months: { 'zh-CN': '近 3 个月', 'en-US': 'Last 3 Months', 'ja-JP': '過去3ヶ月', 'de-DE': '3 Monate' }
}

export function buildBillRangeShortcuts(anchorToday, localeOverride) {
  const lang = normalizeLocaleCode(localeOverride || getLocalePrefs().locale)
  const getTodayEnd = () => {
    const base = anchorToday instanceof Date ? new Date(anchorToday.getTime()) : new Date()
    base.setHours(23, 59, 59, 999)
    return base
  }

  return [
    {
      text: SHORTCUT_TEXTS.today[lang],
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth(), end.getDate(), 0, 0, 0, 0)
        return [start, end]
      },
    },
    {
      text: SHORTCUT_TEXTS.last7[lang],
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth(), end.getDate() - 6, 0, 0, 0, 0)
        return [start, end]
      },
    },
    {
      text: SHORTCUT_TEXTS.thisMonth[lang],
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth(), 1, 0, 0, 0, 0)
        return [start, end]
      },
    },
    {
      text: SHORTCUT_TEXTS.lastMonth[lang],
      value: () => {
        const now = getTodayEnd()
        const start = new Date(now.getFullYear(), now.getMonth() - 1, 1, 0, 0, 0, 0)
        const end = new Date(now.getFullYear(), now.getMonth(), 0, 23, 59, 59, 999)
        return [start, end]
      },
    },
    {
      text: SHORTCUT_TEXTS.last3Months[lang],
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth() - 2, 1, 0, 0, 0, 0)
        return [start, end]
      },
    },
  ]
}

export const BILL_PAYMENT_PRESETS = [
  '微信支付',
  '零钱',
  '零钱通',
  '支付宝',
  '余额宝',
  '花呗',
  '银行卡支付',
  'PayPal',
  '现金支付',
]

export const BILL_STATUS_PRESETS = [
  '支付成功',
  '已转账',
  '交易成功',
  '已到账',
  '已存入零钱',
  '已全额退款',
  '等待确认收货',
]

const PAYMENT_PLATFORM_GROUPS = [
  { key: 'wechat', label: '微信', priority: ['微信支付', '零钱', '零钱通'] },
  { key: 'alipay', label: '支付宝', priority: ['支付宝', '账户余额', '余额宝', '花呗'] },
  { key: 'bank', label: '银行卡', priority: ['银行卡支付'] },
  { key: 'other', label: '其他渠道', priority: ['PayPal', '现金支付'] },
]

const PROMO_NOISE_REGEX = /优惠|立减|红包|补贴|抵扣|随机减|积分|返现|抵用|支付券|代金券/

/**
 * 判断支付方式归属的总平台分组键（微信 -> 支付宝 -> 银行卡 -> 其他渠道）。
 * @param {string} paymentText 收付款方式文本
 * @returns {'wechat'|'alipay'|'bank'|'other'}
 */
export function resolvePaymentPlatformKey(paymentText) {
  const raw = typeof paymentText === 'string' ? paymentText.trim() : ''
  const lower = raw.toLowerCase()
  if (!raw) return 'other'
  if (raw.includes('银行') || raw.includes('储蓄卡') || raw.includes('信用卡') || raw.includes('借记卡') || raw.includes('贷记卡') || raw.includes('银联')) {
    return 'bank'
  }
  if (raw.includes('微信') || raw.includes('零钱')) {
    return 'wechat'
  }
  if (raw.includes('支付宝') || raw.includes('余额宝') || raw.includes('花呗') || raw.includes('账户余额')) {
    return 'alipay'
  }
  if (lower.includes('paypal') || raw.includes('现金')) {
    return 'other'
  }
  return 'other'
}

/**
 * 从账单历史支付方式文本中拆解可复用的干净渠道（滤除占位符与一次性营销立减拼接后缀）。
 * @param {string} rawPayment 数据库账单中的 payment 值
 * @returns {string[]}
 */
export function extractCleanPaymentsFromHistory(rawPayment) {
  const raw = typeof rawPayment === 'string' ? rawPayment.trim() : ''
  if (!raw || raw === '/' || raw === '-' || raw === '未知' || raw === '其他') {
    return []
  }
  if (!raw.includes('&')) {
    return [raw]
  }
  return raw
    .split('&')
    .map((part) => part.trim())
    .filter((part) => {
      if (!part || part === '/' || part === '-') return false
      if (PROMO_NOISE_REGEX.test(part) && !/\(\d{4}\)/.test(part)) return false
      return true
    })
}

/**
 * 将基础预设、数据库已有/导入账单的带尾号卡号及当前表单值，按总平台顺序归组并有序排列。
 * @param {string[]} [historyPayments=[]] 数据库去重返回的历史收付款方式列表
 * @param {string} [currentValue=''] 当前编辑或新建账单中的 payment 值
 * @returns {Array<{ key: string, label: string, options: string[] }>}
 */
export function groupBillPaymentOptions(historyPayments = [], currentValue = '') {
  const seen = new Set()
  const buckets = {
    wechat: [],
    alipay: [],
    bank: [],
    other: [],
  }

  const pushUnique = (raw) => {
    const val = typeof raw === 'string' ? raw.trim() : ''
    if (!val || val === '/' || val === '-' || seen.has(val)) return
    seen.add(val)
    buckets[resolvePaymentPlatformKey(val)].push(val)
  }

  // 1. 先纳入基础总平台预设
  for (const preset of BILL_PAYMENT_PRESETS) {
    pushUnique(preset)
  }

  // 2. 并入数据库已导入账单中的真实渠道（如各类带尾号银行卡），清理组合营销尾缀
  for (const item of Array.isArray(historyPayments) ? historyPayments : []) {
    for (const clean of extractCleanPaymentsFromHistory(item)) {
      pushUnique(clean)
    }
  }

  // 3. 当前正在编辑的那一笔账单值原样兜底加入（如历史某条带 & 组合串），绝不丢值
  const current = typeof currentValue === 'string' ? currentValue.trim() : ''
  if (current && current !== '/') {
    pushUnique(current)
  }

  return PAYMENT_PLATFORM_GROUPS
    .map((group) => {
      const priorityMap = new Map(group.priority.map((name, idx) => [name, idx]))
      const sorted = [...buckets[group.key]].sort((a, b) => {
        const pa = priorityMap.has(a) ? priorityMap.get(a) : Number.MAX_SAFE_INTEGER
        const pb = priorityMap.has(b) ? priorityMap.get(b) : Number.MAX_SAFE_INTEGER
        if (pa !== pb) return pa - pb
        return a.localeCompare(b, 'zh-CN', { numeric: true })
      })
      return {
        key: group.key,
        label: group.label,
        options: sorted,
      }
    })
    .filter((group) => group.options.length > 0)
}

/**
 * 合并预设选项与当前记录值（跳过空白及占位符 "/"），保证既有卡号或特殊状态不丢失。
 * @param {string[]} [presets=[]] 预设列表
 * @param {string} [currentValue=''] 当前值
 * @returns {string[]}
 */
export function mergeSelectableOptions(presets = [], currentValue = '') {
  const seen = new Set()
  const result = []
  const current = typeof currentValue === 'string' ? currentValue.trim() : ''
  if (current && current !== '/') {
    seen.add(current)
    result.push(current)
  }
  for (const item of Array.isArray(presets) ? presets : []) {
    const val = typeof item === 'string' ? item.trim() : ''
    if (!val || seen.has(val)) continue
    seen.add(val)
    result.push(val)
  }
  return result
}

const pad2 = (n) => String(n).padStart(2, '0')

/**
 * 将后端 ISO 日期、Date 对象或本地日期字符串格式化为表单回显用的 YYYY-MM-DD HH:mm:ss。
 * @param {string|Date|number} rawTime 原始时间值
 * @returns {string}
 */
export function formatBillDateTimeInput(rawTime) {
  if (!rawTime) return ''
  const parsed = rawTime instanceof Date ? rawTime : new Date(rawTime)
  if (!Number.isNaN(parsed.getTime())) {
    return `${parsed.getFullYear()}-${pad2(parsed.getMonth() + 1)}-${pad2(parsed.getDate())} ${pad2(parsed.getHours())}:${pad2(parsed.getMinutes())}:${pad2(parsed.getSeconds())}`
  }
  return ''
}

/**
 * 将表单本地时间 YYYY-MM-DD HH:mm:ss 转换为 Jackson java.util.Date 稳定兼容的 ISO-8601 字符串。
 * @param {string|Date} rawTime 表单时间值
 * @returns {string|null}
 */
export function toIsoDateTimeForApi(rawTime) {
  if (!rawTime) return null
  if (rawTime instanceof Date) {
    return Number.isNaN(rawTime.getTime()) ? null : rawTime.toISOString()
  }
  const str = String(rawTime).trim()
  if (!str) return null
  const localMatch = /^(\d{4})-(\d{2})-(\d{2})(?:[ T](\d{2}):(\d{2})(?::(\d{2}))?)?$/.exec(str)
  if (localMatch) {
    const [, y, m, d, hh = '00', mm = '00', ss = '00'] = localMatch
    const dateObj = new Date(Number(y), Number(m) - 1, Number(d), Number(hh), Number(mm), Number(ss), 0)
    return Number.isNaN(dateObj.getTime()) ? null : dateObj.toISOString()
  }
  const fallback = new Date(str)
  return Number.isNaN(fallback.getTime()) ? null : fallback.toISOString()
}

/**
 * 构造新建/更新账单接口提交载荷，确保时间转 ISO 且剔除无关筛选临时属性。
 * @param {Object} [form={}] 弹窗表单数据
 * @returns {Object}
 */
export function buildBillSavePayload(form = {}) {
  const src = form && typeof form === 'object' ? form : {}
  const payload = {
    type: src.type || '支出',
    category: typeof src.category === 'string' ? src.category.trim() : '',
    payee: typeof src.payee === 'string' ? src.payee.trim() : '',
    detail: typeof src.detail === 'string' ? src.detail.trim() : '',
    payment: typeof src.payment === 'string' ? src.payment.trim() : '',
    amount: src.amount,
    status: typeof src.status === 'string' ? src.status.trim() : '',
    comment: typeof src.comment === 'string' ? src.comment.trim() : '',
  }
  if (src.id !== undefined && src.id !== null) payload.id = src.id
  if (src.userId !== undefined && src.userId !== null) payload.userId = src.userId
  const isoTime = toIsoDateTimeForApi(src.time)
  if (isoTime) payload.time = isoTime
  return payload
}
