<template>
  <div class="plan-detail-page">
    <PageSkeleton v-if="showSkeleton" variant="plan-detail" />

    <!-- 无任何存钱计划的空态引导 -->
    <el-card v-else-if="!data.plan?.id" class="empty-placeholder-card" shadow="never">
      <div class="empty-card-inner">
        <div class="empty-card-title">{{ t('plan.detail.notFoundTitle') }}</div>
        <div class="empty-card-sub">{{ t('plan.detail.notFoundSub') }}</div>
        <el-button type="primary" style="margin-top: 10px" @click="goBackToPlans">{{ t('plan.detail.backToPlansBtn') }}</el-button>
      </div>
    </el-card>

    <template v-else>
      <!-- 顶部沉浸式计划汇总 Hero 卡片 -->
      <section class="plan-hero-card">
        <div class="hero-top-bar">
          <div class="hero-nav-left">
            <el-button :icon="ArrowLeft" plain size="small" @click="goBackToPlans">{{ t('plan.detail.backBtn') }}</el-button>
            <span class="hero-period num-font">
              <el-icon><Calendar /></el-icon>
              <span>{{ t('plan.detail.rangeText', { start: data.plan.start ? formatLocalizedDate(data.plan.start, localePrefsRef) : '-', end: data.plan.end ? formatLocalizedDate(data.plan.end, localePrefsRef) : '-' }) }}</span>
            </span>
          </div>

          <div class="hero-actions-right" v-if="data.user.role === 'USER'">
            <el-button
              size="small"
              plain
              :icon="Edit"
              :disabled="Number(data.plan.isHidden || 0) === 1"
              @click="editDialogVisible = true"
            >
              {{ t('plan.detail.editPlanBtn') }}
            </el-button>
            <el-button
              size="small"
              type="primary"
              :icon="Plus"
              :disabled="isReadonlyPlan"
              :title="depositDisabledHint"
              @click="openDepositModal"
            >
              {{ metrics.isExpired ? t('plan.detail.planEndedBtn') : t('plan.detail.depositFromBillBtn') }}
            </el-button>
          </div>
        </div>

        <div class="hero-main-grid">
          <div class="hero-cover-box">
            <el-image
              :key="data.plan.cover || 'plan-hero-' + data.plan.id"
              :src="resolvePlanCoverSrc(data.plan.cover)"
              fit="cover"
              class="hero-cover-img"
            >
              <template #error>
                <img :src="fallbackCoverSrc" :alt="t('plan.coverFallbackAlt')" class="hero-cover-fallback" />
              </template>
            </el-image>
          </div>

          <div class="hero-info-col">
            <div class="hero-title-row">
              <h1 class="hero-plan-name">{{ data.plan.name }}</h1>
              <el-tag :type="statusTagType(data.plan.status)" size="small">{{ translatePlanStatus(data.plan.status || '进行中', currentLocaleRef) }}</el-tag>
              <span v-if="periodBadgeText" class="period-countdown-pill num-font">{{ periodBadgeText }}</span>
            </div>

            <div class="hero-kpi-grid num-font">
              <div class="kpi-tile">
                <span class="kpi-label">{{ t('plan.detail.totalSavedLabel') }}</span>
                <strong class="kpi-value is-primary">{{ formatAbsMoney(metrics.saved) }}</strong>
              </div>
              <div class="kpi-tile">
                <span class="kpi-label">{{ t('plan.detail.targetLabel') }}</span>
                <strong class="kpi-value">{{ formatAbsMoney(metrics.target) }}</strong>
              </div>
              <div class="kpi-tile">
                <span class="kpi-label">{{ metrics.exceeded > 0 ? t('plan.detail.exceededLabel') : t('plan.detail.remainingLabel') }}</span>
                <strong class="kpi-value" :class="metrics.exceeded > 0 ? 'is-success' : 'is-amber'">
                  {{ metrics.exceeded > 0 ? `+${formatAbsMoney(metrics.exceeded)}` : formatAbsMoney(metrics.remaining) }}
                </strong>
              </div>
              <div class="kpi-tile">
                <span class="kpi-label">{{ t('plan.detail.entryCountLabel') }}</span>
                <strong class="kpi-value">{{ t('plan.detail.entryCountVal', { count: allDetails.length }) }}</strong>
              </div>
            </div>

            <div class="hero-progress-wrap">
              <BossProgressBar
                :percent="metrics.percent"
                :from-percent="animFromPct"
                :animate-trigger="animTrigger"
                large
              />
            </div>
          </div>
        </div>
      </section>

      <!-- 类 GitHub 每日攒钱活跃点阵图 -->
      <PlanSavingsHeatmap
        :details="allDetails"
        :selected-date="filters.heatmapDate"
        @select-date="handleSelectHeatmapDate"
      />

      <!-- 明细筛选、日期定位与批量清理栏（1s 自动搜索 + 框内查询；宽屏单行 / 窄屏两行） -->
      <section class="detail-toolbar-card">
        <div class="detail-toolbar-inner">
          <div class="detail-filter-inputs">
          <el-input
            v-model="filters.keyword"
            class="detail-search-input"
            :placeholder="t('plan.detail.searchPh')"
            clearable
            :prefix-icon="Search"
            @input="scheduleAutoSearch"
            @keydown.enter.prevent="handleImmediateFilter"
            @clear="handleImmediateFilter"
          >
            <template #suffix>
              <button
                type="button"
                class="inline-search-btn"
                :title="t('plan.detail.searchNowTitle')"
                @click.stop="handleImmediateFilter"
              >
                {{ t('plan.detail.searchNowBtn') }}
              </button>
            </template>
          </el-input>
          <el-date-picker
            v-model="filters.dateRange"
            type="daterange"
            :range-separator="t('plan.detail.rangeSep')"
            :start-placeholder="t('plan.detail.startPh')"
            :end-placeholder="t('plan.detail.endPh')"
            value-format="YYYY-MM-DD"
            class="detail-daterange"
            clearable
            @change="handleDateRangeChange"
          />
        </div>

        <div class="detail-meta-bar">
          <div class="detail-meta-left">
            <template v-if="canBatchOperate">
              <el-checkbox
                v-if="deletableVisibleIds.length > 0"
                :model-value="isAllVisibleSelected"
                :indeterminate="isVisibleIndeterminate"
                @change="toggleSelectAllVisible"
              >
                {{ t('plan.detail.selectAllVisible', { count: deletableVisibleIds.length }) }}
              </el-checkbox>
              <el-button
                v-if="selectedIds.length > 0"
                type="danger"
                size="small"
                :icon="Delete"
                @click="handleBatchDelete"
              >
                {{ t('plan.detail.batchRemoveBtn', { count: selectedIds.length }) }}
              </el-button>
            </template>
            <el-tag
              v-if="filters.heatmapDate"
              closable
              type="success"
              effect="light"
              @close="handleSelectHeatmapDate('')"
            >
              {{ t('plan.detail.heatmapFilterTag', { date: formatLocalizedDate(filters.heatmapDate, localePrefsRef) }) }}
            </el-tag>
          </div>

          <span class="filter-count-text num-font">
            {{ t('plan.detail.filterCountLine', { count: visibleDetails.length, net: formatSignedPlanMoney(visibleNetSum) }) }}
          </span>
        </div>
        </div>
      </section>

      <!-- 手机照片 App 式按日分组明细时间线 -->
      <section v-if="timelineGroups.length > 0" class="photos-timeline-wrap">
        <div
          v-for="group in timelineGroups"
          :key="group.date"
          class="timeline-day-section"
        >
          <div class="day-section-header">
            <div class="day-header-left">
              <span class="day-dot"></span>
              <span class="day-title">{{ group.title }}</span>
              <span class="day-count num-font">{{ t('plan.detail.dayCount', { count: group.count }) }}</span>
            </div>
            <div class="day-header-right num-font">
              <span v-if="group.grossDeposit > 0" class="day-plus">{{ t('plan.detail.dayPlus', { amount: formatAbsMoney(group.grossDeposit) }) }}</span>
              <span v-if="group.grossDeduction > 0" class="day-minus">{{ t('plan.detail.dayMinus', { amount: formatAbsMoney(group.grossDeduction) }) }}</span>
              <span class="day-net" :class="group.netAmount >= 0 ? 'is-plus' : 'is-minus'">
                {{ t('plan.detail.dayNet', { amount: formatSignedPlanMoney(group.netAmount) }) }}
              </span>
            </div>
          </div>

          <div class="day-cards-grid">
            <article
              v-for="item in group.items"
              :key="item.id"
              class="bill-trace-card"
              :class="{ 'is-selected': selectedSet.has(item.id) }"
              @click="openBillPreview(item)"
            >
              <div class="trace-card-top">
                <div class="trace-top-left">
                  <el-checkbox
                    v-if="canDeleteDetail(item)"
                    :model-value="selectedSet.has(item.id)"
                    @click.stop
                    @change="(val) => setDetailSelected(item.id, val)"
                  />
                  <span
                    class="trace-amount num-font"
                    :class="Number(item.money) < 0 ? 'is-minus' : 'is-plus'"
                  >
                    {{ formatSignedPlanMoney(item.money) }}
                  </span>
                </div>

                <span
                  v-if="item.billId"
                  class="plan-cat-pill"
                  :class="getCategoryPillClass(item.billCategory)"
                >
                  {{ translateCategoryName(item.billCategory || '其他', currentLocaleRef) }}
                </span>
                <el-tag v-else size="small" type="info" effect="plain">{{ t('plan.detail.manualRecordTag') }}</el-tag>
              </div>

              <div class="trace-card-body">
                <div class="trace-payee" :title="item.billPayee || ''">
                  {{ item.billPayee || (item.billId ? t('plan.detail.linkedBillFallback', { id: item.billId }) : t('plan.detail.manualTitleFallback')) }}
                </div>
                <div class="trace-desc" :title="item.billDetail || ''">
                  {{ item.billDetail || (item.billId ? t('plan.detail.linkedTypeEntry', { type: translateBillType(item.billType || '收入', currentLocaleRef) }) : t('plan.detail.manualDescFallback')) }}
                </div>
                <div class="trace-meta-row num-font">
                  <span v-if="item.billPayment" class="meta-pill">{{ translatePaymentChannel(item.billPayment, currentLocaleRef) }}</span>
                  <span v-if="item.billTime">{{ formatBillTime(item.billTime) }}</span>
                  <span v-else>{{ formatLocalizedDate(item.date, localePrefsRef) }}</span>
                </div>
              </div>

              <div class="trace-card-footer">
                <span class="trace-running-sum num-font">
                  {{ t('plan.detail.runningSum') }} <strong>{{ formatAbsMoney(item.sum) }}</strong>
                </span>
                <div class="trace-card-ops" @click.stop>
                  <el-button
                    v-if="item.billId"
                    link
                    size="small"
                    type="primary"
                    :icon="Tickets"
                    @click="openBillPreview(item)"
                  >
                    {{ t('plan.detail.originBillBtn') }}
                  </el-button>
                  <el-button
                    v-if="canDeleteDetail(item)"
                    link
                    size="small"
                    type="danger"
                    :icon="Delete"
                    @click="delSingle(item)"
                  >
                    {{ t('plan.detail.removeBtn') }}
                  </el-button>
                </div>
              </div>
            </article>
          </div>
        </div>
      </section>

      <!-- 空数据引导（区分“确实零明细” vs “筛选无匹配”） -->
      <el-card v-else class="empty-placeholder-card" shadow="never">
        <div class="empty-card-inner">
          <div class="empty-card-title">
            {{ allDetails.length === 0 ? t('plan.detail.emptyNoDetails') : t('plan.detail.emptyNoMatch') }}
          </div>
          <div class="empty-card-sub">
            <template v-if="allDetails.length === 0">
              {{
                isReadonlyPlan
                  ? t('plan.detail.emptyReadonlyHint')
                  : t('plan.detail.emptyCreateHint')
              }}
            </template>
            <template v-else>
              {{ t('plan.detail.emptyRetryFilterHint') }}
            </template>
          </div>
          <div class="empty-actions-row">
            <el-button
              v-if="allDetails.length === 0 && data.user.role === 'USER' && !isReadonlyPlan"
              type="primary"
              size="small"
              :icon="Plus"
              @click="openDepositModal"
            >
              {{ t('plan.detail.depositFromBillBtn') }}
            </el-button>
            <el-button
              v-if="allDetails.length === 0 && data.user.role === 'USER'"
              size="small"
              plain
              @click="router.push('/main/bill')"
            >
              {{ t('plan.detail.goBillPageBtn') }}
            </el-button>
            <el-button
              v-if="allDetails.length > 0"
              size="small"
              type="primary"
              plain
              @click="resetFilters"
            >
              {{ t('plan.detail.viewAllBtn') }}
            </el-button>
          </div>
        </div>
      </el-card>
    </template>

    <!-- 现代计划编辑弹窗 -->
    <PlanFormDialog
      v-model="editDialogVisible"
      mode="edit"
      :initial-plan="data.plan"
      @saved="loadPlanAndDetails(false)"
    />

    <!-- 从真实账单批量选择入账弹窗 -->
    <PlanDepositModal
      v-model="depositDialogVisible"
      :plan="data.plan"
      :current-saved-amount="metrics.saved"
      @deposited="handleDeposited"
    />

    <!-- 原账单摘要只读详情弹窗 -->
    <el-dialog
      v-model="billPreviewVisible"
      :title="activePreviewDetail?.billId ? t('plan.detail.sheetTitleLinked', { id: activePreviewDetail.billId }) : t('plan.detail.sheetTitleManual')"
      width="min(calc(520px * var(--app-font-scale, 1)), 92vw)"
      append-to-body
      destroy-on-close
    >
      <div v-if="activePreviewDetail" class="bill-summary-sheet">
        <div class="sheet-amount-banner">
          <span class="sheet-type-tag">
            {{ activePreviewDetail.billId ? t('plan.detail.linkedTypeEntry', { type: translateBillType(activePreviewDetail.billType || '收入', currentLocaleRef) }) : t('plan.detail.manualRecordTag') }}
          </span>
          <strong
            class="sheet-amount-val num-font"
            :class="Number(activePreviewDetail.money) < 0 ? 'is-minus' : 'is-plus'"
          >
            {{ formatSignedPlanMoney(activePreviewDetail.money) }}
          </strong>
        </div>

        <div class="sheet-grid">
          <div class="sheet-row">
            <span class="sheet-k">{{ t('plan.detail.sheetDateLabel') }}</span>
            <span class="sheet-v num-font">{{ activePreviewDetail.date ? formatLocalizedDate(activePreviewDetail.date, localePrefsRef) : '-' }}</span>
          </div>
          <div class="sheet-row">
            <span class="sheet-k">{{ t('plan.detail.sheetSumLabel') }}</span>
            <span class="sheet-v num-font">{{ formatAbsMoney(activePreviewDetail.sum) }}</span>
          </div>
          <div class="sheet-row">
            <span class="sheet-k">{{ t('plan.detail.sheetCatLabel') }}</span>
            <span class="sheet-v">
              <span
                v-if="activePreviewDetail.billCategory"
                class="plan-cat-pill"
                :class="getCategoryPillClass(activePreviewDetail.billCategory)"
              >
                {{ translateCategoryName(activePreviewDetail.billCategory, currentLocaleRef) }}
              </span>
              <span v-else>-</span>
            </span>
          </div>
          <div class="sheet-row">
            <span class="sheet-k">{{ t('plan.detail.sheetPayeeLabel') }}</span>
            <span class="sheet-v">{{ activePreviewDetail.billPayee || '-' }}</span>
          </div>
          <div class="sheet-row">
            <span class="sheet-k">{{ t('plan.detail.sheetDetailLabel') }}</span>
            <span class="sheet-v">{{ activePreviewDetail.billDetail || '-' }}</span>
          </div>
          <div class="sheet-row">
            <span class="sheet-k">{{ t('plan.detail.sheetPaymentLabel') }}</span>
            <span class="sheet-v">{{ activePreviewDetail.billPayment ? translatePaymentChannel(activePreviewDetail.billPayment, currentLocaleRef) : '-' }}</span>
          </div>
          <div class="sheet-row">
            <span class="sheet-k">{{ t('plan.detail.sheetBillTimeLabel') }}</span>
            <span class="sheet-v num-font">{{ formatBillTime(activePreviewDetail.billTime) || '-' }}</span>
          </div>
        </div>
      </div>

      <template #footer>
        <div class="sheet-footer">
          <el-button @click="billPreviewVisible = false">{{ t('common.close') }}</el-button>
          <el-button v-if="activePreviewDetail?.billId" type="primary" plain @click="goBillManager">
            {{ t('plan.detail.goBillManagerBtn') }}
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  ArrowLeft,
  Calendar,
  Delete,
  Edit,
  Plus,
  Search,
  Tickets,
} from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { clearBreadcrumbContext, resolveBreadcrumbKey, setBreadcrumbContext } from '@/utils/breadcrumb.js'
import { createDebouncedTask, getCategoryPillClass } from '@/utils/billFilter.js'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import {
  translateBillType,
  translateCategoryName,
  translatePaymentChannel,
  translatePlanStatus
} from '@/i18n/enums.js'
import { formatCurrencyAmount, formatLocalizedDate } from '@/utils/localePrefs.js'
import {
  computePlanMetrics,
  groupDetailsByDate,
} from '@/utils/planMedia.js'
import { getPlanCoverFallbackSrc, resolvePlanCoverSrc } from '@/utils/planMediaAssets.js'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import BossProgressBar from '@/components/BossProgressBar.vue'
import PlanFormDialog from '@/components/plan/PlanFormDialog.vue'
import PlanDepositModal from '@/components/plan/PlanDepositModal.vue'
import PlanSavingsHeatmap from '@/components/plan/PlanSavingsHeatmap.vue'
import '@/assets/category-pills.css'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const formatAbsMoney = (val) => formatCurrencyAmount(Math.abs(Number(val) || 0), localePrefsRef.value)
const formatSignedPlanMoney = (val) => formatCurrencyAmount(val, { ...localePrefsRef.value, showPlus: true, decimals: 2 })
const fallbackCoverSrc = getPlanCoverFallbackSrc()
const { showSkeleton, beginLoad, endLoad } = useSkeletonBuffer()
const editDialogVisible = ref(false)
const depositDialogVisible = ref(false)
const billPreviewVisible = ref(false)
const activePreviewDetail = ref(null)

