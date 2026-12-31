<template>
  <div class="sr-skeleton-root" :class="`is-${variant}`" aria-busy="true" :aria-label="$t('common.pageLoading')">
    <!-- 1. 普通用户首页看板骨架（紧凑概览 + 存钱计划小卡片 + 现代公告橱窗） -->
    <template v-if="variant === 'dashboard'">
      <div class="sr-sk-panel sr-sk-hero-banner is-with-metrics">
        <div class="sr-sk-hero-top">
          <div class="sr-sk-hero-left">
            <span class="sr-sk-pill" style="width: 176px"></span>
            <span class="sr-sk-line is-xl" style="width: 260px"></span>
            <span class="sr-sk-line is-sm" style="width: 210px"></span>
            <span class="sr-sk-line" style="width: min(420px, 92%)"></span>
          </div>
          <div class="sr-sk-hero-actions">
            <span class="sr-sk-btn" style="width: 132px"></span>
            <span class="sr-sk-btn" style="width: 132px"></span>
          </div>
        </div>
        <div class="sr-sk-grid-3 sr-sk-compact-metrics">
          <div v-for="n in 3" :key="n" class="sr-sk-compact-pill">
            <span class="sr-sk-line is-sm" style="width: 58px"></span>
            <span class="sr-sk-line is-md" style="width: 96px"></span>
          </div>
        </div>
      </div>

      <div class="sr-sk-panel sr-sk-section-card">
        <div class="sr-sk-row-between sr-sk-card-head">
          <span class="sr-sk-line is-md" style="width: 176px"></span>
          <span class="sr-sk-line is-sm" style="width: 78px"></span>
        </div>
        <div class="sr-sk-grid-3">
          <div v-for="n in 3" :key="n" class="sr-sk-home-plan-item">
            <div class="sr-sk-home-plan-top">
              <span class="sr-sk-thumb-4-3"></span>
              <div class="sr-sk-col-flex" style="gap: 8px">
                <div class="sr-sk-row-between">
                  <span class="sr-sk-line is-md" style="width: 60%"></span>
                  <span class="sr-sk-pill" style="width: 52px"></span>
                </div>
                <span class="sr-sk-line is-sm" style="width: 78%"></span>
              </div>
            </div>
            <span class="sr-sk-bar"></span>
            <div class="sr-sk-row-between">
              <span class="sr-sk-line is-sm" style="width: 68px"></span>
              <span class="sr-sk-line is-sm" style="width: 56px"></span>
            </div>
          </div>
        </div>
      </div>

      <div class="sr-sk-panel sr-sk-section-card">
        <div class="sr-sk-row-between sr-sk-card-head">
          <span class="sr-sk-line is-md" style="width: 140px"></span>
          <span class="sr-sk-pill" style="width: 96px"></span>
        </div>
        <div class="sr-sk-notice-stage">
          <div class="sr-sk-notice-spotlight">
            <span class="sr-sk-line is-lg" style="width: 64%"></span>
            <span class="sr-sk-line" style="width: 94%"></span>
            <span class="sr-sk-line" style="width: 78%"></span>
          </div>
          <div class="sr-sk-notice-queue">
            <span v-for="q in 3" :key="q" class="sr-sk-line is-lg" style="width: 100%; height: 48px; border-radius: 10px"></span>
          </div>
        </div>
      </div>
    </template>

    <!-- 2. 管理员首页看板骨架 -->
    <template v-else-if="variant === 'admin-dashboard'">
      <div class="sr-sk-panel sr-sk-hero-banner">
        <div class="sr-sk-hero-left">
          <span class="sr-sk-pill" style="width: 176px"></span>
          <span class="sr-sk-line is-xl" style="width: 240px"></span>
          <span class="sr-sk-line" style="width: min(440px, 90%)"></span>
        </div>
      </div>

      <div class="sr-sk-grid-4">
        <div v-for="n in 4" :key="n" class="sr-sk-panel sr-sk-admin-quick">
          <span class="sr-sk-avatar-square"></span>
          <div class="sr-sk-col-flex">
            <span class="sr-sk-line is-md" style="width: 112px"></span>
            <span class="sr-sk-line is-sm" style="width: 88%"></span>
          </div>
        </div>
      </div>

      <div class="sr-sk-panel sr-sk-section-card">
        <div class="sr-sk-row-between sr-sk-card-head">
          <span class="sr-sk-line is-md" style="width: 140px"></span>
          <span class="sr-sk-pill" style="width: 70px"></span>
        </div>
        <div v-for="r in 3" :key="r" class="sr-sk-notice-row">
          <span class="sr-sk-line is-md" style="width: 44%"></span>
          <span class="sr-sk-line is-sm" style="width: 82%"></span>
        </div>
      </div>
    </template>

    <!-- 3. 双列/自适应图文卡片骨架（存钱计划 / 理财博客） -->
    <template v-else-if="variant === 'cards'">
      <div class="sr-sk-panel sr-sk-cards-wrap">
        <div class="sr-sk-cards-grid">
          <div v-for="n in cardCount" :key="n" class="sr-sk-card-item">
            <span class="sr-sk-cover-4-3"></span>
            <div class="sr-sk-col-flex" style="gap: 11px">
              <div class="sr-sk-row-between">
                <span class="sr-sk-line is-lg" style="width: 56%"></span>
                <span class="sr-sk-pill" style="width: 78px"></span>
              </div>
              <span class="sr-sk-line is-sm" style="width: 78%"></span>
              <span class="sr-sk-bar"></span>
              <div class="sr-sk-row-between">
                <span class="sr-sk-line is-sm" style="width: 120px"></span>
                <div class="sr-sk-inline-group">
                  <span class="sr-sk-btn is-sm" style="width: 62px"></span>
                  <span class="sr-sk-line is-sm" style="width: 40px"></span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </template>

    <!-- 4. 存钱计划明细页骨架 -->
    <template v-else-if="variant === 'plan-detail'">
      <div class="sr-sk-panel sr-sk-plan-hero">
        <span class="sr-sk-cover-4-3 is-lg"></span>
        <div class="sr-sk-col-flex" style="gap: 14px">
          <div class="sr-sk-inline-group">
            <span class="sr-sk-pill" style="width: 76px"></span>
            <span class="sr-sk-line is-sm" style="width: 180px"></span>
          </div>
          <span class="sr-sk-line is-xl" style="width: 240px"></span>
          <div class="sr-sk-grid-3" style="margin-bottom: 0">
            <span v-for="n in 3" :key="n" class="sr-sk-line is-lg"></span>
          </div>
          <span class="sr-sk-bar is-lg"></span>
        </div>
      </div>

      <div class="sr-sk-panel sr-sk-section-card">
        <div class="sr-sk-row-between sr-sk-card-head">
          <span class="sr-sk-line is-md" style="width: 180px"></span>
          <span class="sr-sk-pill" style="width: 120px"></span>
        </div>
        <span class="sr-sk-block" style="height: 118px"></span>
      </div>

      <div class="sr-sk-panel sr-sk-section-card">
        <div class="sr-sk-row-between sr-sk-card-head">
          <span class="sr-sk-line is-md" style="width: 150px"></span>
          <span class="sr-sk-btn is-sm" style="width: 110px"></span>
        </div>
        <div v-for="r in 3" :key="r" class="sr-sk-timeline-row">
          <span class="sr-sk-pill" style="width: 98px"></span>
          <span class="sr-sk-line" style="flex: 1"></span>
          <span class="sr-sk-line is-md" style="width: 92px"></span>
        </div>
      </div>
    </template>

    <!-- 5. 理财博客杂志风展示详情页骨架 -->
    <template v-else-if="variant === 'blog-detail'">
      <div class="sr-sk-blog-detail-wrap">
        <div class="sr-sk-panel sr-sk-blog-hero">
          <div class="sr-sk-row-between">
            <span class="sr-sk-btn is-sm" style="width: 96px"></span>
            <span class="sr-sk-btn is-sm" style="width: 92px"></span>
          </div>
          <div class="sr-sk-col-flex" style="gap: 12px; margin-top: auto">
            <span class="sr-sk-pill" style="width: 84px"></span>
            <span class="sr-sk-line is-xl" style="width: min(460px, 82%)"></span>
            <div class="sr-sk-inline-group">
              <span class="sr-sk-circle" style="width: 30px; height: 30px"></span>
              <span class="sr-sk-line is-sm" style="width: 240px"></span>
            </div>
          </div>
        </div>

        <div class="sr-sk-panel sr-sk-blog-body">
          <span class="sr-sk-line is-lg" style="width: 42%"></span>
          <span class="sr-sk-line" style="width: 96%"></span>
          <span class="sr-sk-line" style="width: 92%"></span>
          <span class="sr-sk-line" style="width: 78%"></span>
          <span class="sr-sk-block" style="height: 220px; width: min(520px, 100%)"></span>
          <span class="sr-sk-line" style="width: 88%"></span>
          <span class="sr-sk-line" style="width: 66%"></span>
        </div>
      </div>
    </template>

    <!-- 6. 理财博客 Tiptap 双栏编辑器骨架 -->
    <template v-else-if="variant === 'blog-editor'">
      <div class="sr-sk-editor-wrap">
        <div class="sr-sk-panel sr-sk-row-between" style="padding: 14px 18px">
          <div class="sr-sk-inline-group">
            <span class="sr-sk-btn is-sm" style="width: 112px"></span>
            <span class="sr-sk-pill" style="width: 88px"></span>
          </div>
          <div class="sr-sk-inline-group">
            <span class="sr-sk-btn is-sm" style="width: 88px"></span>
            <span class="sr-sk-btn is-sm" style="width: 96px"></span>
            <span class="sr-sk-btn is-sm" style="width: 96px"></span>
          </div>
        </div>

        <div class="sr-sk-editor-grid">
          <div class="sr-sk-col-flex" style="gap: 16px">
            <div class="sr-sk-panel" style="padding: 18px 20px">
              <span class="sr-sk-line is-xl" style="width: 58%"></span>
              <span class="sr-sk-line is-sm" style="width: 180px; margin-top: 12px"></span>
            </div>
            <div class="sr-sk-panel" style="padding: 18px 20px; display: flex; flex-direction: column; gap: 14px">
              <span class="sr-sk-line is-md" style="width: 100%"></span>
              <span class="sr-sk-block" style="height: 320px"></span>
            </div>
          </div>

          <div class="sr-sk-col-flex" style="gap: 16px">
            <div class="sr-sk-panel" style="padding: 18px">
              <span class="sr-sk-line is-md" style="width: 110px; margin-bottom: 12px"></span>
              <span class="sr-sk-block" style="height: 180px"></span>
            </div>
            <div class="sr-sk-panel" style="padding: 18px">
              <span class="sr-sk-line is-md" style="width: 110px; margin-bottom: 12px"></span>
              <span class="sr-sk-block" style="height: 120px"></span>
            </div>
          </div>
        </div>
      </div>
    </template>

    <!-- 7. 个人中心 Bento 双栏骨架 -->
    <template v-else-if="variant === 'profile'">
      <div class="sr-sk-profile-wrap">
        <div class="sr-sk-panel sr-sk-profile-hero">
          <span class="sr-sk-circle" style="width: 92px; height: 92px"></span>
          <div class="sr-sk-col-flex" style="gap: 10px">
            <div class="sr-sk-inline-group">
              <span class="sr-sk-line is-xl" style="width: 180px"></span>
              <span class="sr-sk-pill" style="width: 72px"></span>
              <span class="sr-sk-pill" style="width: 82px"></span>
            </div>
            <span class="sr-sk-line" style="width: min(360px, 85%)"></span>
          </div>
          <div class="sr-sk-hero-actions">
            <span class="sr-sk-btn" style="width: 136px"></span>
            <span class="sr-sk-btn" style="width: 136px"></span>
          </div>
        </div>

        <div class="sr-sk-profile-grid">
          <div class="sr-sk-panel sr-sk-section-card">
            <div class="sr-sk-row-between sr-sk-card-head">
              <span class="sr-sk-line is-md" style="width: 120px"></span>
              <span class="sr-sk-line is-sm" style="width: 48px"></span>
            </div>
            <div class="sr-sk-tiles-grid">
              <div v-for="n in 7" :key="n" class="sr-sk-tile-box">
                <span class="sr-sk-avatar-square is-sm"></span>
                <div class="sr-sk-col-flex">
                  <span class="sr-sk-line is-sm" style="width: 58px"></span>
                  <span class="sr-sk-line" style="width: 82%"></span>
                </div>
              </div>
            </div>
            <span class="sr-sk-block" style="height: 82px"></span>
          </div>

          <div class="sr-sk-col-flex" style="gap: 18px">
            <div class="sr-sk-panel sr-sk-section-card">
              <div class="sr-sk-row-between sr-sk-card-head">
                <span class="sr-sk-line is-md" style="width: 140px"></span>
                <span class="sr-sk-pill" style="width: 74px"></span>
              </div>
              <span class="sr-sk-block" style="height: 64px"></span>
              <span class="sr-sk-line" style="width: 100%"></span>
              <span class="sr-sk-line" style="width: 100%"></span>
              <span class="sr-sk-btn" style="width: 136px; align-self: flex-end"></span>
            </div>
            <div v-for="n in 2" :key="n" class="sr-sk-panel sr-sk-row-between" style="padding: 18px 22px">
              <span class="sr-sk-line is-md" style="width: 160px"></span>
              <span class="sr-sk-btn is-sm" style="width: 96px"></span>
            </div>
          </div>
        </div>
      </div>
    </template>

    <!-- 8. AI 智能分析对话台骨架 -->
    <template v-else-if="variant === 'chat'">
      <div class="sr-sk-panel sr-sk-chat-shell">
        <div class="sr-sk-chat-sidebar">
          <span class="sr-sk-btn" style="width: 100%"></span>
          <span v-for="n in 6" :key="n" class="sr-sk-line is-md" :style="{ width: `${92 - n * 6}%` }"></span>
        </div>
        <div class="sr-sk-chat-main">
          <div class="sr-sk-row-between">
            <span class="sr-sk-line is-md" style="width: 180px"></span>
            <span class="sr-sk-pill" style="width: 112px"></span>
          </div>
          <div class="sr-sk-chat-stream">
            <span class="sr-sk-block" style="height: 76px; width: 68%; align-self: flex-end"></span>
            <span class="sr-sk-block" style="height: 148px; width: 82%"></span>
          </div>
          <span class="sr-sk-block" style="height: 58px"></span>
        </div>
      </div>
    </template>

    <!-- 8.5 数据看板双端图表骨架 -->
    <template v-else-if="variant === 'charts'">
      <div class="sr-sk-panel sr-sk-section-card" style="margin-bottom: 16px">
        <div class="sr-sk-row-between">
          <div class="sr-sk-col-flex" style="gap: 8px">
            <span class="sr-sk-line is-lg" style="width: 140px"></span>
            <span class="sr-sk-line is-sm" style="width: 240px"></span>
          </div>
          <div style="display: flex; gap: 10px">
            <span class="sr-sk-btn is-sm" style="width: 180px"></span>
            <span class="sr-sk-btn is-sm" style="width: 160px"></span>
          </div>
        </div>
      </div>

      <div class="sr-sk-grid-4" style="margin-bottom: 16px">
        <div v-for="n in 4" :key="`kpi-${n}`" class="sr-sk-panel sr-sk-section-card">
          <span class="sr-sk-line is-sm" style="width: 90px"></span>
          <span class="sr-sk-line is-xl" style="width: 140px"></span>
          <span class="sr-sk-line is-sm" style="width: 72%"></span>
        </div>
      </div>

      <div class="sr-sk-panel sr-sk-section-card" style="margin-bottom: 16px">
        <span class="sr-sk-line is-md" style="width: 180px"></span>
        <span class="sr-sk-block" style="height: 240px"></span>
      </div>

      <div class="sr-sk-grid-2">
        <div v-for="n in 2" :key="`c-${n}`" class="sr-sk-panel sr-sk-section-card">
          <span class="sr-sk-line is-md" style="width: 150px"></span>
          <span class="sr-sk-block" style="height: 220px"></span>
        </div>
      </div>
    </template>

    <!-- 9. 通用列表表格骨架（账单 / 会话 / 治理 / 管理后台表格） -->
    <template v-else>
      <div class="sr-sk-panel sr-sk-table-panel">
        <div class="sr-sk-table-head">
          <span
              v-for="c in safeColumns"
              :key="`h-${c}`"
              class="sr-sk-line is-sm"
              :style="{ width: getColWidth(c) }"
          ></span>
        </div>
        <div v-for="r in rows" :key="`r-${r}`" class="sr-sk-table-row">
          <span
              v-for="c in safeColumns"
              :key="`c-${r}-${c}`"
              class="sr-sk-line"
              :class="{ 'is-pill': c === 1 || c === safeColumns }"
              :style="{ width: getCellWidth(r, c) }"
          ></span>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  variant: {
    type: String,
    default: 'table'
  },
  rows: {
    type: Number,
    default: 6
  },
  columns: {
    type: Number,
    default: 6
  },
  cardCount: {
    type: Number,
    default: 4
  }
})

