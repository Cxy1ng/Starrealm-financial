<template>
  <div class="dashboard-page">
    <PageSkeleton v-if="showSkeleton" variant="charts" />

    <template v-else>
      <header class="dashboard-toolbar">
        <div class="toolbar-title-area">
          <div class="title-line">
            <h2 class="page-title">{{ t('dashboard.title') }}</h2>
            <span class="range-tag num-font">{{ rangeBadgeLabel }}</span>
          </div>
          <p class="page-subtitle">
            {{ t('dashboard.subtitleUser') }}
          </p>
        </div>

        <div class="toolbar-controls">
          <div class="period-seg-group" role="tablist" :aria-label="t('dashboard.periodAria')">
            <button
              v-for="opt in rangeOptions"
              :key="opt.key"
              type="button"
              class="period-seg-btn"
              :class="{ 'is-active': activeRange === opt.key }"
              @click="selectPresetRange(opt.key)"
            >
              {{ opt.label }}
            </button>
          </div>

          <el-date-picker
            v-model="customRange"
            type="daterange"
            unlink-panels
            value-format="YYYY-MM-DD"
            :range-separator="t('dashboard.rangeSep')"
            :start-placeholder="t('dashboard.startDate')"
            :end-placeholder="t('dashboard.endDate')"
            :disabled-date="isBillDateDisabled"
            :shortcuts="rangeShortcuts"
            class="custom-range-picker"
            @change="handleCustomRangeChange"
          />

          <el-button
            circle
            :icon="Refresh"
            :loading="loading"
            :title="t('dashboard.refreshData')"
            :aria-label="t('dashboard.refreshData')"
            @click="fetchOverview"
          />
        </div>
      </header>

      <!-- 核心指标摘要带 -->
      <section class="kpi-grid">
        <article class="kpi-card">
          <div class="kpi-head">
            <span>{{ t('dashboard.savingsRate') }}</span>
            <span class="kpi-badge num-font" :class="Number(dashboard.summary?.savingsRate) >= 0 ? 'is-good' : 'is-warn'">
              {{ Number(dashboard.summary?.savingsRate || 0).toFixed(1) }}%
            </span>
          </div>
          <div class="kpi-value num-font">{{ formatChartMoney(dashboard.summary?.netBalance, undefined, localePrefsRef) }}</div>
          <div class="kpi-sub num-font">
            {{ t('dashboard.incomeSub', { income: formatChartMoney(dashboard.summary?.totalIncome, undefined, localePrefsRef), expense: formatChartMoney(dashboard.summary?.totalExpense, undefined, localePrefsRef) }) }}
          </div>
        </article>

        <article class="kpi-card">
          <div class="kpi-head">
            <span>{{ t('dashboard.dailyAvgExpense') }}</span>
            <span class="kpi-badge is-primary num-font">{{ t('dashboard.daysBadge', { days: dashboard.rangeMeta?.days || 90 }) }}</span>
          </div>
          <div class="kpi-value num-font">{{ formatChartMoney(dashboard.summary?.dailyAvgExpense, undefined, localePrefsRef) }}</div>
          <div class="kpi-sub num-font">
            {{ t('dashboard.medianExpense', { amount: formatChartMoney(dashboard.summary?.medianExpense, undefined, localePrefsRef), count: dashboard.summary?.billCount || 0 }) }}
          </div>
        </article>

        <article class="kpi-card">
          <div class="kpi-head">
            <span>{{ t('dashboard.planDeposit') }}</span>
            <span class="kpi-badge is-good num-font">{{ t('dashboard.planCountBadge', { count: dashboard.summary?.activePlanCount || 0 }) }}</span>
          </div>
          <div class="kpi-value num-font">{{ formatChartMoney(dashboard.summary?.planSavedAmount, undefined, localePrefsRef) }}</div>
          <div class="kpi-sub num-font">
            {{ t('dashboard.avgPlanProgress', { pct: Number(dashboard.summary?.avgPlanProgressPct || 0).toFixed(1) }) }}
          </div>
        </article>

        <article class="kpi-card">
          <div class="kpi-head">
            <span>{{ t('dashboard.topChannel') }}</span>
            <span class="kpi-badge is-primary">{{ t('dashboard.mainChannelBadge') }}</span>
          </div>
          <div class="kpi-value">{{ topChannelDisplay }}</div>
          <div class="kpi-sub num-font">
            {{ t('dashboard.expenseCountSub', { count: dashboard.summary?.expenseCount || 0 }) }}
          </div>
        </article>
      </section>

      <!-- 主图表布局网格 -->
      <section class="charts-bento-grid">
        <!-- 全宽 12 列：收支趋势与异常峰值折断轴 -->
        <article class="chart-panel span-12">
          <div class="chart-card-head">
            <div class="chart-title-block">
              <h3 class="chart-title">{{ t('dashboard.trendTitle') }}</h3>
              <p class="chart-desc">
                <template v-if="dashboard.trend?.breakSuggestion?.enabled">
                  {{ t('dashboard.trendBreakHint', { symbol: currencySym, start: dashboard.trend.breakSuggestion.start, end: dashboard.trend.breakSuggestion.end }) }}
                </template>
                <template v-else>
                  {{ t('dashboard.trendSubtitle', { granularity: granularityLabel }) }}
                </template>
              </p>
            </div>
            <span v-if="dashboard.trend?.breakSuggestion?.enabled" class="chart-chip">{{ t('dashboard.axisFoldedChip') }}</span>
          </div>

          <EChartCanvas
            :build-option="buildTrendOpt"
            :watch-source="dataStamp"
            height="340px"
            :is-empty="isTrendEmpty"
            :empty-text="t('dashboard.trendEmpty')"
          />
        </article>

        <!-- 左半区 50%：支付渠道 -> 支出分类流向和弦图 -->
        <article class="chart-panel span-6">
          <div class="chart-card-head">
            <div class="chart-title-block">
              <h3 class="chart-title">{{ t('dashboard.chordTitle') }}</h3>
              <p class="chart-desc">{{ t('dashboard.chordDesc') }}</p>
            </div>
          </div>

          <EChartCanvas
            :build-option="buildChordOpt"
            :watch-source="dataStamp"
            height="340px"
            :is-empty="!dashboard.chord?.links?.length"
            :empty-text="t('dashboard.chordEmpty')"
          />
        </article>

        <!-- 右半区 50%：周内消费分布 / 分类对比 切换 -->
        <article class="chart-panel span-6">
          <div class="chart-card-head">
            <div class="chart-title-block">
              <h3 class="chart-title">
                {{ rightMiddleTab === 'matrix' ? t('dashboard.matrixTitle') : t('dashboard.compareTitle') }}
              </h3>
              <p class="chart-desc">
                {{ rightMiddleTab === 'matrix' ? t('dashboard.matrixDesc') : t('dashboard.compareDesc') }}
              </p>
            </div>

            <div class="inline-switch-group">
              <button
                type="button"
                class="inline-switch-btn"
                :class="{ 'is-active': rightMiddleTab === 'matrix' }"
                @click="rightMiddleTab = 'matrix'"
              >
                {{ t('dashboard.matrixTab') }}
              </button>
              <button
                type="button"
                class="inline-switch-btn"
                :class="{ 'is-active': rightMiddleTab === 'compare' }"
                @click="rightMiddleTab = 'compare'"
              >
                {{ t('dashboard.compareTab') }}
              </button>
            </div>
          </div>

          <EChartCanvas
            :build-option="buildRightMiddleOpt"
            :watch-source="rightMiddleWatchKey"
            height="340px"
            :is-empty="isRightMiddleEmpty"
            :empty-text="t('dashboard.compareEmpty')"
          />
        </article>

        <!-- 底部双环形图：收支分类切换 + 收付款渠道 -->
        <article class="chart-panel span-6">
          <div class="donut-filter-bar">
            <span class="donut-bar-label">{{ t('dashboard.statTypeLabel') }}</span>
            <div class="inline-switch-group">
              <button
                type="button"
                class="inline-switch-btn"
                :class="{ 'is-active': donutDirection === 'expense' }"
                @click="donutDirection = 'expense'"
              >
                {{ t('dashboard.expenseCatTab') }}
              </button>
              <button
                type="button"
                class="inline-switch-btn"
                :class="{ 'is-active': donutDirection === 'income' }"
                @click="donutDirection = 'income'"
              >
                {{ t('dashboard.incomeCatTab') }}
              </button>
            </div>
          </div>

          <ModernDonutChart
            :title="donutDirection === 'expense' ? t('dashboard.expenseCatTab') : t('dashboard.incomeCatTab')"
            :subtitle="t('dashboard.donutSubtitle')"
            :summary-label="donutDirection === 'expense' ? t('dashboard.totalExpense') : t('dashboard.totalIncome')"
            :empty-hint="donutDirection === 'expense' ? t('dashboard.noExpensePeriod') : t('dashboard.noIncomePeriod')"
            :items="activeDirectionItems"
            item-kind="category"
            :palette="donutDirection === 'expense' ? DEFAULT_EXPENSE_PALETTE : DEFAULT_INCOME_PALETTE"
          />
        </article>

        <article class="chart-panel span-6">
          <ModernDonutChart
            :title="t('dashboard.channelDonutTitle')"
            :subtitle="t('dashboard.channelDonutSub')"
            :summary-label="t('dashboard.channelTotal')"
            :empty-hint="t('dashboard.noFlowPeriod')"
            :items="paymentDistributionItems"
            item-kind="channel"
            :palette="PAYMENT_DONUT_PALETTE"
          />
        </article>
      </section>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useI18n } from 'vue-i18n'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, ChordChart, HeatmapChart } from 'echarts/charts'
