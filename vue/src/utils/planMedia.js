import { getBlogPresetGradient } from './blogMedia.js'
import { formatCurrencyAmount, formatLocalizedDate, getLocalePrefs, normalizeLocaleCode } from './localePrefs.js'
import { translateWeekday } from '../i18n/enums.js'

export const DEFAULT_PLAN_COVER_TOKEN = 'gradient:azure-prism'

export const PLAN_MODE_OPTIONS = [
  {
    value: 'SOLO',
    label: '个人独攒',
    desc: '仅本人可见与存入账单，适合个人储蓄目标',
  },
  {
    value: 'SHARED',
    label: '多人共攒',
    desc: '生成邀请码邀请好友一起存入各自真实账单（开启后不可退回个人模式）',
  },
]

export const PLAN_JOIN_POLICY_OPTIONS = [
  { value: 'APPROVAL', label: '需发起人审批' },
  { value: 'DIRECT', label: '凭邀请码直接加入' },
]

const WEEKDAY_NAMES = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

export function getPlanModeOptions(locale) {
  const lang = normalizeLocaleCode(locale || getLocalePrefs().locale)
  if (lang === 'en-US') {
    return [
      { value: 'SOLO', label: 'Solo Goal', desc: 'Private plan visible and funded only by yourself' },
      { value: 'SHARED', label: 'Shared Goal', desc: 'Invite others to deposit their own bills (cannot revert to Solo)' }
    ]
  }
  if (lang === 'ja-JP') {
    return [
      { value: 'SOLO', label: '個人積立', desc: '自分のみ閲覧・入金できる個人目標プラン' },
      { value: 'SHARED', label: '共同積立', desc: '招待コードで仲間と各自の明細を入金（個人モードへ戻せません）' }
    ]
  }
  if (lang === 'de-DE') {
    return [
      { value: 'SOLO', label: 'Einzelziel', desc: 'Nur für Sie sichtbar und mit eigenen Buchungen besparbar' },
      { value: 'SHARED', label: 'Gemeinsam', desc: 'Per Einladungscode gemeinsam besparen (nicht umkehrbar)' }
    ]
  }
  return PLAN_MODE_OPTIONS
}

export function getPlanJoinPolicyOptions(locale) {
  const lang = normalizeLocaleCode(locale || getLocalePrefs().locale)
  if (lang === 'en-US') {
    return [
      { value: 'APPROVAL', label: 'Approval required' },
      { value: 'DIRECT', label: 'Join via code directly' }
    ]
  }
  if (lang === 'ja-JP') {
    return [
      { value: 'APPROVAL', label: '作成者の承認が必要' },
      { value: 'DIRECT', label: 'コードで即時参加' }
    ]
  }
  if (lang === 'de-DE') {
    return [
      { value: 'APPROVAL', label: 'Genehmigung nötig' },
      { value: 'DIRECT', label: 'Direkt per Code beitreten' }
    ]
  }
  return PLAN_JOIN_POLICY_OPTIONS
}

/**
 * 判断存钱计划模式切换是否合法：一旦切换或创建为「多人共攒」，不允许退回「个人独攒」
 */
export function canSwitchPlanMode(currentMode, targetMode) {
  const cur = String(currentMode || 'SOLO').toUpperCase()
  const next = String(targetMode || 'SOLO').toUpperCase()
  if (cur === 'SHARED' && next === 'SOLO') {
    return false
  }
  return next === 'SOLO' || next === 'SHARED'
}

/**
 * 校验封面图引用是否有效（必须为内置预设令牌或合法路径/URL）
 */
export function isValidPlanCover(value) {
  const trimmed = String(value || '').trim()
  if (!trimmed) return false
  if (getBlogPresetGradient(trimmed)) return true
  const lower = trimmed.toLowerCase()
  return lower.startsWith('/files/') || lower.startsWith('http://') || lower.startsWith('https://')
}

export function formatMoneyNumber(value, localeOverride) {
  const prefs = getLocalePrefs()
  return formatCurrencyAmount(value, {
    locale: localeOverride || prefs.locale,
    currency: prefs.currency,
    withSymbol: false,
    decimals: 2
  })
}

export function formatSignedMoney(value, options = {}) {
  const num = Number(value) || 0
  const prefs = getLocalePrefs()
  return formatCurrencyAmount(num, {
    locale: options.locale || prefs.locale,
    currency: options.currency || prefs.currency,
    showPlus: true,
    decimals: 2
  })
}

/**
 * 解析 YYYY-MM-DD 本地零点 Date
 */
export function parsePlanYmd(dateStr) {
  if (typeof dateStr !== 'string') return null
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(dateStr.trim())
  if (!m) return null
  const y = Number(m[1])
  const mo = Number(m[2])
  const d = Number(m[3])
  const dt = new Date(y, mo - 1, d)
  if (dt.getFullYear() !== y || dt.getMonth() !== mo - 1 || dt.getDate() !== d) {
    return null
  }
  return dt
}

