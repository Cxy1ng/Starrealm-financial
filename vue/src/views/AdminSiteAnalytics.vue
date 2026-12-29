<template>
  <div class="admin-dashboard-page">
    <PageSkeleton v-if="showSkeleton" variant="charts" />

    <template v-else>
      <header class="dashboard-toolbar">
        <div class="toolbar-title-area">
          <div class="title-line">
            <h2 class="page-title">数据看板</h2>
            <span class="range-tag num-font">{{ overview.rangeMeta?.label || '近 90 天' }}</span>
          </div>
          <p class="page-subtitle">
            全站注册活跃、会话状态、模块操作密度及内容合规聚合监控
          </p>
        </div>

        <div class="toolbar-controls">
          <div class="period-seg-group" role="tablist" aria-label="统计周期">
            <button
              v-for="opt in RANGE_OPTIONS"
              :key="opt.key"
              type="button"
              class="period-seg-btn"
              :class="{ 'is-active': activeRange === opt.key }"
              @click="selectRange(opt.key)"
            >
              {{ opt.label }}
            </button>
          </div>

          <el-button
            circle
            :icon="Refresh"
            :loading="loading"
            title="刷新数据"
            aria-label="刷新数据"
            @click="fetchOverview"
          />
        </div>
      </header>

      <!-- 全站核心聚合指标（严格不穿透个人流水内容） -->
      <section class="kpi-grid">
        <article class="kpi-card">
          <div class="kpi-head">
            <span>注册账户 / 近 7 日活跃</span>
            <span class="kpi-badge is-good num-font">
              活跃率 {{ Number(overview.summary?.activeRate7d || 0).toFixed(1) }}%
            </span>
          </div>
          <div class="kpi-value num-font">
            {{ overview.summary?.userCount || 0 }} / {{ overview.summary?.recentActiveUsers7d || 0 }}
          </div>
          <div class="kpi-sub num-font">
            普通管理员 {{ overview.summary?.adminCount || 0 }} · 超级管理员 {{ overview.summary?.superAdminCount || 0 }}
          </div>
        </article>

        <article class="kpi-card">
          <div class="kpi-head">
            <span>当前在线可信会话</span>
            <span class="kpi-badge is-primary">实时</span>
          </div>
          <div class="kpi-value num-font">{{ overview.summary?.activeSessionCount || 0 }} 个</div>
          <div class="kpi-sub num-font">
            7 天免登占 {{ Number(overview.summary?.rememberMeRatio || 0).toFixed(1) }}% · 同端替旧 {{ overview.summary?.autoReplacedCount || 0 }} 次
          </div>
        </article>

        <article class="kpi-card">
          <div class="kpi-head">
            <span>周期全站新增流水</span>
            <span class="kpi-badge is-primary num-font">{{ overview.rangeMeta?.days || 90 }} 天</span>
          </div>
          <div class="kpi-value num-font">{{ formatChartCount(overview.summary?.totalNewBills, '笔') }}</div>
          <div class="kpi-sub num-font">
            存钱明细与博客新增 {{ overview.summary?.totalNewPlanAndBlogs || 0 }} 笔
          </div>
        </article>

        <article class="kpi-card">
          <div class="kpi-head">
            <span>小黑屋与账号合规治理</span>
            <span class="kpi-badge is-warn num-font">风控状态</span>
          </div>
          <div class="kpi-value num-font">小黑屋 {{ overview.summary?.hiddenTotalCount || 0 }} 例</div>
          <div class="kpi-sub num-font">
            AI 受限 {{ overview.summary?.aiBannedCount || 0 }} 人 · 账号封禁 {{ overview.summary?.accountBannedCount || 0 }} 人
          </div>
        </article>
      </section>

      <!-- 主图表区 -->
      <section class="charts-bento-grid">
        <article class="chart-panel span-7">
          <div class="chart-card-head">
            <div class="chart-title-block">
              <h3 class="chart-title">全站每日活跃会话与业务写入趋势</h3>
              <p class="chart-desc">聚合每日活跃登录账户与账单 / 存钱 / 博客新增笔数</p>
            </div>
            <span class="chart-chip">双轴趋势</span>
          </div>

          <EChartCanvas
            :build-option="buildDualTrendOpt"
            :watch-source="overview.dailyTrend"
            height="340px"
            :is-empty="!overview.dailyTrend?.dates?.length"
            empty-text="当前周期暂无站内活跃趋势记录"
          />
        </article>

        <article class="chart-panel span-5">
          <div class="chart-card-head">
            <div class="chart-title-block">
              <h3 class="chart-title">模块 × 星期 站点写操作密度矩阵</h3>
              <p class="chart-desc">基于全站审计记录统计六大模块在一周内的分布</p>
            </div>
            <span class="chart-chip">Matrix</span>
          </div>

          <EChartCanvas
            :build-option="buildMatrixOpt"
            :watch-source="overview.moduleMatrix"
            height="340px"
            :is-empty="!overview.moduleMatrix?.cells?.length"
            empty-text="当前周期暂无审计操作矩阵数据"
          />
        </article>

        <article class="chart-panel span-6">
          <ModernDonutChart
            title="全站账单采集来源构成"
            :subtitle="`${overview.rangeMeta?.label || '当前周期'}按支付平台聚合统计`"
            summary-label="总采集笔数"
            value-type="count"
            unit-label="笔"
            empty-hint="所选周期暂无全站账单数据"
            :items="overview.billChannels || []"
            :palette="['#10b981', '#1677ff', '#6366f1', '#f59e0b', '#06b6d4']"
          />
        </article>

        <article class="chart-panel span-6">
          <div class="chart-card-head">
            <div class="chart-title-block">
              <h3 class="chart-title">全站内容审核与冷静期治理闭环</h3>
              <p class="chart-desc">展示陶片放逐撤回状态与小黑屋整改重发统计</p>
            </div>
            <span class="chart-chip">治理闭环</span>
          </div>

          <EChartCanvas
            :build-option="buildGovOpt"
            :watch-source="overview.governance"
            height="278px"
            :is-empty="!overview.governance?.items?.length"
            empty-text="暂无治理与冷静期操作数据"
          />
        </article>
      </section>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, HeatmapChart } from 'echarts/charts'
