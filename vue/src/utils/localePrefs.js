export const LOCALE_PREFS_STORAGE_KEY = 'sr_locale_prefs_v1'

export const SUPPORTED_LOCALES = ['zh-CN', 'en-US', 'ja-JP', 'de-DE']
export const SUPPORTED_DATE_FORMATS = ['auto', 'iso', 'us', 'de']
export const SUPPORTED_CURRENCIES = ['CNY', 'USD', 'JPY', 'EUR']

export const LOCALE_OPTIONS = [
  { key: 'zh-CN', nativeLabel: '简体中文', shortCode: 'ZH', country: 'CN' },
  { key: 'en-US', nativeLabel: 'English', shortCode: 'EN', country: 'US' },
  { key: 'ja-JP', nativeLabel: '日本語', shortCode: 'JA', country: 'JP' },
  { key: 'de-DE', nativeLabel: 'Deutsch', shortCode: 'DE', country: 'DE' }
]

export const CURRENCY_META = {
  CNY: { code: 'CNY', symbol: '¥', decimals: 2 },
  USD: { code: 'USD', symbol: '$', decimals: 2 },
  JPY: { code: 'JPY', symbol: '¥', decimals: 0 },
  EUR: { code: 'EUR', symbol: '€', decimals: 2 }
}

const DEFAULT_PREFS = Object.freeze({
  locale: 'zh-CN',
  dateFormat: 'auto',
  currency: 'CNY'
})

let currentPrefsState = { ...DEFAULT_PREFS }
const prefListeners = new Set()

export function normalizeLocaleCode(raw) {
  const s = String(raw || '').trim()
  if (!s) return DEFAULT_PREFS.locale
  if (SUPPORTED_LOCALES.includes(s)) return s
  const lower = s.toLowerCase()
  if (lower.startsWith('en')) return 'en-US'
  if (lower.startsWith('ja')) return 'ja-JP'
  if (lower.startsWith('de')) return 'de-DE'
  if (lower.startsWith('zh')) return 'zh-CN'
  return DEFAULT_PREFS.locale
}

export function normalizeDateFormatCode(raw) {
  const s = String(raw || '').trim().toLowerCase()
  return SUPPORTED_DATE_FORMATS.includes(s) ? s : DEFAULT_PREFS.dateFormat
}

export function normalizeCurrencyCode(raw) {
  const s = String(raw || '').trim().toUpperCase()
  return SUPPORTED_CURRENCIES.includes(s) ? s : DEFAULT_PREFS.currency
}

export function normalizeLocalePrefs(raw = {}) {
  const obj = raw && typeof raw === 'object' ? raw : {}
  return {
    locale: normalizeLocaleCode(obj.locale),
    dateFormat: normalizeDateFormatCode(obj.dateFormat),
    currency: normalizeCurrencyCode(obj.currency)
  }
}

function readPrefsFromStorage() {
  if (typeof window === 'undefined' || !window.localStorage) {
    return { ...DEFAULT_PREFS }
  }
  try {
    const raw = window.localStorage.getItem(LOCALE_PREFS_STORAGE_KEY)
    if (!raw) return { ...DEFAULT_PREFS }
    return normalizeLocalePrefs(JSON.parse(raw))
  } catch {
    return { ...DEFAULT_PREFS }
  }
}

function writePrefsToStorage(prefs) {
  if (typeof window === 'undefined' || !window.localStorage) return
  try {
    window.localStorage.setItem(LOCALE_PREFS_STORAGE_KEY, JSON.stringify(prefs))
  } catch {
    // 忽略无痕模式或配额异常
  }
}

currentPrefsState = readPrefsFromStorage()

export function getLocalePrefs() {
  return { ...currentPrefsState }
}

export function setLocalePrefs(patch = {}) {
  const merged = normalizeLocalePrefs({ ...currentPrefsState, ...patch })
  currentPrefsState = merged
  writePrefsToStorage(merged)
  for (const cb of prefListeners) {
    try {
      cb({ ...merged })
    } catch {
      // 忽略订阅者异常
    }
  }
  return { ...merged }
}

export function subscribeLocalePrefs(listener) {
  if (typeof listener !== 'function') return () => {}
  prefListeners.add(listener)
  return () => {
    prefListeners.delete(listener)
  }
}

