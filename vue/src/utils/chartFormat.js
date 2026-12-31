import { getChartFontScale, resolveThemePreset } from './theme.js'
import {
  formatCurrencyAmount,
  getCurrencySymbol,
  getLocalePrefs,
  normalizeLocaleCode
} from './localePrefs.js'
import {
  translateAuditModule,
  translateAuditModuleShort,
  translateCategoryName,
  translateGovernanceItem,
  translatePaymentChannel,
  translateWeekday
} from '../i18n/enums.js'

export const DEFAULT_INCOME_PALETTE = [
  '#10b981',
  '#06b6d4',
  '#3b82f6',
  '#8b5cf6',
  '#f59e0b',
  '#14b8a6'
]

export const DEFAULT_EXPENSE_PALETTE = [
  '#1677ff',
  '#6366f1',
  '#ec4899',
  '#f97316',
  '#14b8a6',
  '#8b5cf6',
  '#06b6d4',
  '#f59e0b'
]

/**
 * 将数值安全格式化为本地化千分位货币文本（遵循主货币单位设置，支持显式空前缀）
 * @param {number | string} amount 金额数值
 * @param {string} [prefix] 显式货币前缀（传入 '' 时仅返回纯数字）
 * @param {{ locale?: string, currency?: string }} [options]
 * @returns {string}
 */
export function formatChartMoney(amount, prefix, options = {}) {
  const num = Number(amount)
  const safe = Number.isFinite(num) ? num : 0
  const prefs = getLocalePrefs()
  const locale = normalizeLocaleCode(options.locale || prefs.locale)
  const currency = options.currency || prefs.currency
  if (typeof prefix === 'string') {
    const absText = Math.abs(safe).toLocaleString(locale, {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    })
    return `${safe < 0 ? '-' : ''}${prefix}${absText}`
  }
  return formatCurrencyAmount(safe, {
    locale,
    currency,
    ...(typeof options.decimals === 'number' ? { decimals: options.decimals } : {})
  })
}

/**
 * 将笔数/计数安全格式化为千分位整数文本（支持多语言数量单位）
 * @param {number | string} count 数量数值
 * @param {string} [unit='笔'] 单位后缀
 * @param {string} [localeOverride]
 * @returns {string}
 */
export function formatChartCount(count, unit = '笔', localeOverride) {
  const num = Math.round(Number(count))
  const safe = Number.isFinite(num) ? num : 0
  const lang = normalizeLocaleCode(localeOverride || getLocalePrefs().locale)
  const unitMap = {
    '笔': { 'zh-CN': '笔', 'en-US': 'entries', 'ja-JP': '件', 'de-DE': 'Buchungen' },
    '条': { 'zh-CN': '条', 'en-US': 'items', 'ja-JP': '件', 'de-DE': 'Einträge' },
    '项': { 'zh-CN': '项', 'en-US': 'items', 'ja-JP': '件', 'de-DE': 'Einträge' }
  }
  const localizedUnit = unitMap[unit]?.[lang] ?? unit
  const numText = safe.toLocaleString(lang)
  return localizedUnit ? `${numText} ${localizedUnit}`.trim() : numText
}

/**
 * 格式化百分比显示文案，避免极小正数被四舍五入为 0.0%
 * @param {number} ratio 0~1 比例值
 * @returns {string}
 */
export function formatChartPercent(ratio) {
  const safe = Number.isFinite(ratio) && ratio > 0 ? ratio : 0
  const pct = safe * 100
  if (pct > 0 && pct < 0.1) return '<0.1%'
  return `${pct.toFixed(1)}%`
}

const THEME_HEATMAP_RAMPS = {
  blue: {
    dark: ['rgba(148, 163, 184, 0.11)', '#1e4e96', '#2563eb', '#38bdf8', '#7dd3fc'],
    light: ['rgba(15, 23, 42, 0.08)', '#93c5fd', '#3b82f6', '#1d4ed8', '#1e3a8a']
  },
  teal: {
    dark: ['rgba(148, 163, 184, 0.11)', '#11695e', '#0d9488', '#10b981', '#5eead4'],
    light: ['rgba(15, 23, 42, 0.08)', '#5eead4', '#14b8a6', '#0f766e', '#115e59']
  },
  violet: {
    dark: ['rgba(148, 163, 184, 0.11)', '#5b21b6', '#7c3aed', '#a855f7', '#e879f9'],
    light: ['rgba(15, 23, 42, 0.08)', '#c4b5fd', '#8b5cf6', '#6d28d9', '#4c1d95']
  },
  amber: {
    dark: ['rgba(148, 163, 184, 0.11)', '#92400e', '#d97706', '#f59e0b', '#fde047'],
    light: ['rgba(15, 23, 42, 0.08)', '#fcd34d', '#f59e0b', '#d97706', '#92400e']
  }
}

const THEME_MATRIX_RAMPS = {
  blue: {
    dark: ['rgba(15, 23, 42, 0.5)', '#123163', '#1d55b0', '#0ea5e9'],
    light: ['#f1f5f9', '#dbeafe', '#93c5fd', '#3b82f6']
  },
  teal: {
    dark: ['rgba(10, 26, 24, 0.55)', '#0d453d', '#0f766e', '#10b981'],
    light: ['#f0f7f5', '#ccfbf1', '#5eead4', '#0d9488']
  },
  violet: {
    dark: ['rgba(22, 15, 41, 0.55)', '#381b6e', '#6d28d9', '#a855f7'],
    light: ['#f5f3ff', '#ede9fe', '#c4b5fd', '#7c3aed']
  },
  amber: {
    dark: ['rgba(28, 20, 10, 0.55)', '#573109', '#a14f0b', '#d97706'],
    light: ['#fdf8ef', '#fef3c7', '#fcd34d', '#d97706']
  }
}

/**
 * 解析当前主题对应的 5 阶类 GitHub 热力图渐变色阶 [level0 .. level4]
 */