import {
  GridComponent,
  TooltipComponent,
  LegendComponent,
  DataZoomComponent,
  MatrixComponent,
  VisualMapComponent
} from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { Refresh } from '@element-plus/icons-vue'
import PageSkeleton from '@/components/PageSkeleton.vue'
import EChartCanvas from '@/components/charts/EChartCanvas.vue'
import ModernDonutChart from '@/components/charts/ModernDonutChart.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import { request } from '@/utils/request.js'
import {
  buildAdminDualTrendOption,
  buildAdminGovernanceOption,
  buildAdminMatrixOption,
  formatChartCount
} from '@/utils/chartFormat.js'

echarts.use([
  BarChart,
  LineChart,
  HeatmapChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  DataZoomComponent,
  MatrixComponent,
  VisualMapComponent,
  CanvasRenderer
])

const RANGE_OPTIONS = [
  { key: '30d', label: '近 30 天' },
  { key: '90d', label: '近 90 天' },
  { key: '365d', label: '近 1 年' },
  { key: 'all', label: '全部' }
]

const { showSkeleton, wrapLoad } = useSkeletonBuffer()
const activeRange = ref('all')
const loading = ref(false)

const overview = ref({
  rangeMeta: {},
  summary: {},
  dailyTrend: {},
  moduleMatrix: {},
  billChannels: [],
  governance: {}
})

const buildDualTrendOpt = (tokens) =>
  buildAdminDualTrendOption({
    dates: overview.value.dailyTrend?.dates || [],
    activeUsers: overview.value.dailyTrend?.activeUsers || [],
    billWrites: overview.value.dailyTrend?.billWrites || [],
    planAndBlogWrites: overview.value.dailyTrend?.planAndBlogWrites || [],
    tokens
  })

const buildMatrixOpt = (tokens, width) =>
  buildAdminMatrixOption({
    weekdays: overview.value.moduleMatrix?.weekdays || [],
    modules: overview.value.moduleMatrix?.modules || [],
    cells: overview.value.moduleMatrix?.cells || [],
    maxCount: overview.value.moduleMatrix?.maxCount || 0,
    isNarrow: width < 380,
    tokens
  })

const buildGovOpt = (tokens) =>
  buildAdminGovernanceOption({
    items: overview.value.governance?.items || [],
    tokens
  })

const fetchOverview = async () => {
  loading.value = true
  try {
    const res = await request.get('/analytics/admin/overview', {
      params: { range: activeRange.value }
    })
    if (res.code === 200 && res.data) {
      overview.value = res.data
    }
  } finally {
    loading.value = false
  }
}

const selectRange = (key) => {
  activeRange.value = key
  fetchOverview()
}

onMounted(() => {
  wrapLoad(fetchOverview)
})
</script>

<style scoped>
.admin-dashboard-page {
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

.span-7 {
  grid-column: span 7;
}

.span-5 {
  grid-column: span 5;
}

.span-6 {
  grid-column: span 6;
}

@media (max-width: 1080px) {
  .span-7,
  .span-5,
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
</style>