export function getCurrencyMeta(currencyCode) {
  const code = normalizeCurrencyCode(currencyCode || currentPrefsState.currency)
  return CURRENCY_META[code] || CURRENCY_META.CNY
}

export function getCurrencySymbol(currencyCode) {
  return getCurrencyMeta(currencyCode).symbol
}

/**
 * 格式化金额展示（按设置切换货币符号及本地化千分位/小数格式，不改变账务原数值）
 * @param {number|string|null|undefined} amount
 * @param {{ currency?: string, locale?: string, withSymbol?: boolean, showPlus?: boolean, decimals?: number }} [options]
 * @returns {string}
 */
export function formatCurrencyAmount(amount, options = {}) {
  const num = Number(amount)
  const safe = Number.isFinite(num) ? num : 0
  const locale = normalizeLocaleCode(options.locale || currentPrefsState.locale)
  const meta = getCurrencyMeta(options.currency)
  const withSymbol = options.withSymbol !== false
  const showPlus = Boolean(options.showPlus)

  // 日元在原库内金额刚好为整数时可略去 .00；存在小数部分时仍保留 2 位避免精度丢失
  const autoDecimals =
    typeof options.decimals === 'number'
      ? options.decimals
      : meta.code === 'JPY' && Math.abs(safe - Math.round(safe)) < 1e-6
        ? 0
        : 2

  const absText = Math.abs(safe).toLocaleString(locale, {
    minimumFractionDigits: autoDecimals,
    maximumFractionDigits: Math.max(autoDecimals, 2)
  })

  const sign = safe < 0 ? '-' : showPlus && safe > 0 ? '+' : ''
  const prefix = withSymbol ? meta.symbol : ''
  return `${sign}${prefix}${absText}`
}

/**
 * 解析并格式化日期为目标区域标准串
 * @param {Date|string|number|null|undefined} input
 * @param {{ locale?: string, dateFormat?: string, withTime?: boolean }} [options]
 * @returns {string}
 */
export function formatLocalizedDate(input, options = {}) {
  if (input === null || input === undefined || input === '') return '-'
  let dateObj = null
  if (input instanceof Date) {
    dateObj = Number.isNaN(input.getTime()) ? null : input
  } else if (typeof input === 'number') {
    const d = new Date(input)
    dateObj = Number.isNaN(d.getTime()) ? null : d
  } else {
    const raw = String(input).trim()
    if (!raw) return '-'
    const normalized = raw.includes(' ') && !raw.includes('T') ? raw.replace(' ', 'T') : raw
    const d = new Date(normalized)
    dateObj = Number.isNaN(d.getTime()) ? null : d
  }
  if (!dateObj) return String(input)

  const locale = normalizeLocaleCode(options.locale || currentPrefsState.locale)
  const fmt = normalizeDateFormatCode(options.dateFormat || currentPrefsState.dateFormat)
  const pad = (n) => String(n).padStart(2, '0')
  const y = dateObj.getFullYear()
  const m = pad(dateObj.getMonth() + 1)
  const day = pad(dateObj.getDate())

  let datePart = `${y}-${m}-${day}`
  const effectiveFmt = fmt === 'auto'
    ? (locale === 'en-US' ? 'us' : locale === 'de-DE' ? 'de' : 'iso')
    : fmt

  if (effectiveFmt === 'us') {
    datePart = `${m}/${day}/${y}`
  } else if (effectiveFmt === 'de') {
    datePart = `${day}.${m}.${y}`
  } else if (fmt === 'auto' && locale === 'ja-JP') {
    datePart = `${y}/${m}/${day}`
  }

  if (!options.withTime) return datePart
  const hh = pad(dateObj.getHours())
  const mm = pad(dateObj.getMinutes())
  const ss = pad(dateObj.getSeconds())
  return `${datePart} ${hh}:${mm}:${ss}`
}

/**
 * 依据当前语言与日期格式生成主页顶部星期及农历日历行
 * @param {Date} [referenceDate]
 * @param {{ locale?: string, dateFormat?: string }} [prefsOverride]
 * @returns {string}
 */