export function resolveThemeHeatmapScale(themeKey, isDark = false) {
  const key = THEME_HEATMAP_RAMPS[themeKey] ? themeKey : 'blue'
  return isDark ? [...THEME_HEATMAP_RAMPS[key].dark] : [...THEME_HEATMAP_RAMPS[key].light]
}

/**
 * 解析当前主题对应的 Matrix 热力矩阵连续渐变色阶（兼顾格内文字对比度）
 */
export function resolveThemeMatrixScale(themeKey, isDark = false) {
  const key = THEME_MATRIX_RAMPS[themeKey] ? themeKey : 'blue'
  return isDark ? [...THEME_MATRIX_RAMPS[key].dark] : [...THEME_MATRIX_RAMPS[key].light]
}

/**
 * 依据当前明暗状态与主题预设解析 ECharts 通用画布令牌
 * @param {boolean} isDark 是否为暗黑模式
 * @param {number} [fontScaleOverride] 可选字体缩放覆写（用于单测无 DOM 环境）
 * @param {string} [themeKeyOverride] 可选主题键覆写（用于单测验证多主题渐变）
 * @returns {Record<string, any>}
 */
export function resolveChartThemeTokens(isDark, fontScaleOverride = null, themeKeyOverride = null) {
  const preset = resolveThemePreset(themeKeyOverride || undefined)
  const scale = Number.isFinite(fontScaleOverride) && fontScaleOverride > 0
    ? fontScaleOverride
    : getChartFontScale()
  const dark = Boolean(isDark)
  const themeKey = themeKeyOverride || preset.key

  return {
    isDark: dark,
    themeKey,
    fontScale: scale,
    primary: dark ? (preset.darkTextPrimary || preset.darkPrimary) : preset.primary,
    secondary: preset.secondary,
    text: dark ? '#f1f5f9' : '#0f172a',
    subText: dark ? '#94a3b8' : '#64748b',
    gridLine: dark ? 'rgba(148, 163, 184, 0.14)' : 'rgba(100, 116, 139, 0.16)',
    cellBorder: dark ? '#1e293b' : '#cbd5e1',
    matrixOuterBorder: dark ? 'rgba(148, 163, 184, 0.12)' : 'rgba(100, 116, 139, 0.2)',
    matrixBorderColor: dark ? 'rgba(148, 163, 184, 0.08)' : 'rgba(148, 163, 184, 0.18)',
    matrixDividerColor: dark ? 'rgba(148, 163, 184, 0.16)' : 'rgba(100, 116, 139, 0.22)',
    matrixHeaderBg: dark ? 'rgba(255, 255, 255, 0.025)' : 'rgba(15, 23, 42, 0.025)',
    matrixCellGapColor: dark ? preset.tableRowDark : preset.tableRowLight,
    heatmapRamp: resolveThemeHeatmapScale(themeKey, dark),
    matrixRamp: resolveThemeMatrixScale(themeKey, dark),
    tooltipBg: dark ? 'rgba(15, 23, 42, 0.94)' : 'rgba(255, 255, 255, 0.96)',
    tooltipBorder: dark ? 'rgba(148, 163, 184, 0.25)' : 'rgba(203, 213, 225, 0.9)',
    cardBg: dark ? preset.tableRowDark : preset.tableRowLight
  }
}

/**
 * 构建统一柔和边框样式的 ECharts 6 Matrix 坐标系基础配置
 */
function buildMatrixThemeFrame({
  top = 10,
  bottom = 44,
  xData = [],
  yData = [],
  yLevelSize = 80,
  yLabelSize = 11,
  cornerLabel = '',
  tokens
}) {
  const outerBorder = tokens.matrixOuterBorder || (tokens.isDark ? 'rgba(148, 163, 184, 0.12)' : 'rgba(100, 116, 139, 0.2)')
  const cellBorder = tokens.matrixBorderColor || (tokens.isDark ? 'rgba(148, 163, 184, 0.08)' : 'rgba(148, 163, 184, 0.18)')
  const dividerColor = tokens.matrixDividerColor || outerBorder
  const headerBg = tokens.matrixHeaderBg || (tokens.isDark ? 'rgba(255, 255, 255, 0.025)' : 'rgba(15, 23, 42, 0.025)')

  return {
    top,
    left: 12,
    right: 12,
    bottom,
    backgroundStyle: {
      color: 'transparent',
      borderColor: outerBorder,
      borderWidth: 1
    },
    x: {
      data: xData,
      itemStyle: {
        color: headerBg,
        borderColor: cellBorder,
        borderWidth: 0.75
      },
      dividerLineStyle: {
        color: dividerColor,
        width: 1
      },
      label: { color: tokens.subText, fontSize: Math.round(10.5 * tokens.fontScale) }
    },
    y: {
      data: yData,
      levelSize: yLevelSize,
      itemStyle: {
        color: headerBg,
        borderColor: cellBorder,
        borderWidth: 0.75
      },
      dividerLineStyle: {
        color: dividerColor,
        width: 1
      },
      label: {
        color: tokens.subText,
        fontSize: Math.round(yLabelSize * tokens.fontScale),
        overflow: 'truncate'
      }
    },
    body: {
      itemStyle: {
        color: 'transparent',
        borderColor: cellBorder,
        borderWidth: 0.75
      }
    },
    corner: {
      data: [{ coord: [-1, -1], value: cornerLabel }],
      itemStyle: {
        color: headerBg,
        borderColor: cellBorder,
        borderWidth: 0.75
      },
      label: { color: tokens.subText, fontSize: Math.round(10 * tokens.fontScale) }
    }
  }
}

const HEATMAP_SHORT_MONTHS = {
  'zh-CN': ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月'],
  'ja-JP': ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月'],
  'en-US': ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'],
  'de-DE': ['Jan', 'Feb', 'Mär', 'Apr', 'Mai', 'Jun', 'Jul', 'Aug', 'Sep', 'Okt', 'Nov', 'Dez']
}

