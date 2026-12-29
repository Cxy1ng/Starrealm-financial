<template>
  <section class="bento-panel profile-activity-panel" :style="heatmapThemeVars">
    <div class="panel-head">
      <div class="panel-title-group">
        <div class="panel-icon-box activity-icon">
          <el-icon :size="18"><TrendCharts /></el-icon>
        </div>
        <div>
          <h3 class="panel-title">全站使用概况与活跃轨迹</h3>
          <span class="panel-sub">近 180 天账单记账、存钱入账与博客创作记录</span>
        </div>
      </div>

      <span class="activity-days-pill num-font">
        活跃 {{ activity.activeDays180 || 0 }} 天
      </span>
    </div>

    <div class="activity-metrics-grid">
      <div class="activity-metric-tile">
        <span class="tile-label">累计有效账单</span>
        <span class="tile-value num-font">{{ formatChartCount(activity.billCount, '笔') }}</span>
        <span class="tile-sub">常用渠道：{{ activity.topPaymentChannel || '暂无' }}</span>
      </div>

      <div class="activity-metric-tile">
        <span class="tile-label">存钱计划与入账</span>
        <span class="tile-value num-font">{{ activity.planTotalCount || 0 }} 项 · {{ activity.planDetailCount || 0 }} 笔</span>
        <span class="tile-sub">已达标 {{ activity.planCompletedCount || 0 }} 项 · 累计 {{ formatChartMoney(activity.planTotalSaved) }}</span>
      </div>

      <div class="activity-metric-tile">
        <span class="tile-label">理财博客创作</span>
        <span class="tile-value num-font">{{ activity.blogTotalCount || 0 }} 篇</span>
        <span class="tile-sub">公开 {{ activity.blogPublicCount || 0 }} · 私有 {{ activity.blogPrivateCount || 0 }} · 浏览 {{ activity.blogViewTotal || 0 }}</span>
      </div>

      <div class="activity-metric-tile">
        <span class="tile-label">会话与误操作撤回</span>
        <span class="tile-value num-font">{{ activity.activeSessionCount || 0 }} 台在线</span>
        <span class="tile-sub">自助撤回 {{ activity.userRollbackCount || 0 }} 次</span>
      </div>
    </div>

    <!-- 类 GitHub 贡献点阵热力图（随当前明暗与四套主题色渐变联动） -->
    <div class="gh-heatmap-box">
      <div v-if="!loading && (!activity.calendarDays || activity.calendarDays.length === 0)" class="gh-empty">
        暂无近 180 天活跃记录
      </div>

      <template v-else>
        <div class="gh-scroll-area">
          <div class="gh-grid-shell">
            <div class="gh-weekday-col" aria-hidden="true">
              <span class="gh-wd-spacer"></span>
              <span class="gh-wd-label"></span>
              <span class="gh-wd-label">一</span>
              <span class="gh-wd-label"></span>
              <span class="gh-wd-label">三</span>
              <span class="gh-wd-label"></span>
              <span class="gh-wd-label">五</span>
              <span class="gh-wd-label"></span>
            </div>

            <div class="gh-weeks-track">
              <div
                v-for="(week, wIdx) in heatmapData.weeks"
                :key="wIdx"
                class="gh-week-col"
              >
                <span class="gh-month-label">{{ heatmapData.monthLabels[wIdx] || '' }}</span>
                <el-tooltip
                  v-for="day in week"
                  :key="day.date"
                  placement="top"
                  :show-after="100"
                  :disabled="!day.inRange"
                >
                  <template #content>
                    <div class="gh-tooltip num-font">
                      <div class="gh-tip-date">{{ day.date }}</div>
                      <div v-if="day.total === 0" class="gh-tip-sub">当日暂无活跃记录</div>
                      <template v-else>
                        <div>共活跃 <strong>{{ day.total }}</strong> 次</div>
                        <div class="gh-tip-sub">
                          账单 {{ day.billCount }} 笔 · 存钱 {{ day.planCount }} 笔 · 博客 {{ day.blogCount }} 篇
                        </div>
                      </template>
                    </div>
                  </template>

                  <span
                    class="gh-cell"
                    :class="[
                      `level-${day.level}`,
                      { 'is-out': !day.inRange, 'is-active': day.inRange && day.total > 0 }
                    ]"
                    :aria-label="day.inRange ? `${day.date} 活跃 ${day.total} 次` : undefined"
                  />
                </el-tooltip>
              </div>
            </div>
          </div>
        </div>

        <div class="gh-heatmap-footer">
          <span class="gh-summary-note num-font">
            近 180 天累计 <strong>{{ heatmapData.totalActivities }}</strong> 次站内记录（{{ heatmapData.activeDays }} 个活跃日）
          </span>
          <div class="gh-legend-strip" aria-label="活跃强度图例">
            <span class="gh-legend-text">少</span>
            <span class="gh-cell gh-legend-tile level-0"></span>
            <span class="gh-cell gh-legend-tile level-1"></span>
            <span class="gh-cell gh-legend-tile level-2"></span>
            <span class="gh-cell gh-legend-tile level-3"></span>
            <span class="gh-cell gh-legend-tile level-4"></span>
            <span class="gh-legend-text">多</span>
          </div>
        </div>
      </template>
    </div>
  </section>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useDark } from '@vueuse/core'
import { TrendCharts } from '@element-plus/icons-vue'
import { request } from '@/utils/request.js'
import { useThemePalette } from '@/utils/theme.js'
import {
  buildProfileActivityHeatmap,
  formatChartCount,
  formatChartMoney,
  resolveThemeHeatmapScale
} from '@/utils/chartFormat.js'