const data = reactive({
  user: getStoredLoginUser(),
  plan: {},
  planId: route.query.planId ? Number(route.query.planId) : null,
})

const allDetails = ref([])
const filteredDetails = ref(null) // null 表示直接复用 allDetails，避免重复请求；有筛选条件时存储筛选结果
const filters = reactive({
  keyword: '',
  dateRange: [],
  heatmapDate: '',
})

const selectedSet = reactive(new Set())
const animFromPct = ref(0)
const animTrigger = ref(0)

const visibleDetails = computed(() => {
  const base = filteredDetails.value !== null ? filteredDetails.value : allDetails.value
  if (filters.heatmapDate) {
    return base.filter((d) => String(d.date || '').slice(0, 10) === filters.heatmapDate)
  }
  return base
})

const metrics = computed(() => computePlanMetrics(data.plan, allDetails.value))

const isReadonlyPlan = computed(
  () => metrics.value.isExpired || Number(data.plan?.isHidden || 0) === 1
)

const depositDisabledHint = computed(() => {
  if (Number(data.plan?.isHidden || 0) === 1) return t('plan.detail.hiddenHint')
  if (metrics.value.isExpired) return t('plan.detail.expiredHint')
  return t('plan.depositTip')
})

const periodBadgeText = computed(() => {
  if (metrics.value.isExpired) return t('plan.detail.endedBadge')
  const days = metrics.value.remainingDays
  if (days === null) return ''
  if (days === 0) return t('plan.detail.dueTodayBadge')
  if (days > 0) return t('plan.detail.daysLeftBadge', { days })
  return ''
})