import {
  GridComponent,
  TooltipComponent,
  LegendComponent,
  DataZoomComponent,
  MatrixComponent,
  VisualMapComponent
} from 'echarts/components'
import { AxisBreak, LabelLayout } from 'echarts/features'
import { CanvasRenderer } from 'echarts/renderers'
import { Refresh } from '@element-plus/icons-vue'
import PageSkeleton from '@/components/PageSkeleton.vue'
import EChartCanvas from '@/components/charts/EChartCanvas.vue'
import ModernDonutChart from '@/components/charts/ModernDonutChart.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import { request } from '@/utils/request.js'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import { translatePaymentChannel, translateRangeLabel } from '@/i18n/enums.js'
import { getCurrencySymbol } from '@/utils/localePrefs.js'
import { isBillDateDisabled, buildBillRangeShortcuts } from '@/utils/billFilter.js'
import {
  DEFAULT_EXPENSE_PALETTE,
  DEFAULT_INCOME_PALETTE,
  buildBrokenTrendOption,
  buildCategoryComparisonOption,
  buildChannelChordOption,
  buildHabitMatrixOption,
  formatChartMoney
} from '@/utils/chartFormat.js'

echarts.use([
  BarChart,
  LineChart,
  ChordChart,
  HeatmapChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  DataZoomComponent,
  MatrixComponent,
  VisualMapComponent,
  AxisBreak,
  LabelLayout,
  CanvasRenderer
])

