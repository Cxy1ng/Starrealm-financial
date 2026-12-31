<template>
  <div class="plan-page-wrap">
    <!-- 顶部检索与新建控制栏 -->
    <el-card class="plan-toolbar-card">
      <div class="plan-toolbar-wrap">
        <div class="plan-toolbar-inner">
          <div class="plan-toolbar-left">
            <el-input
              v-model="data.name"
              class="plan-search-input"
              :placeholder="t('plan.searchPh')"
              clearable
              :prefix-icon="Search"
              @input="scheduleAutoSearch"
              @keydown.enter.prevent="handleSearch"
              @clear="handleSearch"
            >
              <template #suffix>
                <button
                  type="button"
                  class="inline-search-btn"
                  :title="t('plan.searchTitle')"
                  @click.stop="handleSearch"
                >
                  {{ t('plan.searchBtn') }}
                </button>
              </template>
            </el-input>
          </div>

          <div class="plan-toolbar-right">
            <span class="plan-total-pill num-font">{{ t('plan.totalPill', { count: data.total }) }}</span>
            <el-button
              v-if="data.user.role === 'USER'"
              type="success"
              :icon="Plus"
              class="btn-create-plan"
              @click="handleAdd"
            >
              {{ t('plan.createBtn') }}
            </el-button>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 计划卡片列表 -->
    <PageSkeleton v-if="showSkeleton" variant="cards" :card-count="4" style="margin-top: 10px" />
    <el-card style="margin-top: 10px" v-else-if="data.tableData.length" class="sr-table-shell">
      <div v-if="isRefreshing" class="sr-refresh-indicator"></div>
      <div class="plan-cards-wrap">
        <div class="plan-cards-grid">
        <el-card
          v-for="item in data.tableData"
          :key="item.id"
          class="plan-card"
          shadow="hover"
          @click="openPlanDetail(item)"
        >
          <div class="plan-card-body">
            <div class="plan-cover-frame">
              <el-image
                :key="item.cover || 'empty-' + item.id"
                :src="resolvePlanCoverSrc(item.cover)"
                fit="cover"
                class="plan-cover"
              >
                <template #error>
                  <img :src="fallbackCoverSrc" :alt="t('plan.coverFallbackAlt')" class="plan-cover-fallback" />
                </template>
              </el-image>
            </div>

            <div class="plan-content">
              <div class="plan-header-row">
                <div class="plan-title-group">
                  <div class="plan-title" :title="item.name">{{ item.name }}</div>
                  <el-tag :type="statusTagType(item.status)" size="small" class="plan-status-tag">{{ translatePlanStatus(item.status, currentLocaleRef) }}</el-tag>
                </div>
                <div class="plan-date num-font" :title="t('plan.periodRangeTitle', { start: item.start ? formatLocalizedDate(item.start, localePrefsRef) : '-', end: item.end ? formatLocalizedDate(item.end, localePrefsRef) : '-' })">
                  <el-icon><Calendar /></el-icon>
                  <span>{{ t('plan.deadlineText', { date: formatLocalizedDate(item.end, localePrefsRef) }) }}</span>
                </div>
              </div>

              <div class="plan-metrics-line num-font">
                <span class="saved-val">{{ t('plan.savedPrefix') }} {{ formatPlanMoney(item.savedAmount || 0) }}</span>
                <span class="metric-sep">/</span>
                <span class="target-val">{{ t('plan.targetPrefix') }} {{ formatPlanMoney(item.money || 0) }}</span>
              </div>

              <BossProgressBar
                :percent="getRealPercent(item)"
                :from-percent="animMap[item.id]?.fromPct ?? getRealPercent(item)"
                :animate-trigger="animMap[item.id]?.trigger ?? 0"
              />

              <div class="plan-footer">
                <div class="plan-user-info">
                  <span class="plan-meta-item"><el-icon><User /></el-icon> {{ item.userName }}</span>
                  <span class="plan-meta-item num-font"><el-icon><Calendar /></el-icon> {{ formatLocalizedDate(item.date, localePrefsRef) }}</span>
                </div>
                <div class="plan-actions">
                  <el-button
                    v-if="data.user.role === 'USER'"
                    size="small"
                    type="primary"
                    :disabled="isPlanExpired(item)"
                    :title="isPlanExpired(item) ? t('plan.expiredTip') : t('plan.depositTip')"
                    @click.stop="openDepositModal(item)"
                  >
                    {{ isPlanExpired(item) ? t('plan.endedBtn') : t('plan.depositBtn') }}
                  </el-button>
                  <el-button
                    v-if="data.user.role === 'USER'"
                    size="small"
                    :icon="Edit"
                    link
                    @click.stop="handleEdit(item)"
                  >
                    {{ t('plan.editBtn') }}
                  </el-button>
                  <el-button
                    v-if="data.user.perm >= 10"
                    size="small"
                    type="warning"
                    link
                    :disabled="!canAdminHideItem(item)"
                    :title="canAdminHideItem(item) ? t('plan.hideTitle') : t('plan.hideLimitTip')"
                    @click.stop="handleHide(item)"
                  >
                    {{ t('plan.hideBtn') }}
                  </el-button>
                  <el-button
                    size="small"
                    :icon="Delete"
                    link
                    type="danger"
                    @click.stop="del(item.id)"
                  >
                    {{ t('plan.deleteBtn') }}
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </el-card>
        </div>
      </div>

      <div class="plan-pagination-wrap">
        <el-pagination
          @current-change="load"
          @size-change="load"
          v-model:current-page="data.pageNum"
          v-model:page-size="data.pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="data.total"
        />
      </div>
    </el-card>

    <!-- 空状态 -->
    <el-card style="margin-top: 10px" v-else>
      <el-card class="empty-placeholder-card" shadow="never">
        <div class="empty-card-inner">
          <div class="empty-card-title">{{ t('plan.emptyTitle') }}</div>
          <div class="empty-card-sub">
            {{ data.user.role === 'USER' ? t('plan.emptyUserSub') : t('plan.emptyAdminSub') }}
          </div>
          <el-button
            v-if="data.user.role === 'USER'"
            type="primary"
            size="small"
            style="margin-top: 8px"
            @click="handleAdd"
          >
            {{ t('plan.emptyCreateBtn') }}
          </el-button>
        </div>
      </el-card>
    </el-card>

    <!-- 现代化的存钱计划新建 / 编辑弹窗 -->
    <PlanFormDialog
      v-model="formDialogVisible"
      :mode="formDialogMode"
      :initial-plan="activeEditPlan"
      @saved="load()"
    />

    <!-- 真实账单关联「存一笔」多选弹窗 -->
    <PlanDepositModal
      v-model="depositDialogVisible"
      :plan="activeDepositPlan"
      @deposited="handleDeposited"
    />
  </div>
