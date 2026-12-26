<template>
  <el-dialog
    :model-value="modelValue"
    title="从账单选择资金"
    width="min(calc(860px * var(--app-font-scale, 1)), 95vw)"
    class="plan-deposit-dialog"
    :close-on-click-modal="false"
    append-to-body
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <!-- 目标计划上下文条 -->
    <div v-if="plan" class="deposit-plan-banner">
      <div class="banner-main">
        <span class="banner-plan-name">{{ plan.name }}</span>
        <span class="banner-progress num-font">
          当前已攒 ¥{{ formatMoneyNumber(currentSaved) }} / 目标 ¥{{ formatMoneyNumber(plan.money) }}
        </span>
      </div>
      <div class="banner-rule-hint">
        选择收入账单增加进度（+），选择支出账单将从已攒金额中扣除（-）；每笔账单仅可关联 1 个有效计划
      </div>
    </div>

    <!-- 筛选控制栏 -->
    <div class="deposit-filter-row">
      <el-input
        v-model="filters.keyword"
        class="filter-keyword"
        placeholder="搜索商户、商品说明、分类或金额"
        clearable
        :prefix-icon="Search"
        @keydown.enter.prevent="handleSearch"
        @clear="handleSearch"
      />
      <el-radio-group v-model="filters.type" class="type-switch" @change="handleSearch">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button value="收入">收入 (+)</el-radio-button>
        <el-radio-button value="支出">支出 (-)</el-radio-button>
      </el-radio-group>
      <el-button :icon="Search" type="primary" @click="handleSearch">筛选</el-button>
      <el-button :icon="Refresh" @click="resetFilters">重置</el-button>
      <el-button
        v-if="hasAnyBill"
        link
        type="primary"
        class="go-bill-link"
        @click="goToBillPage()"
      >
        去账单页添加 / 导入 →
      </el-button>
    </div>

    <!-- 可选账单列表 -->
    <div class="deposit-table-wrap" v-loading="loading">
      <template v-if="!loading && tableData.length === 0">
        <div class="deposit-empty-box">
          <el-empty
            :description="
              !hasAnyBill
                ? '您当前还没有任何收支账单，请先记一笔或导入账单后再存入计划'
                : '当前没有未关联存钱计划的可选账单'
            "
          >
            <div class="empty-cta-actions">
              <el-button type="primary" :icon="Plus" @click="goToBillPage('create')">
                去记一笔账单
              </el-button>
              <el-button type="success" plain :icon="Upload" @click="goToBillPage('import')">
                去批量导入账单
              </el-button>
              <el-button v-if="hasAnyBill && (filters.keyword || filters.type)" @click="resetFilters">
                清空筛选条件
              </el-button>
            </div>
          </el-empty>
        </div>
      </template>

      <div v-else-if="isMobileDeposit" class="mobile-deposit-list">
        <div class="mobile-deposit-select-bar">
          <el-checkbox
            :model-value="isPageAllSelected"
            :indeterminate="isPageIndeterminate"
            @change="toggleSelectCurrentPage"
          >
            全选本页可选账单
          </el-checkbox>
        </div>

        <div
          v-for="row in tableData"
          :key="row.id"
          class="mobile-deposit-card"
          :class="{ 'is-selected': selectedMap.has(row.id) }"
          @click="toggleRowSelection(row)"
        >
          <div class="mobile-deposit-top">
            <div class="mobile-deposit-tags">
              <el-checkbox
                :model-value="selectedMap.has(row.id)"
                @click.stop
                @change="(checked) => setRowSelected(row, checked)"
              />
              <span class="plan-cat-pill" :class="getCategoryPillClass(row.category)">
                {{ row.category || '其他' }}
              </span>
            </div>
            <span class="delta-amount num-font" :class="row.type === '支出' ? 'is-minus' : 'is-plus'">
              {{ row.type === '支出' ? '-' : '+' }}¥{{ formatMoneyNumber(row.amount) }}
            </span>
          </div>

          <div class="bill-payee-cell">
            <div class="payee-title">{{ row.payee || '-' }}</div>
            <div class="payee-sub" v-if="row.detail">{{ row.detail }}</div>
          </div>

          <div class="mobile-deposit-bottom">
            <span class="num-font">{{ formatTimeText(row.time) }}</span>
            <span>{{ row.payment || '-' }}</span>
          </div>
        </div>
      </div>

      <el-table
        v-else
        :data="tableData"
        border
        max-height="360"
        row-key="id"
        class="deposit-bill-table"
        @row-click="toggleRowSelection"
      >
        <el-table-column width="46" align="center">
          <template #header>
            <el-checkbox
              :model-value="isPageAllSelected"
              :indeterminate="isPageIndeterminate"
              @change="toggleSelectCurrentPage"
            />
          </template>
          <template #default="{ row }">
            <el-checkbox
              :model-value="selectedMap.has(row.id)"
              @click.stop
              @change="(checked) => setRowSelected(row, checked)"
            />
          </template>
        </el-table-column>

        <el-table-column label="交易时间" width="152" class-name="num-font">
          <template #default="{ row }">
            {{ formatTimeText(row.time) }}
          </template>
        </el-table-column>

        <el-table-column label="分类" width="120" align="center">
          <template #default="{ row }">
            <span class="plan-cat-pill" :class="getCategoryPillClass(row.category)">
              {{ row.category || '其他' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="商户 / 商品说明" min-width="210">
          <template #default="{ row }">
            <div class="bill-payee-cell">
              <div class="payee-title">{{ row.payee || '-' }}</div>
              <div class="payee-sub" v-if="row.detail">{{ row.detail }}</div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="收付款方式" width="130" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.payment || '-' }}
          </template>
        </el-table-column>

        <el-table-column label="入账变动" width="136" align="right" class-name="num-font">
          <template #default="{ row }">
            <span class="delta-amount" :class="row.type === '支出' ? 'is-minus' : 'is-plus'">
              {{ row.type === '支出' ? '-' : '+' }}¥{{ formatMoneyNumber(row.amount) }}
            </span>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="total > 0" class="deposit-pagination">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          :total="total"
          @current-change="loadAvailableBills"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <!-- 已选汇总 + 操作确认底部栏 -->
    <template #footer>
      <div class="deposit-footer-bar">
        <div class="selection-summary">
          <span class="sum-chip">
            已选 <strong class="num-font">{{ selectedList.length }}</strong> 笔
          </span>
          <span v-if="selectedSummary.income > 0" class="sum-chip is-plus num-font">
            收入 +¥{{ formatMoneyNumber(selectedSummary.income) }}
          </span>
          <span v-if="selectedSummary.expense > 0" class="sum-chip is-minus num-font">
            支出 -¥{{ formatMoneyNumber(selectedSummary.expense) }}
          </span>
          <span class="sum-net num-font">
            净变动：<strong :class="selectedSummary.net >= 0 ? 'is-plus' : 'is-minus'">{{ formatSignedMoney(selectedSummary.net) }}</strong>
          </span>
          <el-button
            v-if="selectedList.length > 0"
            link
            size="small"
            type="info"
            @click="clearSelection"
          >
            清空已选
          </el-button>
        </div>

        <div class="footer-btns">
          <el-button @click="emit('update:modelValue', false)">取消</el-button>
          <el-button
            type="primary"
            :disabled="selectedList.length === 0"
            :loading="submitting"
            @click="submitBatchDeposit"
          >
            确认关联入账（{{ selectedList.length }} 笔）
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import request from '@/utils/request.js'
import { getCategoryPillClass } from '@/utils/billFilter.js'
import { formatMoneyNumber, formatSignedMoney } from '@/utils/planMedia.js'
import '@/assets/category-pills.css'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  plan: { type: Object, default: null },
  currentSavedAmount: { type: Number, default: null },
})