const { t } = useI18n()
const PAYMENT_DONUT_PALETTE = ['#6366f1', '#1677ff', '#10b981', '#06b6d4', '#f59e0b']

const rangeOptions = computed(() => [
  { key: '30d', label: t('dashboard.range30d') },
  { key: '90d', label: t('dashboard.range90d') },
  { key: '365d', label: t('dashboard.range365d') },
  { key: 'all', label: t('dashboard.rangeAll') }
])

const rangeShortcuts = computed(() => buildBillRangeShortcuts(currentLocaleRef.value))
const currencySym = computed(() => getCurrencySymbol(localePrefsRef.value?.currency))
const { showSkeleton, wrapLoad } = useSkeletonBuffer()

const activeRange = ref('all')
const customRange = ref([])
const loading = ref(false)
const rightMiddleTab = ref('matrix')
const donutDirection = ref('expense')

const dashboard = ref({
  rangeMeta: {},
  summary: {},
  trend: {},
  chord: {},
  habitMatrix: {},
  categoryComparison: {},
  donuts: {}
})

const rangeBadgeLabel = computed(() => {
  const raw = dashboard.value.rangeMeta?.label
  return raw ? translateRangeLabel(raw, currentLocaleRef.value) : t('dashboard.defaultRange90d')
})

const topChannelDisplay = computed(() => {
  const raw = dashboard.value.summary?.topPaymentChannel
  if (!raw || raw === '暂无流水') return translatePaymentChannel('暂无流水', currentLocaleRef.value)
  return translatePaymentChannel(raw, currentLocaleRef.value)
})

