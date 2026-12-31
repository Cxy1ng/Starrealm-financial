<template>
  <Teleport to="body">
    <div
      v-if="splashState.visible"
      class="sr-splash-portal-root"
      :style="overlayThemeStyle"
      role="status"
      aria-live="polite"
      :aria-label="splashState.hint"
    >
      <div
        ref="overlayLayerRef"
        class="sr-p5-layer"
        :class="layerClasses"
        :style="dynamicMaskStyle"
        @click="handleLayerClick"
      >
        <canvas
          v-if="!splashState.reducedMotion"
          ref="starCanvasRef"
          class="sr-p5-stars"
          aria-hidden="true"
        />

        <div ref="logoStageRef" class="sr-p5-logo-stage" :class="{ 'is-locked': isLocked }">
          <template v-if="!splashState.reducedMotion">
            <div class="sr-p5-shockwave" />
            <div class="sr-p5-shockwave-2" />
          </template>

          <svg
            class="sr-p5-logo-svg"
            :class="{ 'is-locked': isLocked }"
            xmlns="http://www.w3.org/2000/svg"
            viewBox="0 0 200 200"
            width="108"
            height="108"
            aria-hidden="true"
          >
            <defs>
              <mask :id="carveMaskId">
                <rect x="0" y="0" width="200" height="200" fill="#ffffff" />
                <rect
                  x="28"
                  :y="cutLeftY"
                  width="38"
                  :height="cutHeight"
                  fill="#000000"
                />
                <rect
                  x="134"
                  y="86"
                  width="38"
                  :height="cutHeight"
                  fill="#000000"
                />
                <g :transform="satRootTransform">
                  <g :transform="wingsTransform">
                    <rect x="-84" y="-3.85" width="59" height="7.7" fill="#000000" />
                    <rect x="25" y="-3.85" width="59" height="7.7" fill="#000000" />
                  </g>
                </g>
              </mask>
              <clipPath :id="hexClipId">
                <path :d="HEX_OUTER_CLIP" />
              </clipPath>
            </defs>

            <!-- 动态旋切塑形层（锁止瞬间与最终无痕矢量路径无缝交接） -->
            <g
              v-if="!splashState.reducedMotion"
              class="sr-p5-planet-in"
              :class="{ 'is-instant': splashState.planetShownImmediately }"
              :style="{ opacity: isLocked ? 0 : 1 }"
            >
              <path
                fill="currentColor"
                fill-rule="evenodd"
                :mask="`url(#${carveMaskId})`"
                :d="CLOSED_HEX_PATH"
              />
              <g :clip-path="`url(#${hexClipId})`">
                <g :transform="satRootTransform">
                  <path fill="currentColor" fill-rule="evenodd" :d="CORE_PATH" />
                  <g :transform="wingsTransform">
                    <path fill="currentColor" :d="SOLAR_LEFT_WING" />
                    <path fill="currentColor" :d="SOLAR_RIGHT_WING" />
                  </g>
                </g>
              </g>
            </g>

            <!-- 锁止后点亮的星界完整品牌 Logo（减弱动效模式直接渲染此层） -->
            <g :style="{ opacity: isLocked || splashState.reducedMotion ? 1 : 0 }">
              <path fill="currentColor" :d="TOP_PATH" />
              <path fill="currentColor" :d="BOT_PATH" />
              <g transform="translate(100, 100) rotate(29)">
                <path fill="currentColor" fill-rule="evenodd" :d="CORE_PATH" />
              </g>
            </g>
          </svg>
        </div>

        <div class="sr-p5-brand-title" :class="{ 'is-instant': splashState.reducedMotion }">
          {{ t('common.brandName') }}
        </div>
        <div class="sr-p5-brand-sub" :class="{ 'is-instant': splashState.reducedMotion }">
          STAR REALM
        </div>

        <div class="sr-p5-hint" :class="{ 'is-instant': splashState.reducedMotion }">
          <span class="sr-live-dot" />
          <span>{{ splashState.hint }}</span>
        </div>

        <div
          v-if="showSkipHint"
          class="sr-p5-skip"
          role="button"
          tabindex="0"
          @click.stop="triggerSkip"
          @keydown.enter.stop="triggerSkip"
        >
          {{ t('splash.skipHint') }}
        </div>
      </div>

      <!-- 中心向外扩散揭幕时的聚光环边缘（真实宽高渲染锐利边缘光圈） -->
      <div
        v-show="haloState.active"
        class="sr-p5-expand-halo"
        :style="{
          left: anchorOrigin.x,
          top: anchorOrigin.y,
          width: `${haloState.diameter}px`,
          height: `${haloState.diameter}px`,
          opacity: haloState.opacity
        }"
        aria-hidden="true"
      />
    </div>
  </Teleport>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useDark } from '@vueuse/core'