const timelineGroups = computed(() => {
  void currentLocaleRef.value
  void localePrefsRef.value
  return groupDetailsByDate(visibleDetails.value)
})

const visibleNetSum = computed(() =>
  visibleDetails.value.reduce((acc, d) => acc + (Number(d.money) || 0), 0)
)

const canDeleteDetail = (item) => {
  if (!item || data.user.role !== 'USER' || isReadonlyPlan.value) return false
  return (
    Number(data.plan?.userId) === Number(data.user.id) ||
    Number(item.contributorUserId) === Number(data.user.id)
  )
}

const canBatchOperate = computed(() => data.user.role === 'USER' && !isReadonlyPlan.value)

const deletableVisibleIds = computed(() =>
  visibleDetails.value.filter(canDeleteDetail).map((item) => item.id)
)

const selectedIds = computed(() => Array.from(selectedSet))

const isAllVisibleSelected = computed(
  () =>
    deletableVisibleIds.value.length > 0 &&
    deletableVisibleIds.value.every((id) => selectedSet.has(id))
)

const isVisibleIndeterminate = computed(() => {
  const count = deletableVisibleIds.value.filter((id) => selectedSet.has(id)).length
  return count > 0 && count < deletableVisibleIds.value.length
})

const formatBillTime = (tVal) => (tVal ? formatLocalizedDate(tVal, { ...localePrefsRef.value, withTime: true }) : '')