export function formatHomeCalendarLine(referenceDate = new Date(), prefsOverride = {}) {
  const now = referenceDate instanceof Date && !Number.isNaN(referenceDate.getTime()) ? referenceDate : new Date()
  const locale = normalizeLocaleCode(prefsOverride.locale || currentPrefsState.locale)
  const fmt = normalizeDateFormatCode(prefsOverride.dateFormat || currentPrefsState.dateFormat)

  if (locale === 'zh-CN' && fmt === 'auto') {
    const solarStr = `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日`
    const weekNames = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
    const weekStr = weekNames[now.getDay()]
    let lunarStr = ''
    try {
      const chineseFmt = new Intl.DateTimeFormat('zh-CN-u-ca-chinese', {
        year: 'numeric',
        month: 'long',
        day: 'numeric'
      })
      const parts = chineseFmt.formatToParts(now)
      const yName = parts.find((p) => p.type === 'yearName')?.value || ''
      const mVal = parts.find((p) => p.type === 'month')?.value || ''
      const dVal = parts.find((p) => p.type === 'day')?.value || ''
      const zodiacMap = {
        子: '鼠', 丑: '牛', 寅: '虎', 卯: '兔', 辰: '龙', 巳: '蛇',
        午: '马', 未: '羊', 申: '猴', 酉: '鸡', 戌: '狗', 亥: '猪'
      }
      const branch = yName.length >= 2 ? yName[1] : ''
      const animal = zodiacMap[branch] || ''
      const dayCn = {
        '1': '初一', '2': '初二', '3': '初三', '4': '初四', '5': '初五',
        '6': '初六', '7': '初七', '8': '初八', '9': '初九', '10': '初十',
        '11': '十一', '12': '十二', '13': '十三', '14': '十四', '15': '十五',
        '16': '十六', '17': '十七', '18': '十八', '19': '十九', '20': '二十',
        '21': '廿一', '22': '廿二', '23': '廿三', '24': '廿四', '25': '廿五',
        '26': '廿六', '27': '廿七', '28': '廿八', '29': '廿九', '30': '三十'
      }[dVal] || dVal
      lunarStr = `农历${yName}${animal ? animal + '年' : ''}${mVal}${dayCn}`
    } catch {
      lunarStr = ''
    }
    return `今天是 ${solarStr}，${weekStr}${lunarStr ? '，' + lunarStr : ''}`
  }

  if (fmt === 'auto') {
    try {
      return new Intl.DateTimeFormat(locale, {
        weekday: 'long',
        year: 'numeric',
        month: 'long',
        day: 'numeric'
      }).format(now)
    } catch {
      return formatLocalizedDate(now, { locale, dateFormat: fmt })
    }
  }

  let weekdayStr = ''
  try {
    weekdayStr = new Intl.DateTimeFormat(locale, { weekday: 'long' }).format(now)
  } catch {
    weekdayStr = ''
  }
  const shortDate = formatLocalizedDate(now, { locale, dateFormat: fmt })
  return weekdayStr ? `${shortDate} · ${weekdayStr}` : shortDate
}

/**
 * 从后端拉取已登录账户的语言与地区偏好并同步至本地状态
 * @param {import('axios').AxiosInstance} req
 * @returns {Promise<object | null>}
 */
export async function syncLocalePrefsFromServer(req) {
  if (!req || typeof req.get !== 'function') return null
  try {
    const res = await req.get('/account/locale-prefs')
    if (res && res.code === 200 && res.data) {
      return setLocalePrefs(res.data)
    }
  } catch {
    // 忽略未登录或瞬时网络失败，回退本地偏好
  }
  return null
}

/**
 * 将本地语言、日期与主货币偏好持久化至后端（需当前存在登录态）
 * @param {import('axios').AxiosInstance} req
 * @param {object} [patch]
 * @returns {Promise<{ synced: boolean, prefs: object }>}
 */
export async function saveLocalePrefsToServer(req, patch = {}) {
  const next = Object.keys(patch || {}).length > 0 ? setLocalePrefs(patch) : getLocalePrefs()
  if (!req || typeof req.put !== 'function') {
    return { synced: false, prefs: next }
  }
  try {
    const res = await req.put('/account/locale-prefs', next)
    if (res && res.code === 200 && res.data) {
      const normalized = setLocalePrefs(res.data)
      return { synced: true, prefs: normalized }
    }
  } catch {
    // 保留本地生效结果，上报未同步标记
  }
  return { synced: false, prefs: next }
}