const granularityLabel = computed(() => {
  const g = dashboard.value.trend?.granularity
  if (g === 'day') return t('dashboard.granularity.day')
  if (g === 'month') return t('dashboard.granularity.month')
  return t('dashboard.granularity.week')
})

const isTrendEmpty = computed(() => {
  const inc = dashboard.value.trend?.income || []
  const exp = dashboard.value.trend?.expense || []
  return inc.every((v) => Number(v) === 0) && exp.every((v) => Number(v) === 0)
})

const isRightMiddleEmpty = computed(() => {
  if (rightMiddleTab.value === 'matrix') {
    return !dashboard.value.habitMatrix?.categories?.length
  }
  return !dashboard.value.categoryComparison?.categories?.length
})

const activeDirectionItems = computed(() =>
  donutDirection.value === 'expense'
    ? (dashboard.value.donuts?.expenseCategories || [])
    : (dashboard.value.donuts?.incomeCategories || [])
)

const paymentDistributionItems = computed(() => dashboard.value.donuts?.paymentDistribution || [])

const dataStamp = computed(() => {
  const rm = dashboard.value.rangeMeta || {}
  const sm = dashboard.value.summary || {}
  const lp = localePrefsRef.value || {}
  return `${lp.locale || ''}::${lp.currency || ''}::${lp.dateFormat || ''}::${rm.rangeKey || ''}::${rm.startDate || ''}::${rm.endDate || ''}::${sm.billCount || 0}::${sm.totalExpense || 0}::${sm.totalIncome || 0}`
})

const rightMiddleWatchKey = computed(() => `${rightMiddleTab.value}::${dataStamp.value}`)

const buildTrendOpt = (tokens) =>
  buildBrokenTrendOption({
    dates: dashboard.value.trend?.dates || [],
    income: dashboard.value.trend?.income || [],
    expense: dashboard.value.trend?.expense || [],
    net: dashboard.value.trend?.net || [],
    breakSuggestion: dashboard.value.trend?.breakSuggestion,
    tokens
  })

const buildChordOpt = (tokens, width) =>
  buildChannelChordOption({
    nodes: dashboard.value.chord?.nodes || [],
    links: dashboard.value.chord?.links || [],
    isNarrow: width < 430,
    tokens
  })

const buildRightMiddleOpt = (tokens, width) => {
  if (rightMiddleTab.value === 'compare') {
    return buildCategoryComparisonOption({
      categories: dashboard.value.categoryComparison?.categories || [],
      current: dashboard.value.categoryComparison?.current || [],
      previous: dashboard.value.categoryComparison?.previous || [],
      changeRates: dashboard.value.categoryComparison?.changeRates || [],
      tokens
    })
  }
  return buildHabitMatrixOption({
    weekdays: dashboard.value.habitMatrix?.weekdays || [],
    categories: dashboard.value.habitMatrix?.categories || [],
    cells: dashboard.value.habitMatrix?.cells || [],
    maxAmount: dashboard.value.habitMatrix?.maxAmount || 0,
    isNarrow: width < 460,
    tokens
  })
}

const fetchOverview = async () => {
  loading.value = true
  try {
    const params = { range: activeRange.value }
    if (activeRange.value === 'custom' && Array.isArray(customRange.value) && customRange.value.length === 2) {
      params.start = customRange.value[0]
      params.end = customRange.value[1]
    }
    const res = await request.get('/analytics/user/overview', { params })
    if (res.code === 200 && res.data) {
      dashboard.value = res.data
    }
  } finally {
    loading.value = false
  }
}

const selectPresetRange = (key) => {
  activeRange.value = key
  customRange.value = []
  fetchOverview()
}

const handleCustomRangeChange = (val) => {
  if (Array.isArray(val) && val.length === 2) {
    activeRange.value = 'custom'
    fetchOverview()
  } else {
    activeRange.value = 'all'
    fetchOverview()
  }
}