import { useThemePalette } from '@/utils/theme.js'
import {
  SPLASH_EXIT_EXPAND_MS,
  computeCoreScale,
  computeRotationAndCut,
  computeWingScale,
  getSplashSceneConfig,
  useSplashTransition
} from '@/composables/useSplashTransition.js'

const TOP_PATH =
  'M 83 6 L 94 6 L 94 25.5 L 100 22 L 106 25.5 L 106 6 L 117 6 L 117 30 L 166 58 L 166 86 L 138 86 L 138 72 L 100 50 L 68.4 68.3 L 88 79.1 L 83.6 87.1 L 89.2 90.2 L 86 96 L 80.4 92.9 L 75.9 100.9 L 34 77.7 L 34 67.8 L 76.2 91.2 L 79.9 84.5 L 34 59.1 L 34 58 L 83 30 Z'
const BOT_PATH =
  'M 117 194 L 106 194 L 106 174.5 L 100 178 L 94 174.5 L 94 194 L 83 194 L 83 170 L 34 142 L 34 114 L 62 114 L 62 128 L 100 150 L 131.6 131.7 L 112 120.9 L 116.4 112.9 L 110.8 109.8 L 114 104 L 119.6 107.1 L 124.1 99.1 L 166 122.3 L 166 132.2 L 123.8 108.8 L 120.1 115.5 L 166 140.9 L 166 142 L 117 170 Z'
const CORE_PATH =
  'M -7.4 -15.4 L 7.4 -15.4 L 15.4 -7.4 L 15.4 7.4 L 7.4 15.4 L -7.4 15.4 L -15.4 7.4 L -15.4 -7.4 Z M 0 -8.7 A 8.7 8.7 0 1 1 0 8.7 A 8.7 8.7 0 1 1 0 -8.7 Z'
const CLOSED_HEX_PATH =
  'M 83 6 L 94 6 L 94 25.5 L 100 22 L 106 25.5 L 106 6 L 117 6 L 117 30 L 166 58 L 166 142 L 117 170 L 117 194 L 106 194 L 106 174.5 L 100 178 L 94 174.5 L 94 194 L 83 194 L 83 170 L 34 142 L 34 58 L 83 30 Z M 100 50 L 138 72 L 138 128 L 100 150 L 62 128 L 62 72 Z'
const HEX_OUTER_CLIP = 'M 100 22 L 166 58 L 166 142 L 100 178 L 34 142 L 34 58 Z'
const SOLAR_LEFT_WING =
  'M -14.2 -3.3 L -20.6 -3.3 L -20.6 -12.5 L -78 -12.5 L -78 -3.8 L -25.1 -3.8 L -25.1 3.8 L -78 3.8 L -78 12.5 L -20.6 12.5 L -20.6 3.3 L -14.2 3.3 Z'
const SOLAR_RIGHT_WING =
  'M 14.2 -3.3 L 20.6 -3.3 L 20.6 -12.5 L 78 -12.5 L 78 -3.8 L 25.1 -3.8 L 25.1 3.8 L 78 3.8 L 78 12.5 L 20.6 12.5 L 20.6 3.3 L 14.2 3.3 Z'

