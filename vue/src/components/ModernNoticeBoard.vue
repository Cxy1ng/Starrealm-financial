<template>
  <section
      class="modern-notice-board"
      :class="{ 'is-paused': isAutoPaused }"
      @mouseenter="isHovering = true"
      @mouseleave="isHovering = false"
      @focusin="isFocused = true"
      @focusout="handleFocusOut"
  >
    <div class="board-header">
      <div class="board-title-group">
        <span class="board-icon-wrap">
          <el-icon><Bell /></el-icon>
        </span>
        <div class="board-title-meta">
          <h3 class="board-title">{{ displayTitle }}</h3>
          <span class="board-count-chip num-font" v-if="notices.length">{{ t('noticeBoard.countChip', { count: notices.length }) }}</span>
        </div>
      </div>

      <div class="board-controls" v-if="notices.length">
        <template v-if="notices.length > 1">
          <el-button
              circle
              size="small"
              class="nav-circle-btn"
              :aria-label="t('noticeBoard.prevAria')"
              :title="t('noticeBoard.prevTitle')"
              @click="goStep(-1, 'down')"
          >
            <el-icon><ArrowUp /></el-icon>
          </el-button>
          <span class="index-badge num-font">{{ activeIndex + 1 }} / {{ notices.length }}</span>
          <el-button
              circle
              size="small"
              class="nav-circle-btn"
              :aria-label="t('noticeBoard.nextAria')"
              :title="t('noticeBoard.nextTitle')"
              @click="goStep(1, 'up')"
          >
            <el-icon><ArrowDown /></el-icon>
          </el-button>
        </template>

        <el-button
            size="small"
            plain
            class="all-notices-btn"
            @click="openAllDialog"
        >
          {{ t('noticeBoard.allBtn') }}
        </el-button>
      </div>
    </div>

    <div v-if="notices.length && activeNotice" class="board-stage">
      <!-- 左侧：自动向上滚动主视窗（点击打开全文详情） -->
      <div class="stage-spotlight-wrap">
        <div
            class="spotlight-viewport"
            role="button"
            tabindex="0"
            :aria-label="t('noticeBoard.viewNoticeAria', { title: activeNotice.title })"
            @click="openDetail(activeIndex)"
            @keydown.enter.prevent="openDetail(activeIndex)"
        >
          <Transition :name="slideDirection === 'up' ? 'sr-notice-up' : 'sr-notice-down'" mode="out-in">
            <div :key="`${activeNotice.id}-${activeIndex}`" class="spotlight-slide">
              <div class="slide-meta-row">
                <div class="slide-badges">
                  <span v-if="activeIndex === 0" class="latest-badge">{{ t('noticeBoard.latestBadge') }}</span>
                  <span class="seq-badge num-font">#{{ String(activeIndex + 1).padStart(2, '0') }}</span>
                </div>
                <div class="slide-time-author num-font">
                  <span v-if="activeNotice.user">{{ activeNotice.user }}</span>
                  <span v-if="activeNotice.user && activeNotice.time" class="meta-dot">·</span>
                  <span v-if="activeNotice.time">{{ formatNoticeTime(activeNotice.time) }}</span>
                </div>
              </div>

              <h4 class="slide-title">{{ activeNotice.title }}</h4>
              <p class="slide-content">{{ activeNotice.content }}</p>

              <div class="slide-foot">
                <span class="read-more-link">{{ t('noticeBoard.readMore') }}</span>
              </div>
            </div>
          </Transition>
        </div>

        <div
            v-if="notices.length > 1 && !reducedMotion"
            class="cycle-progress-track"
            aria-hidden="true"
        >
          <div
              :key="`progress-${cycleKey}`"
              class="cycle-progress-fill"
              :style="{ animationDuration: `${intervalMs}ms` }"
              @animationend="handleCycleEnd"
          ></div>
        </div>
      </div>

      <!-- 右侧：伴随高亮同步平滑滚动的队列目录 -->
      <div
          v-if="notices.length > 1"
          ref="queueListRef"
          class="stage-queue-list"
          :aria-label="t('noticeBoard.quickListAria')"
      >
        <button
            v-for="(item, idx) in notices"
            :key="item.id || idx"
            type="button"
            class="queue-item"
            :class="{ 'is-active': idx === activeIndex }"
            @click="jumpToIndex(idx)"
        >
          <span class="queue-idx num-font">{{ String(idx + 1).padStart(2, '0') }}</span>
          <div class="queue-text">
            <div class="queue-item-title">{{ item.title }}</div>
            <div class="queue-item-time num-font">{{ formatNoticeTime(item.time) }}</div>
          </div>
          <span v-if="idx === 0" class="queue-new-dot" :title="t('noticeBoard.latestTitle')"></span>
        </button>
      </div>
    </div>

    <div v-if="notices.length > 1" class="mobile-dots-bar">
      <button
          v-for="(item, idx) in notices"
          :key="`dot-${item.id || idx}`"
          type="button"
          class="dot-pill"
          :class="{ 'is-active': idx === activeIndex }"
          :aria-label="t('noticeBoard.dotAria', { index: idx + 1 })"
          @click="jumpToIndex(idx)"
      ></button>
    </div>

    <div v-if="!notices.length" class="board-empty">
      <el-empty :description="t('noticeBoard.emptyDesc')" :image-size="64" />
    </div>

    <!-- 单条公告全文阅读弹窗 -->
    <el-dialog
        v-model="detailVisible"
        :title="t('noticeBoard.detailTitle')"
        width="min(calc(580px * var(--app-font-scale, 1)), 92vw)"
        align-center
        append-to-body
        destroy-on-close
    >
      <div v-if="detailNotice" class="dialog-notice-detail">
        <div class="detail-head">
          <h3 class="detail-title">{{ detailNotice.title }}</h3>
          <div class="detail-meta num-font">
            <span>{{ t('noticeBoard.publisher', { name: detailNotice.user || t('noticeBoard.systemAdmin') }) }}</span>
            <span v-if="detailNotice.time">{{ t('noticeBoard.publishTime', { time: formatNoticeTime(detailNotice.time) }) }}</span>
          </div>
        </div>
        <div class="detail-body">{{ detailNotice.content }}</div>
      </div>
      <template #footer>
        <div class="dialog-footer-bar">
          <div v-if="notices.length > 1" class="detail-switch-btns">
            <el-button size="small" plain @click="switchDetail(-1)">{{ t('noticeBoard.prevTitle') }}</el-button>
            <span class="index-badge num-font">{{ detailIndex + 1 }} / {{ notices.length }}</span>
            <el-button size="small" plain @click="switchDetail(1)">{{ t('noticeBoard.nextTitle') }}</el-button>
          </div>
          <el-button type="primary" @click="detailVisible = false">{{ t('common.close') }}</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 全部公告总览弹窗 -->
    <el-dialog
        v-model="allVisible"
        :title="t('noticeBoard.allTitle')"
        width="min(calc(640px * var(--app-font-scale, 1)), 92vw)"
        align-center
        append-to-body
        destroy-on-close
    >
      <div class="all-notices-scroll">
        <div
            v-for="(item, idx) in notices"
            :key="`all-${item.id || idx}`"
            class="all-notice-card"
            :class="{ 'is-highlighted': idx === activeIndex }"
            @click="selectFromAllDialog(idx)"
        >
          <div class="all-card-head">
            <div class="all-card-title-row">
              <span v-if="idx === 0" class="latest-badge">{{ t('noticeBoard.latestBadge') }}</span>
              <span class="all-card-title">{{ item.title }}</span>
            </div>
            <span class="all-card-time num-font">{{ formatNoticeTime(item.time) }}</span>
          </div>
          <p class="all-card-content">{{ item.content }}</p>
          <div class="all-card-foot">{{ t('noticeBoard.publisher', { name: item.user || t('noticeBoard.systemAdmin') }) }}</div>
        </div>
      </div>
      <template #footer>
        <el-button type="primary" @click="allVisible = false">{{ t('common.close') }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArrowDown, ArrowUp, Bell } from '@element-plus/icons-vue'
