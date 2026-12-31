<template>
  <svg
    class="sr-flag-svg"
    :class="[`is-${rounded}`, { 'has-border': bordered }]"
    :width="width"
    :height="height"
    viewBox="0 0 28 20"
    aria-hidden="true"
  >
    <!-- 中国五星红旗 -->
    <template v-if="countryCode === 'CN'">
      <rect width="28" height="20" fill="#DE2910" />
      <polygon fill="#FFDE00" points="6.2,3.1 6.95,5.35 9.3,5.35 7.4,6.75 8.1,9.0 6.2,7.62 4.3,9.0 5.0,6.75 3.1,5.35 5.45,5.35" />
      <circle cx="11.2" cy="2.6" r="0.85" fill="#FFDE00" />
      <circle cx="12.7" cy="4.7" r="0.85" fill="#FFDE00" />
      <circle cx="12.5" cy="7.3" r="0.85" fill="#FFDE00" />
      <circle cx="10.8" cy="9.2" r="0.85" fill="#FFDE00" />
    </template>

    <!-- 美国星条旗 -->
    <template v-else-if="countryCode === 'US'">
      <rect width="28" height="20" fill="#FFFFFF" />
      <g fill="#B22234">
        <rect y="0" width="28" height="1.54" />
        <rect y="3.08" width="28" height="1.54" />
        <rect y="6.15" width="28" height="1.54" />
        <rect y="9.23" width="28" height="1.54" />
        <rect y="12.31" width="28" height="1.54" />
        <rect y="15.38" width="28" height="1.54" />
        <rect y="18.46" width="28" height="1.54" />
      </g>
      <rect width="12.6" height="10.77" fill="#3C3B6E" />
      <g fill="#FFFFFF">
        <circle cx="2.3" cy="2.2" r="0.7" />
        <circle cx="5.2" cy="2.2" r="0.7" />
        <circle cx="8.1" cy="2.2" r="0.7" />
        <circle cx="10.6" cy="2.2" r="0.7" />
        <circle cx="3.7" cy="4.3" r="0.7" />
        <circle cx="6.6" cy="4.3" r="0.7" />
        <circle cx="9.5" cy="4.3" r="0.7" />
        <circle cx="2.3" cy="6.4" r="0.7" />
        <circle cx="5.2" cy="6.4" r="0.7" />
        <circle cx="8.1" cy="6.4" r="0.7" />
        <circle cx="10.6" cy="6.4" r="0.7" />
        <circle cx="3.7" cy="8.5" r="0.7" />
        <circle cx="6.6" cy="8.5" r="0.7" />
        <circle cx="9.5" cy="8.5" r="0.7" />
      </g>
    </template>

    <!-- 日本日章旗 -->
    <template v-else-if="countryCode === 'JP'">
      <rect width="28" height="20" fill="#FFFFFF" />
      <circle cx="14" cy="10" r="5.6" fill="#BC002D" />
    </template>

    <!-- 德国黑红金三色旗 -->
    <template v-else>
      <rect y="0" width="28" height="6.67" fill="#111827" />
      <rect y="6.67" width="28" height="6.67" fill="#DD0000" />
      <rect y="13.33" width="28" height="6.67" fill="#FFCE00" />
    </template>
  </svg>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  locale: { type: String, default: 'zh-CN' },
  width: { type: [Number, String], default: 20 },
  height: { type: [Number, String], default: 14 },
  rounded: { type: String, default: 'sm' },
  bordered: { type: Boolean, default: true }
})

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
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.22);
}

.sr-flag-svg.is-sm {
  border-radius: 3px;
}

.sr-flag-svg.is-pill {
  border-radius: 999px;
}

.sr-flag-svg.has-border {
  outline: 1px solid rgba(148, 163, 184, 0.34);
  outline-offset: -1px;
}
</style>
