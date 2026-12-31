<template>
  <section class="heatmap-card">
    <div class="heatmap-header">
      <div class="heatmap-title-group">
        <span class="heatmap-title">{{ t('plan.heatmap.title') }}</span>
        <span class="heatmap-stats num-font">
          {{ t('plan.heatmap.netPrefix') }} <strong>{{ formatHeatmapSigned(heatmap.totalWindowNet) }}</strong>
          · {{ t('plan.heatmap.activeDays', { days: heatmap.activeDepositDays }) }}
        </span>
      </div>

      <div class="heatmap-controls">
        <button
          type="button"
          class="period-chip"
          :class="{ 'is-active': activePeriod === 'RECENT' }"
          @click="activePeriod = 'RECENT'"
        >
          {{ t('plan.heatmap.recentHalfYear') }}
        </button>
        <button
          v-for="yr in heatmap.years"
          :key="yr"
          type="button"
          class="period-chip num-font"
          :class="{ 'is-active': String(activePeriod) === String(yr) }"
          @click="activePeriod = String(yr)"
        >
          {{ yr }}
        </button>
      </div>
    </div>

    <div class="heatmap-scroll-box">
      <div class="heatmap-body">
        <!-- 左侧星期刻度（周日~周六，展示一/三/五对齐 GitHub 样式） -->
        <div class="weekday-col" aria-hidden="true">
          <span class="wd-spacer"></span>
          <span class="wd-label"></span>
          <span class="wd-label">{{ t('plan.heatmap.weekdays.0') }}</span>
          <span class="wd-label"></span>
          <span class="wd-label">{{ t('plan.heatmap.weekdays.1') }}</span>
          <span class="wd-label"></span>
          <span class="wd-label">{{ t('plan.heatmap.weekdays.2') }}</span>
          <span class="wd-label"></span>
        </div>

        <!-- 周列网格（含顶部月份标签行） -->
        <div class="weeks-track">
          <div
            v-for="(week, wIdx) in heatmap.weeks"
            :key="wIdx"
            class="week-column"
          >
            <span class="month-label">{{ heatmap.monthLabels[wIdx] || '' }}</span>
            <el-tooltip
              v-for="day in week"
              :key="day.date"
              placement="top"
              :show-after="120"
              :disabled="!day.inRange"
            >
              <template #content>
                <div class="heatmap-tip num-font">
                  <div class="tip-date">{{ formatLocalizedDate(day.date, localePrefsRef) }}</div>
                  <div v-if="day.count === 0" class="tip-zero">{{ t('plan.heatmap.noChange') }}</div>
                  <template v-else>
                    <div>
                      {{ t('plan.heatmap.netChange', { amount: formatHeatmapSigned(day.netAmount), count: day.count }) }}
                    </div>
                    <div v-if="day.grossDeposit > 0 && day.grossDeduction > 0" class="tip-breakdown">
                      {{ t('plan.heatmap.breakdown', { income: formatHeatmapAbs(day.grossDeposit), expense: formatHeatmapAbs(day.grossDeduction) }) }}
                    </div>
                  </template>
                </div>
              </template>

              <button
                type="button"
                class="heat-cell"
                :class="[
                  'level-' + day.level,
                  {
                    'is-out': !day.inRange,
                    'has-records': day.inRange && day.count > 0,
                    'has-net-deduction': day.inRange && day.hasNetDeduction,
                    'is-selected': selectedDate && selectedDate === day.date,
                  },
                ]"
                :disabled="!day.inRange || day.count === 0"
                :aria-label="`${formatLocalizedDate(day.date, localePrefsRef)} ${formatHeatmapSigned(day.netAmount)}`"
                @click="handleCellClick(day)"
              />
            </el-tooltip>
          </div>
        </div>
      </div>
    </div>

    <div class="heatmap-footer">
      <span class="heatmap-tip-note">{{ t('plan.heatmap.footerHint') }}</span>
      <div class="legend-strip">
        <span class="legend-text">{{ t('plan.heatmap.less') }}</span>
        <span class="heat-cell legend-tile level-0"></span>
        <span class="heat-cell legend-tile level-1"></span>
        <span class="heat-cell legend-tile level-2"></span>
        <span class="heat-cell legend-tile level-3"></span>
        <span class="heat-cell legend-tile level-4"></span>
        <span class="legend-text">{{ t('plan.heatmap.more') }}</span>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import { formatCurrencyAmount, formatLocalizedDate } from '@/utils/localePrefs.js'
import { buildSavingsHeatmap } from '@/utils/planMedia.js'

const { t } = useI18n()

const props = defineProps({
  details: { type: Array, default: () => [] },
  selectedDate: { type: String, default: '' },
})

const emit = defineEmits(['select-date'])