const emit = defineEmits(['update:modelValue', 'deposited'])

const router = useRouter()
const loading = ref(false)
const submitting = ref(false)
const hasAnyBill = ref(true)
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)

const depositMobileMedia =
  typeof window !== 'undefined' && typeof window.matchMedia === 'function'
    ? window.matchMedia('(max-width: 680px)')
    : null
const isMobileDeposit = ref(Boolean(depositMobileMedia?.matches))

const handleDepositMediaChange = (event) => {
  isMobileDeposit.value = Boolean(event?.matches)
}

onMounted(() => {
  depositMobileMedia?.addEventListener('change', handleDepositMediaChange)
})

onBeforeUnmount(() => {
  depositMobileMedia?.removeEventListener('change', handleDepositMediaChange)
})

const filters = reactive({
  keyword: '',
  type: '',
})

// 跨页保留勾选的账单集合（id -> bill 对象）
const selectedMap = reactive(new Map())

const currentSaved = computed(() => {
  if (props.currentSavedAmount !== null && props.currentSavedAmount !== undefined) {
    return Number(props.currentSavedAmount) || 0
  }
  return Number(props.plan?.savedAmount ?? props.plan?._realSum ?? 0) || 0
})

const selectedList = computed(() => Array.from(selectedMap.values()))

const selectedSummary = computed(() => {
  let income = 0
  let expense = 0
  for (const item of selectedList.value) {
    const amt = Math.abs(Number(item?.amount) || 0)
    if (item?.type === '支出') {
      expense = Number((expense + amt).toFixed(2))
    } else {
      income = Number((income + amt).toFixed(2))
    }
  }
  return {
    income,
    expense,
    net: Number((income - expense).toFixed(2)),
  }
})

const isPageAllSelected = computed(
  () => tableData.value.length > 0 && tableData.value.every((row) => selectedMap.has(row.id))
)

const isPageIndeterminate = computed(() => {
  const count = tableData.value.filter((row) => selectedMap.has(row.id)).length
  return count > 0 && count < tableData.value.length
})

const formatTimeText = (val) => (val ? dayjs(val).format('YYYY-MM-DD HH:mm') : '-')