const resolveActivePlanId = async () => {
  const qid = route.query.planId ? Number(route.query.planId) : null
  if (qid && Number.isFinite(qid)) {
    data.planId = qid
    return qid
  }
  const res = await request.get('/plans', { params: { pageNum: 1, pageSize: 1 } })
  const first = res.data?.list?.[0]
  if (first?.id) {
    data.planId = first.id
    router.replace({ path: '/main/planDetail', query: { planId: first.id } }).catch(() => {})
    return first.id
  }
  data.planId = null
  return null
}

const loadFilteredOnly = async () => {
  if (!data.planId) return
  const kw = filters.keyword.trim()
  const hasRange = Array.isArray(filters.dateRange) && filters.dateRange.length === 2
  if (!kw && !hasRange) {
    filteredDetails.value = null
    return
  }
  const res = await request.get('/plan-details/all', {
    params: {
      planId: data.planId,
      keyword: kw || undefined,
      start: hasRange ? filters.dateRange[0] : undefined,
      end: hasRange ? filters.dateRange[1] : undefined,
    },
  })
  filteredDetails.value = res.code === 200 && Array.isArray(res.data) ? res.data : []
}

const loadPlanAndDetails = async (shouldAnimate = false, prevPct = 0) => {
  const seq = beginLoad()
  try {
    const pid = await resolveActivePlanId()
    if (!pid) {
      data.plan = {}
      allDetails.value = []
      return
    }
    const [planRes, detailRes] = await Promise.all([
      request.get('/plans/' + pid),
      request.get('/plan-details/all', { params: { planId: pid } }),
    ])
    if (planRes.code !== 200) {
      ElMessage.error(planRes.msg || t('plan.detail.loadPlanErr'))
    }
    if (detailRes.code !== 200) {
      ElMessage.error(detailRes.msg || t('plan.detail.loadDetailsErr'))
    }
    data.plan = planRes.data || {}
    allDetails.value = detailRes.code === 200 && Array.isArray(detailRes.data) ? detailRes.data : []
    selectedSet.clear()
    await loadFilteredOnly()
    if (shouldAnimate) {
      animFromPct.value = prevPct
      animTrigger.value += 1
    } else {
      animFromPct.value = metrics.value.percent
    }
  } finally {
    endLoad(seq)
  }
}

