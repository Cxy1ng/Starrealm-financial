<template>
  <svg
    class="sr-flag-svg"
    :class="[`is-${rounded}`, { 'has-border': bordered && rounded === 'sm' }]"
    :width="resolvedWidth"
    :height="resolvedHeight"
    viewBox="0 0 24 24"
    aria-hidden="true"
  >
    <defs>
      <clipPath :id="clipId">
        <circle cx="12" cy="12" r="12" />
      </clipPath>
    </defs>

    <g :clip-path="isCircular ? `url(#${clipId})` : undefined">
      <!-- 中国五星红旗 -->
      <template v-if="countryCode === 'CN'">
        <rect width="24" height="24" fill="#DE2910" />
        <polygon
          fill="#FFDE00"
          points="8.2,6.45 8.92,8.61 11.2,8.63 9.36,9.98 10.05,12.15 8.2,10.82 6.35,12.15 7.04,9.98 5.2,8.63 7.48,8.61"
        />
        <circle cx="12.6" cy="5.4" r="0.92" fill="#FFDE00" />
        <circle cx="14.5" cy="7.6" r="0.92" fill="#FFDE00" />
        <circle cx="14.3" cy="10.4" r="0.92" fill="#FFDE00" />
        <circle cx="12.3" cy="12.6" r="0.92" fill="#FFDE00" />
      </template>

      <!-- 美国星条旗 -->
      <template v-else-if="countryCode === 'US'">
        <rect width="24" height="24" fill="#FFFFFF" />
        <g fill="#B22234">
          <rect y="0" width="24" height="1.85" />
          <rect y="3.69" width="24" height="1.85" />
          <rect y="7.38" width="24" height="1.85" />
          <rect y="11.08" width="24" height="1.85" />
          <rect y="14.77" width="24" height="1.85" />
          <rect y="18.46" width="24" height="1.85" />
          <rect y="22.15" width="24" height="1.85" />
        </g>
        <rect width="12.6" height="12.92" fill="#3C3B6E" />
        <g fill="#FFFFFF">
          <circle cx="6.4" cy="4.4" r="0.72" />
          <circle cx="8.8" cy="4.4" r="0.72" />
          <circle cx="11.2" cy="4.4" r="0.72" />
          <circle cx="4.8" cy="6.5" r="0.72" />
          <circle cx="7.6" cy="6.5" r="0.72" />
          <circle cx="10.4" cy="6.5" r="0.72" />
          <circle cx="3.6" cy="8.6" r="0.72" />
          <circle cx="6.4" cy="8.6" r="0.72" />
          <circle cx="8.8" cy="8.6" r="0.72" />
          <circle cx="11.2" cy="8.6" r="0.72" />
          <circle cx="4.8" cy="10.7" r="0.72" />
          <circle cx="7.6" cy="10.7" r="0.72" />
          <circle cx="10.4" cy="10.7" r="0.72" />
        </g>
      </template>

      <!-- 日本日章旗 -->
      <template v-else-if="countryCode === 'JP'">
        <rect width="24" height="24" fill="#FFFFFF" />
        <circle cx="12" cy="12" r="5.6" fill="#BC002D" />
      </template>

      <!-- 德国黑红金三色旗 -->
      <template v-else>
        <rect y="0" width="24" height="8" fill="#111827" />
        <rect y="8" width="24" height="8" fill="#DD0000" />
        <rect y="16" width="24" height="8" fill="#FFCE00" />
      </template>
    </g>

    <!-- 圆形国旗内描边，防止浅色模式下白底边缘融入背景 -->
    <circle
      v-if="bordered && isCircular"
      cx="12"
      cy="12"
      r="11.55"
      fill="none"
      stroke="rgba(148, 163, 184, 0.45)"
      stroke-width="0.9"
    />
  </svg>
</template>

<script setup>
import { computed, useId } from 'vue'

/**
 * 圆形国旗图标组件，支持中/美/日/德四套 1:1 矢量徽章渲染。
 */
const props = defineProps({
  locale: { type: String, default: 'zh-CN' },
  size: { type: [Number, String], default: null },
  width: { type: [Number, String], default: 20 },
  height: { type: [Number, String], default: 20 },
  rounded: { type: String, default: 'circle' },
  bordered: { type: Boolean, default: true }
})

const rawUid = useId()
const clipId = `sr-flag-clip-${rawUid.replace(/[^a-zA-Z0-9_-]/g, '')}`

const resolvedWidth = computed(() => props.size ?? props.width)
const resolvedHeight = computed(() => props.size ?? props.height)
const isCircular = computed(() => props.rounded === 'circle' || props.rounded === 'pill')

const countryCode = computed(() => {
  const val = String(props.locale || '').toLowerCase()
  if (val.startsWith('en')) return 'US'
  if (val.startsWith('ja')) return 'JP'
  if (val.startsWith('de')) return 'DE'
  return 'CN'
})
</script>

<style scoped>
.sr-flag-svg {
  display: inline-block;
  flex-shrink: 0;
  vertical-align: middle;
  overflow: hidden;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.22);
}

.sr-flag-svg.is-circle,
.sr-flag-svg.is-pill {
  border-radius: 50%;
}

.sr-flag-svg.is-sm {
  border-radius: 3px;
}

.sr-flag-svg.has-border {
  outline: 1px solid rgba(148, 163, 184, 0.34);
  outline-offset: -1px;
}
</style>