const { t } = useI18n()
const isDark = useDark()
const { currentPreset } = useThemePalette()
const { splashState, skipCurrentSplash, removePrebootSplash } = useSplashTransition()

const overlayLayerRef = ref(null)
const logoStageRef = ref(null)
const starCanvasRef = ref(null)

const isLocked = ref(false)
const satRootTransform = ref('translate(100, 100) rotate(-22) scale(0.001)')
const wingsTransform = ref('scale(0.01, 1)')
const cutHeight = ref('0')
const cutLeftY = ref('114')
const expandMask = ref('')
const showSkipHint = ref(false)

const anchorOrigin = reactive({
  x: '50%',
  y: '45%',
  cx: 0,
  cy: 0
})

const haloState = reactive({
  active: false,
  diameter: 0,
  opacity: 0
})

let carveRafId = null
let starRafId = null
let expandRafId = null
let skipHintTimer = null
let resizeHandler = null
let keydownHandler = null

const currentScene = computed(() => getSplashSceneConfig(splashState.value.mode))
const carveMaskId = computed(() => `srSplashCarveMask-${splashState.value.runId}`)
const hexClipId = computed(() => `srSplashHexClip-${splashState.value.runId}`)

const overlayThemeStyle = computed(() => {
  const preset = currentPreset.value
  const tm = currentScene.value.timing
  const offsetSec = (splashState.value.animAnchorMs || 0) / 1000
  const titleDelay = Math.max(0.08, tm.titleDelay - offsetSec).toFixed(2)
  const subDelay = Math.max(0.14, tm.subDelay - offsetSec).toFixed(2)
  const hintDelay = Math.max(0.18, tm.hintDelay - offsetSec).toFixed(2)

  return {
    '--sr-primary': preset.primary,
    '--sr-secondary': preset.secondary,
    '--sr-rgb': preset.rgb,
    '--sr-sec-rgb': preset.secondaryRgb || preset.rgb,
    '--sr-bg': isDark.value ? preset.darkPageBg : preset.lightPageBg,
    '--sr-text': isDark.value ? '#f8fafc' : '#0f172a',
    '--sr-sub': isDark.value ? '#8b9bb4' : '#475569',
    '--sr-origin-x': anchorOrigin.x,
    '--sr-origin-y': anchorOrigin.y,
    '--t-planet': `${(tm.planetMs / 1000).toFixed(2)}s`,
    '--t-planet-delay': `-${splashState.value.planetNegativeDelayMs || 0}ms`,
    '--t-title-dur': `${tm.titleDur}s`,
    '--t-title-delay': `${titleDelay}s`,
    '--t-sub-delay': `${subDelay}s`,
    '--t-hint-delay': `${hintDelay}s`
  }
})

const layerClasses = computed(() => {
  const { phase, direction, reducedMotion } = splashState.value
  return {
    'is-pre-cover': phase === 'pre-cover',
    'is-covering': phase === 'covering',
    'is-bursting': phase === 'exiting' && direction === 'expand' && !reducedMotion,
    'is-iris-contract': phase === 'exiting' && direction === 'contract' && !reducedMotion,
    'is-reduced-exit': phase === 'exiting' && reducedMotion,
    'is-exiting': phase === 'exiting'
  }
})

const dynamicMaskStyle = computed(() => {
  if (!expandMask.value) return {}
  return {
    webkitMaskImage: expandMask.value,
    maskImage: expandMask.value
  }
})

function stopMotionLoops() {
  if (carveRafId) {
    cancelAnimationFrame(carveRafId)
    carveRafId = null
  }
  if (starRafId) {
    cancelAnimationFrame(starRafId)
    starRafId = null
  }
  if (expandRafId) {
    cancelAnimationFrame(expandRafId)
    expandRafId = null
  }
  if (skipHintTimer) {
    clearTimeout(skipHintTimer)
    skipHintTimer = null
  }
}