watch(
  () => route.query.planId,
  () => {
    filters.keyword = ''
    filters.dateRange = []
    filters.heatmapDate = ''
    filteredDetails.value = null
    loadPlanAndDetails(false)
  },
  { immediate: true }
)

const applyFilter = () => {
  selectedSet.clear()
  loadFilteredOnly()
}

const autoFilterSearch = createDebouncedTask(() => {
  applyFilter()
}, 1000)

const scheduleAutoSearch = () => {
  autoFilterSearch.trigger()
}

const handleImmediateFilter = () => {
  autoFilterSearch.cancel()
  applyFilter()
}

const handleDateRangeChange = () => {
  filters.heatmapDate = ''
  if (!Array.isArray(filters.dateRange) || filters.dateRange.length === 0) {
    handleImmediateFilter()
    return
  }
  scheduleAutoSearch()
}

const handleSelectHeatmapDate = (dateStr) => {
  autoFilterSearch.cancel()
  filters.heatmapDate = dateStr || ''
  if (filters.heatmapDate) {
    filters.dateRange = []
    filteredDetails.value = null
  }
  selectedSet.clear()
}

const resetFilters = () => {
  autoFilterSearch.cancel()
  filters.keyword = ''
  filters.dateRange = []
  filters.heatmapDate = ''
  filteredDetails.value = null
  selectedSet.clear()
}

