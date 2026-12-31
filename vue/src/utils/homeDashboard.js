import { computePlanMetrics, parsePlanYmd } from './planMedia.js'
import { getLocalePrefs, normalizeLocaleCode } from './localePrefs.js'

const PLAN_PRIORITY_WEIGHT = {
  '进行中': 0,
  '已完成': 1,
  '未开始': 2,
}

/**
 * 归一化提取存钱计划状态，缺省时依据目标金额与起止日期回退推导
 */
export function resolvePlanDisplayStatus(plan, referenceDate = new Date()) {
  const raw = String(plan?.status || '').trim()
  if (raw === '已结束' || raw === '进行中' || raw === '已完成' || raw === '未开始') {
    return raw
  }
  const metrics = computePlanMetrics(plan, plan?.savedAmount ?? 0, referenceDate)
  if (metrics.isExpired) return '已结束'
  if (metrics.isCompleted) return '已完成'
  if (metrics.notStarted) return '未开始'
  return '进行中'
}

/**
 * 生成存钱计划主页小卡片倒计时或阶段摘要文案
 */
export function formatPlanCountdownLabel(plan, resolvedStatus, metrics, referenceDate = new Date(), localeOverride) {
  const status = resolvedStatus || resolvePlanDisplayStatus(plan, referenceDate)
  const calc = metrics || computePlanMetrics(plan, plan?.savedAmount ?? 0, referenceDate)
  const lang = normalizeLocaleCode(localeOverride || getLocalePrefs().locale)

  if (status === '未开始') {
    const refZero = new Date(referenceDate.getFullYear(), referenceDate.getMonth(), referenceDate.getDate())
    const startDt = parsePlanYmd(String(plan?.start || '').trim())
    if (startDt) {
      const daysToStart = Math.round((startDt.getTime() - refZero.getTime()) / 86400_000)
      if (daysToStart <= 0) {
        return { 'zh-CN': '今日开始', 'en-US': 'Starts today', 'ja-JP': '本日から開始', 'de-DE': 'Startet heute' }[lang]
      }
      return {
        'zh-CN': `${daysToStart} 天后开始`,
        'en-US': `Starts in ${daysToStart}d`,
        'ja-JP': `開始まであと ${daysToStart} 日`,
        'de-DE': `Start in ${daysToStart} T.`
      }[lang]
    }
    return { 'zh-CN': '即将开始', 'en-US': 'Starting soon', 'ja-JP': 'まもなく開始', 'de-DE': 'Startet bald' }[lang]
  }

  if (status === '已完成') {
    if (calc.remainingDays === 0) {
      return { 'zh-CN': '今日截止 · 已达标', 'en-US': 'Due today · Goal met', 'ja-JP': '本日締切 · 目標達成', 'de-DE': 'Heute fällig · Erreicht' }[lang]
    }
    if (calc.remainingDays !== null && calc.remainingDays > 0) {
      return {
        'zh-CN': `已达标 · 剩 ${calc.remainingDays} 天`,
        'en-US': `Goal met · ${calc.remainingDays}d left`,
        'ja-JP': `達成済み · 残り ${calc.remainingDays} 日`,
        'de-DE': `Erreicht · noch ${calc.remainingDays} T.`
      }[lang]
    }
    return { 'zh-CN': '已达标', 'en-US': 'Goal met', 'ja-JP': '目標達成', 'de-DE': 'Erreicht' }[lang]
  }

  if (calc.remainingDays === 0) {
    return { 'zh-CN': '今日截止', 'en-US': 'Due today', 'ja-JP': '本日締切', 'de-DE': 'Heute fällig' }[lang]
  }
  if (calc.remainingDays !== null && calc.remainingDays > 0) {
    return {
      'zh-CN': `剩余 ${calc.remainingDays} 天`,
      'en-US': `${calc.remainingDays}d left`,
      'ja-JP': `残り ${calc.remainingDays} 日`,
      'de-DE': `Noch ${calc.remainingDays} T.`
    }[lang]
  }
  return { 'zh-CN': '进行中', 'en-US': 'Active', 'ja-JP': '進行中', 'de-DE': 'Aktiv' }[lang]
}

function toSortDateKey(dateStr) {
  const s = String(dateStr || '').trim()
  return /^\d{4}-\d{2}-\d{2}$/.test(s) ? s : '9999-12-31'
}

/**
 * 筛选并排序系统主页展示的活跃存钱计划
 * 优先级：进行中 > 已完成 > 未开始，自动过滤已结束及隐藏计划
 */
export function selectActiveHomePlans(plans = [], options = {}) {
  const referenceDate = options.referenceDate instanceof Date ? options.referenceDate : new Date()
  const rawLimit = Number(options.limit)
  const limit = Number.isFinite(rawLimit) && rawLimit > 0 ? rawLimit : 6

  const statusCounts = {
    inProgress: 0,
    done: 0,
    notStarted: 0,
  }

  const enriched = []
  for (const item of Array.isArray(plans) ? plans : []) {
    if (!item || Number(item.hidden) === 1) continue
    const resolvedStatus = resolvePlanDisplayStatus(item, referenceDate)
    if (!(resolvedStatus in PLAN_PRIORITY_WEIGHT)) continue

    if (resolvedStatus === '进行中') statusCounts.inProgress += 1
    else if (resolvedStatus === '已完成') statusCounts.done += 1
    else if (resolvedStatus === '未开始') statusCounts.notStarted += 1

    const metrics = computePlanMetrics(item, item.savedAmount ?? 0, referenceDate)
    const countdownText = formatPlanCountdownLabel(item, resolvedStatus, metrics, referenceDate, options.locale)

    enriched.push({
      ...item,
      resolvedStatus,
      priority: PLAN_PRIORITY_WEIGHT[resolvedStatus],
      metrics,
      countdownText,
    })
  }

  enriched.sort((a, b) => {
    if (a.priority !== b.priority) return a.priority - b.priority
    if (a.resolvedStatus === '未开始') {
      const sa = toSortDateKey(a.start)
      const sb = toSortDateKey(b.start)
      if (sa !== sb) return sa.localeCompare(sb)
    } else {
      const ea = toSortDateKey(a.end)
      const eb = toSortDateKey(b.end)
      if (ea !== eb) return ea.localeCompare(eb)
    }
    return (Number(b.id) || 0) - (Number(a.id) || 0)
  })

  return {
    visiblePlans: enriched.slice(0, limit),
    totalActiveCount: enriched.length,
    statusCounts,
  }
}

