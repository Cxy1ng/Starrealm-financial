/**
 * 账单筛选与日期范围校验工具函数。
 * 保持纯函数设计，供 Bill.vue 与单元测试共用。
 */

const STRICT_YMD_RE = /^(\d{4})-(\d{2})-(\d{2})$/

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

  if (!startStr || !endStr) {
    return {
      valid: false,
      message: '请选择完整的开始日期和结束日期',
    }
  }

  if (!parseStrictYmdDate(startStr) || !parseStrictYmdDate(endStr)) {
    return {
      valid: false,
      message: '请输入有效的日期（格式如 2026-12-06）',
    }
  }

  const todayYmd = typeof today === 'string' ? today.trim() : formatDateYmd(today)
  if (todayYmd && (startStr > todayYmd || endStr > todayYmd)) {
    return {
      valid: false,
      message: '不能选择晚于今天的日期',
    }
  }

  if (startStr > endStr) {
    return {
      valid: false,
      message: '开始日期不能晚于结束日期',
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
export function buildBillRangeShortcuts(anchorToday) {
  const getTodayEnd = () => {
    const base = anchorToday instanceof Date ? new Date(anchorToday.getTime()) : new Date()
    base.setHours(23, 59, 59, 999)
    return base
  }

  return [
    {
      text: '今天',
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth(), end.getDate(), 0, 0, 0, 0)
        return [start, end]
      },
    },
    {
      text: '近 7 天',
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth(), end.getDate() - 6, 0, 0, 0, 0)
        return [start, end]
      },
    },
    {
      text: '本月',
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth(), 1, 0, 0, 0, 0)
        return [start, end]
      },
    },
    {
      text: '上月',
      value: () => {
        const now = getTodayEnd()
        const start = new Date(now.getFullYear(), now.getMonth() - 1, 1, 0, 0, 0, 0)
        const end = new Date(now.getFullYear(), now.getMonth(), 0, 23, 59, 59, 999)
        return [start, end]
      },
    },
    {
      text: '近 3 个月',
      value: () => {
        const end = getTodayEnd()
        const start = new Date(end.getFullYear(), end.getMonth() - 2, 1, 0, 0, 0, 0)
        return [start, end]
      },
    },
  ]
}