/**
 * 构建个人中心近 180 天「类 GitHub 活跃贡献网格」纯数据结构
 */
export function buildProfileActivityHeatmap(calendarDays = [], rangeStart = '', rangeEnd = '', localeOverride) {
  const lang = normalizeLocaleCode(localeOverride || getLocalePrefs().locale)
  const monthNames = HEATMAP_SHORT_MONTHS[lang] || HEATMAP_SHORT_MONTHS['zh-CN']
  const dayLookup = new Map()
  let maxDayTotal = 0
  let activeDays = 0
  let totalActivities = 0

  const validDays = (Array.isArray(calendarDays) ? calendarDays : []).filter((d) => d && d.date)
  for (const d of validDays) {
    const total = Number(d.total) || 0
    if (total > 0) {
      activeDays += 1
      totalActivities += total
      if (total > maxDayTotal) maxDayTotal = total
    }
    dayLookup.set(d.date, {
      date: d.date,
      total,
      billCount: Number(d.billCount) || 0,
      planCount: Number(d.planCount) || 0,
      blogCount: Number(d.blogCount) || 0
    })
  }

  const parseYmdLocal = (ymd) => {
    const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(ymd || '').trim())
    if (!m) return null
    return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]))
  }
  const formatYmdLocal = (dt) => {
    const y = dt.getFullYear()
    const mo = String(dt.getMonth() + 1).padStart(2, '0')
    const da = String(dt.getDate()).padStart(2, '0')
    return `${y}-${mo}-${da}`
  }

  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const rawEnd = parseYmdLocal(rangeEnd) || (validDays.length ? parseYmdLocal(validDays[validDays.length - 1].date) : null) || today
  const fallbackStart = new Date(rawEnd.getTime())
  fallbackStart.setDate(fallbackStart.getDate() - 179)
  const rawStart = parseYmdLocal(rangeStart) || (validDays.length ? parseYmdLocal(validDays[0].date) : null) || fallbackStart

  const startMs = rawStart.getTime()
  const endMs = rawEnd.getTime()

  // 向前对齐到周日，形成标准 7 行周列点阵
  const startGridSunday = new Date(rawStart.getTime())
  startGridSunday.setDate(startGridSunday.getDate() - startGridSunday.getDay())
  const totalSpanDays = Math.max(7, Math.round((endMs - startGridSunday.getTime()) / 86400000) + 1)
  const totalWeeks = Math.ceil(totalSpanDays / 7)

  const resolveLevel = (total) => {
    if (total <= 0) return 0
    if (maxDayTotal <= 4) return Math.min(4, total)
    return Math.min(4, Math.max(1, Math.ceil((total / maxDayTotal) * 4)))
  }

  const weeks = []
  const monthLabels = []
  let lastMonthLabeled = -1

  for (let w = 0; w < totalWeeks; w++) {
    const col = []
    let monthHeader = ''
    for (let d = 0; d < 7; d++) {
      const cellDate = new Date(startGridSunday.getTime())
      cellDate.setDate(cellDate.getDate() + w * 7 + d)
      const ms = cellDate.getTime()
      const inRange = ms >= startMs && ms <= endMs
      const dateStr = formatYmdLocal(cellDate)
      const rec = dayLookup.get(dateStr) || { date: dateStr, total: 0, billCount: 0, planCount: 0, blogCount: 0 }

      if (inRange && d === 0 && cellDate.getMonth() !== lastMonthLabeled) {
        if (w === 0 || cellDate.getDate() <= 7) {
          monthHeader = monthNames[cellDate.getMonth()] || `${cellDate.getMonth() + 1}`
          lastMonthLabeled = cellDate.getMonth()
        }
      } else if (inRange && w === 0 && lastMonthLabeled === -1 && cellDate.getDate() <= 14) {
        monthHeader = monthNames[cellDate.getMonth()] || `${cellDate.getMonth() + 1}`
        lastMonthLabeled = cellDate.getMonth()
      }

      col.push({
        date: dateStr,
        inRange,
        total: inRange ? rec.total : 0,
        billCount: inRange ? rec.billCount : 0,
        planCount: inRange ? rec.planCount : 0,
        blogCount: inRange ? rec.blogCount : 0,
        level: inRange ? resolveLevel(rec.total) : 0
      })
    }
    monthLabels.push(monthHeader)
    weeks.push(col)
  }

  return {
    weeks,
    monthLabels,
    activeDays,
    totalActivities,
    maxDayTotal,
    rangeStart: formatYmdLocal(rawStart),
    rangeEnd: formatYmdLocal(rawEnd)
  }
}

/**
 * 归一化并降序排列环形图维度条目
 * @param {Array<Record<string, any>>} rawList 原始数据数组
 * @param {object} [options]
 * @param {string[]} [options.palette] 调色板
 * @param {string} [options.labelKey='category'] 名称字段键
 * @param {string} [options.valueKey='amount'] 数值字段键
 * @returns {{ total: number, items: Array<{ index: number, name: string, value: number, pct: number, pctText: string, color: string }> }}
 */
export function normalizeDonutItems(rawList, options = {}) {
  const palette = Array.isArray(options.palette) && options.palette.length > 0
    ? options.palette
    : DEFAULT_EXPENSE_PALETTE
  const labelKey = options.labelKey || 'category'
  const valueKey = options.valueKey || 'amount'

  const merged = new Map()
  for (const row of Array.isArray(rawList) ? rawList : []) {
    if (!row || typeof row !== 'object') continue
    const rawName = row[labelKey] ?? row.name ?? row.category ?? ''
    const name = String(rawName).trim()
    const rawVal = Number(row[valueKey] ?? row.value ?? row.amount ?? 0)
    if (!name || !Number.isFinite(rawVal) || rawVal <= 0) continue
    merged.set(name, (merged.get(name) || 0) + rawVal)
  }

  const sorted = Array.from(merged.entries())
    .map(([name, value]) => ({ name, value }))
    .sort((a, b) => b.value - a.value || a.name.localeCompare(b.name, 'zh-CN'))

  const total = sorted.reduce((acc, item) => acc + item.value, 0)
  const safeTotal = total > 0 ? total : 1

  const items = sorted.map((item, index) => {
    const pct = item.value / safeTotal
    return {
      index,
      name: item.name,
      value: item.value,
      pct,
      pctText: formatChartPercent(pct),
      color: palette[index % palette.length]
    }
  })

  return { total, items }
}