const safeColumns = computed(() => Math.min(8, Math.max(3, Number(props.columns) || 6)))

const getColWidth = (idx) => {
  if (idx === 1) return '48px'
  if (idx === safeColumns.value) return '76px'
  if (idx === 2) return '120px'
  return '96px'
}

const getCellWidth = (row, col) => {
  if (col === 1) return '54px'
  if (col === safeColumns.value) return '86px'
  const offsets = [78, 92, 64, 84, 70]
  return `${offsets[(row + col) % offsets.length]}%`
}
</script>

<style scoped>
.sr-skeleton-root {
  display: flex;
  flex-direction: column;
  gap: 16px;
  width: 100%;
  box-sizing: border-box;
}

.sr-sk-panel {
  border-radius: 16px;
  background: var(--table-row-bg, #f6f9fe);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: var(--mica-shadow-light);
  box-sizing: border-box;
}

html.dark .sr-sk-panel {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: var(--mica-shadow-dark);
}

.sr-sk-line,
.sr-sk-pill,
.sr-sk-btn,
.sr-sk-bar,
.sr-sk-block,
.sr-sk-circle,
.sr-sk-donut,
.sr-sk-avatar-square,
.sr-sk-cover-4-3 {
  position: relative;
  display: block;
  overflow: hidden;
  border-radius: 8px;
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.085);
}