const isDark = useDark()
const { activeThemeKey } = useThemePalette()

const loading = ref(true)
const activity = ref({
  billCount: 0,
  topPaymentChannel: '暂无',
  planTotalCount: 0,
  planCompletedCount: 0,
  planDetailCount: 0,
  planTotalSaved: 0,
  blogTotalCount: 0,
  blogPublicCount: 0,
  blogPrivateCount: 0,
  blogViewTotal: 0,
  activeSessionCount: 0,
  userRollbackCount: 0,
  activeDays180: 0,
  rangeStart: '',
  rangeEnd: '',
  calendarDays: []
})

const heatmapData = computed(() =>
  buildProfileActivityHeatmap(
    activity.value.calendarDays,
    activity.value.rangeStart,
    activity.value.rangeEnd
  )
)

const heatmapThemeVars = computed(() => {
  const ramp = resolveThemeHeatmapScale(activeThemeKey.value, isDark.value)
  return {
    '--gh-l0': ramp[0],
    '--gh-l1': ramp[1],
    '--gh-l2': ramp[2],
    '--gh-l3': ramp[3],
    '--gh-l4': ramp[4]
  }
})

const fetchActivity = async () => {
  loading.value = true
  try {
    const res = await request.get('/analytics/user/profile-activity')
    if (res.code === 200 && res.data) {
      activity.value = res.data
    }
  } catch {
    // 静默兜底空态，不阻断个人资料页展示
  } finally {
    loading.value = false
  }
}

onMounted(fetchActivity)
</script>

<style scoped>
.profile-activity-panel {
  padding: 22px 24px;
  border-radius: 18px;
  background: var(--table-row-bg, #f6f9fe);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: var(--mica-shadow-light);
}

html.dark .profile-activity-panel {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: var(--mica-shadow-dark);
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.16);
}

.panel-title-group {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.panel-icon-box {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
}

.panel-title {
  margin: 0;
  font-size: calc(15.5px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.panel-sub {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.activity-days-pill {
  padding: 4px 11px;
  border-radius: 999px;
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 700;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  border: 1px solid rgba(var(--theme-rgb), 0.28);
  white-space: nowrap;
}

.activity-metrics-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 14px;
}

@media (max-width: 560px) {
  .activity-metrics-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.activity-metric-tile {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: 12px;
  background: rgba(148, 163, 184, 0.06);
  border: 1px solid rgba(148, 163, 184, 0.14);
  min-width: 0;
}

html.dark .activity-metric-tile {
  background: rgba(255, 255, 255, 0.03);
  border-color: rgba(255, 255, 255, 0.06);
}

.tile-label {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  font-weight: 600;
}

.tile-value {
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 800;
  color: var(--el-text-color-primary);
  word-break: break-word;
}

.tile-sub {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-color-primary);
  font-weight: 600;
}

.gh-heatmap-box {
  border-radius: 14px;
  padding: 14px 16px 12px;
  background: rgba(148, 163, 184, 0.05);
  border: 1px solid rgba(148, 163, 184, 0.14);
}

html.dark .gh-heatmap-box {
  background: rgba(255, 255, 255, 0.02);
  border-color: rgba(255, 255, 255, 0.06);
}

.gh-empty {
  padding: 28px 0;
  text-align: center;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.gh-scroll-area {
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
  padding-bottom: 4px;
}

.gh-grid-shell {
  display: inline-flex;
  align-items: flex-start;
  gap: 8px;
  min-width: max-content;
}

.gh-weekday-col {
  display: grid;
  grid-template-rows: 16px repeat(7, 13px);
  gap: 4px;
  align-items: center;
  user-select: none;
}

.gh-wd-spacer {
  height: 16px;
}

.gh-wd-label {
  font-size: 11px;
  line-height: 13px;
  color: var(--el-text-color-secondary);
  text-align: right;
  min-width: 14px;
}

.gh-weeks-track {
  display: flex;
  gap: 4px;
}

.gh-week-col {
  display: grid;
  grid-template-rows: 16px repeat(7, 13px);
  gap: 4px;
}

.gh-month-label {
  font-size: 11px;
  line-height: 16px;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.gh-cell {
  display: inline-block;
  width: 13px;
  height: 13px;
  border-radius: 3px;
  background-color: var(--gh-l0);
  transition: transform 0.14s ease, box-shadow 0.14s ease, background-color 0.25s ease;
}

.gh-cell.is-active {
  cursor: pointer;
  box-shadow: inset 0 0 0 1px rgba(15, 23, 42, 0.12);
}

html.dark .gh-cell.is-active {
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.16);
}

.gh-cell.is-active:hover {
  transform: scale(1.18);
  box-shadow: 0 0 0 1.5px var(--el-color-primary);
}

.gh-cell.is-out {
  opacity: 0;
  pointer-events: none;
}

.gh-cell.level-0 {
  background-color: var(--gh-l0);
}

.gh-cell.level-1 {
  background-color: var(--gh-l1);
}

.gh-cell.level-2 {
  background-color: var(--gh-l2);
}

.gh-cell.level-3 {
  background-color: var(--gh-l3);
}

.gh-cell.level-4 {
  background-color: var(--gh-l4);
}

.gh-heatmap-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-top: 10px;
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.gh-summary-note strong {
  color: var(--el-color-primary);
}

.gh-legend-strip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.gh-legend-tile {
  pointer-events: none;
}

.gh-tooltip {
  line-height: 1.5;
}

.gh-tip-date {
  font-weight: 700;
  margin-bottom: 2px;
}

.gh-tip-sub {
  opacity: 0.85;
  font-size: 12px;
}
</style>