/**
 * 计算环形图中心 Hub 动态读数（支持金额与笔数两种口径）
 * @param {{ total: number, items: Array<{ name: string, value: number, pctText: string, color: string }> }} normalized
 * @param {number | null | undefined} activeIndex 当前激活扇区索引
 * @param {object} [options]
 * @returns {{ label: string, valueText: string, subText: string, accentColor: string | null, isEmpty: boolean }}
 */
export function resolveDonutCenterReadout(normalized, activeIndex, options = {}) {
  const lang = normalizeLocaleCode(options.locale || getLocalePrefs().locale)
  const defaultSummary = { 'zh-CN': '总计', 'en-US': 'Total', 'ja-JP': '合計', 'de-DE': 'Gesamt' }[lang]
  const defaultEmptyTitle = { 'zh-CN': '暂无数据', 'en-US': 'No Data', 'ja-JP': 'データなし', 'de-DE': 'Keine Daten' }[lang]
  const defaultEmptyHint = { 'zh-CN': '记入账单后自动统计', 'en-US': 'Auto-tracked from bills', 'ja-JP': '明細登録で自動集計', 'de-DE': 'Automatisch aus Buchungen' }[lang]

  const summaryLabel = options.summaryLabel || defaultSummary
  const emptyTitle = options.emptyTitle || defaultEmptyTitle
  const emptyHint = options.emptyHint || defaultEmptyHint
  const valueType = options.valueType === 'count' ? 'count' : 'money'
  const unitLabel = options.unitLabel || '笔'
  const fmt = (val) => (valueType === 'count' ? formatChartCount(val, unitLabel, lang) : formatChartMoney(val, undefined, { locale: lang }))

  const items = Array.isArray(normalized?.items) ? normalized.items : []
  const total = Number(normalized?.total) || 0

  if (items.length === 0 || total <= 0) {
    return {
      label: emptyTitle,
      valueText: fmt(0),
      subText: emptyHint,
      accentColor: null,
      isEmpty: true
    }
  }

  const idx = Number.isInteger(activeIndex) ? activeIndex : -1
  if (idx >= 0 && idx < items.length) {
    const focused = items[idx]
    const ratioText = {
      'zh-CN': `占比 ${focused.pctText}`,
      'en-US': `Share ${focused.pctText}`,
      'ja-JP': `割合 ${focused.pctText}`,
      'de-DE': `Anteil ${focused.pctText}`
    }[lang]
    return {
      label: focused.name,
      valueText: fmt(focused.value),
      subText: ratioText,
      accentColor: focused.color,
      isEmpty: false
    }
  }

  const countText = {
    'zh-CN': `共 ${items.length} 项`,
    'en-US': `${items.length} items`,
    'ja-JP': `全 ${items.length} 件`,
    'de-DE': `${items.length} Einträge`
  }[lang]

  return {
    label: summaryLabel,
    valueText: fmt(total),
    subText: countText,
    accentColor: null,
    isEmpty: false
  }
}

/**
 * 构建适用于 ECharts 6 PieChart 的现代圆角环形图配置
 * @param {object} params
 * @returns {Record<string, any>}
 */
export function buildModernDonutOption({
  items = [],
  isDark = false,
  fontScale = 1,
  valueType = 'money',
  unitLabel = '笔'
} = {}) {
  const safeScale = Number.isFinite(fontScale) && fontScale > 0 ? fontScale : 1
  const hasMulti = items.length > 1
  const fmt = (val) => (valueType === 'count' ? formatChartCount(val, unitLabel) : formatChartMoney(val))

  return {
    backgroundColor: 'transparent',
    animationDuration: 420,
    animationEasing: 'cubicOut',
    tooltip: {
      trigger: 'item',
      confine: true,
      backgroundColor: isDark ? 'rgba(15, 23, 42, 0.94)' : 'rgba(255, 255, 255, 0.96)',
      borderColor: isDark ? 'rgba(148, 163, 184, 0.24)' : 'rgba(203, 213, 225, 0.9)',
      borderWidth: 1,
      padding: [8, 12],
      textStyle: {
        color: isDark ? '#f1f5f9' : '#0f172a',
        fontSize: Math.round(12.5 * safeScale)
      },
      formatter: (param) => {
        if (!param || param.value == null) return ''
        return `<div style="font-weight:600;margin-bottom:2px;">${param.name}</div>` +
          `<div style="font-variant-numeric:tabular-nums;">${fmt(param.value)} <span style="opacity:.72;">(${param.percent}%)</span></div>`
      }
    },
    series: [
      {
        type: 'pie',
        radius: ['66%', '90%'],
        center: ['50%', '50%'],
        avoidLabelOverlap: false,
        padAngle: hasMulti ? 2.5 : 0,
        showEmptyCircle: true,
        emptyCircleStyle: {
          color: isDark ? 'rgba(148, 163, 184, 0.14)' : 'rgba(148, 163, 184, 0.22)',
          borderColor: isDark ? 'rgba(255, 255, 255, 0.08)' : 'rgba(148, 163, 184, 0.28)',
          borderWidth: 1
        },
        itemStyle: {
          borderRadius: 6
        },
        emphasis: {
          scale: true,
          scaleSize: 5
        },
        label: { show: false },
        labelLine: { show: false },
        data: items.map((item) => ({
          name: item.name,
          value: item.value,
          itemStyle: {
            color: item.color
          }
        }))
      }
    ]
  }
}