function detachGlobalListeners() {
  if (resizeHandler && typeof window !== 'undefined') {
    window.removeEventListener('resize', resizeHandler)
    resizeHandler = null
  }
  if (keydownHandler && typeof window !== 'undefined') {
    window.removeEventListener('keydown', keydownHandler)
    keydownHandler = null
  }
}

function measureLogoOrigin() {
  const vw = window.innerWidth || 1280
  const vh = window.innerHeight || 720
  let cx = vw * 0.5
  let cy = vh * 0.45
  const rect = logoStageRef.value?.getBoundingClientRect()
  if (rect && rect.width > 0 && rect.height > 0) {
    cx = rect.left + rect.width / 2
    cy = rect.top + rect.height / 2
  }
  anchorOrigin.cx = cx
  anchorOrigin.cy = cy
  anchorOrigin.x = `${cx.toFixed(1)}px`
  anchorOrigin.y = `${cy.toFixed(1)}px`
  return { cx, cy, vw, vh }
}

function resetVisualState() {
  isLocked.value = false
  satRootTransform.value = 'translate(100, 100) rotate(-22) scale(0.001)'
  wingsTransform.value = 'scale(0.01, 1)'
  cutHeight.value = '0'
  cutLeftY.value = '114'
  expandMask.value = ''
  showSkipHint.value = false
  haloState.active = false
  haloState.diameter = 0
  haloState.opacity = 0
}

function startStarCanvas() {
  const canvas = starCanvasRef.value
  if (!canvas || splashState.value.reducedMotion) return
  const ctx = canvas.getContext('2d')
  if (!ctx) return

  let width = 0
  let height = 0
  let stars = []

  const setupSize = () => {
    const dpr = Math.min(window.devicePixelRatio || 1, 2)
    width = window.innerWidth || 1280
    height = window.innerHeight || 720
    canvas.width = width * dpr
    canvas.height = height * dpr
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    stars = Array.from({ length: 22 }, () => ({
      x: Math.random() * width,
      y: Math.random() * height,
      r: Math.random() * 0.9 + 0.85,
      phase: Math.random() * Math.PI * 2,
      speed: 0.015 + Math.random() * 0.02,
      vy: -(0.07 + Math.random() * 0.12)
    }))
  }

  setupSize()
  resizeHandler = setupSize
  window.addEventListener('resize', resizeHandler)

  const draw = () => {
    ctx.clearRect(0, 0, width, height)
    const particleRgb = isDark.value ? '226, 232, 240' : currentPreset.value.rgb
    for (const s of stars) {
      s.phase += s.speed
      s.y += s.vy
      if (s.y < -4) s.y = height + 4
      const pulse = 0.5 + 0.5 * Math.sin(s.phase)
      const alpha = isDark.value ? 0.18 + 0.36 * pulse : 0.28 + 0.34 * pulse
      ctx.beginPath()
      ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2)
      ctx.fillStyle = `rgba(${particleRgb}, ${alpha.toFixed(2)})`
      ctx.fill()
    }
    starRafId = requestAnimationFrame(draw)
  }
  starRafId = requestAnimationFrame(draw)
}

function startCarveAnimation() {
  if (splashState.value.reducedMotion) {
    isLocked.value = true
    return
  }

  const timing = currentScene.value.timing
  const anchorOffset = splashState.value.animAnchorMs || 0
  const animOriginTs = performance.now() - anchorOffset
  const runIdAtStart = splashState.value.runId

  const tick = (now) => {
    if (!splashState.value.visible || splashState.value.runId !== runIdAtStart) return
    const elapsed = now - animOriginTs

    const coreScale = computeCoreScale(elapsed, timing)
    const wingScale = computeWingScale(elapsed, timing)
    const { rotT, angle, cutHeight: cutH, isLocked: reachedEnd } = computeRotationAndCut(elapsed, timing)

    const rootScale = rotT > 0 ? 1 : coreScale
    satRootTransform.value = `translate(100, 100) rotate(${angle.toFixed(2)}) scale(${rootScale.toFixed(3)})`
    wingsTransform.value = `scale(${wingScale.toFixed(3)}, 1)`
    cutLeftY.value = (114 - cutH).toFixed(2)
    cutHeight.value = cutH.toFixed(2)

    if (!reachedEnd) {
      carveRafId = requestAnimationFrame(tick)
    } else {
      isLocked.value = true
      carveRafId = null
    }
  }

  carveRafId = requestAnimationFrame(tick)
}

