<template>
  <section class="modern-donut-card">
    <header class="donut-header">
      <div class="donut-title-group">
        <h4 class="donut-title">{{ title }}</h4>
        <span v-if="subtitle" class="donut-subtitle">{{ subtitle }}</span>
      </div>
      <div class="donut-header-actions">
        <button
          v-if="lockedIndex !== null"
          type="button"
          class="donut-reset-chip"
          @click="clearLock"
        >
          {{ t('dashboard.donutResetView') }}
        </button>
        <span class="donut-count-pill num-font">
          {{ normalized.items.length > 0 ? t('dashboard.donutCountItems', { count: normalized.items.length }) : t('dashboard.donutEmptyTitle') }}
        </span>
      </div>
    </header>

    <div class="donut-stage" :class="{ 'is-empty': normalized.items.length === 0 }">
      <div class="donut-ring-box">
        <div ref="chartRef" class="donut-canvas"></div>
        <div class="donut-center-hub" aria-live="polite">
          <span class="hub-label" :title="centerReadout.label">{{ centerReadout.label }}</span>
          <span
            class="hub-value num-font"
            :style="centerReadout.accentColor ? { color: centerReadout.accentColor } : undefined"
          >
            {{ centerReadout.valueText }}
          </span>
          <span
            class="hub-sub num-font"
            :style="centerReadout.accentColor ? { color: centerReadout.accentColor } : undefined"
          >
            {{ centerReadout.subText }}
          </span>
        </div>
      </div>

      <div v-if="normalized.items.length > 0" class="donut-ranking-list" role="list">
        <button
          v-for="item in normalized.items"
          :key="item.name"
          type="button"
          role="listitem"
          class="rank-row"
          :class="{
            'is-active': activeIndex === item.index,
            'is-locked': lockedIndex === item.index,
            'is-dimmed': activeIndex !== null && activeIndex !== item.index
          }"
          @mouseenter="handleRowEnter(item.index)"
          @mouseleave="handleRowLeave"
          @click="handleRowClick(item.index)"
        >
          <div class="rank-top">
            <span class="rank-name-wrap">
              <span class="rank-dot" :style="{ backgroundColor: item.color }"></span>
              <span class="rank-name" :title="item.name">{{ item.name }}</span>
            </span>
            <span class="rank-metrics num-font">
              <span class="rank-pct">{{ item.pctText }}</span>
              <span class="rank-amt">{{ props.valueType === 'count' ? formatChartCount(item.value, unitLabelDisplay, currentLocaleRef) : formatChartMoney(item.value, undefined, localePrefsRef) }}</span>
            </span>
          </div>
          <div class="rank-track">
            <div
              class="rank-fill"
              :style="{
                width: `${Math.max(4, Math.min(100, item.pct * 100)).toFixed(1)}%`,
                backgroundColor: item.color
              }"
            ></div>
          </div>
        </button>
      </div>

      <div v-else class="donut-empty-aside">
        <span class="empty-aside-title">{{ emptyHintDisplay }}</span>
        <span class="empty-aside-desc">{{ t('dashboard.donutEmptyAsideDesc') }}</span>
      </div>
    </div>
  </section>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useI18n } from 'vue-i18n'
import * as echarts from 'echarts/core'
import { PieChart } from 'echarts/charts'
import { TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { useDark } from '@vueuse/core'
import { getChartFontScale } from '@/utils/theme.js'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import { translateCategoryName, translatePaymentChannel } from '@/i18n/enums.js'
import {
  DEFAULT_EXPENSE_PALETTE,
  buildModernDonutOption,
  formatChartCount,
  formatChartMoney,
  normalizeDonutItems,
  resolveDonutCenterReadout
} from '@/utils/chartFormat.js'

echarts.use([PieChart, TooltipComponent, CanvasRenderer])

const { t } = useI18n()

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  summaryLabel: { type: String, default: '' },
  emptyHint: { type: String, default: '' },
  items: { type: Array, default: () => [] },
  palette: { type: Array, default: () => DEFAULT_EXPENSE_PALETTE },
  labelKey: { type: String, default: 'category' },
  valueKey: { type: String, default: 'amount' },
  valueType: { type: String, default: 'money' },
  unitLabel: { type: String, default: '' },
  itemKind: { type: String, default: 'raw' }
})

const summaryLabelDisplay = computed(() => props.summaryLabel || t('dashboard.donutSummaryDefault'))
const emptyHintDisplay = computed(() => props.emptyHint || t('dashboard.donutEmptyTitle'))
const unitLabelDisplay = computed(() => props.unitLabel || (props.valueType === 'count' ? t('dashboard.billsUnit') : ''))