</template>

<script setup>
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Delete, Edit, Plus, Search, User } from '@element-plus/icons-vue'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { canAdminHideItem, promptGovernanceReason } from '@/utils/governance.js'
import { createDebouncedTask } from '@/utils/billFilter.js'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import { translatePlanStatus } from '@/i18n/enums.js'
import { formatCurrencyAmount, formatLocalizedDate } from '@/utils/localePrefs.js'
import { getPlanCoverFallbackSrc, resolvePlanCoverSrc } from '@/utils/planMediaAssets.js'
import { cacheBreadcrumbEntities, setBreadcrumbContext } from '@/utils/breadcrumb.js'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import BossProgressBar from '@/components/BossProgressBar.vue'
import PlanFormDialog from '@/components/plan/PlanFormDialog.vue'
import PlanDepositModal from '@/components/plan/PlanDepositModal.vue'

const { t } = useI18n()
const router = useRouter()
const fallbackCoverSrc = getPlanCoverFallbackSrc()
const formatPlanMoney = (val) => formatCurrencyAmount(val, localePrefsRef.value)
const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()

const formDialogVisible = ref(false)
const formDialogMode = ref('create')
const activeEditPlan = ref({})

const depositDialogVisible = ref(false)
const activeDepositPlan = ref(null)

const data = reactive({
  user: getStoredLoginUser(),
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  name: '',
})

const animMap = reactive({})

const getRealPercent = (item) => {
  if (!item) return 0
  const target = Number(item.money) || 0
  const saved = Number(item.savedAmount ?? 0)
  if (target > 0) {
    return Math.max(0, Math.round((saved * 100) / target))
  }
  return Math.max(0, Number(item.percent) || 0)
}

const isPlanExpired = (item) => {
  if (!item) return false
  if (item.status === '已结束') return true
  if (!item.end) return false
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const endDate = new Date(String(item.end).replace(/-/g, '/'))
  endDate.setHours(0, 0, 0, 0)
  return endDate.getTime() < today.getTime()
}

