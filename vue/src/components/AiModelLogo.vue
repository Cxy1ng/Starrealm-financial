<template>
  <span
    class="ai-brand-logo"
    :class="{ 'is-mono': useMono }"
    :style="wrapperStyle"
    :aria-label="normalizedBrand"
  >
    <span v-if="renderedSvg" class="svg-slot" v-html="renderedSvg"></span>
    <!-- 未知小众模型回退：通用星界节点 SVG -->
    <svg v-else viewBox="0 0 24 24" width="1em" height="1em" fill="none" class="fallback-svg">
      <rect x="5" y="5" width="14" height="14" rx="3.5" stroke="currentColor" stroke-width="1.8" />
      <circle cx="12" cy="12" r="2.6" fill="currentColor" />
      <path
        d="M9 2.5v2.5M15 2.5v2.5M9 19v2.5M15 19v2.5M2.5 9H5M2.5 15H5M19 9h2.5M19 15h2.5"
        stroke="currentColor"
        stroke-width="1.7"
        stroke-linecap="round"
      />
    </svg>
  </span>
</template>

<script setup>
import { computed, useId } from 'vue'
import { AI_MODEL_ICONS } from '@/assets/ai-logos/aiModelIcons.js'
import { resolveBrandKey } from '@/utils/aiModel.js'

const props = defineProps({
  brand: {
    type: String,
    default: ''
  },
  modelId: {
    type: String,
    default: ''
  },
  size: {
    type: [Number, String],
    default: 20
  },
  tone: {
    type: String,
    default: 'color' // 'color' 渲染官方彩色 SVG；'light' 渲染单色反白；'mono' 渲染跟随文字单色
  }
})

const uid = useId().replace(/[^a-zA-Z0-9_-]/g, '')

const BRAND_ALIAS = {
  openai: 'gpt',
  llama: 'meta',
  ernie: 'wenxin',
  moonshot: 'kimi',
  zhipu: 'glm'
}

const normalizedBrand = computed(() => {
  const raw = String(props.brand || resolveBrandKey(props.modelId) || 'generic').trim().toLowerCase()
  return BRAND_ALIAS[raw] || raw
})

const useMono = computed(() => props.tone === 'light' || props.tone === 'mono')

const scopeSvgGradientIds = (svgText) => {
  if (!svgText) return ''
  // 为多实例场景重写渐变 ID，避免隐藏节点导致 url(#...) 引用失效
  return svgText
    .replace(/id="(sr-[^"]+)"/g, `id="$1-${uid}"`)
    .replace(/url\(#(sr-[^)]+)\)/g, `url(#$1-${uid})`)
}

const renderedSvg = computed(() => {
  const entry = AI_MODEL_ICONS[normalizedBrand.value]
  if (!entry) return ''
  const rawSvg = useMono.value ? (entry.mono || entry.color) : (entry.color || entry.mono)
  return scopeSvgGradientIds(rawSvg)
})

const wrapperStyle = computed(() => {
  const px = Number(props.size) || 20
  return {
    fontSize: `${px}px`,
    width: `${px}px`,
    height: `${px}px`,
    color: props.tone === 'light' ? '#ffffff' : 'var(--el-text-color-primary)'
  }
})
</script>

<style scoped>
.ai-brand-logo {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  line-height: 1;
  user-select: none;
}

.svg-slot {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1em;
  height: 1em;
  line-height: 1;
}

.svg-slot :deep(svg),
.fallback-svg {
  display: block;
  width: 1em;
  height: 1em;
}
</style>
