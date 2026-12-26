import { computePlanMetrics, parsePlanYmd } from './planMedia.js'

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
export function formatPlanCountdownLabel(plan, resolvedStatus, metrics, referenceDate = new Date()) {
  const status = resolvedStatus || resolvePlanDisplayStatus(plan, referenceDate)
  const calc = metrics || computePlanMetrics(plan, plan?.savedAmount ?? 0, referenceDate)

  if (status === '未开始') {
    const refZero = new Date(referenceDate.getFullYear(), referenceDate.getMonth(), referenceDate.getDate())
    const startDt = parsePlanYmd(String(plan?.start || '').trim())
    if (startDt) {
      const daysToStart = Math.round((startDt.getTime() - refZero.getTime()) / 86400_000)
      if (daysToStart <= 0) return '今日开始'
      return `${daysToStart} 天后开始`
    }
    return '即将开始'
  }

  if (status === '已完成') {
    if (calc.remainingDays === 0) return '今日截止 · 已达标'
    if (calc.remainingDays !== null && calc.remainingDays > 0) return `已达标 · 剩 ${calc.remainingDays} 天`
    return '已达标'
  }

  if (calc.remainingDays === 0) return '今日截止'
  if (calc.remainingDays !== null && calc.remainingDays > 0) return `剩余 ${calc.remainingDays} 天`
  return '进行中'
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
    const countdownText = formatPlanCountdownLabel(item, resolvedStatus, metrics, referenceDate)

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
 * 计算公告轮播组件环形安全索引
 */
export function stepNoticeIndex(currentIndex, total, delta = 1) {
  const count = Number(total) || 0
  if (count <= 0) return 0
  const cur = Number(currentIndex) || 0
  const step = Number(delta) || 0
  return ((cur + step) % count + count) % count
}