import { stepNoticeIndex } from '@/utils/homeDashboard.js'
import { localePrefsRef } from '@/i18n/index.js'
import { formatLocalizedDate } from '@/utils/localePrefs.js'

const { t } = useI18n()
const formatNoticeTime = (raw) => (raw ? formatLocalizedDate(raw, { ...localePrefsRef.value, withTime: true }) : '')

const props = defineProps({
  notices: {
    type: Array,
    default: () => [],
  },
  intervalMs: {
    type: Number,
    default: 5200,
  },
  title: {
    type: String,
    default: '',
  },
})

const displayTitle = computed(() => props.title || t('noticeBoard.defaultTitle'))

const activeIndex = ref(0)
const cycleKey = ref(0)
const slideDirection = ref('up')
const isHovering = ref(false)
const isFocused = ref(false)
const isTabHidden = ref(typeof document !== 'undefined' ? document.hidden : false)
const reducedMotion = ref(false)
const pendingCycleAdvance = ref(false)

const detailVisible = ref(false)
const detailIndex = ref(0)
const allVisible = ref(false)
const queueListRef = ref(null)

let motionMediaQuery = null

const isAutoPaused = computed(
  () => isHovering.value || isFocused.value || isTabHidden.value || detailVisible.value || allVisible.value
)