onMounted(() => {
  wrapLoad(fetchOverview)
})
</script>

<style scoped>
.dashboard-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 1380px;
  margin: 0 auto;
  padding-bottom: 28px;
}

.dashboard-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px 18px;
  padding: 16px 20px;
  border-radius: 18px;
  background: var(--mica-bg-light);
  backdrop-filter: blur(20px) saturate(160%);
  border: 1px solid rgba(var(--theme-rgb), 0.16);
  box-shadow: var(--mica-shadow-light);
}

html.dark .dashboard-toolbar {
  background: var(--mica-bg-dark);
  border-color: rgba(255, 255, 255, 0.08);
  box-shadow: var(--mica-shadow-dark);
}

.toolbar-title-area {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.title-line {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.page-title {
  margin: 0;
  font-size: calc(19px * var(--app-font-scale, 1));
  font-weight: 800;
  color: var(--el-text-color-primary);
}

.range-tag {
  padding: 2px 10px;
  border-radius: 999px;
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 700;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  border: 1px solid rgba(var(--theme-rgb), 0.25);
}

.page-subtitle {
  margin: 0;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.toolbar-controls {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  max-width: 100%;
}

.period-seg-group {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  max-width: 100%;
  gap: 3px;
  padding: 3px;
  border-radius: 12px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .period-seg-group {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.period-seg-btn {
  padding: 6px 12px;
  border-radius: 9px;
  border: none;
  background: transparent;
  color: var(--el-text-color-secondary);
  font-size: calc(12.5px * var(--app-font-scale, 1));
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
  white-space: nowrap;
}

.period-seg-btn.is-active {
  background: var(--el-color-primary);
  color: #ffffff;
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.28);
}

.custom-range-picker {
  width: min(260px, 100%) !important;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

@media (max-width: 1060px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .kpi-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.kpi-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 15px 18px;
  border-radius: 16px;
  background: var(--table-row-bg, #f6f9fe);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: var(--mica-shadow-light);
}

html.dark .kpi-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: var(--mica-shadow-dark);
}

.kpi-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  font-weight: 600;
}

.kpi-badge {
  font-size: calc(11px * var(--app-font-scale, 1));
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  white-space: nowrap;
}

.kpi-badge.is-good {
  background: rgba(16, 185, 129, 0.14);
  color: #10b981;
}

.kpi-badge.is-warn {
  background: rgba(245, 158, 11, 0.16);
  color: #f59e0b;
}

.kpi-badge.is-primary {
  background: rgba(var(--theme-rgb), 0.14);
  color: var(--el-color-primary);
}

.kpi-value {
  font-size: calc(21px * var(--app-font-scale, 1));
  font-weight: 800;
  color: var(--el-text-color-primary);
  line-height: 1.2;
}

.kpi-sub {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.charts-bento-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 16px;
}

.span-12 {
  grid-column: span 12;
}

.span-6 {
  grid-column: span 6;
}

@media (max-width: 1080px) {
  .span-6 {
    grid-column: span 12;
  }
}

.chart-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px 20px;
  border-radius: 18px;
  background: var(--table-row-bg, #f6f9fe);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: var(--mica-shadow-light);
  min-width: 0;
}

html.dark .chart-panel {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: var(--mica-shadow-dark);
}

.chart-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.chart-title-block {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.chart-title {
  margin: 0;
  font-size: calc(15px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.chart-desc {
  margin: 0;
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.chart-chip {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: calc(11px * var(--app-font-scale, 1));
  font-weight: 700;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  border: 1px solid rgba(var(--theme-rgb), 0.25);
  white-space: nowrap;
}

.inline-switch-group {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 3px;
  border-radius: 10px;
  background: rgba(148, 163, 184, 0.1);
  border: 1px solid rgba(148, 163, 184, 0.2);
}

.inline-switch-btn {
  padding: 4px 10px;
  border-radius: 7px;
  border: none;
  background: transparent;
  color: var(--el-text-color-secondary);
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
}

.inline-switch-btn.is-active {
  background: var(--el-color-primary);
  color: #ffffff;
}

.donut-filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px dashed rgba(148, 163, 184, 0.2);
}

.donut-bar-label {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  font-weight: 600;
}
</style>