const isDark = useDark()
const chartRef = ref(null)
const hoverIndex = ref(null)
const lockedIndex = ref(null)
const fontScale = ref(getChartFontScale())

let chartInstance = null
let resizeObserver = null
let resizeRaf = null
let pendingOptionUpdate = false

const translatedItems = computed(() => {
  const lang = currentLocaleRef.value
  const source = Array.isArray(props.items) ? props.items : []
  if (props.itemKind === 'raw') return source
  return source.map((item) => {
    const rawName = item?.[props.labelKey] ?? item?.name ?? ''
    const nextName =
      props.itemKind === 'category'
        ? translateCategoryName(rawName, lang)
        : props.itemKind === 'channel'
        ? translatePaymentChannel(rawName, lang)
        : rawName
    return {
      ...item,
      [props.labelKey]: nextName
    }
  })
})

const normalized = computed(() =>
  normalizeDonutItems(translatedItems.value, {
    palette: props.palette,
    labelKey: props.labelKey,
    valueKey: props.valueKey
  })
)

const activeIndex = computed(() => {
  if (hoverIndex.value !== null && hoverIndex.value < normalized.value.items.length) {
    return hoverIndex.value
  }
  if (lockedIndex.value !== null && lockedIndex.value < normalized.value.items.length) {
    return lockedIndex.value
  }
  return null
})

const centerReadout = computed(() =>
  resolveDonutCenterReadout(normalized.value, activeIndex.value, {
    summaryLabel: summaryLabelDisplay.value,
    emptyTitle: t('dashboard.donutEmptyTitle'),
    emptyHint: emptyHintDisplay.value,
    valueType: props.valueType,
    unitLabel: unitLabelDisplay.value,
    locale: currentLocaleRef.value
  })
)

const syncEchartsHighlight = (targetIdx) => {
  if (!chartInstance) return
  const count = normalized.value.items.length
  if (count <= 0) return
  chartInstance.dispatchAction({ type: 'downplay', seriesIndex: 0 })
  if (targetIdx !== null && targetIdx >= 0 && targetIdx < count) {
    chartInstance.dispatchAction({
      type: 'highlight',
      seriesIndex: 0,
      dataIndex: targetIdx
    })
  }
}

const renderChart = () => {
  const el = chartRef.value
  if (!el || el.clientWidth <= 0 || el.clientHeight <= 0) {
    pendingOptionUpdate = true
    return
  }

  if (!chartInstance) {
    chartInstance = echarts.init(el)
    chartInstance.on('mouseover', (params) => {
      if (Number.isInteger(params?.dataIndex)) {
        hoverIndex.value = params.dataIndex
      }
    })
    chartInstance.on('globalout', () => {
      hoverIndex.value = null
    })
    chartInstance.on('click', (params) => {
      if (Number.isInteger(params?.dataIndex)) {
        lockedIndex.value = lockedIndex.value === params.dataIndex ? null : params.dataIndex
      }
    })
  }

  pendingOptionUpdate = false
  chartInstance.setOption(
    buildModernDonutOption({
      items: normalized.value.items,
      isDark: isDark.value,
      fontScale: fontScale.value,
      valueType: props.valueType,
      unitLabel: unitLabelDisplay.value
    }),
    true
  )
  syncEchartsHighlight(activeIndex.value)
}

const scheduleResize = () => {
  if (resizeRaf) cancelAnimationFrame(resizeRaf)
  resizeRaf = requestAnimationFrame(() => {
    const el = chartRef.value
    if (!el || el.clientWidth <= 0 || el.clientHeight <= 0) return
    if (!chartInstance || pendingOptionUpdate) {
      renderChart()
      chartInstance?.resize()
    } else {
      chartInstance.resize()
    }
  })
}

const handleRowEnter = (idx) => {
  hoverIndex.value = idx
}

const handleRowLeave = () => {
  hoverIndex.value = null
}

const handleRowClick = (idx) => {
  lockedIndex.value = lockedIndex.value === idx ? null : idx
}

const clearLock = () => {
  lockedIndex.value = null
  hoverIndex.value = null
}

const handleFontSizeChange = () => {
  fontScale.value = getChartFontScale()
  nextTick(renderChart)
}

const handleAccentThemeChange = () => {
  nextTick(renderChart)
}

watch(
  () => [props.items, props.palette, isDark.value, localePrefsRef.value],
  () => {
    if (lockedIndex.value !== null && lockedIndex.value >= normalized.value.items.length) {
      lockedIndex.value = null
    }
    nextTick(renderChart)
  },
  { deep: true }
)