const activeNotice = computed(() => {
  if (!props.notices.length) return null
  const safeIdx = Math.min(Math.max(0, activeIndex.value), props.notices.length - 1)
  return props.notices[safeIdx]
})

const detailNotice = computed(() => {
  if (!props.notices.length) return null
  const safeIdx = Math.min(Math.max(0, detailIndex.value), props.notices.length - 1)
  return props.notices[safeIdx]
})

const scrollQueueToActive = () => {
  nextTick(() => {
    const container = queueListRef.value
    if (!container) return
    const activeEl = container.querySelector('.queue-item.is-active')
    if (!activeEl) return
    const itemTop = activeEl.offsetTop
    const itemBottom = itemTop + activeEl.offsetHeight
    const viewTop = container.scrollTop
    const viewBottom = viewTop + container.clientHeight
    if (itemTop < viewTop) {
      container.scrollTo({ top: Math.max(0, itemTop - 6), behavior: 'smooth' })
    } else if (itemBottom > viewBottom) {
      container.scrollTo({ top: itemBottom - container.clientHeight + 6, behavior: 'smooth' })
    }
  })
}

const goStep = (delta, dir) => {
  if (props.notices.length <= 1) return
  pendingCycleAdvance.value = false
  slideDirection.value = dir || (delta >= 0 ? 'up' : 'down')
  activeIndex.value = stepNoticeIndex(activeIndex.value, props.notices.length, delta)
  cycleKey.value += 1
  scrollQueueToActive()
}

const jumpToIndex = (idx) => {
  if (idx === activeIndex.value || idx < 0 || idx >= props.notices.length) return
  pendingCycleAdvance.value = false
  slideDirection.value = idx > activeIndex.value ? 'up' : 'down'
  activeIndex.value = idx
  cycleKey.value += 1
  scrollQueueToActive()
}

const handleCycleEnd = () => {
  if (props.notices.length <= 1 || reducedMotion.value) return
  if (isAutoPaused.value) {
    pendingCycleAdvance.value = true
    return
  }
  goStep(1, 'up')
}

watch(isAutoPaused, (paused) => {
  if (!paused && pendingCycleAdvance.value && props.notices.length > 1 && !reducedMotion.value) {
    goStep(1, 'up')
  }
})

const handleFocusOut = (event) => {
  const root = event.currentTarget
  const nextTarget = event.relatedTarget
  if (!root || !nextTarget || !root.contains(nextTarget)) {
    isFocused.value = false
  }
}

const openDetail = (idx) => {
  detailIndex.value = idx
  detailVisible.value = true
}

const switchDetail = (delta) => {
  detailIndex.value = stepNoticeIndex(detailIndex.value, props.notices.length, delta)
}

const openAllDialog = () => {
  allVisible.value = true
}

const selectFromAllDialog = (idx) => {
  jumpToIndex(idx)
  allVisible.value = false
  openDetail(idx)
}

