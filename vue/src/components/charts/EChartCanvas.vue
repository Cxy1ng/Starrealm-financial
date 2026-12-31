<template>
  <div ref="wrapRef" class="echart-canvas-shell" :style="{ height: resolvedHeight }">
    <div v-if="isEmpty" class="echart-empty-state">
      <el-empty :description="resolvedEmptyText" :image-size="56" />
    </div>
    <div v-show="!isEmpty" ref="canvasRef" class="echart-canvas-dom"></div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useI18n } from 'vue-i18n'
import * as echarts from 'echarts/core'
import { useDark } from '@vueuse/core'
import { resolveChartThemeTokens } from '@/utils/chartFormat.js'

const { t } = useI18n()

const props = defineProps({
  buildOption: { type: Function, required: true },
  watchSource: { type: [Object, Array, String, Number, Boolean], default: null },
  height: { type: [String, Number], default: 320 },
  isEmpty: { type: Boolean, default: false },
  emptyText: { type: String, default: '' }
})

const resolvedEmptyText = computed(() => props.emptyText || t('common.noData'))

const isDark = useDark()
const wrapRef = ref(null)
const canvasRef = ref(null)

let chartInstance = null
let resizeObserver = null
let resizeRaf = null
let pendingRender = false
let lastWidth = 0
let lastOptionFingerprint = ''

const resolvedHeight = computed(() =>
  typeof props.height === 'number' ? `${props.height}px` : String(props.height || '320px')
)

const buildOptionFingerprint = (option, tokens, width) => {
  try {
    return `${tokens.isDark}|${tokens.themeKey}|${tokens.fontScale}|${width < 460}|${JSON.stringify(option)}`
  } catch {
    return ''
  }
}

const renderChart = () => {
  if (props.isEmpty) {
    chartInstance?.dispose()
    chartInstance = null
    pendingRender = false
    lastOptionFingerprint = ''
    return
  }

  const el = canvasRef.value
  if (!el || el.clientWidth <= 0 || el.clientHeight <= 0) {
    pendingRender = true
    return
  }

  if (!chartInstance) {
    chartInstance = echarts.init(el)
    lastOptionFingerprint = ''
  }

  pendingRender = false
  lastWidth = el.clientWidth
  const tokens = resolveChartThemeTokens(isDark.value)
  const option = props.buildOption(tokens, el.clientWidth)
  if (!option) return

  const nextFingerprint = buildOptionFingerprint(option, tokens, el.clientWidth)
  if (nextFingerprint && nextFingerprint === lastOptionFingerprint) {
    return
  }
  lastOptionFingerprint = nextFingerprint
  chartInstance.setOption(option, true)
}

const scheduleResize = () => {
  if (resizeRaf) cancelAnimationFrame(resizeRaf)
  resizeRaf = requestAnimationFrame(() => {
    if (props.isEmpty) return
    const el = canvasRef.value
    if (!el || el.clientWidth <= 0 || el.clientHeight <= 0) return

    const widthCrossed = Math.abs(el.clientWidth - lastWidth) > 24
    if (!chartInstance || pendingRender || widthCrossed) {
      renderChart()
      chartInstance?.resize()
    } else {
      chartInstance.resize()
    }
  })
}

const handleThemeOrFontChange = () => {
  nextTick(renderChart)
}

watch(
  () => [props.watchSource, props.isEmpty, isDark.value],
  () => {
    nextTick(renderChart)
  },
  { deep: true }
)

onMounted(() => {
  window.addEventListener('accent-theme-change', handleThemeOrFontChange)
  window.addEventListener('font-size-change', handleThemeOrFontChange)
  window.addEventListener('resize', scheduleResize)

  if (typeof ResizeObserver !== 'undefined' && wrapRef.value) {
    resizeObserver = new ResizeObserver(() => scheduleResize())
    resizeObserver.observe(wrapRef.value)
  }

  nextTick(renderChart)
})

onBeforeUnmount(() => {
  if (resizeRaf) cancelAnimationFrame(resizeRaf)
  resizeObserver?.disconnect()
  resizeObserver = null
  window.removeEventListener('accent-theme-change', handleThemeOrFontChange)
  window.removeEventListener('font-size-change', handleThemeOrFontChange)
  window.removeEventListener('resize', scheduleResize)
  chartInstance?.dispose()
  chartInstance = null
  lastOptionFingerprint = ''
})

defineExpose({
  resize: scheduleResize,
  refresh: renderChart
})
</script>

<style scoped>
.echart-canvas-shell {
  position: relative;
  width: 100%;
  min-width: 0;
}

.echart-canvas-dom {
  width: 100%;
  height: 100%;
}

.echart-empty-state {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  border: 1px dashed rgba(148, 163, 184, 0.25);
}
</style>