watch(activeIndex, (nextIdx) => {
  syncEchartsHighlight(nextIdx)
})

onMounted(() => {
  window.addEventListener('font-size-change', handleFontSizeChange)
  window.addEventListener('accent-theme-change', handleAccentThemeChange)
  window.addEventListener('resize', scheduleResize)

  if (typeof ResizeObserver !== 'undefined' && chartRef.value) {
    resizeObserver = new ResizeObserver(() => scheduleResize())
    resizeObserver.observe(chartRef.value)
  }

  nextTick(renderChart)
})

onBeforeUnmount(() => {
  if (resizeRaf) cancelAnimationFrame(resizeRaf)
  resizeObserver?.disconnect()
  resizeObserver = null
  window.removeEventListener('font-size-change', handleFontSizeChange)
  window.removeEventListener('accent-theme-change', handleAccentThemeChange)
  window.removeEventListener('resize', scheduleResize)
  chartInstance?.dispose()
  chartInstance = null
})

defineExpose({
  resize: scheduleResize
})
</script>

<style scoped>
.modern-donut-card {
  container-type: inline-size;
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.donut-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.donut-title-group {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.donut-title {
  margin: 0;
  font-size: calc(14.5px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  line-height: 1.3;
}

.donut-subtitle {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  line-height: 1.35;
}

.donut-header-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.donut-reset-chip {
  padding: 3px 9px;
  border-radius: 999px;
  border: 1px solid rgba(var(--theme-rgb), 0.35);
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

.donut-reset-chip:hover {
  background: rgba(var(--theme-rgb), 0.2);
}

.donut-count-pill {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: rgba(148, 163, 184, 0.12);
  border: 1px solid rgba(148, 163, 184, 0.2);
  white-space: nowrap;
}

.donut-stage {
  display: grid;
  grid-template-columns: 196px minmax(0, 1fr);
  align-items: center;
  gap: 16px;
  min-height: 224px;
}

.donut-ring-box {
  position: relative;
  width: 196px;
  height: 196px;
  margin: 0 auto;
}

.donut-canvas {
  width: 100%;
  height: 100%;
}

.donut-center-hub {
  position: absolute;
  inset: 31px;
  border-radius: 50%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 6px;
  pointer-events: none;
}

.hub-label {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-secondary);
  max-width: 112px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.hub-value {
  margin-top: 2px;
  font-size: clamp(13.5px, calc(15.5px * var(--app-font-scale, 1)), 18.5px);
  font-weight: 800;
  color: var(--el-text-color-primary);
  line-height: 1.15;
  max-width: 118px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.hub-sub {
  margin-top: 3px;
  font-size: calc(11px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-color-primary);
}

.donut-ranking-list {
  display: flex;
  flex-direction: column;
  gap: 7px;
  max-height: 232px;
  overflow-y: auto;
  padding-right: 4px;
}

.rank-row {
  width: 100%;
  text-align: left;
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 8px 10px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: rgba(148, 163, 184, 0.06);
  cursor: pointer;
  transition: all 0.18s ease;
}

html.dark .rank-row {
  background: rgba(255, 255, 255, 0.03);
}

.rank-row:hover,
.rank-row.is-active {
  background: rgba(var(--theme-rgb), 0.1);
  border-color: rgba(var(--theme-rgb), 0.34);
  transform: translateX(2px);
}

.rank-row.is-dimmed {
  opacity: 0.45;
}

.rank-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: calc(12.5px * var(--app-font-scale, 1));
}

.rank-name-wrap {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.rank-dot {
  width: 8px;
  height: 8px;
  border-radius: 3px;
  flex-shrink: 0;
}

.rank-name {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rank-metrics {
  display: inline-flex;
  align-items: baseline;
  gap: 8px;
  flex-shrink: 0;
}

.rank-pct {
  font-size: calc(11px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  font-weight: 600;
}

.rank-amt {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.rank-track {
  height: 4px;
  border-radius: 999px;
  background: rgba(148, 163, 184, 0.18);
  overflow: hidden;
}

html.dark .rank-track {
  background: rgba(148, 163, 184, 0.14);
}

.rank-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.35s cubic-bezier(0.22, 1, 0.36, 1);
}

.donut-empty-aside {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px dashed rgba(148, 163, 184, 0.28);
  color: var(--el-text-color-secondary);
}

.empty-aside-title {
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.empty-aside-desc {
  font-size: calc(12px * var(--app-font-scale, 1));
}

@container (max-width: 470px) {
  .donut-stage {
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
    min-height: 0;
  }

  .donut-ranking-list {
    max-height: 210px;
  }

  .donut-empty-aside {
    text-align: center;
  }
}
</style>