const handleVisibilityChange = () => {
  isTabHidden.value = document.hidden
}

const updateMotionPref = () => {
  reducedMotion.value = Boolean(motionMediaQuery?.matches)
}

watch(
  () => props.notices.length,
  (len) => {
    if (len === 0) {
      activeIndex.value = 0
      detailIndex.value = 0
    } else if (activeIndex.value >= len) {
      activeIndex.value = 0
    }
    cycleKey.value += 1
  }
)

onMounted(() => {
  if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
    motionMediaQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
    updateMotionPref()
    motionMediaQuery.addEventListener?.('change', updateMotionPref)
  }
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onBeforeUnmount(() => {
  motionMediaQuery?.removeEventListener?.('change', updateMotionPref)
  document.removeEventListener('visibilitychange', handleVisibilityChange)
})
</script>

<style scoped>
.modern-notice-board {
  container-type: inline-size;
  container-name: noticeBoard;
  border-radius: 16px;
  padding: 18px 20px;
  background: var(--table-row-bg, #ffffff);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: var(--mica-shadow-light);
}

html.dark .modern-notice-board {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: var(--mica-shadow-dark);
}

.board-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
  margin-bottom: 14px;
}

.board-title-group {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.board-icon-wrap {
  width: calc(32px * var(--app-font-scale, 1));
  height: calc(32px * var(--app-font-scale, 1));
  border-radius: 9px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.board-title-meta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.board-title {
  margin: 0;
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.board-count-chip {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(var(--theme-rgb), 0.09);
  color: var(--el-color-primary);
  font-weight: 600;
}

.board-controls {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-left: auto;
}

.nav-circle-btn {
  margin: 0 !important;
}

.index-badge {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  min-width: 38px;
  text-align: center;
}

.all-notices-btn {
  border-radius: 8px !important;
  margin-left: 4px !important;
}

.board-stage {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 14px;
  align-items: stretch;
}

.stage-spotlight-wrap {
  display: flex;
  flex-direction: column;
  border-radius: 13px;
  overflow: hidden;
  border: 1px solid rgba(var(--theme-rgb), 0.18);
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.065) 0%, rgba(var(--theme-rgb), 0.02) 100%);
}

html.dark .stage-spotlight-wrap {
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.11) 0%, rgba(15, 23, 42, 0.55) 100%);
  border-color: rgba(var(--theme-rgb), 0.25);
}

.spotlight-viewport {
  position: relative;
  flex: 1;
  min-height: 176px;
  padding: 16px 18px 14px;
  cursor: pointer;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.spotlight-viewport:focus-visible {
  outline: 2px solid var(--el-color-primary);
  outline-offset: -2px;
}

.spotlight-slide {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.slide-meta-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.slide-badges {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.latest-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 1px 7px;
  border-radius: 5px;
  background: rgba(var(--theme-rgb), 0.16);
  color: var(--el-color-primary);
}

.seq-badge {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--el-text-color-secondary);
}

.slide-time-author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.slide-title {
  margin: 0 0 8px 0;
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  line-height: 1.4;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 1;
  overflow: hidden;
}

.slide-content {
  margin: 0;
  font-size: calc(13.5px * var(--app-font-scale, 1));
  line-height: 1.65;
  color: var(--el-text-color-regular);
  white-space: pre-line;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  overflow: hidden;
}

.slide-foot {
  margin-top: auto;
  padding-top: 10px;
  display: flex;
  justify-content: flex-end;
}

.read-more-link {
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-color-primary);
}

.cycle-progress-track {
  height: 3px;
  width: 100%;
  background: rgba(var(--theme-rgb), 0.1);
  overflow: hidden;
}

.cycle-progress-fill {
  height: 100%;
  width: 100%;
  transform-origin: left center;
  background: linear-gradient(90deg, var(--theme-primary), var(--theme-secondary));
  animation-name: noticeCycleProgress;
  animation-timing-function: linear;
  animation-fill-mode: forwards;
}

.modern-notice-board.is-paused .cycle-progress-fill {
  animation-play-state: paused;
}