let lastBreadcrumbKey = ''
watch(
  [() => route.name, () => route.query.planId, () => data.plan?.name],
  ([, , name]) => {
    if (route.name !== 'planDetail') return
    lastBreadcrumbKey = resolveBreadcrumbKey(route)
    setBreadcrumbContext({
      key: lastBreadcrumbKey,
      title: name || ''
    })
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  autoFilterSearch.cancel()
  clearBreadcrumbContext(lastBreadcrumbKey)
})

const setDetailSelected = (id, checked) => {
  if (checked) {
    selectedSet.add(id)
  } else {
    selectedSet.delete(id)
  }
}

const toggleSelectAllVisible = (checked) => {
  if (checked) {
    for (const id of deletableVisibleIds.value) {
      selectedSet.add(id)
    }
  } else {
    selectedSet.clear()
  }
}

const openDepositModal = () => {
  if (isReadonlyPlan.value) {
    ElMessage.warning(depositDisabledHint.value)
    return
  }
  depositDialogVisible.value = true
}

const handleDeposited = () => {
  const prevPct = metrics.value.percent
  loadPlanAndDetails(true, prevPct)
}

const delSingle = (item) => {
  if (!canDeleteDetail(item)) return
  ElMessageBox.confirm(
    t('plan.detail.delSingleMsg'),
    t('plan.detail.delSingleTitle'),
    { confirmButtonText: t('plan.detail.delConfirmBtn'), cancelButtonText: t('common.cancel'), type: 'warning' }
  )
    .then(async () => {
      const prevPct = metrics.value.percent
      const res = await request.delete('/plan-details/' + item.id)
      if (res.code === 200) {
        ElMessage.success(t('plan.detail.delSingleSuccess'))
        loadPlanAndDetails(true, prevPct)
      } else {
        ElMessage.error(res.msg || t('plan.opFailed'))
      }
    })
    .catch(() => {})
}