/**
 * 构建用户「收支趋势与异常峰值折断轴」配置（ECharts 6 yAxis.breaks）
 */
export function buildBrokenTrendOption({
  dates = [],
  income = [],
  expense = [],
  net = [],
  breakSuggestion = null,
  tokens
} = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const sym = getCurrencySymbol()
  const useBreak = Boolean(breakSuggestion?.enabled)
  const yAxisOption = {
    type: 'value',
    axisLabel: {
      color: tokens.subText,
      fontSize: Math.round(11 * tokens.fontScale),
      formatter: (v) => `${sym}${v}`
    },
    splitLine: { lineStyle: { color: tokens.gridLine } }
  }

  if (useBreak) {
    yAxisOption.breaks = [{ start: Number(breakSuggestion.start), end: Number(breakSuggestion.end), gap: '12%' }]
    yAxisOption.breakArea = {
      show: true,
      zigzagAmplitude: 4,
      zigzagMinSpan: 12,
      zigzagMaxSpan: 24,
      expandOnClick: true,
      itemStyle: {
        color: tokens.isDark ? 'rgba(148, 163, 184, 0.08)' : 'rgba(148, 163, 184, 0.14)',
        borderColor: tokens.primary,
        borderWidth: 1,
        borderType: 'dashed'
      }
    }
  }

  return {
    backgroundColor: 'transparent',
    animationDuration: 360,
    animationEasing: 'cubicOut',
    tooltip: {
      trigger: 'axis',
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) }
    },
    legend: {
      top: 0,
      textStyle: { color: tokens.subText, fontSize: Math.round(12 * tokens.fontScale) }
    },
    grid: { left: 62, right: 20, top: 44, bottom: dates.length > 16 ? 48 : 28 },
    dataZoom: dates.length > 16 ? [
      { type: 'inside', start: 0, end: 100 },
      { type: 'slider', height: 16, bottom: 6, borderColor: tokens.gridLine, textStyle: { color: tokens.subText } }
    ] : undefined,
    xAxis: {
      type: 'category',
      data: dates,
      axisLabel: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
      axisLine: { lineStyle: { color: tokens.gridLine } }
    },
    yAxis: yAxisOption,
    series: [
      { name: { 'zh-CN': '收入', 'en-US': 'Income', 'ja-JP': '収入', 'de-DE': 'Einnahmen' }[lang], type: 'bar', barMaxWidth: 14, itemStyle: { color: '#10b981', borderRadius: [4, 4, 0, 0] }, data: income },
      { name: { 'zh-CN': '支出', 'en-US': 'Expense', 'ja-JP': '支出', 'de-DE': 'Ausgaben' }[lang], type: 'bar', barMaxWidth: 14, itemStyle: { color: tokens.primary, borderRadius: [4, 4, 0, 0] }, data: expense },
      { name: { 'zh-CN': '净结余', 'en-US': 'Net', 'ja-JP': '純収支', 'de-DE': 'Saldo' }[lang], type: 'line', smooth: true, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#f59e0b' }, lineStyle: { width: 2.4 }, data: net }
    ]
  }
}

/**
 * 构建用户「支付渠道 → 支出分类流向和弦图」配置（ECharts 6 ChordChart）
 */
export function buildChannelChordOption({ nodes = [], links = [], isNarrow = false, tokens } = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const palette = [...DEFAULT_EXPENSE_PALETTE, '#10b981', '#0ea5e9']
  const nodeKindMap = new Map()
  const coloredNodes = nodes.map((n, idx) => {
    nodeKindMap.set(n.name, n.kind)
    return {
      name: n.name,
      itemStyle: {
        color: n.kind === 'channel'
          ? ({ '微信支付': '#10b981', '支付宝': '#1677ff', '银行卡流水': '#6366f1', 'PayPal': '#06b6d4' }[n.name] || '#64748b')
          : palette[(idx + 2) % palette.length]
      }
    }
  })

  const translateChordNode = (rawName) => {
    const kind = nodeKindMap.get(rawName)
    const trimmed = String(rawName || '').trim()
    if (kind === 'channel') return translatePaymentChannel(trimmed, lang)
    return translateCategoryName(trimmed, lang)
  }
  const amountPrefix = { 'zh-CN': '金额：', 'en-US': 'Amount: ', 'ja-JP': '金額：', 'de-DE': 'Betrag: ' }[lang]

  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'item',
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) },
      formatter: (p) => (p.dataType === 'edge'
        ? `${translatePaymentChannel(String(p.data.source || '').trim(), lang)} → ${translateCategoryName(String(p.data.target || '').trim(), lang)}<br/>${amountPrefix}${formatChartMoney(p.data.value)}`
        : translateChordNode(p.name))
    },
    series: [
      {
        type: 'chord',
        center: ['50%', '50%'],
        radius: isNarrow ? ['36%', '44%'] : ['46%', '55%'],
        startAngle: 90,
        padAngle: 3,
        minAngle: 8,
        data: coloredNodes,
        links,
        label: {
          show: true,
          position: 'outside',
          rotate: 'radial',
          color: tokens.text,
          distance: isNarrow ? 6 : 9,
          fontSize: isNarrow ? 10 : Math.round(11 * tokens.fontScale),
          formatter: (p) => translateChordNode(p.name)
        },
        labelLayout: { hideOverlap: true },
        lineStyle: { color: 'source', opacity: 0.44 },
        emphasis: { focus: 'adjacency', lineStyle: { opacity: 0.88 } }
      }
    ]
  }
}

/**
 * 解析 Matrix 热力格内数字标签的前景色（避免 ECharts label.color 传入非字符串回调）
 */
function resolveMatrixCellTextColor(val, safeMax, tokens) {
  if (val <= 0) return tokens.subText
  if (!tokens.isDark && safeMax > 0 && val / safeMax >= 0.72) return '#ffffff'
  return tokens.text
}