const load = (animatePlanId = null, prevPct = null) => {
  const seq = beginLoad()
  request
    .get('/plans', {
      params: {
        pageNum: data.pageNum,
        pageSize: data.pageSize,
        name: data.name?.trim() || undefined,
      },
    })
    .then((res) => {
      const list = res.data?.list || []
      data.tableData = list
      data.total = res.data?.total || 0
      cacheBreadcrumbEntities('plan', list, 'name')
      list.forEach((p) => {
        const pct = getRealPercent(p)
        p.percent = pct
        if (animatePlanId && p.id === animatePlanId && prevPct !== null) {
          const prevTrig = animMap[p.id]?.trigger || 0
          animMap[p.id] = { fromPct: prevPct, trigger: prevTrig + 1 }
        } else if (!animMap[p.id]) {
          animMap[p.id] = { fromPct: pct, trigger: 0 }
        }
      })
    })
    .finally(() => {
      endLoad(seq)
    })
}

load()

const autoPlanSearch = createDebouncedTask(() => {
  data.pageNum = 1
  load()
}, 1000)

const scheduleAutoSearch = () => {
  autoPlanSearch.trigger()
}

const handleSearch = () => {
  autoPlanSearch.cancel()
  data.pageNum = 1
  load()
}

onBeforeUnmount(() => {
  autoPlanSearch.cancel()
})

const openPlanDetail = (item) => {
  if (!item?.id) return
  if (item.name) {
    setBreadcrumbContext({ key: `planDetail:${item.id}`, title: item.name })
  }
  router.push(`/main/planDetail?planId=${item.id}`)
}

const handleAdd = () => {
  formDialogMode.value = 'create'
  activeEditPlan.value = {}
  formDialogVisible.value = true
}

const handleEdit = (row) => {
  formDialogMode.value = 'edit'
  activeEditPlan.value = JSON.parse(JSON.stringify(row))
  formDialogVisible.value = true
}

const openDepositModal = (item) => {
  if (isPlanExpired(item)) {
    ElMessage.warning(t('plan.expiredToast'))
    return
  }
  activeDepositPlan.value = JSON.parse(JSON.stringify(item))
  depositDialogVisible.value = true
}

const handleDeposited = (resPayload) => {
  const pid = resPayload?.planId
  const target = data.tableData.find((p) => p.id === pid)
  const prevPct = target ? getRealPercent(target) : 0
  load(pid, prevPct)
}

const handleHide = async (item) => {
  if (!canAdminHideItem(item)) {
    ElMessage.warning(t('plan.hideLimitWarn'))
    return
  }
  const reason = await promptGovernanceReason({
    title: t('plan.hideDialogTitle'),
    message: t('plan.hideDialogMsg', { name: item.name }),
    confirmText: t('plan.hideConfirmText'),
  })
  if (!reason) return
  request.put(`/plans/${item.id}/hide`, { reason }).then((res) => {
    if (res.code === 200) {
      ElMessage.success(t('plan.hideSuccess'))
      load()
    } else {
      ElMessage.error(res.msg || t('plan.opFailed'))
    }
  })
}

const del = async (id) => {
  if (data.user.perm >= 10) {
    const reason = await promptGovernanceReason({
      title: t('plan.adminDelTitle'),
      message: t('plan.adminDelMsg'),
      confirmText: t('plan.adminDelConfirm'),
    })
    if (!reason) return
    request.delete('/plans/' + id, { params: { reason } }).then((res) => {
      if (res.code === 200) {
        ElMessage.success(t('plan.opSuccess'))
        load()
      } else {
        ElMessage.error(res.msg)
      }
    })
    return
  }
  ElMessageBox.confirm(t('plan.userDelMsg'), t('plan.delTitle'), {
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel'),
    type: 'warning',
  })
    .then(() => {
      request.delete('/plans/' + id).then((res) => {
        if (res.code === 200) {
          ElMessage.success(t('plan.opSuccess'))
          load()
        } else {
          ElMessage.error(res.msg)
        }
      })
    })
    .catch(() => {})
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
.plan-toolbar-card :deep(.el-card__body) {
  padding: calc(13px * var(--app-font-scale, 1)) calc(16px * var(--app-font-scale, 1));
}

.plan-toolbar-wrap {
  container-type: inline-size;
  container-name: planToolbar;
}

.plan-toolbar-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px 14px;
}

.plan-toolbar-left {
  flex: 1 1 auto;
  min-width: 0;
  max-width: calc(320px * var(--app-font-scale, 1));
}

.plan-search-input {
  width: 100%;
}