function runOutwardExpand() {
  if (splashState.value.reducedMotion) return
  if (carveRafId) {
    cancelAnimationFrame(carveRafId)
    carveRafId = null
  }
  isLocked.value = true
  showSkipHint.value = false

  const { cx, cy, vw, vh } = measureLogoOrigin()
  const maxRadius = Math.hypot(Math.max(cx, vw - cx), Math.max(cy, vh - cy)) + 16
  const startTs = performance.now()
  const duration = SPLASH_EXIT_EXPAND_MS
  const runIdAtExit = splashState.value.runId
  haloState.active = true

  const step = (now) => {
    if (!splashState.value.visible || splashState.value.runId !== runIdAtExit) return
    const rawT = Math.min(1, (now - startTs) / duration)
    // 五次方缓动，中心先蓄势再平稳爆破扩散
    const ease = rawT < 0.5
      ? 16 * rawT * rawT * rawT * rawT * rawT
      : 1 - Math.pow(-2 * rawT + 2, 5) / 2
    const rPx = ease * maxRadius
    expandMask.value = `radial-gradient(circle at ${cx.toFixed(1)}px ${cy.toFixed(1)}px, transparent ${rPx.toFixed(1)}px, #000 ${(rPx + 1.5).toFixed(1)}px)`
    haloState.diameter = Math.round(rPx * 2)
    haloState.opacity = rawT < 0.15
      ? Number((rawT / 0.15).toFixed(2))
      : Number(Math.max(0, 1 - (rawT - 0.15) / 0.72).toFixed(2))

    if (rawT < 1) {
      expandRafId = requestAnimationFrame(step)
    } else {
      haloState.active = false
      haloState.opacity = 0
      expandRafId = null
    }
  }

  expandRafId = requestAnimationFrame(step)
}

function triggerSkip() {
  if (!splashState.value.allowSkip || splashState.value.phase !== 'playing') return
  skipCurrentSplash()
}

function handleLayerClick() {
  triggerSkip()
}

function attachSkipListener() {
  if (!splashState.value.allowSkip) return
  keydownHandler = (e) => {
    if (e.key === 'Escape') {
      triggerSkip()
    }
  }
  window.addEventListener('keydown', keydownHandler)
  skipHintTimer = setTimeout(() => {
    if (splashState.value.visible && splashState.value.phase === 'playing' && splashState.value.allowSkip) {
      showSkipHint.value = true
    }
  }, 360)
}

watch(
  () => splashState.value.runId,
  async (runId) => {
    stopMotionLoops()
    detachGlobalListeners()
    resetVisualState()
    if (!runId || !splashState.value.visible) return

    await nextTick()
    if (!splashState.value.visible || splashState.value.runId !== runId) return

    // 在新遮罩完全就位的一帧后撤下静态预加载节点，确保 0 帧空白或跳变
    if (splashState.value.mode === 'boot') {
      requestAnimationFrame(() => removePrebootSplash())
    }

    measureLogoOrigin()
    startStarCanvas()
    attachSkipListener()
    if (splashState.value.phase === 'playing') {
      startCarveAnimation()
    }
  },
  { immediate: true }
)

watch(
  () => splashState.value.phase,
  (phase, prevPhase) => {
    if (phase === 'playing' && (prevPhase === 'covering' || prevPhase === 'pre-cover')) {
      measureLogoOrigin()
      startCarveAnimation()
    } else if (phase === 'exiting') {
      showSkipHint.value = false
      measureLogoOrigin()
      if (splashState.value.direction === 'expand') {
        runOutwardExpand()
      }
    } else if (phase === 'idle') {
      stopMotionLoops()
      detachGlobalListeners()
      resetVisualState()
    }
  }
)