/**
 * 构建用户「星期 × Top 支出分类消费节律矩阵」配置（ECharts 6 MatrixComponent）
 */
export function buildHabitMatrixOption({
  weekdays = [],
  categories = [],
  cells = [],
  maxAmount = 0,
  isNarrow = false,
  tokens
} = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const safeMax = Math.max(10, Math.ceil(Number(maxAmount) || 0))
  const displayWeekdays = weekdays.map((w) => translateWeekday(w, lang))
  const displayCategories = categories.map((c) => translateCategoryName(c, lang))
  const cellLookup = new Map()
  for (const c of cells) {
    const dw = translateWeekday(c.weekday, lang)
    const dc = translateCategoryName(c.category, lang)
    cellLookup.set(`${dw}::${dc}`, c)
  }

  const heatmapData = cells.map((c) => {
    const val = Number(c.amount) || 0
    return {
      value: [translateWeekday(c.weekday, lang), translateCategoryName(c.category, lang), val],
      label: { color: resolveMatrixCellTextColor(val, safeMax, tokens) }
    }
  })

  const tipLabel = { 'zh-CN': '支出：', 'en-US': 'Spend: ', 'ja-JP': '支出：', 'de-DE': 'Ausgabe: ' }[lang]
  const cornerText = isNarrow
    ? { 'zh-CN': '分类/周', 'en-US': 'Cat/Day', 'ja-JP': '分類/曜', 'de-DE': 'Kat/Tag' }[lang]
    : { 'zh-CN': '分类 / 星期', 'en-US': 'Category / Day', 'ja-JP': 'カテゴリ / 曜日', 'de-DE': 'Kategorie / Tag' }[lang]

  return {
    backgroundColor: 'transparent',
    tooltip: {
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) },
      formatter: (p) => {
        const key = `${p.value[0]}::${p.value[1]}`
        const cell = cellLookup.get(key)
        const cnt = cell ? cell.count : 0
        return `${p.value[1]} · ${p.value[0]}<br/>${tipLabel}${formatChartMoney(p.value[2])} (${formatChartCount(cnt, '笔', lang)})`
      }
    },
    visualMap: {
      min: 0,
      max: safeMax,
      orient: 'horizontal',
      left: 'center',
      bottom: 2,
      itemWidth: 11,
      itemHeight: 110,
      textStyle: { color: tokens.subText, fontSize: Math.round(10.5 * tokens.fontScale) },
      inRange: {
        color: Array.isArray(tokens.matrixRamp) && tokens.matrixRamp.length
          ? tokens.matrixRamp
          : resolveThemeMatrixScale(tokens.themeKey, tokens.isDark)
      }
    },
    matrix: buildMatrixThemeFrame({
      top: 10,
      bottom: 44,
      xData: displayWeekdays,
      yData: displayCategories,
      yLevelSize: isNarrow ? 74 : Math.round(92 * tokens.fontScale),
      yLabelSize: isNarrow ? 10 : 11,
      cornerLabel: cornerText,
      tokens
    }),
    series: [
      {
        type: 'heatmap',
        coordinateSystem: 'matrix',
        data: heatmapData,
        itemStyle: {
          borderColor: tokens.matrixCellGapColor || tokens.cardBg,
          borderWidth: 2,
          borderRadius: 4
        },
        label: {
          show: true,
          color: tokens.text,
          fontSize: Math.round(10 * tokens.fontScale),
          formatter: (p) => {
            const val = Number(p.value[2]) || 0
            if (val <= 0) return '-'
            return val >= 1000 ? `${(val / 1000).toFixed(1)}k` : `${Math.round(val)}`
          }
        }
      }
    ]
  }
}

/**
 * 构建用户「本期 vs 上期支出分类环比对照」配置
 */
export function buildCategoryComparisonOption({
  categories = [],
  current = [],
  previous = [],
  changeRates = [],
  tokens
} = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const sym = getCurrencySymbol()
  const displayCategories = categories.map((c) => translateCategoryName(c, lang))
  const changeLabel = { 'zh-CN': '环比变化：', 'en-US': 'MoM / Period Δ: ', 'ja-JP': '前期比：', 'de-DE': 'Veränderung: ' }[lang]
  const curName = { 'zh-CN': '当前周期', 'en-US': 'Current', 'ja-JP': '今期', 'de-DE': 'Aktuell' }[lang]
  const prevName = { 'zh-CN': '上一周期', 'en-US': 'Previous', 'ja-JP': '前期', 'de-DE': 'Vorperiode' }[lang]

  return {
    backgroundColor: 'transparent',
    animationDuration: 360,
    animationEasing: 'cubicOut',
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) },
      formatter: (params) => {
        if (!Array.isArray(params) || params.length === 0) return ''
        const idx = params[0].dataIndex
        const rate = changeRates[idx] ?? 0
        const sign = rate > 0 ? `+${rate}%` : `${rate}%`
        const lines = params.map((p) => `${p.marker}${p.seriesName}: ${formatChartMoney(p.value)}`)
        lines.push(`${changeLabel}${sign}`)
        return `<div style="font-weight:600;margin-bottom:4px;">${params[0].axisValue}</div>` + lines.join('<br/>')
      }
    },
    legend: {
      top: 0,
      textStyle: { color: tokens.subText, fontSize: Math.round(12 * tokens.fontScale) }
    },
    grid: { left: 56, right: 16, top: 40, bottom: 30 },
    xAxis: {
      type: 'category',
      data: displayCategories,
      axisLabel: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale), interval: 0 },
      axisLine: { lineStyle: { color: tokens.gridLine } }
    },
    yAxis: {
      type: 'value',
      axisLabel: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale), formatter: (v) => `${sym}${v}` },
      splitLine: { lineStyle: { color: tokens.gridLine } }
    },
    series: [
      { name: curName, type: 'bar', barMaxWidth: 18, itemStyle: { color: tokens.primary, borderRadius: [4, 4, 0, 0] }, data: current },
      { name: prevName, type: 'bar', barMaxWidth: 18, itemStyle: { color: tokens.isDark ? '#475569' : '#94a3b8', borderRadius: [4, 4, 0, 0] }, data: previous }
    ]
  }
}