.plan-search-input :deep(.el-input__wrapper) {
  padding-right: calc(5px * var(--app-font-scale, 1)) !important;
}

.plan-search-input :deep(.el-input__suffix-inner) {
  display: inline-flex;
  align-items: center;
  gap: calc(4px * var(--app-font-scale, 1));
}

.plan-search-input :deep(.el-input__clear) {
  order: 1;
  margin-left: 0 !important;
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
  line-height: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  white-space: nowrap;
  flex-shrink: 0;
  cursor: pointer;
  box-shadow: 0 2px 6px -1px rgba(var(--theme-rgb, 37, 99, 235), 0.35);
  transition: filter 0.16s ease, transform 0.12s ease;
}

.inline-search-btn:hover {
  filter: brightness(1.08);
}

.inline-search-btn:active {
  transform: scale(0.97);
}

.plan-toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
  margin-left: auto;
}

.plan-total-pill {
  display: inline-flex;
  align-items: center;
  height: calc(34px * var(--app-font-scale, 1));
  padding: 0 calc(12px * var(--app-font-scale, 1));
  border-radius: calc(9px * var(--app-font-scale, 1));
  font-size: calc(12.5px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-regular);
  background: var(--table-head-bg, #f8fafc);
  border: 1px solid var(--table-border-color, #d3e1f4);
  white-space: nowrap;
}

@container planToolbar (max-width: 520px) {
  .plan-toolbar-inner {
    flex-wrap: wrap;
  }

  .plan-toolbar-left {
    flex: 1 1 100%;
    max-width: 100%;
  }

  .plan-toolbar-right {
    width: 100%;
    justify-content: space-between;
    margin-left: 0;
  }
}

.btn-create-plan {
  background: linear-gradient(135deg, #10b981, #059669);
  border-color: #10b981;
}

.plan-cards-wrap {
  container-type: inline-size;
  container-name: planList;
}

.plan-cards-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px 20px;
}

/* 容器 >=1200px（如 1536/1920px 展开或 1440px 收起侧栏）2 列；>=1900px（带鱼屏/2K）封顶 3 列 */
@container planList (min-width: 1200px) {
  .plan-cards-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@container planList (min-width: 1900px) {
  .plan-cards-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

.plan-card {
  margin-top: 0;
  min-width: 0;
  cursor: pointer;
}

.plan-card :deep(.el-card__body) {
  height: 100%;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.plan-card-body {
  display: flex;
  gap: 18px;
  align-items: center;
}

.plan-cover-frame {
  width: 164px;
  aspect-ratio: 4 / 3;
  border-radius: 10px;
  overflow: hidden;
  flex-shrink: 0;
  align-self: center;
  background: #0b1120;
  border: 1px solid var(--table-border-color, #d3e1f4);
}

.plan-cover,
.plan-cover-fallback {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.plan-content {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 9px;
}

.plan-header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 12px;
}

.plan-title-group {
  display: flex;
  align-items: center;
  flex: 1 1 calc(180px * var(--app-font-scale, 1));
  min-width: 0;
  gap: 8px;
}

.plan-title {
  flex: 0 1 auto;
  min-width: 0;
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-primary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  line-height: 1.4;
  word-break: break-word;
}

.plan-status-tag {
  flex-shrink: 0;
}

@container planList (max-width: 480px) {
  .plan-header-row {
    flex-direction: column;
    align-items: flex-start;
    gap: 5px;
  }

  .plan-title-group {
    flex: none;
    width: 100%;
  }
}

.plan-date {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  white-space: nowrap;
}

.plan-metrics-line {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px 6px;
  font-size: calc(12.5px * var(--app-font-scale, 1));
}

.saved-val {
  font-weight: 700;
  color: var(--el-color-primary);
  white-space: nowrap;
}

.metric-sep,
.target-val {
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.plan-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 12px;
  margin-top: 2px;
}

.plan-user-info {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-regular);
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 10px;
  min-width: 0;
}

.plan-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.plan-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  margin-left: auto;
}

.plan-pagination-wrap {
  margin-top: 15px;
  display: flex;
  justify-content: flex-end;
}

.plan-pagination-wrap :deep(.el-pagination) {
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 6px;
  max-width: 100%;
}

@media (max-width: 768px) {
  .plan-card-body {
    flex-direction: column;
    align-items: stretch;
  }

  .plan-cover-frame {
    width: 100%;
    max-width: 320px;
    margin: 0 auto;
  }
}
</style>