const handleBatchDelete = () => {
  if (selectedIds.value.length === 0) return
  ElMessageBox.confirm(
    t('plan.detail.delBatchMsg', { count: selectedIds.value.length }),
    t('plan.detail.delBatchTitle'),
    { confirmButtonText: t('plan.detail.delConfirmBtn'), cancelButtonText: t('common.cancel'), type: 'warning' }
  )
    .then(async () => {
      const prevPct = metrics.value.percent
      const res = await request.delete('/plan-details/batch', { data: selectedIds.value })
      if (res.code === 200) {
        ElMessage.success(t('plan.detail.delBatchSuccess', { count: selectedIds.value.length }))
        loadPlanAndDetails(true, prevPct)
      } else {
        ElMessage.error(res.msg || t('plan.detail.delBatchFailed'))
      }
    })
    .catch(() => {})
}

const openBillPreview = (item) => {
  activePreviewDetail.value = item
  billPreviewVisible.value = true
}

const goBackToPlans = () => {
  router.push('/main/plan')
}

const goBillManager = () => {
  billPreviewVisible.value = false
  router.push('/main/bill')
}

const statusTagType = (status) => {
  switch (status) {
    case '未开始':
      return 'warning'
    case '进行中':
      return 'primary'
    case '已完成':
      return 'success'
    case '已结束':
      return 'danger'
    default:
      return 'info'
  }
}
</script>

<style scoped>
.plan-detail-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.plan-hero-card {
  container-type: inline-size;
  container-name: planHero;
  border-radius: 16px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  padding: 18px 22px;
  box-shadow: 0 8px 24px -10px rgba(15, 23, 42, 0.08);
}

html.dark .plan-hero-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: 0 14px 30px -12px rgba(0, 0, 0, 0.55);
}

.hero-top-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px 14px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--border-subtle, rgba(148, 163, 184, 0.16));
  margin-bottom: 16px;
}

.hero-nav-left {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 10px;
}

.hero-actions-right {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 10px;
  margin-left: auto;
}

.hero-period {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

@container planHero (max-width: 600px) {
  .hero-top-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .hero-actions-right {
    margin-left: 0;
    justify-content: flex-end;
  }
}

.hero-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 10px;
}

.period-countdown-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--table-head-bg, #eef4ff);
  border: 1px solid var(--border-subtle, rgba(148, 163, 184, 0.2));
  white-space: nowrap;
}

html.dark .period-countdown-pill {
  background: rgba(15, 23, 42, 0.68);
}

.hero-main-grid {
  display: grid;
  grid-template-columns: clamp(176px, 22%, 220px) minmax(0, 1fr);
  gap: 20px;
  align-items: center;
}