@keyframes noticeCycleProgress {
  from { transform: scaleX(0); }
  to { transform: scaleX(1); }
}

/* 向上 / 向下平滑滚动切换动画 */
.sr-notice-up-enter-active,
.sr-notice-up-leave-active,
.sr-notice-down-enter-active,
.sr-notice-down-leave-active {
  transition: opacity 0.28s ease, transform 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}

.sr-notice-up-enter-from {
  opacity: 0;
  transform: translateY(16px);
}

.sr-notice-up-leave-to {
  opacity: 0;
  transform: translateY(-16px);
}

.sr-notice-down-enter-from {
  opacity: 0;
  transform: translateY(-16px);
}

.sr-notice-down-leave-to {
  opacity: 0;
  transform: translateY(16px);
}

/* 右侧队列目录 */
.stage-queue-list {
  display: flex;
  flex-direction: column;
  gap: 7px;
  max-height: 204px;
  overflow-y: auto;
  padding-right: 4px;
}

.queue-item {
  width: 100%;
  text-align: left;
  border: 1px solid transparent;
  background: rgba(148, 163, 184, 0.06);
  border-radius: 10px;
  padding: 9px 12px;
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  transition: background-color 0.2s ease, border-color 0.2s ease, transform 0.2s ease;
}

html.dark .queue-item {
  background: rgba(30, 41, 59, 0.45);
}

.queue-item:hover {
  background: rgba(var(--theme-rgb), 0.08);
  border-color: rgba(var(--theme-rgb), 0.22);
}

.queue-item.is-active {
  background: rgba(var(--theme-rgb), 0.12);
  border-color: rgba(var(--theme-rgb), 0.45);
}

.queue-idx {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.queue-item.is-active .queue-idx {
  color: var(--el-color-primary);
}

.queue-text {
  flex: 1;
  min-width: 0;
}

.queue-item-title {
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.queue-item-time {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.queue-new-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--el-color-primary);
  flex-shrink: 0;
}

.mobile-dots-bar {
  display: none;
  justify-content: center;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
}

.dot-pill {
  width: 16px;
  height: 5px;
  border: none;
  border-radius: 999px;
  padding: 0;
  background: rgba(148, 163, 184, 0.35);
  cursor: pointer;
  transition: width 0.25s ease, background-color 0.25s ease;
}

.dot-pill.is-active {
  width: 28px;
  background: var(--el-color-primary);
}

@container noticeBoard (max-width: 780px) {
  .board-stage {
    grid-template-columns: minmax(0, 1fr);
  }

  .stage-queue-list {
    display: none;
  }

  .mobile-dots-bar {
    display: flex;
  }
}

.dialog-notice-detail {
  padding: 4px 2px;
}

.detail-head {
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.detail-title {
  margin: 0 0 8px 0;
  font-size: calc(17px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.detail-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.detail-body {
  font-size: calc(14px * var(--app-font-scale, 1));
  line-height: 1.75;
  color: var(--el-text-color-regular);
  white-space: pre-line;
  max-height: 52vh;
  overflow-y: auto;
}

.dialog-footer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
}

.detail-switch-btns {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.all-notices-scroll {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 58vh;
  overflow-y: auto;
  padding-right: 4px;
}

.all-notice-card {
  padding: 13px 15px;
  border-radius: 11px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: rgba(var(--theme-rgb), 0.03);
  cursor: pointer;
  transition: border-color 0.2s ease, background-color 0.2s ease;
}

html.dark .all-notice-card {
  border-color: var(--table-border-color, #1e2c46);
  background: rgba(15, 23, 42, 0.45);
}

.all-notice-card:hover,
.all-notice-card.is-highlighted {
  border-color: rgba(var(--theme-rgb), 0.48);
  background: rgba(var(--theme-rgb), 0.08);
}

.all-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 6px;
}

.all-card-title-row {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.all-card-title {
  font-size: calc(14.5px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.all-card-time {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.all-card-content {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-regular);
  white-space: pre-line;
}

.all-card-foot {
  margin-top: 8px;
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
  text-align: right;
}
</style>