html.dark .sr-sk-line,
html.dark .sr-sk-pill,
html.dark .sr-sk-btn,
html.dark .sr-sk-bar,
html.dark .sr-sk-block,
html.dark .sr-sk-circle,
html.dark .sr-sk-donut,
html.dark .sr-sk-avatar-square,
html.dark .sr-sk-cover-4-3 {
  background: rgba(148, 163, 184, 0.11);
}

.sr-sk-line::after,
.sr-sk-pill::after,
.sr-sk-btn::after,
.sr-sk-bar::after,
.sr-sk-block::after,
.sr-sk-circle::after,
.sr-sk-donut::after,
.sr-sk-avatar-square::after,
.sr-sk-cover-4-3::after {
  content: '';
  position: absolute;
  inset: 0;
  transform: translateX(-100%);
  background: linear-gradient(
    90deg,
    transparent 0%,
    rgba(var(--theme-rgb, 22, 119, 255), 0.2) 50%,
    transparent 100%
  );
  animation: srSkeletonShimmer 1.45s cubic-bezier(0.4, 0, 0.2, 1) infinite;
}

@keyframes srSkeletonShimmer {
  100% {
    transform: translateX(100%);
  }
}

@media (prefers-reduced-motion: reduce) {
  .sr-sk-line::after,
  .sr-sk-pill::after,
  .sr-sk-btn::after,
  .sr-sk-bar::after,
  .sr-sk-block::after,
  .sr-sk-circle::after,
  .sr-sk-donut::after,
  .sr-sk-avatar-square::after,
  .sr-sk-cover-4-3::after {
    animation: none;
  }
}