onBeforeUnmount(() => {
  stopMotionLoops()
  detachGlobalListeners()
})
</script>

<style scoped>
.sr-splash-portal-root {
  position: fixed;
  inset: 0;
  z-index: 9999;
  pointer-events: none;
  font-family: 'Plus Jakarta Sans', 'Noto Sans SC', -apple-system, BlinkMacSystemFont, 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

.sr-p5-layer {
  position: fixed;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--sr-text);
  background:
    radial-gradient(circle at 50% 48%, rgba(var(--sr-rgb), 0.16), transparent 56%),
    var(--sr-bg);
  clip-path: circle(150% at var(--sr-origin-x, 50%) var(--sr-origin-y, 45%));
  transition: clip-path 0.72s cubic-bezier(0.76, 0, 0.24, 1), opacity 0.14s ease-out;
  will-change: clip-path, mask-image, opacity;
  pointer-events: auto;
  user-select: none;
}

.sr-p5-layer.is-pre-cover {
  opacity: 0;
}

.sr-p5-layer.is-pre-cover .sr-p5-planet-in,
.sr-p5-layer.is-pre-cover .sr-p5-brand-title,
.sr-p5-layer.is-pre-cover .sr-p5-brand-sub,
.sr-p5-layer.is-pre-cover .sr-p5-hint,
.sr-p5-layer.is-covering .sr-p5-planet-in,
.sr-p5-layer.is-covering .sr-p5-brand-title,
.sr-p5-layer.is-covering .sr-p5-brand-sub,
.sr-p5-layer.is-covering .sr-p5-hint {
  animation: none !important;
  opacity: 0 !important;
}

.sr-p5-layer.is-iris-contract {
  clip-path: circle(0% at var(--sr-origin-x, 50%) var(--sr-origin-y, 45%));
  pointer-events: none;
}

.sr-p5-layer.is-reduced-exit {
  opacity: 0;
  transition: opacity 0.24s ease;
  pointer-events: none;
}

.sr-p5-layer.is-exiting {
  pointer-events: none;
}