const loadAvailableBills = async () => {
  loading.value = true
  try {
    const res = await request.get('/bills/available-for-plan', {
      params: {
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        keyword: filters.keyword.trim() || undefined,
        type: filters.type || undefined,
      },
    })
    if (res.code === 200) {
      const payload = res.data || {}
      const page = payload.page || {}
      tableData.value = Array.isArray(page.list) ? page.list : []
      total.value = Number(page.total) || 0
      hasAnyBill.value = payload.hasAnyBill !== false
    } else {
      ElMessage.error(res.msg || '拉取可选账单失败')
    }
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pageNum.value = 1
  loadAvailableBills()
}

const handleSizeChange = () => {
  pageNum.value = 1
  loadAvailableBills()
}

const resetFilters = () => {
  filters.keyword = ''
  filters.type = ''
  pageNum.value = 1
  loadAvailableBills()
}

const setRowSelected = (row, checked) => {
  if (!row?.id) return
  if (checked) {
    selectedMap.set(row.id, row)
  } else {
    selectedMap.delete(row.id)
  }
}

const toggleRowSelection = (row) => {
  if (!row?.id) return
  setRowSelected(row, !selectedMap.has(row.id))
}

const toggleSelectCurrentPage = (checked) => {
  for (const row of tableData.value) {
    setRowSelected(row, checked)
  }
}

const clearSelection = () => {
  selectedMap.clear()
}

const goToBillPage = (intent) => {
  emit('update:modelValue', false)
  router.push(intent ? { path: '/main/bill', query: { intent } } : '/main/bill')
}

const submitBatchDeposit = async () => {
  if (!props.plan?.id || selectedList.value.length === 0) return
  submitting.value = true
  try {
    const billIds = selectedList.value.map((item) => item.id)
    const res = await request.post('/plan-details/batch', {
      planId: props.plan.id,
      billIds,
    })
    if (res.code === 200) {
      ElMessage.success(`成功关联入账 ${billIds.length} 笔账单`)
      emit('update:modelValue', false)
      emit('deposited', {
        planId: props.plan.id,
        ...(res.data || {}),
      })
    } else {
      ElMessage.error(res.msg || '入账失败')
    }
  } finally {
    submitting.value = false
  }
}

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      selectedMap.clear()
      filters.keyword = ''
      filters.type = ''
      pageNum.value = 1
      loadAvailableBills()
    }
  }
)
</script>

<style scoped>
.deposit-plan-banner {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 14px;
  border-radius: 10px;
  background: var(--table-head-bg, #eef4ff);
  border: 1px solid var(--table-border-color, #d3e1f4);
  margin-bottom: 12px;
}

html.dark .deposit-plan-banner {
  background: rgba(15, 23, 42, 0.72);
  border-color: rgba(148, 163, 184, 0.2);
}

.banner-main {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.banner-plan-name {
  font-weight: 700;
  font-size: calc(14.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-primary);
}

.banner-progress {
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-color-primary);
}

.banner-rule-hint {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.deposit-filter-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.filter-keyword {
  flex: 1 1 210px;
  min-width: 180px;
}

.go-bill-link {
  margin-left: auto;
  white-space: nowrap;
}

.deposit-table-wrap {
  min-height: 220px;
}

.deposit-bill-table {
  width: 100%;
  cursor: pointer;
}

.bill-payee-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.payee-title {
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.payee-sub {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.delta-amount {
  font-weight: 700;
}

.delta-amount.is-plus,
.sum-chip.is-plus,
.sum-net .is-plus {
  color: #10b981;
}

.delta-amount.is-minus,
.sum-chip.is-minus,
.sum-net .is-minus {
  color: #f59e0b;
}

.deposit-empty-box {
  border: 1px dashed var(--table-border-color, #cbd5e1);
  border-radius: 12px;
  padding: 16px;
}

.empty-cta-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
}

.deposit-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}

.deposit-footer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
  width: 100%;
}

.selection-summary {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--el-text-color-regular);
}

.sum-net {
  color: var(--el-text-color-primary);
}

.footer-btns {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.mobile-deposit-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.mobile-deposit-select-bar {
  padding: 6px 10px;
  border-radius: 8px;
  background: var(--table-head-bg, #eef4ff);
  border: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .mobile-deposit-select-bar {
  background: rgba(15, 23, 42, 0.72);
  border-color: rgba(148, 163, 184, 0.2);
}

.mobile-deposit-card {
  padding: 11px 12px;
  border-radius: 10px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  display: flex;
  flex-direction: column;
  gap: 7px;
  cursor: pointer;
}

html.dark .mobile-deposit-card {
  background: rgba(15, 23, 42, 0.65);
  border-color: rgba(148, 163, 184, 0.2);
}

.mobile-deposit-card.is-selected {
  border-color: var(--el-color-primary);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.08);
}

.mobile-deposit-top,
.mobile-deposit-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.mobile-deposit-tags {
  display: flex;
  align-items: center;
  gap: 8px;
}

.mobile-deposit-bottom {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

@media (max-width: 680px) {
  .deposit-filter-row .filter-keyword {
    flex: 1 1 100%;
  }

  .go-bill-link {
    margin-left: 0;
  }

  .deposit-pagination {
    justify-content: center;
  }

  .footer-btns {
    width: 100%;
    margin-left: 0;
  }

  .footer-btns .el-button {
    flex: 1;
  }
}
</style>