.sr-sk-line {
  height: calc(14px * var(--app-font-scale, 1));
}
.sr-sk-line.is-sm {
  height: calc(11px * var(--app-font-scale, 1));
}
.sr-sk-line.is-md {
  height: calc(17px * var(--app-font-scale, 1));
}
.sr-sk-line.is-lg {
  height: calc(20px * var(--app-font-scale, 1));
}
.sr-sk-line.is-xl {
  height: calc(26px * var(--app-font-scale, 1));
}
.sr-sk-line.is-xxl {
  height: calc(32px * var(--app-font-scale, 1));
}
.sr-sk-line.is-pill {
  border-radius: 999px;
}

.sr-sk-pill {
  height: 22px;
  border-radius: 999px;
  flex-shrink: 0;
}

.sr-sk-btn {
  height: calc(36px * var(--app-font-scale, 1));
  border-radius: 10px;
  flex-shrink: 0;
}
.sr-sk-btn.is-sm {
  height: 30px;
}

.sr-sk-bar {
  width: 100%;
  height: 10px;
  border-radius: 999px;
}
.sr-sk-bar.is-lg {
  height: 16px;
}

.sr-sk-circle {
  border-radius: 50%;
  flex-shrink: 0;
}

.sr-sk-avatar-square {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  flex-shrink: 0;
}
.sr-sk-avatar-square.is-sm {
  width: 34px;
  height: 34px;
  border-radius: 10px;
}