.sr-p5-stars {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

.sr-p5-expand-halo {
  position: fixed;
  left: 50%;
  top: 48%;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  pointer-events: none;
  z-index: 10000;
  border: 1.5px solid rgba(var(--sr-sec-rgb), 0.72);
  box-shadow:
    0 0 24px 2px rgba(var(--sr-rgb), 0.42),
    inset 0 0 18px rgba(var(--sr-sec-rgb), 0.24);
}

.sr-p5-logo-stage {
  position: relative;
  width: 148px;
  height: 148px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.sr-p5-planet-in {
  transform-origin: 100px 100px;
  animation: srP5PlanetIn var(--t-planet, 0.45s) cubic-bezier(0.22, 1, 0.36, 1) var(--t-planet-delay, 0ms) both;
}

.sr-p5-planet-in.is-instant {
  animation: none;
  transform: scale(1);
}

@keyframes srP5PlanetIn {
  0% {
    opacity: 0;
    transform: scale(0.84);
  }
  100% {
    opacity: 1;
    transform: scale(1);
  }
}

.sr-p5-logo-svg {
  position: relative;
  z-index: 2;
  color: var(--sr-text);
  transition: filter 0.35s ease, transform 0.55s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.4s ease;
}

.sr-p5-logo-svg.is-locked {
  filter: drop-shadow(0 0 14px rgba(var(--sr-rgb), 0.38));
}

.sr-p5-layer.is-bursting .sr-p5-logo-svg {
  transform: scale(1.16);
  opacity: 0;
}

.sr-p5-shockwave,
.sr-p5-shockwave-2 {
  position: absolute;
  width: 120px;
  height: 120px;
  border-radius: 50%;
  opacity: 0;
  transform: scale(0.45);
  pointer-events: none;
}

.sr-p5-shockwave {
  border: 1.5px solid var(--sr-secondary);
}

.sr-p5-shockwave-2 {
  border: 1px solid var(--sr-primary);
}

.sr-p5-logo-stage.is-locked .sr-p5-shockwave {
  animation: srP5Shock 0.78s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}

.sr-p5-logo-stage.is-locked .sr-p5-shockwave-2 {
  animation: srP5Shock 0.96s 0.08s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}

@keyframes srP5Shock {
  0% {
    opacity: 0.85;
    transform: scale(0.48);
  }
  100% {
    opacity: 0;
    transform: scale(2.05);
  }
}

.sr-p5-brand-title {
  margin-top: 14px;
  font-size: 21px;
  font-weight: 700;
  line-height: 1.4;
  letter-spacing: 0.44em;
  padding-left: 0.44em;
  color: var(--sr-text);
  opacity: 0;
  animation: srP5LetterSettle var(--t-title-dur, 0.65s) var(--t-title-delay, 0.98s) cubic-bezier(0.22, 1, 0.36, 1) forwards;
  transition: opacity 0.25s ease, transform 0.35s ease;
}

@keyframes srP5LetterSettle {
  0% {
    opacity: 0;
    letter-spacing: 0.68em;
    transform: translateY(6px);
  }
  100% {
    opacity: 1;
    letter-spacing: 0.34em;
    transform: translateY(0);
  }
}

.sr-p5-brand-sub {
  margin-top: 4px;
  font-size: 10px;
  font-weight: 600;
  line-height: 1.4;
  letter-spacing: 0.36em;
  padding-left: 0.36em;
  color: var(--sr-sub);
  opacity: 0;
  animation: srP5FadeUp 0.5s var(--t-sub-delay, 1.12s) ease forwards;
  transition: opacity 0.2s ease;
}

.sr-p5-hint {
  margin-top: 22px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  line-height: 1.5;
  letter-spacing: 0.08em;
  color: var(--sr-sub);
  opacity: 0;
  animation: srP5FadeUp 0.5s var(--t-hint-delay, 1.22s) ease forwards;
  transition: opacity 0.2s ease;
}

.sr-p5-brand-title.is-instant,
.sr-p5-brand-sub.is-instant,
.sr-p5-hint.is-instant {
  animation: none;
  opacity: 1;
}

.sr-p5-brand-title.is-instant {
  letter-spacing: 0.34em;
  padding-left: 0.34em;
}

@keyframes srP5FadeUp {
  0% {
    opacity: 0;
    transform: translateY(5px);
  }
  100% {
    opacity: 0.85;
    transform: translateY(0);
  }
}

.sr-p5-layer.is-bursting .sr-p5-brand-title,
.sr-p5-layer.is-bursting .sr-p5-brand-sub,
.sr-p5-layer.is-bursting .sr-p5-hint {
  opacity: 0 !important;
  animation: none;
}

.sr-live-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--sr-secondary);
  box-shadow: 0 0 8px var(--sr-secondary);
  animation: srPulseDot 1.6s ease-in-out infinite;
}

@keyframes srPulseDot {
  0%,
  100% {
    opacity: 0.5;
    transform: scale(0.9);
  }
  50% {
    opacity: 1;
    transform: scale(1.2);
  }
}

.sr-p5-skip {
  position: fixed;
  bottom: 28px;
  left: 50%;
  transform: translateX(-50%);
  padding: 5px 14px;
  border-radius: 999px;
  font-size: 12px;
  letter-spacing: 0.06em;
  color: var(--sr-sub);
  background: rgba(var(--sr-rgb), 0.08);
  border: 1px solid rgba(var(--sr-rgb), 0.18);
  cursor: pointer;
  opacity: 0.62;
  transition: opacity 0.2s ease, background 0.2s ease, transform 0.2s ease;
}

.sr-p5-skip:hover,
.sr-p5-skip:focus-visible {
  opacity: 0.96;
  background: rgba(var(--sr-rgb), 0.15);
  outline: none;
}
</style>