/**
 * 构建个人中心「近 180 天全站活跃贡献日历」配置（ECharts 6 CalendarComponent）
 */
export function buildCalendarActivityOption({ rangeStart, rangeEnd, days = [], tokens } = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const dayLookup = new Map()
  let maxVal = 4
  const calData = days.map((d) => {
    const val = Number(d.total) || 0
    if (val > maxVal) maxVal = val
    dayLookup.set(d.date, d)
    return [d.date, val]
  })

  const emptyDayLabel = {
    'zh-CN': '当日暂无活跃记录',
    'en-US': 'No activity on this day',
    'ja-JP': 'この日の活動はありません',
    'de-DE': 'Keine Aktivität an diesem Tag'
  }[lang]
  const dayNameMap = {
    'zh-CN': 'ZH',
    'en-US': 'EN',
    'ja-JP': ['日', '月', '火', '水', '木', '金', '土'],
    'de-DE': ['So', 'Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa']
  }[lang]
  const monthNameMap = {
    'zh-CN': 'ZH',
    'en-US': 'EN',
    'ja-JP': ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月'],
    'de-DE': ['Jan', 'Feb', 'Mär', 'Apr', 'Mai', 'Jun', 'Jul', 'Aug', 'Sep', 'Okt', 'Nov', 'Dez']
  }[lang]

  return {
    backgroundColor: 'transparent',
    tooltip: {
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) },
      formatter: (p) => {
        const d = dayLookup.get(p.value[0])
        if (!d || d.total === 0) return `${p.value[0]}<br/>${emptyDayLabel}`
        if (lang === 'en-US') {
          return `${d.date} (${d.total} total)<br/>Bills ${d.billCount} · Plans ${d.planCount} · Blogs ${d.blogCount}`
        }
        if (lang === 'ja-JP') {
          return `${d.date}（合計 ${d.total} 回）<br/>収支 ${d.billCount} 件 · 貯蓄 ${d.planCount} 件 · 記事 ${d.blogCount} 件`
        }
        if (lang === 'de-DE') {
          return `${d.date} (${d.total} gesamt)<br/>Buchungen ${d.billCount} · Ziele ${d.planCount} · Blogs ${d.blogCount}`
        }
        return `${d.date}（共 ${d.total} 次）<br/>账单 ${d.billCount} 笔 · 存钱 ${d.planCount} 笔 · 博客 ${d.blogCount} 篇`
      }
    },
    visualMap: {
      show: false,
      min: 0,
      max: Math.max(4, maxVal),
      inRange: {
        color: tokens.isDark
          ? ['#111c33', '#164e63', '#0d9488', '#10b981', '#34d399']
          : ['#e2e8f0', '#99f6e4', '#2dd4bf', '#0d9488', '#0f766e']
      }
    },
    calendar: {
      top: 26,
      left: 30,
      right: 12,
      bottom: 8,
      cellSize: ['auto', 14],
      range: [rangeStart, rangeEnd],
      itemStyle: {
        borderWidth: 2.5,
        borderColor: tokens.cardBg,
        borderRadius: 3
      },
      splitLine: { show: false },
      yearLabel: { show: false },
      monthLabel: { nameMap: monthNameMap, color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
      dayLabel: { nameMap: dayNameMap, color: tokens.subText, fontSize: Math.round(10 * tokens.fontScale) }
    },
    series: [
      {
        type: 'heatmap',
        coordinateSystem: 'calendar',
        data: calData
      }
    ]
  }
}

/**
 * 构建管理侧「全站每日活跃账户与业务写入双轴趋势」配置
 */
export function buildAdminDualTrendOption({
  dates = [],
  activeUsers = [],
  billWrites = [],
  planAndBlogWrites = [],
  tokens
} = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const defaultZoomStart = dates.length > 35 ? Math.max(0, Math.round((1 - 35 / dates.length) * 100)) : 0
  const yUsersName = { 'zh-CN': '活跃账户', 'en-US': 'Active Users', 'ja-JP': 'アクティブ', 'de-DE': 'Aktive Konten' }[lang]
  const yWritesName = { 'zh-CN': '新增笔数', 'en-US': 'New Entries', 'ja-JP': '新規件数', 'de-DE': 'Neue Einträge' }[lang]
  const sBillName = { 'zh-CN': '新增账单', 'en-US': 'New Bills', 'ja-JP': '新規明細', 'de-DE': 'Neue Buchungen' }[lang]
  const sOtherName = { 'zh-CN': '计划与博客', 'en-US': 'Plans & Blogs', 'ja-JP': '貯蓄・記事', 'de-DE': 'Ziele & Blogs' }[lang]

  return {
    backgroundColor: 'transparent',
    animationDuration: 360,
    animationEasing: 'cubicOut',
    tooltip: {
      trigger: 'axis',
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) }
    },
    legend: {
      top: 0,
      itemWidth: 12,
      itemHeight: 8,
      textStyle: { color: tokens.subText, fontSize: Math.round(11.5 * tokens.fontScale) }
    },
    grid: { left: 42, right: 44, top: 62, bottom: 52 },
    dataZoom: [
      { type: 'inside', start: defaultZoomStart, end: 100 },
      { type: 'slider', height: 18, bottom: 6, borderColor: tokens.gridLine, textStyle: { color: tokens.subText } }
    ],
    xAxis: {
      type: 'category',
      data: dates,
      axisLabel: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
      axisLine: { lineStyle: { color: tokens.gridLine } }
    },
    yAxis: [
      {
        type: 'value',
        name: yUsersName,
        nameGap: 14,
        minInterval: 1,
        nameTextStyle: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
        axisLabel: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
        splitLine: { lineStyle: { color: tokens.gridLine } }
      },
      {
        type: 'value',
        name: yWritesName,
        nameGap: 14,
        minInterval: 1,
        nameTextStyle: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
        axisLabel: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
        splitLine: { show: false }
      }
    ],
    series: [
      { name: yUsersName, type: 'line', smooth: true, yAxisIndex: 0, itemStyle: { color: tokens.primary }, areaStyle: { opacity: 0.14 }, data: activeUsers },
      { name: sBillName, type: 'bar', yAxisIndex: 1, barMaxWidth: 14, itemStyle: { color: '#10b981', borderRadius: [4, 4, 0, 0] }, data: billWrites },
      { name: sOtherName, type: 'bar', yAxisIndex: 1, barMaxWidth: 14, itemStyle: { color: '#8b5cf6', borderRadius: [4, 4, 0, 0] }, data: planAndBlogWrites }
    ]
  }
}