@container planHero (max-width: 680px) {
  .hero-main-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.hero-cover-box {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: #0b1120;
}

.hero-cover-img,
.hero-cover-fallback {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.hero-info-col {
  container-type: inline-size;
  container-name: heroInfo;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.hero-plan-name {
  margin: 0;
  font-size: calc(22px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  line-height: 1.3;
  word-break: break-word;
}

.hero-kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

@container heroInfo (max-width: 600px) {
  .hero-kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@container heroInfo (max-width: 300px) {
  .hero-kpi-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.kpi-tile {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--table-head-bg, #f1f5f9);
  border: 1px solid var(--border-subtle, rgba(148, 163, 184, 0.16));
  min-width: 0;
}

html.dark .kpi-tile {
  background: rgba(15, 23, 42, 0.68);
}

.kpi-label {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.kpi-value {
  font-size: clamp(13px, calc(15px * var(--app-font-scale, 1)), 19px);
  color: var(--el-text-color-primary);
  font-weight: 700;
  line-height: 1.3;
  white-space: nowrap;
}

.kpi-value.is-primary {
  color: var(--el-color-primary);
}

.kpi-value.is-success {
  color: #10b981;
}

.kpi-value.is-amber {
  color: #f59e0b;
}

.hero-progress-wrap {
  padding-top: 2px;
}

.detail-toolbar-card {
  container-type: inline-size;
  container-name: detailToolbar;
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  width: 100%;
  max-width: 100%;
  box-sizing: border-box;
}

html.dark .detail-toolbar-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

/* @container 不能匹配容器自身，由内层 wrapper 承担宽屏单行 / 窄屏两行切换 */
.detail-toolbar-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px 16px;
  width: 100%;
  min-width: 0;
}

.detail-filter-inputs {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(0, 1fr);
  align-items: center;
  gap: 10px;
  flex: 1 1 0;
  min-width: 0;
}

.detail-search-input {
  width: 100%;
  min-width: 0;
}

:deep(.detail-search-input .el-input__wrapper) {
  min-width: 0;
  width: 100%;
  box-sizing: border-box;
}

.detail-daterange,
:deep(.detail-daterange.el-date-editor.el-date-editor--daterange) {
  min-width: 0;
  width: 100% !important;
  max-width: 100%;
  box-sizing: border-box;
  --el-date-editor-daterange-width: 100%;
}

:deep(.detail-daterange .el-range-input) {
  min-width: 0;
  width: 0;
  flex: 1 1 0;
}

:deep(.detail-daterange .el-range-separator) {
  flex: 0 0 auto;
  padding: 0 4px;
}

.inline-search-btn {
  order: 2;
  height: calc(24px * var(--app-font-scale, 1));
  padding: 0 calc(9px * var(--app-font-scale, 1));
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 6px;
  background: linear-gradient(135deg, var(--theme-grad-start, #3b82f6) 0%, var(--theme-grad-end, #1d4ed8) 100%);
  color: #ffffff;
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  cursor: pointer;
  line-height: 1;
  transition: filter 0.16s ease, transform 0.12s ease;
}

.inline-search-btn:hover {
  filter: brightness(1.08);
}

.inline-search-btn:active {
  transform: scale(0.97);
}

.detail-meta-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px 14px;
  flex: 0 0 auto;
  min-width: 0;
}

.detail-meta-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.filter-count-text {
  margin-left: auto;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

@container detailToolbar (max-width: 900px) {
  .detail-toolbar-inner {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
  }

  .detail-filter-inputs {
    flex: none;
    width: 100%;
  }

  .detail-meta-bar {
    width: 100%;
    flex-wrap: wrap;
    padding-top: 8px;
    border-top: 1px dashed var(--border-subtle, rgba(148, 163, 184, 0.2));
  }
}

/* 手机照片 App 式按日分组时间线 */
.photos-timeline-wrap {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.timeline-day-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.day-section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
  padding: 8px 14px;
  border-radius: 10px;
  background: var(--table-head-bg, #eef4ff);
  border: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .day-section-header {
  background: rgba(15, 23, 42, 0.78);
  border-color: rgba(148, 163, 184, 0.18);
}

.day-header-left,
.day-header-right {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.day-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 8px rgba(34, 197, 94, 0.55);
}

.day-title {
  font-size: calc(14px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.day-count {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.day-header-right {
  font-size: calc(12.5px * var(--app-font-scale, 1));
}

.day-plus {
  color: #10b981;
}

.day-minus {
  color: #f59e0b;
}

.day-net {
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(16, 185, 129, 0.12);
  color: #059669;
}

.day-net.is-minus {
  background: rgba(245, 158, 11, 0.14);
  color: #d97706;
}

html.dark .day-net {
  color: #34d399;
}

html.dark .day-net.is-minus {
  color: #fbbf24;
}

.day-cards-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, calc(295px * var(--app-font-scale, 1))), 1fr));
  gap: 12px;
}

.bill-trace-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 10px;
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}

html.dark .bill-trace-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.bill-trace-card:hover {
  transform: translateY(-2px);
  border-color: var(--el-color-primary, #1677ff);
  box-shadow: 0 10px 24px -10px rgba(var(--theme-rgb, 22, 119, 255), 0.25);
}

.bill-trace-card.is-selected {
  border-color: var(--el-color-primary, #1677ff);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.06);
}

.trace-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.trace-top-left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.trace-amount {
  font-size: calc(18px * var(--app-font-scale, 1));
  font-weight: 700;
}

.trace-amount.is-plus {
  color: #10b981;
}

.trace-amount.is-minus {
  color: #f59e0b;
}

.trace-card-body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.trace-payee {
  font-size: calc(14px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.trace-desc {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.trace-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}

.meta-pill {
  padding: 1px 6px;
  border-radius: 4px;
  background: var(--table-head-bg, #eef4ff);
}

html.dark .meta-pill {
  background: rgba(148, 163, 184, 0.14);
}

.trace-card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 8px;
  border-top: 1px dashed var(--border-subtle, rgba(148, 163, 184, 0.22));
}

.trace-running-sum {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.trace-running-sum strong {
  color: var(--el-text-color-primary);
}

.trace-card-ops {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.empty-actions-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-top: 10px;
}

.bill-summary-sheet {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.sheet-amount-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--table-head-bg, #eef4ff);
}

html.dark .sheet-amount-banner {
  background: rgba(15, 23, 42, 0.72);
}

.sheet-type-tag {
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.sheet-amount-val {
  font-size: calc(22px * var(--app-font-scale, 1));
  font-weight: 700;
}

.sheet-amount-val.is-plus {
  color: #10b981;
}

.sheet-amount-val.is-minus {
  color: #f59e0b;
}

.sheet-grid {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.sheet-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--border-subtle, rgba(148, 163, 184, 0.14));
}

.sheet-k {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.sheet-v {
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--el-text-color-primary);
  text-align: right;
  word-break: break-word;
}

.sheet-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