.sr-sk-block {
  width: 100%;
  border-radius: 12px;
}

.sr-sk-cover-4-3 {
  width: 156px;
  aspect-ratio: 4 / 3;
  border-radius: 12px;
  flex-shrink: 0;
}
.sr-sk-cover-4-3.is-lg {
  width: 210px;
}

.sr-sk-row-between {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.sr-sk-inline-group {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.sr-sk-col-flex {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.sr-sk-hero-banner {
  padding: 26px 28px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.sr-sk-hero-banner.is-with-metrics {
  flex-direction: column;
  align-items: stretch;
}

.sr-sk-hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.sr-sk-compact-metrics {
  padding-top: 14px;
  border-top: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.16));
}

.sr-sk-compact-pill {
  padding: 10px 14px;
  border-radius: 11px;
  border: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.16));
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.sr-sk-home-plan-item {
  padding: 14px 16px;
  border-radius: 13px;
  border: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.18));
  background: var(--table-row-alt-bg, #eef4fc);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

html.dark .sr-sk-home-plan-item {
  background: var(--table-row-alt-bg, #101829);
}

.sr-sk-home-plan-top {
  display: flex;
  align-items: center;
  gap: 12px;
}

.sr-sk-thumb-4-3 {
  width: 68px;
  aspect-ratio: 4 / 3;
  border-radius: 9px;
  flex-shrink: 0;
}

.sr-sk-notice-stage {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 14px;
}

.sr-sk-notice-spotlight {
  min-height: 176px;
  padding: 18px;
  border-radius: 13px;
  border: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.18));
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.sr-sk-notice-queue {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.sr-sk-hero-left {
  flex: 1;
  min-width: 220px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.sr-sk-hero-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.sr-sk-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.sr-sk-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.sr-sk-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.sr-sk-metric-card {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.sr-sk-section-card {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.sr-sk-card-head {
  padding-bottom: 12px;
  border-bottom: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.16));
}

.sr-sk-progress-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sr-sk-chart-card {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 18px;
  height: 360px;
}

.sr-sk-donut-wrap {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.sr-sk-donut {
  width: 190px;
  height: 190px;
  border-radius: 50%;
}

.sr-sk-admin-quick {
  padding: 18px;
  display: flex;
  align-items: center;
  gap: 14px;
}

.sr-sk-notice-row {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 10px 0;
  border-bottom: 1px dashed rgba(148, 163, 184, 0.16);
}
.sr-sk-notice-row:last-child {
  border-bottom: none;
}

.sr-sk-cards-wrap {
  padding: 18px;
}

.sr-sk-cards-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.sr-sk-card-item {
  padding: 16px;
  border-radius: 14px;
  border: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.18));
  background: var(--table-row-alt-bg, #eef4fc);
  display: flex;
  align-items: center;
  gap: 16px;
}

html.dark .sr-sk-card-item {
  background: var(--table-row-alt-bg, #101829);
}

.sr-sk-plan-hero {
  padding: 22px;
  display: flex;
  align-items: center;
  gap: 22px;
  flex-wrap: wrap;
}

.sr-sk-timeline-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
}

.sr-sk-blog-detail-wrap {
  max-width: 960px;
  width: 100%;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.sr-sk-blog-hero {
  min-height: 290px;
  padding: 22px 26px;
  display: flex;
  flex-direction: column;
}

.sr-sk-blog-body {
  padding: 26px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.sr-sk-editor-wrap {
  max-width: 1320px;
  width: 100%;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.sr-sk-editor-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.85fr) minmax(260px, 1fr);
  gap: 18px;
}

.sr-sk-profile-wrap {
  max-width: 1220px;
  width: 100%;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.sr-sk-profile-hero {
  padding: 26px 30px;
  display: flex;
  align-items: center;
  gap: 24px;
  flex-wrap: wrap;
}

.sr-sk-profile-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 20px;
}

.sr-sk-tiles-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(195px, 1fr));
  gap: 12px;
}

.sr-sk-tile-box {
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--table-row-alt-bg, #eef4fc);
  display: flex;
  align-items: center;
  gap: 10px;
}

html.dark .sr-sk-tile-box {
  background: var(--table-row-alt-bg, #101829);
}

.sr-sk-chat-shell {
  min-height: 520px;
  padding: 18px;
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  gap: 18px;
}

.sr-sk-chat-sidebar {
  padding-right: 16px;
  border-right: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.16));
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.sr-sk-chat-main {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.sr-sk-chat-stream {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 12px 0;
}

.sr-sk-table-panel {
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.sr-sk-table-head {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: minmax(0, 1fr);
  align-items: center;
  gap: 16px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--table-head-bg, #e4eefb);
  margin-bottom: 6px;
}

html.dark .sr-sk-table-head {
  background: var(--table-head-bg, #121b2d);
}

.sr-sk-table-row {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: minmax(0, 1fr);
  align-items: center;
  gap: 16px;
  padding: 13px 12px;
  border-bottom: 1px solid var(--table-border-color, rgba(148, 163, 184, 0.12));
}
.sr-sk-table-row:last-child {
  border-bottom: none;
}

@media (max-width: 1120px) {
  .sr-sk-grid-4 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .sr-sk-cards-grid,
  .sr-sk-editor-grid,
  .sr-sk-profile-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 780px) {
  .sr-sk-grid-3,
  .sr-sk-grid-2,
  .sr-sk-grid-4,
  .sr-sk-notice-stage,
  .sr-sk-chat-shell {
    grid-template-columns: minmax(0, 1fr);
  }
  .sr-sk-notice-queue {
    display: none;
  }
  .sr-sk-chat-sidebar {
    display: none;
  }
  .sr-sk-card-item {
    flex-direction: column;
    align-items: flex-start;
  }
  .sr-sk-cover-4-3,
  .sr-sk-cover-4-3.is-lg {
    width: 100%;
    max-width: 240px;
  }
  .sr-sk-table-head > :nth-child(n + 4),
  .sr-sk-table-row > :nth-child(n + 4) {
    display: none;
  }
}
</style>