/**
 * 金融理财与进步主题古诗词句（主页欢迎语随机展示）
 */
export const FINANCE_WELCOME_POEMS = [
  '历览前贤国与家，成由勤俭破由奢。',
  '千淘万漉虽辛苦，吹尽狂沙始到金。',
  '天生我材必有用，千金散尽还复来。',
  '问渠那得清如许？为有源头活水来。',
  '粗缯大布裹生涯，腹有诗书气自华。',
  '劝君莫惜金缕衣，劝君惜取少年时。',
  '昼出耘田夜绩麻，村庄儿女各当家。',
  '谁知盘中餐，粒粒皆辛苦。',
  '莫听穿林打叶声，何妨吟啸且徐行。',
  '不畏浮云遮望眼，自缘身在最高层。',
  '长风破浪会有时，直挂云帆济沧海。',
  '春风得意马蹄疾，一日看尽长安花。',
  '大鹏一日同风起，扶摇直上九万里。',
  '会当凌绝顶，一览众山小。',
  '欲穷千里目，更上一层楼。',
  '山重水复疑无路，柳暗花明又一村。',
  '沉舟侧畔千帆过，病树前头万木春。',
  '千磨万击还坚劲，任尔东西南北风。',
  '海到无边天作岸，山登绝顶我为峰。',
  '宝剑锋从磨砺出，梅花香自苦寒来。',
]

export const WELCOME_POEMS_BY_LOCALE = {
  'zh-CN': FINANCE_WELCOME_POEMS,
  'en-US': [
    'A penny saved is a penny earned.',
    'Do not save what is left after spending; spend what is left after saving.',
    'Small daily habits compound into lasting wealth.',
    'Wealth grows quietly where patience and discipline meet.',
    'Every step forward brings the distant shore closer.',
    'Steady effort turns small streams into an ocean.',
    'Look beyond the clouds and stay focused on the summit.',
    'Consistency today builds tomorrow’s freedom.',
    'Plan with clarity, spend with purpose, save with confidence.',
    'Smooth seas never made a skilled navigator.'
  ],
  'ja-JP': [
    '塵も積もれば山となる。',
    '備えあれば憂いなし。',
    '継続は力なり、小さな積立が未来をつくる。',
    '千里の道も一歩から。',
    '石の上にも三年、地道な努力は必ず実る。',
    '七転び八起き、一歩ずつ目標へ近づく。',
    '入るを量りて出ずるを制す。',
    '急がば回れ、焦らず着実に歩もう。',
    '雲外蒼天、努力の先には必ず晴れ間がある。',
    '為せば成る、日々の記録が確かな力になる。'
  ],
  'de-DE': [
    'Wer den Pfennig nicht ehrt, ist des Talers nicht wert.',
    'Sparen heißt nicht verzichten, sondern klug priorisieren.',
    'Steter Tropfen höhlt den Stein.',
    'Kleine Beträge von heute bilden das Polster von morgen.',
    'Beharrlichkeit führt sicher ans Ziel.',
    'Ohne Fleiß kein Preis – jeder Schritt zählt.',
    'Wer sein Ziel kennt, findet auch den richtigen Weg.',
    'Ausdauer und Maß sind der Schlüssel zu ruhigem Wachstum.',
    'Klarheit bei den Ausgaben schafft Freiheit im Alltag.',
    'Auch ein weiter Weg beginnt mit dem ersten Schritt.'
  ]
}

/**
 * 随机抽取一条当前语言对应的财务/励志欢迎短句
 * @param {() => number} [randomFn=Math.random] 随机数生成函数（便于单测注入）
 * @param {string} [localeOverride] 显式指定语言
 * @returns {string}
 */
export function pickWelcomeFinancePoem(randomFn = Math.random, localeOverride) {
  const lang = normalizeLocaleCode(localeOverride || getLocalePrefs().locale)
  const pool = WELCOME_POEMS_BY_LOCALE[lang] || FINANCE_WELCOME_POEMS
  const total = pool.length
  if (total <= 0) return ''
  const raw = typeof randomFn === 'function' ? Number(randomFn()) : Math.random()
  const safe = Number.isFinite(raw) ? Math.min(0.999999, Math.max(0, raw)) : 0
  return pool[Math.floor(safe * total)]
}

/**
 * 计算公告轮播组件环形安全索引
 */
export function stepNoticeIndex(currentIndex, total, delta = 1) {
  const count = Number(total) || 0
  if (count <= 0) return 0
  const cur = Number(currentIndex) || 0
  const step = Number(delta) || 0
  return ((cur + step) % count + count) % count
}