const activePeriod = ref('RECENT')

const formatHeatmapSigned = (val) =>
  formatCurrencyAmount(val, { ...localePrefsRef.value, showPlus: true, decimals: 2 })
const formatHeatmapAbs = (val) =>
  formatCurrencyAmount(Math.abs(Number(val) || 0), localePrefsRef.value)

const heatmap = computed(() => {
  void currentLocaleRef.value
  return buildSavingsHeatmap(props.details, {
    year: activePeriod.value,
    weeks: 26,
  })
})

const handleCellClick = (day) => {
  if (!day?.inRange || day.count === 0) return
  emit('select-date', props.selectedDate === day.date ? '' : day.date)
}
</script>

<style scoped>
.heatmap-card {
  border-radius: 14px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  padding: 16px 20px;
}

html.dark .heatmap-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.heatmap-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
  margin-bottom: 14px;
}

.heatmap-title-group {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 6px 14px;
}

.heatmap-title {
  font-size: calc(15px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.heatmap-stats {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.heatmap-stats strong {
  color: #16a34a;
}

html.dark .heatmap-stats strong {
  color: #4ade80;
}

.heatmap-controls {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.period-chip {
  padding: 3px 10px;
  border-radius: 999px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: calc(12px * var(--app-font-scale, 1));
  cursor: pointer;
  transition: all 0.16s ease;
}

.period-chip:hover {
  border-color: #22c55e;
  color: #16a34a;
}

.period-chip.is-active {
  background: rgba(34, 197, 94, 0.14);
  border-color: #22c55e;
  color: #15803d;
  font-weight: 600;
}

html.dark .period-chip.is-active {
  color: #4ade80;
}

.heatmap-scroll-box {
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
  padding-bottom: 4px;
}

.heatmap-body {
  display: inline-flex;
  align-items: flex-start;
  gap: 8px;
  min-width: max-content;
}

.weekday-col {
  display: grid;
  grid-template-rows: 16px repeat(7, 13px);
  gap: 4px;
  align-items: center;
  user-select: none;
}

.wd-spacer {
  height: 16px;
}

.wd-label {
  font-size: 11px;
  line-height: 13px;
  color: var(--el-text-color-secondary);
  text-align: right;
  min-width: 16px;
}

.weeks-track {
  display: flex;
  gap: 4px;
}

.week-column {
  display: grid;
  grid-template-rows: 16px repeat(7, 13px);
  gap: 4px;
}

.month-label {
  font-size: 11px;
  line-height: 16px;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.heat-cell {
  width: 13px;
  height: 13px;
  padding: 0;
  border: none;
  border-radius: 3px;
  background-color: #ebedf0;
  cursor: default;
  transition: transform 0.12s ease, box-shadow 0.12s ease;
}

.heat-cell.has-records {
  cursor: pointer;
}

.heat-cell.has-records:hover {
  transform: scale(1.18);
  box-shadow: 0 0 0 1.5px var(--el-text-color-primary);
}

.heat-cell.is-out {
  opacity: 0;
  pointer-events: none;
}

.heat-cell.level-0 {
  background-color: #edf2f7;
}
.heat-cell.level-1 {
  background-color: #9be9a8;
}
.heat-cell.level-2 {
  background-color: #40c463;
}
.heat-cell.level-3 {
  background-color: #30a14e;
}
.heat-cell.level-4 {
  background-color: #216e39;
}

html.dark .heat-cell.level-0 {
  background-color: rgba(148, 163, 184, 0.14);
}
html.dark .heat-cell.level-1 {
  background-color: #0e4429;
}
html.dark .heat-cell.level-2 {
  background-color: #006d32;
}
html.dark .heat-cell.level-3 {
  background-color: #26a641;
}
html.dark .heat-cell.level-4 {
  background-color: #39d353;
}

.heat-cell.has-net-deduction {
  box-shadow: inset 0 0 0 1.5px rgba(245, 158, 11, 0.78);
}

.heat-cell.is-selected {
  box-shadow: 0 0 0 2px var(--el-color-primary, #1677ff);
}

.heatmap-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin-top: 10px;
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.legend-strip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.legend-tile {
  pointer-events: none;
}

.heatmap-tip {
  line-height: 1.5;
}

.tip-date {
  font-weight: 700;
  margin-bottom: 2px;
}

.tip-zero,
.tip-breakdown {
  opacity: 0.85;
  font-size: 12px;
}

@media (max-width: 600px) {
  .heatmap-card {
    padding: 12px 14px;
    border-radius: 12px;
  }

  .heatmap-header {
    gap: 8px;
    margin-bottom: 10px;
  }

  .heatmap-footer {
    flex-direction: column;
    align-items: flex-start;
    gap: 6px;
  }
}
</style>