export function formatYmd(dateObj) {
  if (!(dateObj instanceof Date) || Number.isNaN(dateObj.getTime())) return ''
  const y = dateObj.getFullYear()
  const m = String(dateObj.getMonth() + 1).padStart(2, '0')
  const d = String(dateObj.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function addDays(dateObj, delta) {
  return new Date(dateObj.getFullYear(), dateObj.getMonth(), dateObj.getDate() + delta)
}

/**
 * 计算存钱计划的核心进度指标与时间剩余状态
 */
export function computePlanMetrics(plan, detailsOrSum = 0, referenceDate = new Date()) {
  const target = Number(plan?.money) || 0
  const saved = Array.isArray(detailsOrSum)
    ? detailsOrSum.reduce((acc, item) => acc + (Number(item?.money) || 0), 0)
    : Number(detailsOrSum ?? plan?.savedAmount ?? 0) || 0

  const percent = target > 0 ? Math.max(0, Math.round((saved * 100) / target)) : 0
  const remaining = Math.max(0, Number((target - saved).toFixed(2)))
  const exceeded = Math.max(0, Number((saved - target).toFixed(2)))

  const refZero = new Date(referenceDate.getFullYear(), referenceDate.getMonth(), referenceDate.getDate())
  const endDt = parsePlanYmd(plan?.end || '')
  const startDt = parsePlanYmd(plan?.start || '')
  const isExpired = plan?.status === '已结束' || (endDt ? endDt.getTime() < refZero.getTime() : false)
  const notStarted = startDt ? startDt.getTime() > refZero.getTime() : false
  const isCompleted = !isExpired && target > 0 && saved >= target

  let remainingDays = null
  if (endDt) {
    remainingDays = Math.round((endDt.getTime() - refZero.getTime()) / 86400_000)
  }

  return {
    target,
    saved,
    percent,
    remaining,
    exceeded,
    isExpired,
    notStarted,
    isCompleted,
    remainingDays,
  }
}

/**
 * 按手机照片 App 时间线风格将存钱明细按日期归组，每日聚合笔数与净存入额
 */
export function groupDetailsByDate(details = [], referenceDate = new Date()) {
  if (!Array.isArray(details) || details.length === 0) return []
  const todayYmd = formatYmd(referenceDate)
  const yesterdayYmd = formatYmd(addDays(referenceDate, -1))

  const prefs = getLocalePrefs()
  const lang = normalizeLocaleCode(prefs.locale)
  const todayText = { 'zh-CN': '今天', 'en-US': 'Today', 'ja-JP': '今日', 'de-DE': 'Heute' }[lang]
  const yesterdayText = { 'zh-CN': '昨天', 'en-US': 'Yesterday', 'ja-JP': '昨日', 'de-DE': 'Gestern' }[lang]
  const unknownText = { 'zh-CN': '未知日期', 'en-US': 'Unknown Date', 'ja-JP': '不明な日付', 'de-DE': 'Unbekannt' }[lang]

  const map = new Map()
  for (const item of details) {
    if (!item) continue
    const dateKey = String(item.date || '').trim().slice(0, 10) || unknownText
    if (!map.has(dateKey)) {
      map.set(dateKey, {
        date: dateKey,
        count: 0,
        grossDeposit: 0,
        grossDeduction: 0,
        netAmount: 0,
        items: [],
      })
    }
    const group = map.get(dateKey)
    const val = Number(item.money) || 0
    group.count += 1
    if (val >= 0) {
      group.grossDeposit = Number((group.grossDeposit + val).toFixed(2))
    } else {
      group.grossDeduction = Number((group.grossDeduction + Math.abs(val)).toFixed(2))
    }
    group.netAmount = Number((group.netAmount + val).toFixed(2))
    group.items.push(item)
  }

  const sortedDates = Array.from(map.values()).sort((a, b) => b.date.localeCompare(a.date))
  return sortedDates.map((group) => {
    const dt = parsePlanYmd(group.date)
    const displayDate = dt ? formatLocalizedDate(group.date, prefs) : group.date
    let title = displayDate
    if (group.date === todayYmd) {
      title = `${todayText} · ${displayDate}`
    } else if (group.date === yesterdayYmd) {
      title = `${yesterdayText} · ${displayDate}`
    } else if (dt) {
      title = `${displayDate} · ${translateWeekday(WEEKDAY_NAMES[dt.getDay()], lang)}`
    }
    return {
      ...group,
      title,
    }
  })
}

/**
 * 构造类 GitHub 贡献热力图网格（亮暗绿色阶反映当日净攒钱量）
 */
export function buildSavingsHeatmap(details = [], options = {}) {
  const referenceDate = options.referenceDate instanceof Date ? options.referenceDate : new Date()
  const refZero = new Date(referenceDate.getFullYear(), referenceDate.getMonth(), referenceDate.getDate())
  const weeksCount = Number(options.weeks) > 0 ? Number(options.weeks) : 26

  const dailyMap = new Map()
  const yearSet = new Set()
  let latestDetailYmd = ''

  for (const item of Array.isArray(details) ? details : []) {
    const dStr = String(item?.date || '').trim().slice(0, 10)
    const dt = parsePlanYmd(dStr)
    if (!dt) continue
    yearSet.add(dt.getFullYear())
    if (!latestDetailYmd || dStr > latestDetailYmd) {
      latestDetailYmd = dStr
    }
    if (!dailyMap.has(dStr)) {
      dailyMap.set(dStr, {
        date: dStr,
        count: 0,
        grossDeposit: 0,
        grossDeduction: 0,
        netAmount: 0,
      })
    }
    const bucket = dailyMap.get(dStr)
    const val = Number(item?.money) || 0
    bucket.count += 1
    if (val >= 0) {
      bucket.grossDeposit = Number((bucket.grossDeposit + val).toFixed(2))
    } else {
      bucket.grossDeduction = Number((bucket.grossDeduction + Math.abs(val)).toFixed(2))
    }
    bucket.netAmount = Number((bucket.netAmount + val).toFixed(2))
  }

  let endDate = refZero
  let totalWeeks = weeksCount
  const selectedYear = options.year && options.year !== 'RECENT' ? Number(options.year) : null

  if (selectedYear && Number.isFinite(selectedYear)) {
    const jan1 = new Date(selectedYear, 0, 1)
    const dec31 = new Date(selectedYear, 11, 31)
    const gridStart = addDays(jan1, -jan1.getDay())
    const gridEnd = addDays(dec31, 6 - dec31.getDay())
    endDate = gridEnd
    totalWeeks = Math.round((gridEnd.getTime() - gridStart.getTime()) / (7 * 86400_000)) + 1
  } else {
    const recentStartYmd = formatYmd(addDays(refZero, -(weeksCount * 7 - 1)))
    const todayYmd = formatYmd(refZero)
    const hasRecentRecord = Array.from(dailyMap.keys()).some((k) => k >= recentStartYmd && k <= todayYmd)
    if (!hasRecentRecord && latestDetailYmd) {
      const latestDt = parsePlanYmd(latestDetailYmd)
      if (latestDt) {
        endDate = latestDt
      }
    }
  }

  const endWeekSaturday = addDays(endDate, 6 - endDate.getDay())
  const startGridSunday = addDays(endWeekSaturday, -(totalWeeks * 7 - 1))

  let maxPositiveNet = 0
  let totalWindowNet = 0
  let activeDepositDays = 0

  for (let i = 0; i < totalWeeks * 7; i++) {
    const cellYmd = formatYmd(addDays(startGridSunday, i))
    const bucket = dailyMap.get(cellYmd)
    if (bucket) {
      totalWindowNet = Number((totalWindowNet + bucket.netAmount).toFixed(2))
      if (bucket.netAmount > 0) {
        activeDepositDays += 1
        if (bucket.netAmount > maxPositiveNet) {
          maxPositiveNet = bucket.netAmount
        }
      }
    }
  }

  const weeks = []
  const monthLabels = []
  let lastMonthLabeled = -1

  for (let w = 0; w < totalWeeks; w++) {
    const days = []
    let monthHeader = ''
    for (let d = 0; d < 7; d++) {
      const cellDate = addDays(startGridSunday, w * 7 + d)
      const cellYmd = formatYmd(cellDate)
      const bucket = dailyMap.get(cellYmd)
      const netAmount = bucket ? bucket.netAmount : 0

      let level = 0
      if (netAmount > 0 && maxPositiveNet > 0) {
        const ratio = netAmount / maxPositiveNet
        if (ratio <= 0.25) level = 1
        else if (ratio <= 0.5) level = 2
        else if (ratio <= 0.75) level = 3
        else level = 4
      }

      if (d === 0 && cellDate.getMonth() !== lastMonthLabeled) {
        if (w === 0 || cellDate.getDate() <= 7) {
          const curLang = normalizeLocaleCode(getLocalePrefs().locale)
          const mNum = cellDate.getMonth() + 1
          monthHeader = curLang === 'zh-CN' || curLang === 'ja-JP'
            ? `${mNum}月`
            : new Intl.DateTimeFormat(curLang, { month: 'short' }).format(cellDate)
          lastMonthLabeled = cellDate.getMonth()
        }
      }

      days.push({
        date: cellYmd,
        inRange: selectedYear ? cellDate.getFullYear() === selectedYear : cellDate.getTime() <= endDate.getTime(),
        count: bucket?.count || 0,
        grossDeposit: bucket?.grossDeposit || 0,
        grossDeduction: bucket?.grossDeduction || 0,
        netAmount,
        hasNetDeduction: Boolean(bucket && bucket.count > 0 && netAmount < 0),
        level,
      })
    }
    monthLabels.push(monthHeader)
    weeks.push(days)
  }

  const years = Array.from(yearSet).sort((a, b) => b - a)
  return {
    weeks,
    monthLabels,
    years,
    maxPositiveNet,
    totalWindowNet,
    activeDepositDays,
    startYmd: formatYmd(startGridSunday),
    endYmd: formatYmd(endDate),
  }
}
