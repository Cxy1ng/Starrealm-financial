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
 * 将数值安全格式化为千分位货币文本
 * @param {number | string} amount 金额数值
 * @param {string} [prefix='¥'] 货币前缀
 * @returns {string}
 */
export function formatChartMoney(amount, prefix = '¥') {
  const num = Number(amount)
  const safe = Number.isFinite(num) ? num : 0
  return `${prefix}${safe.toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })}`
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
 * 计算环形图中心 Hub 动态读数（支持悬停/锁定聚焦单项，默认展示总计）
 * @param {{ total: number, items: Array<{ name: string, value: number, pctText: string, color: string }> }} normalized
 * @param {number | null | undefined} activeIndex 当前激活扇区索引
 * @param {object} [options]
 * @param {string} [options.summaryLabel='总计'] 未选中任何维度时的中心标签
 * @param {string} [options.emptyTitle='暂无数据'] 无数据时的中心标签
 * @param {string} [options.emptyHint='记入账单后自动统计'] 无数据时的中心副文本
 * @returns {{ label: string, valueText: string, subText: string, accentColor: string | null, isEmpty: boolean }}
 */
export function resolveDonutCenterReadout(normalized, activeIndex, options = {}) {
  const summaryLabel = options.summaryLabel || '总计'
  const emptyTitle = options.emptyTitle || '暂无数据'
  const emptyHint = options.emptyHint || '记入账单后自动统计'

  const items = Array.isArray(normalized?.items) ? normalized.items : []
  const total = Number(normalized?.total) || 0

  if (items.length === 0 || total <= 0) {
    return {
      label: emptyTitle,
      valueText: formatChartMoney(0),
      subText: emptyHint,
      accentColor: null,
      isEmpty: true
    }
  }

  const idx = Number.isInteger(activeIndex) ? activeIndex : -1
  if (idx >= 0 && idx < items.length) {
    const focused = items[idx]
    return {
      label: focused.name,
      valueText: formatChartMoney(focused.value),
      subText: `占比 ${focused.pctText}`,
      accentColor: focused.color,
      isEmpty: false
    }
  }

  return {
    label: summaryLabel,
    valueText: formatChartMoney(total),
    subText: `共 ${items.length} 个维度`,
    accentColor: null,
    isEmpty: false
  }
}

/**
 * 构建适用于 ECharts 6 PieChart 的现代圆角环形图配置
 * @param {object} params
 * @param {Array<{ name: string, value: number, color: string, pctText: string }>} params.items 已归一化的数据列表
 * @param {boolean} [params.isDark=false] 是否为暗黑模式
 * @param {number} [params.fontScale=1] 全局字号缩放倍率
 * @returns {Record<string, any>}
 */
export function buildModernDonutOption({ items = [], isDark = false, fontScale = 1 } = {}) {
  const safeScale = Number.isFinite(fontScale) && fontScale > 0 ? fontScale : 1
  const hasMulti = items.length > 1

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
          `<div style="font-variant-numeric:tabular-nums;">${formatChartMoney(param.value)} <span style="opacity:.72;">(${param.percent}%)</span></div>`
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