/**
 * 构建管理侧「模块 × 星期 站点写操作密度矩阵」配置（ECharts 6 MatrixComponent）
 */
export function buildAdminMatrixOption({
  weekdays = [],
  modules = [],
  cells = [],
  maxCount = 0,
  isNarrow = false,
  tokens
} = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const safeMax = Math.max(5, Number(maxCount) || 0)
  const labelMap = (m) => {
    if (isNarrow) return translateAuditModuleShort(m, lang)
    // 管理员矩阵桌面端中文沿用侧边栏命名“收支账单”，保持与既有用例一致
    if (lang === 'zh-CN' && m === 'BILL') return '收支账单'
    return translateAuditModule(m, lang)
  }
  const displayModules = modules.map(labelMap)
  const displayWeekdays = weekdays.map((w) => translateWeekday(w, lang))
  const opLabel = { 'zh-CN': '操作：', 'en-US': 'Ops: ', 'ja-JP': '操作：', 'de-DE': 'Vorgänge: ' }[lang]
  const timesSuffix = { 'zh-CN': ' 次', 'en-US': '', 'ja-JP': ' 回', 'de-DE': '' }[lang]
  const cornerText = isNarrow
    ? { 'zh-CN': '模块/周', 'en-US': 'Mod/Day', 'ja-JP': '機能/曜', 'de-DE': 'Mod/Tag' }[lang]
    : { 'zh-CN': '模块 / 星期', 'en-US': 'Module / Day', 'ja-JP': '機能 / 曜日', 'de-DE': 'Modul / Tag' }[lang]

  return {
    backgroundColor: 'transparent',
    tooltip: {
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) },
      formatter: (p) => `${p.value[1]} · ${p.value[0]}<br/>${opLabel}${p.value[2]}${timesSuffix}`
    },
    visualMap: {
      min: 0,
      max: safeMax,
      orient: 'horizontal',
      left: 'center',
      bottom: 4,
      itemWidth: 12,
      itemHeight: 110,
      textStyle: { color: tokens.subText, fontSize: Math.round(10.5 * tokens.fontScale) },
      inRange: {
        color: Array.isArray(tokens.matrixRamp) && tokens.matrixRamp.length
          ? tokens.matrixRamp
          : resolveThemeMatrixScale(tokens.themeKey, tokens.isDark)
      }
    },
    matrix: buildMatrixThemeFrame({
      top: 12,
      bottom: 46,
      xData: displayWeekdays,
      yData: displayModules,
      yLevelSize: isNarrow ? 54 : Math.round(80 * tokens.fontScale),
      yLabelSize: 10.5,
      cornerLabel: cornerText,
      tokens
    }),
    series: [
      {
        type: 'heatmap',
        coordinateSystem: 'matrix',
        data: cells.map((c) => {
          const val = Number(c.count) || 0
          return {
            value: [translateWeekday(c.weekday, lang), labelMap(c.module), val],
            label: { color: resolveMatrixCellTextColor(val, safeMax, tokens) }
          }
        }),
        itemStyle: {
          borderColor: tokens.matrixCellGapColor || tokens.cardBg,
          borderWidth: 2,
          borderRadius: 4
        },
        label: {
          show: true,
          color: tokens.text,
          fontSize: Math.round(10.5 * tokens.fontScale)
        }
      }
    ]
  }
}

/**
 * 构建管理侧「全站内容审核与冷静期治理闭环」横向柱状图配置
 */
export function buildAdminGovernanceOption({ items = [], tokens } = {}) {
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const safeItems = Array.isArray(items) ? items : []
  return {
    backgroundColor: 'transparent',
    animationDuration: 360,
    animationEasing: 'cubicOut',
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      confine: true,
      backgroundColor: tokens.tooltipBg,
      borderColor: tokens.tooltipBorder,
      textStyle: { color: tokens.text, fontSize: Math.round(12 * tokens.fontScale) },
      formatter: (params) => {
        const p = Array.isArray(params) ? params[0] : params
        return p ? `${p.name}：${formatChartCount(p.value, '条', lang)}` : ''
      }
    },
    grid: { left: lang === 'zh-CN' ? 126 : 138, right: 34, top: 14, bottom: 26 },
    xAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: tokens.subText, fontSize: Math.round(11 * tokens.fontScale) },
      splitLine: { lineStyle: { color: tokens.gridLine } }
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: safeItems.map((it) => translateGovernanceItem(it.label, lang)),
      axisLabel: { color: tokens.text, fontSize: Math.round(11.5 * tokens.fontScale) },
      axisLine: { lineStyle: { color: tokens.gridLine } }
    },
    series: [
      {
        type: 'bar',
        barMaxWidth: 18,
        data: safeItems.map((it) => ({
          value: Number(it.value) || 0,
          itemStyle: { color: it.color || tokens.primary }
        })),
        itemStyle: { borderRadius: [0, 6, 6, 0] },
        label: {
          show: true,
          position: 'right',
          color: tokens.subText,
          fontSize: Math.round(11 * tokens.fontScale)
        }
      }
    ]
  }
}
