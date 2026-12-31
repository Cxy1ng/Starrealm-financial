<template>
  <div ref="billPageWrapRef" class="bill-page-wrap">
    <!-- 1. 顶部检索与操作统一控制卡片 -->
    <div class="surface-card bill-control-card" :class="{ 'is-ultra-narrow': isUltraNarrow }">
      <div class="control-filter-row" :class="{ 'is-wrapped': isCompactFilterRow, 'is-ultra-narrow': isUltraNarrow }">
        <div class="filter-inputs-grid">
          <el-input
              v-model="data.keyword"
              class="filter-keyword-input"
              :placeholder="t('bill.keywordPh')"
              clearable
              :prefix-icon="Search"
              @keyup.enter="handleSearch"
              @clear="handleSearch"
          >
            <template #suffix>
              <button
                  type="button"
                  class="inline-search-btn"
                  :title="t('bill.searchTitle')"
                  @click.stop="handleSearch"
              >
                {{ t('bill.searchBtn') }}
              </button>
            </template>
          </el-input>

          <el-popover
              v-model:visible="categoryPopoverVisible"
              placement="bottom-start"
              :width="isUltraNarrow ? 304 : 350"
              trigger="click"
              popper-class="bill-category-popover"
              @show="ensureCategoriesLoaded"
          >
            <template #reference>
              <button
                  type="button"
                  class="category-filter-trigger"
                  :class="{ 'is-open': categoryPopoverVisible, 'has-value': Boolean(data.category) }"
              >
                <span class="trigger-main">
                  <template v-if="data.category">
                    <span class="cat-pill trigger-cat-pill" :class="getCategoryClass(data.category)">
                      {{ translateCategoryName(data.category, currentLocaleRef) }}
                    </span>
                    <span v-if="data.type" class="trigger-type-tag">{{ translateBillType(data.type, currentLocaleRef) }}</span>
                  </template>
                  <span v-else class="trigger-placeholder">{{ t('bill.allCategories') }}</span>
                </span>
                <span class="trigger-suffix">
                  <el-icon
                      v-if="data.category"
                      class="trigger-clear-icon"
                      @click.stop="clearCategoryFilter"
                  >
                    <CircleClose />
                  </el-icon>
                  <el-icon class="trigger-arrow-icon" :class="{ 'is-rotated': categoryPopoverVisible }">
                    <ArrowDown />
                  </el-icon>
                </span>
              </button>
            </template>

            <div class="category-popover-panel">
              <div class="category-popover-header">
                <span class="popover-title">{{ t('bill.categoryPickerTitle') }}</span>
                <button
                    v-if="data.category"
                    type="button"
                    class="popover-clear-btn"
                    @click="clearCategoryFilter"
                >
                  {{ t('bill.clearCategoryAll') }}
                </button>
              </div>
              <div class="category-columns-grid">
                <div class="category-col">
                  <div class="category-col-heading is-expense">
                    <span class="col-dot"></span>
                    <span>{{ t('bill.expense') }}</span>
                  </div>
                  <div class="category-pill-list">
                    <button
                        v-for="item in groupedCategories.expense"
                        :key="`expense-${item.id ?? item.name}`"
                        type="button"
                        class="category-pill-btn"
                        :class="{ 'is-selected': isCategorySelected(item) }"
                        @click="selectCategoryFilter(item)"
                    >
                      <span class="cat-pill" :class="getCategoryClass(item.name)">{{ translateCategoryName(item.name, currentLocaleRef) }}</span>
                    </button>
                    <span v-if="!groupedCategories.expense.length" class="category-empty-tip">{{ t('bill.noExpenseCategories') }}</span>
                  </div>
                </div>
                <div class="category-col is-income-col">
                  <div class="category-col-heading is-income">
                    <span class="col-dot"></span>
                    <span>{{ t('bill.income') }}</span>
                  </div>
                  <div class="category-pill-list">
                    <button
                        v-for="item in groupedCategories.income"
                        :key="`income-${item.id ?? item.name}`"
                        type="button"
                        class="category-pill-btn"
                        :class="{ 'is-selected': isCategorySelected(item) }"
                        @click="selectCategoryFilter(item)"
                    >
                      <span class="cat-pill" :class="getCategoryClass(item.name)">{{ translateCategoryName(item.name, currentLocaleRef) }}</span>
                    </button>
                    <span v-if="!groupedCategories.income.length" class="category-empty-tip">{{ t('bill.noIncomeCategories') }}</span>
                  </div>
                </div>
              </div>
            </div>
          </el-popover>

          <div
              ref="dateRangeWrapRef"
              class="filter-daterange-wrap"
              @mousedown.capture="handleDateMouseDownCapture"
              @input.capture="handleDateInputCapture"
              @focusout.capture="handleDateFocusOutCapture"
              @keydown.enter.capture="handleDateEnterCapture"
          >
            <el-date-picker
                v-model="data.dateRange"
                type="daterange"
                unlink-panels
                :range-separator="t('bill.rangeSep')"
                :start-placeholder="t('bill.startDatePh')"
                :end-placeholder="t('bill.endDatePh')"
                format="YYYY-MM-DD"
                value-format="YYYY-MM-DD"
                :shortcuts="dateShortcuts"
                :disabled-date="disabledDate"
                :editable="true"
                clearable
                popper-class="bill-daterange-popper"
                @change="handleDateRangeChange"
            />
          </div>
        </div>
        <div class="filter-query-actions">
          <el-button
              class="btn-action btn-toolbar-reset"
              :class="{ 'is-icon-only': isUltraNarrow }"
              :icon="Refresh"
              :title="t('bill.resetFilterTitle')"
              :aria-label="t('bill.resetFilterTitle')"
              @click="reset"
          >
            <span v-if="!isUltraNarrow">{{ t('bill.resetBtn') }}</span>
          </el-button>
        </div>
      </div>

      <div class="control-toolbar-row" :class="{ 'is-wrapped': isCompactToolbarRow, 'is-ultra-narrow': isUltraNarrow }">
        <div class="toolbar-left">
          <el-button
              class="btn-action btn-toolbar-create"
              :class="{ 'is-icon-only': isUltraNarrow }"
              :icon="Plus"
              :title="t('bill.createBtn')"
              :aria-label="t('bill.createBtn')"
              @click="handleAdd"
          >
            <span v-if="!isUltraNarrow">{{ t('bill.createBtn') }}</span>
          </el-button>
          <el-button
              class="btn-action btn-toolbar-delete"
              :class="{ 'is-icon-only': isUltraNarrow }"
              :icon="Delete"
              :disabled="!data.ids.length"
              :title="t('bill.batchDeleteBtn')"
              :aria-label="t('bill.batchDeleteBtn')"
              @click="delBatch"
          >
            <span v-if="!isUltraNarrow">{{ t('bill.batchDeleteBtn') }}</span>
          </el-button>
          <el-button
              class="btn-action btn-toolbar-import"
              :class="{ 'is-icon-only': isUltraNarrow }"
              :icon="Upload"
              :title="t('bill.importTitle')"
              :aria-label="t('bill.importTitle')"
              @click="importModalVisible = true"
          >
            <span v-if="!isUltraNarrow">{{ t('bill.importBtn') }}</span>
          </el-button>
          <el-button
              class="btn-action btn-toolbar-export"
              :class="{ 'is-icon-only': isUltraNarrow }"
              :icon="Download"
              :title="t('bill.exportTitle')"
              :aria-label="t('bill.exportTitle')"
              @click="exportData"
          >
            <span v-if="!isUltraNarrow">{{ t('bill.exportBtn') }}</span>
          </el-button>
        </div>

        <div class="toolbar-right">
          <div class="kpi-strip" v-if="data.total !== undefined">
            <div class="kpi-item">
              <span>{{ isUltraNarrow ? t('bill.totalShort') : t('bill.totalFull') }}</span>
              <span class="kpi-val num-font" style="color: var(--text-main);">{{ t('bill.countUnit', { count: data.total }) }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 3. 无竖线金融账单大表卡片 -->
    <div ref="tableCardRef" class="surface-card bill-table-card sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="8" :columns="6" />
      <template v-else>
      <div v-if="isMobileCardView" class="mobile-bill-list">
        <div v-if="data.tableData.length" class="mobile-bill-select-bar">
          <el-checkbox
              :model-value="isMobilePageAllSelected"
              :indeterminate="isMobilePageIndeterminate"
              @change="toggleMobileSelectAll"
          >
            {{ t('bill.selectAllPage') }}
          </el-checkbox>
          <span v-if="data.ids.length" class="mobile-selected-hint num-font">
            {{ t('bill.selectedCount', { count: data.ids.length }) }}
          </span>
        </div>

        <div v-if="!data.tableData.length" class="empty-table-placeholder">
          <div class="empty-table-title">{{ t('bill.emptyTitle') }}</div>
          <div class="empty-table-sub">{{ t('bill.emptySub') }}</div>
        </div>

        <div
            v-for="row in data.tableData"
            :key="row.id"
            class="mobile-bill-card"
            :class="{ 'is-selected': isMobileRowSelected(row.id) }"
            @click="handleRowClick(row, null, $event)"
        >
          <div class="mobile-card-top">
            <div class="mobile-card-badges">
              <el-checkbox
                  :model-value="isMobileRowSelected(row.id)"
                  @click.stop
                  @change="(checked) => toggleMobileCardRow(row, checked)"
              />
              <span class="cat-pill" :class="getCategoryClass(row.category)">
                {{ translateCategoryName(row.category, currentLocaleRef) }}
              </span>
              <span class="status-pill" :class="'status-' + getStatusMeta(row.status, row.type).type">
                <span class="status-dot"></span>
                <span>{{ getStatusMeta(row.status, row.type).label }}</span>
              </span>
            </div>
            <div class="num-font amount-main" :class="row.type === '支出' ? 'amount-expense' : 'amount-income'">
              {{ row.type === '支出' ? '-' : '+' }}{{ formatBillAmount(row.amount) }}
            </div>
          </div>

          <div class="mobile-card-merchant">
            <span class="cell-title">{{ getMerchantTitleText(row) }}</span>
            <span v-if="row.rawPayee && row.rawPayee !== row.payee" class="cleaned-tag">{{ t('bill.translatedTag') }}</span>
            <span v-if="getMerchantDisplay(row).hasSub" class="mobile-card-sub">
              · {{ getMerchantDisplay(row).sub }}
            </span>
          </div>

          <div class="mobile-card-bottom">
            <div class="mobile-card-meta">
              <span class="num-font">{{ splitDateTime(row.time).date }} {{ splitDateTime(row.time).clock }}</span>
              <span v-if="row.payment && row.payment !== '/'" class="payment-cell-badge">
                <span class="payment-mini-icon" v-html="getPaymentMiniSvg(row.payment)"></span>
                <span class="payment-label-text">{{ translatePaymentChannel(row.payment, currentLocaleRef) }}</span>
              </span>
            </div>
            <div class="table-action-group" @click.stop>
              <button
                  v-if="!isAdmin"
                  type="button"
                  class="action-link-btn is-edit"
                  :title="t('bill.editBtn')"
                  :aria-label="t('bill.editBtn')"
                  @click.stop="handleUpdate(row)"
              >
                <el-icon><Edit /></el-icon>
                <span>{{ t('bill.editBtn') }}</span>
              </button>
              <button
                  type="button"
                  class="action-link-btn is-del"
                  :title="t('bill.deleteBtn')"
                  :aria-label="t('bill.deleteBtn')"
                  @click.stop="handleDelete(row.id)"
              >
                <el-icon><Delete /></el-icon>
                <span>{{ t('bill.deleteBtn') }}</span>
              </button>
            </div>
          </div>
        </div>
      </div>

      <el-table
          v-else
          :data="data.tableData"
          class="custom-bill-table main-bill-table"
          :class="{ 'is-double-table': layoutMode === 'double', 'is-ultra-narrow-table': isUltraNarrow }"
          :default-sort="isAdmin ? { prop: 'id', order: 'descending' } : {}"
          style="width: 100%;"
          @selection-change="handleSelectionChange"
          @row-click="handleRowClick"
      >
        <template #empty>
          <div class="empty-table-placeholder">
            <div class="empty-table-title">{{ t('bill.emptyTitle') }}</div>
            <div class="empty-table-sub">{{ t('bill.emptySub') }}</div>
          </div>
        </template>

        <el-table-column type="selection" :width="layoutMode === 'double' ? 34 : 38" align="center"/>
        <el-table-column v-if="isAdmin" :label="t('bill.colId')" prop="id" :width="layoutMode === 'double' ? 50 : 56" align="center" sortable class-name="num-font"/>

        <!-- 交易时间（按容器宽度自动切换单行/双行排版） -->
        <el-table-column
            :label="t('bill.colTime')"
            prop="time"
            :width="layoutMode === 'double' ? Math.round(96 * tableColScale) : Math.round(162 * currentFontScale)"
            class-name="num-font"
            sortable
        >
          <template #default="{ row }">
            <div class="cell-time-box" :class="{ 'is-double-line': layoutMode === 'double' }">
              <span class="time-date">{{ splitDateTime(row.time).date }}</span>
              <span class="time-clock">{{ splitDateTime(row.time).clock }}</span>
            </div>
          </template>
        </el-table-column>

        <!-- 柔和色点分类徽标（大屏单行溢出省略+悬浮全称，小屏双行模式下自动折两行显示） -->
        <el-table-column
            :label="t('bill.colCategory')"
            prop="category"
            :width="layoutMode === 'double' ? Math.round((isCompactLocale ? 84 : 96) * tableColScale) : Math.round((isCompactLocale ? 108 : 122) * currentFontScale)"
        >
          <template #default="{ row }">
            <el-tooltip
                :content="translateCategoryName(row.category, currentLocaleRef)"
                placement="top"
                :show-after="180"
                :disabled="!shouldShowCategoryTooltip(translateCategoryName(row.category, currentLocaleRef), layoutMode)"
            >
              <span
                  class="cat-pill"
                  :class="[getCategoryClass(row.category), { 'is-double-line': layoutMode === 'double' }]"
              >
                <span class="cat-pill-text">{{ translateCategoryName(row.category, currentLocaleRef) }}</span>
              </span>
            </el-tooltip>
          </template>
        </el-table-column>

        <!-- 商户 / 商品说明（主力弹性列：大屏单行将多余横向空间优先分配给商品说明） -->
        <el-table-column :label="t('bill.colMerchant')" :min-width="layoutMode === 'double' ? 112 : 180">
          <template #default="{ row }">
            <div class="cell-merchant-product" :class="{ 'is-double-line': layoutMode === 'double' }">
              <el-tooltip v-if="row.rawPayee && row.rawPayee !== row.payee" :content="t('bill.rawMerchantTip', { raw: row.rawPayee })" placement="top" :show-after="180">
                <span class="cell-title">
                  <span>{{ getMerchantTitleText(row) }}</span>
                  <span class="cleaned-tag">{{ t('bill.translatedTag') }}</span>
                </span>
              </el-tooltip>
              <el-tooltip v-else :content="getMerchantTitleText(row)" placement="top" :show-after="250">
                <span class="cell-title">{{ getMerchantTitleText(row) }}</span>
              </el-tooltip>
              <template v-if="getMerchantDisplay(row).hasSub">
                <span class="cell-divider">·</span>
                <el-tooltip :content="getMerchantDisplay(row).sub" placement="top" :show-after="220">
                  <span class="cell-sub">{{ getMerchantDisplay(row).sub }}</span>
                </el-tooltip>
              </template>
            </div>
          </template>
        </el-table-column>

        <!-- 账单类型徽标 -->
        <el-table-column :label="t('bill.colType')" prop="type" :width="layoutMode === 'double' ? Math.round((isCompactLocale ? 52 : 70) * tableColScale) : Math.round((isCompactLocale ? 58 : 74) * currentFontScale)" align="center">
          <template #default="{ row }">
            <span class="type-badge" :class="row.type === '支出' ? 'is-expense' : 'is-income'">{{ translateBillType(row.type || '支出', currentLocaleRef) }}</span>
          </template>
        </el-table-column>

        <!-- 核心金额排版 -->
        <el-table-column :label="t('bill.colAmountUnit', { currency: localePrefsRef.currency })" prop="amount" :width="layoutMode === 'double' ? Math.round(90 * tableColScale) : Math.round(112 * currentFontScale)" align="right">
          <template #default="{ row }">
            <div class="num-font amount-main" :class="row.type === '支出' ? 'amount-expense' : 'amount-income'">
              {{ row.type === '支出' ? '-' : '+' }}{{ formatBillAmount(row.amount) }}
            </div>
            <div v-if="row.rawAmount" class="num-font amount-sub">{{ row.rawAmount }}</div>
          </template>
        </el-table-column>

        <!-- 收付款方式 -->
        <el-table-column :label="t('bill.colPayment')" prop="payment" :width="layoutMode === 'double' ? Math.round(102 * tableColScale) : Math.round(128 * currentFontScale)">
          <template #default="{ row }">
            <el-tooltip :content="row.payment ? translatePaymentChannel(row.payment, currentLocaleRef) : '-'" placement="top" :show-after="200">
              <div class="payment-cell-badge">
                <span class="payment-mini-icon" v-html="getPaymentMiniSvg(row.payment)"></span>
                <span class="payment-label-text">{{ row.payment ? translatePaymentChannel(row.payment, currentLocaleRef) : '-' }}</span>
              </div>
            </el-tooltip>
          </template>
        </el-table-column>

        <!-- 交易状态（带 status-dot 呼吸小圆点动效） -->
        <el-table-column
            :label="t('bill.colStatus')"
            prop="status"
            :width="layoutMode === 'double' ? Math.round((isCompactLocale ? 92 : 104) * tableColScale) : Math.round((isCompactLocale ? 108 : 118) * currentFontScale)"
            align="center"
            class-name="bill-status-col"
        >
          <template #default="{ row }">
            <el-tooltip :content="getStatusMeta(row.status, row.type).label" placement="top" :show-after="150">
              <span class="status-pill" :class="'status-' + getStatusMeta(row.status, row.type).type">
                <span class="status-dot"></span>
                <span>{{ getStatusMeta(row.status, row.type).label }}</span>
              </span>
            </el-tooltip>
          </template>
        </el-table-column>

        <el-table-column v-if="isAdmin" :label="t('bill.colUserId')" prop="userId" width="76" align="center" show-overflow-tooltip/>
        <el-table-column v-if="isAdmin" :label="t('bill.colUserName')" prop="userName" width="110" show-overflow-tooltip/>

        <!-- 操作链接按钮组 -->
        <el-table-column
            :label="t('bill.colActions')"
            align="center"
            :width="billActionColWidth"
            fixed="right"
            class-name="bill-action-col"
        >
          <template #default="scope">
            <div class="table-action-group">
              <button
                  v-if="!isAdmin"
                  type="button"
                  class="action-link-btn is-edit"
                  :title="t('bill.editBtn')"
                  :aria-label="t('bill.editBtn')"
                  @click.stop="handleUpdate(scope.row)"
              >
                <el-icon><Edit /></el-icon>
                <span v-if="!isUltraNarrow">{{ t('bill.editBtn') }}</span>
              </button>
              <button
                  type="button"
                  class="action-link-btn is-del"
                  :title="t('bill.deleteBtn')"
                  :aria-label="t('bill.deleteBtn')"
                  @click.stop="handleDelete(scope.row.id)"
              >
                <el-icon><Delete /></el-icon>
                <span v-if="!isUltraNarrow">{{ t('bill.deleteBtn') }}</span>
              </button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <!-- 底部统计与分页 -->
      <div class="table-pagination-row">
        <div class="pagination-info">
          {{ t('bill.paginationInfo', {
            total: data.total,
            from: data.total ? (data.pageNum - 1) * data.pageSize + 1 : 0,
            to: Math.min(data.pageNum * data.pageSize, data.total)
          }) }}
        </div>
        <el-pagination
            @current-change="load"
            @size-change="load"
            v-model:current-page="data.pageNum"
            v-model:page-size="data.pageSize"
            :page-sizes="[10, 20, 50, 100]"
            background
            layout="sizes, prev, pager, next, jumper"
            :total="data.total"
            size="small"
        />
      </div>
      </template>
    </div>

    <!-- 方案B：只读账单详情悬浮窗 -->
    <el-dialog
        v-model="detailVisible"
        class="bill-modal-dialog"
        width="min(calc(560px * var(--app-font-scale, 1)), 92vw)"
        append-to-body
        :close-on-click-modal="true"
        destroy-on-close
    >
      <template #header>
        <div class="bill-dialog-header-title">
          <span>{{ t('bill.detailTitle') }}</span>
          <span v-if="isAdmin && detailRow.id" class="bill-dialog-id-badge num-font">#{{ detailRow.id }}</span>
        </div>
      </template>

      <div class="bill-detail-hero-card">
        <div>
          <div
              class="bill-detail-hero-amount num-font"
              :class="detailRow.type === '收入' ? 'amount-income' : 'amount-expense'"
          >
            {{ detailRow.type === '收入' ? '+' : '-' }}{{ formatBillAmount(detailRow.amount) }}
          </div>
          <div v-if="detailRow.rawAmount" class="bill-detail-raw-amt num-font">{{ detailRow.rawAmount }}</div>
          <div class="bill-detail-hero-meta">
            <span class="cat-pill" :class="getCategoryClass(detailRow.category)">
              {{ translateCategoryName(detailRow.category, currentLocaleRef) }}
            </span>
            <span class="num-font">{{ detailRow.time ? formatLocalizedDate(detailRow.time, { ...localePrefsRef, withTime: true }) : '-' }}</span>
          </div>
        </div>
        <el-tooltip
            :content="getStatusMeta(detailRow.status, detailRow.type).label"
            placement="top"
            :show-after="150"
        >
          <span class="status-pill" :class="'status-' + getStatusMeta(detailRow.status, detailRow.type).type">
            <span class="status-dot"></span>
            <span>{{ getStatusMeta(detailRow.status, detailRow.type).label }}</span>
          </span>
        </el-tooltip>
      </div>

      <div class="bill-detail-kv-grid">
        <div class="bill-detail-kv-item">
          <div class="bill-detail-kv-label">{{ t('bill.detailPayeeLabel') }}</div>
          <div
              class="bill-detail-kv-val"
              :class="{ 'is-empty': (!detailRow.payee || detailRow.payee === '/') && getMerchantDisplay(detailRow).isOtherFallback }"
          >
            {{ (detailRow.payee && detailRow.payee !== '/') ? detailRow.payee : (!getMerchantDisplay(detailRow).isOtherFallback ? getMerchantTitleText(detailRow) : '-') }}
          </div>
          <div v-if="detailRow.rawPayee && detailRow.rawPayee !== detailRow.payee" class="bill-detail-raw-payee">
            {{ t('bill.rawMerchantTip', { raw: detailRow.rawPayee }) }}
          </div>
        </div>

        <div class="bill-detail-kv-item">
          <div class="bill-detail-kv-label">{{ t('bill.detailPaymentLabel') }}</div>
          <div class="bill-detail-kv-val" :class="{ 'is-empty': !detailRow.payment || detailRow.payment === '/' }">
            <span v-if="detailRow.payment && detailRow.payment !== '/'" class="bill-detail-payment-val">
              <span class="payment-mini-icon" v-html="getPaymentMiniSvg(detailRow.payment)"></span>
              <span>{{ translatePaymentChannel(detailRow.payment, currentLocaleRef) }}</span>
            </span>
            <span v-else>-</span>
          </div>
        </div>

        <div class="bill-detail-kv-item bill-detail-span-2">
          <div class="bill-detail-kv-label">{{ t('bill.detailDescLabel') }}</div>
          <div class="bill-detail-kv-val" :class="{ 'is-empty': !detailRow.detail || detailRow.detail === '/' }">
            {{ (detailRow.detail && detailRow.detail !== '/') ? detailRow.detail : t('bill.noProductDesc') }}
          </div>
        </div>

        <div class="bill-detail-kv-item bill-detail-span-2">
          <div class="bill-detail-kv-label">{{ t('bill.detailCommentLabel') }}</div>
          <div class="bill-detail-kv-val" :class="{ 'is-empty': !detailRow.comment }">
            {{ detailRow.comment || t('bill.noComment') }}
          </div>
        </div>
        <div v-if="isAdmin" class="bill-detail-kv-item bill-detail-span-2">
          <div class="bill-detail-kv-label">{{ t('bill.ownerUserLabel') }}</div>
          <div class="bill-detail-kv-val">{{ detailRow.userName || (`#${detailRow.userId || '-'}`) }}</div>
        </div>
      </div>

      <template #footer>
        <div class="bill-detail-footer">
          <el-button type="danger" plain @click="handleDelete(detailRow.id)">
            <el-icon style="margin-right: 4px;"><Delete /></el-icon>{{ t('bill.deleteBtn') }}
          </el-button>
          <div class="bill-detail-footer-right">
            <el-button @click="detailVisible = false">{{ t('common.close') }}</el-button>
            <el-button v-if="!isAdmin" type="primary" @click="switchDetailToEdit">
              <el-icon style="margin-right: 4px;"><Edit /></el-icon>{{ t('bill.editThisBill') }}
            </el-button>
          </div>
        </div>
      </template>
    </el-dialog>

    <!-- 方案A：账单编辑与新建紧凑双列弹窗 -->
    <el-dialog
        v-model="data.formVisible"
        class="bill-modal-dialog"
        width="min(calc(620px * var(--app-font-scale, 1)), 92vw)"
        append-to-body
        :close-on-click-modal="false"
        destroy-on-close
    >
      <template #header>
        <div class="bill-dialog-header-title">
          <span>{{ data.form.id ? t('bill.editTitle') : t('bill.createTitle') }}</span>
          <span v-if="isAdmin && data.form.id" class="bill-dialog-id-badge num-font">#{{ data.form.id }}</span>
        </div>
      </template>

      <el-form
          ref="formRef"
          :rules="formRules"
          :model="data.form"
          label-position="top"
          class="bill-editor-form-grid"
      >
        <el-form-item v-if="isAdmin && !data.form.id" :label="t('bill.ownerUserLabel')" prop="userId" class="bill-form-span-2">
          <el-select
              v-model="data.form.userId"
              style="width: 100%;"
              filterable
              :placeholder="t('bill.ownerSelectPh')"
          >
            <el-option
                v-for="u in normalUsers"
                :key="u.id"
                :label="`${u.username}${u.nickname ? '（' + u.nickname + '）' : ''} · #${u.id}`"
                :value="u.id"
            />
          </el-select>
        </el-form-item>

        <!-- 第1排：收支类型切换 + 金额 -->
        <el-form-item :label="t('bill.billTypeLabel')" prop="type">
          <div class="bill-type-switcher" role="radiogroup" :aria-label="t('bill.billTypeLabel')">
            <button
                type="button"
                class="bill-type-opt"
                :class="{ 'is-active-expense': data.form.type === '支出' }"
                @click="handleFormTypeChange('支出')"
            >
              {{ t('bill.expense') }}
            </button>
            <button
                type="button"
                class="bill-type-opt"
                :class="{ 'is-active-income': data.form.type === '收入' }"
                @click="handleFormTypeChange('收入')"
            >
              {{ t('bill.income') }}
            </button>
          </div>
        </el-form-item>

        <el-form-item :label="t('bill.colAmountUnit', { currency: localePrefsRef.currency })" prop="amount">
          <el-input
              v-model="data.form.amount"
              class="bill-amount-input num-font"
              :class="data.form.type === '收入' ? 'is-income' : 'is-expense'"
              placeholder="0.00"
              inputmode="decimal"
          >
            <template #prefix>
              <span class="bill-amount-prefix">{{ currencySymbol }}</span>
            </template>
          </el-input>
        </el-form-item>

        <!-- 第2排：交易分类胶囊选择 + 交易时间 -->
        <el-form-item :label="t('bill.categoryLabel')" prop="category">
          <el-select
              v-model="data.form.category"
              style="width: 100%;"
              :placeholder="t('bill.categorySelectPh', { type: translateBillType(data.form.type, currentLocaleRef) })"
              popper-class="bill-editor-cat-popper"
          >
            <template #label="{ value }">
              <span v-if="value" class="cat-pill editor-selected-pill" :class="getCategoryClass(value)">
                {{ translateCategoryName(value, currentLocaleRef) }}
              </span>
            </template>
            <el-option v-for="item in data.categoryList" :key="item.id" :label="translateCategoryName(item.name, currentLocaleRef)" :value="item.name">
              <span class="cat-pill" :class="getCategoryClass(item.name)">{{ translateCategoryName(item.name, currentLocaleRef) }}</span>
            </el-option>
          </el-select>
        </el-form-item>

        <el-form-item :label="t('bill.timeLabel')" prop="time">
          <el-date-picker
              v-model="data.form.time"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              format="YYYY-MM-DD HH:mm:ss"
              :placeholder="t('bill.timeSelectPh')"
              :disabled-date="disabledDate"
              style="width: 100%;"
              class="num-font"
          />
        </el-form-item>

        <!-- 第3排：收款方 + 收付款方式(可选可输) -->
        <el-form-item :label="t('bill.detailPayeeLabel')" prop="payee">
          <el-input v-model="data.form.payee" :placeholder="t('bill.payeePh')" clearable />
          <div v-if="data.form.rawPayee && data.form.rawPayee !== data.form.payee" class="bill-form-raw-hint">
            {{ t('bill.rawMerchantTip', { raw: data.form.rawPayee }) }}
          </div>
        </el-form-item>

        <el-form-item :label="t('bill.detailPaymentLabel')" prop="payment">
          <el-select
              v-model="data.form.payment"
              style="width: 100%;"
              filterable
              allow-create
              default-first-option
              popper-class="bill-payment-select-popper"
              :placeholder="t('bill.paymentSelectPh')"
          >
            <template #prefix>
              <span
                  v-if="data.form.payment"
                  class="payment-mini-icon"
                  style="display: inline-flex; align-items: center;"
                  v-html="getPaymentMiniSvg(data.form.payment)"
              ></span>
            </template>
            <el-option-group
                v-for="group in paymentOptionGroups"
                :key="group.key"
                :label="translatePaymentGroup(group.key, currentLocaleRef)"
            >
              <el-option v-for="opt in group.options" :key="opt" :label="translatePaymentChannel(opt, currentLocaleRef)" :value="opt">
                <span class="payment-opt-row">
                  <span class="payment-mini-icon" v-html="getPaymentMiniSvg(opt)"></span>
                  <span>{{ translatePaymentChannel(opt, currentLocaleRef) }}</span>
                </span>
              </el-option>
            </el-option-group>
          </el-select>
        </el-form-item>

        <!-- 第4排：交易说明 + 交易状态(可选可输) -->
        <el-form-item :label="t('bill.detailDescLabel')" prop="detail">
          <el-input v-model="data.form.detail" :placeholder="t('bill.detailPh')" clearable />
        </el-form-item>

        <el-form-item :label="t('bill.statusLabel')" prop="status">
          <el-select
              v-model="data.form.status"
              style="width: 100%;"
              filterable
              allow-create
              default-first-option
              :placeholder="t('bill.statusSelectPh')"
          >
            <el-option v-for="opt in statusSelectOptions" :key="opt" :label="translateBillStatus(opt, currentLocaleRef)" :value="opt" />
          </el-select>
        </el-form-item>

        <!-- 第5排：通栏备注 -->
        <el-form-item :label="t('bill.detailCommentLabel')" prop="comment" class="bill-form-span-2">
          <el-input
              v-model="data.form.comment"
              type="textarea"
              :rows="2"
              :placeholder="t('bill.commentPh')"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.formVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="savingBill" :disabled="savingBill" @click="save">
            {{ data.form.id ? t('bill.saveChangesBtn') : t('bill.confirmCreateBtn') }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 批量账单智能导入向导模态框 -->
    <BillImportModal v-model:visible="importModalVisible" @success="handleBillsMutated" />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useI18n } from "vue-i18n";
import { Delete, Edit, Search, Refresh, Plus, Download, Upload, ArrowDown, CircleClose } from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { request } from "@/utils/request.js";
import { buildApiUrl } from "@/utils/apiBase.js";
import BillImportModal from "@/components/BillImportModal.vue";
import PageSkeleton from "@/components/PageSkeleton.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";
import { getStoredLoginUser } from "@/utils/auth.js";
import { getChartFontScale } from "@/utils/theme.js";
import { promptGovernanceReason } from "@/utils/governance.js";
import { currentLocaleRef, localePrefsRef } from "@/i18n/index.js";
import {
  translateCategoryName,
  translateBillType,
  translateBillStatus,
  translatePaymentChannel,
  translatePaymentGroup
} from "@/i18n/enums.js";
import { formatCurrencyAmount, formatLocalizedDate, getCurrencySymbol } from "@/utils/localePrefs.js";
import {
  BILL_STATUS_PRESETS,
  buildBillQueryParams,
  buildBillRangeShortcuts,
  buildBillSavePayload,
  createDebouncedTask,
  formatBillDateTimeInput,
  getCategoryPillClass,
  groupBillPaymentOptions,
  groupCategoriesByType,
  isBillDateDisabled,
  mergeSelectableOptions,
  resolveBillLayoutMode,
  resolveDateChangeGuard,
  shouldShowCategoryTooltip,
  validateBillDateRange,
} from "@/utils/billFilter.js";

const { t } = useI18n();
const isCompactLocale = computed(() => currentLocaleRef.value === 'zh-CN' || currentLocaleRef.value === 'ja-JP');
const currencySymbol = computed(() => getCurrencySymbol(localePrefsRef.value.currency));
const formatBillAmount = (val) => formatCurrencyAmount(Math.abs(Number(val || 0)), localePrefsRef.value);
const billActionColWidth = computed(() => {
  if (isUltraNarrow.value) {
    return isAdmin.value ? Math.round(44 * tableColScale.value) : Math.round(68 * tableColScale.value);
  }
  const compact = isCompactLocale.value;
  if (layoutMode.value === 'double') {
    return isAdmin.value
      ? Math.round((compact ? 72 : 90) * tableColScale.value)
      : Math.round((compact ? 114 : 148) * tableColScale.value);
  }
  return isAdmin.value
    ? Math.round((compact ? 78 : 96) * currentFontScale.value)
    : Math.round((compact ? 132 : 168) * currentFontScale.value);
});

const detailVisible = ref(false);
const detailRow = ref({});
const route = useRoute();
const router = useRouter();

const importModalVisible = ref(false);
const billPageWrapRef = ref(null);
const tableCardRef = ref(null);
const currentFontScale = ref(getChartFontScale());
const layoutMode = ref('single'); // 由容器实际净宽与字体倍率自动切换：'single' | 'double'
const isCompactFilterRow = ref(false);
const isCompactToolbarRow = ref(false);
const isUltraNarrow = ref(false);
const isMobileCardView = ref(false);
// 双行窄版列宽在大字体倍率下封顶缩放，避免桌面半屏与 1280px 视图挤压右侧辅助列
const tableColScale = computed(() =>
  layoutMode.value === 'double' ? Math.min(currentFontScale.value, 1.08) : currentFontScale.value
);
const savingBill = ref(false);
const categoryPopoverVisible = ref(false);
const dateRangeWrapRef = ref(null);

const getMerchantDisplay = (row) => {
  if (!row) return { title: '-', sub: '', hasSub: false };
  let payee = (row.payee || '').trim();
  let detail = (row.detail || '').trim();

  // 过滤无效纯符号的商品说明
  if (detail === '/' || detail === '-' || detail === '.' || detail === '无' || detail === '无说明' || detail === '无商品说明') {
    detail = '';
  }

  const isInvalidPayee = !payee || payee === '/' || payee === '-' || payee === '.' || payee === '未知商户' || payee === '未知' || payee === '其他';

  // 1. 当收款方为空或无效符号时，智能从商品说明/交易摘要中提取商户名与业务子项
  if (isInvalidPayee) {
    if (!detail) {
      return { title: '其他收支', sub: '', hasSub: false, isOtherFallback: true };
    }

    // 匹配如 "网易BUFF出售-印花|TYLOO (全息) | 2020 RMR" -> brand: "网易BUFF", sub: "出售 印花|TYLOO..."
    const match = detail.match(/^([a-zA-Z0-9\u4e00-\u9fa5]+?)(出售|代发|充值|退款|快捷支付|支付|App|商城|平台)?\s*[-_—:|/]\s*(.*)$/);
    if (match && match[1].trim().length >= 2) {
      const brand = match[1].trim();
      const action = match[2] ? match[2].trim() : '';
      const rest = match[3] ? match[3].trim() : '';
      const sub = action ? `${action} ${rest}`.trim() : rest;
      return { title: brand, sub, hasSub: Boolean(sub) };
    }

    // 常见分隔符分割商户与子项
    const delIdx = detail.search(/[-_—:|/]/);
    if (delIdx > 1 && delIdx < detail.length - 1) {
      const title = detail.substring(0, delIdx).trim();
      const sub = detail.substring(delIdx + 1).trim();
      return { title, sub, hasSub: Boolean(sub) };
    }

    // 空格分割商户与子项（如 "海底捞火锅 3号桌消费"）
    const spaceIdx = detail.indexOf(' ');
    if (spaceIdx >= 2 && spaceIdx <= 12) {
      const title = detail.substring(0, spaceIdx).trim();
      const sub = detail.substring(spaceIdx + 1).trim();
      return { title, sub, hasSub: Boolean(sub) };
    }

    return { title: detail, sub: '', hasSub: false };
  }

  // 2. 当商户与说明完全一致或说明为空时
  if (!detail || detail === payee) {
    // 智能分解类似 "团app短视频-现金激励-微信零钱" 中的品牌与细项
    const match = payee.match(/^([^\-_—:|/]+?)[\-_—:|/]\s*(.+)$/);
    if (match && match[1].trim().length >= 2 && !match[1].startsWith('商户')) {
      return { title: match[1].trim(), sub: match[2].trim(), hasSub: true };
    }
    return { title: payee, sub: '', hasSub: false };
  }

  return { title: payee, sub: detail, hasSub: true };
};

const getMerchantTitleText = (row) => {
  const disp = getMerchantDisplay(row);
  return disp.isOtherFallback ? translateCategoryName('其他收支', currentLocaleRef.value) : disp.title;
};

const {
  showSkeleton,
  isRefreshing,
  beginLoad: beginBillLoad,
  endLoad: endBillLoad,
} = useSkeletonBuffer();

const data = reactive({
  user: getStoredLoginUser(),
  form: {},
  name: null,
  tableData: [],
  keyword: '',
  type: '',
  category: '',
  dateRange: [],
  allCategories: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  formVisible: false,
  ids: [],
  rows: [],
  categoryList: []
});

const formRules = computed(() => ({
  userId: [
    {
      validator: (_rule, val, callback) => {
        if (isAdmin.value && !data.form.id && !val) {
          callback(new Error(t('bill.ruleOwnerRequired')));
          return;
        }
        callback();
      },
      trigger: 'change',
    }
  ],
  category: [
    { required: true, message: t('bill.ruleCategoryRequired'), trigger: 'change' },
  ],
  type: [
    { required: true, message: t('bill.ruleTypeRequired'), trigger: 'change' },
  ],
  payment: [
    { required: true, message: t('bill.rulePaymentRequired'), trigger: 'change' },
  ],
  amount: [
    { required: true, message: t('bill.ruleAmountRequired'), trigger: 'blur' },
    { pattern: /^(([1-9]{1}\d*)|([0]{1}))(\.(\d){1,2})?$/, message: t('bill.ruleAmountPattern'), trigger: 'blur' },
    {
      validator: (_rule, val, callback) => {
        if (val !== undefined && val !== null && String(val).trim() !== '' && Number(val) <= 0) {
          callback(new Error(t('bill.ruleAmountPositive')));
          return;
        }
        callback();
      },
      trigger: 'blur',
    }
  ]
}));

const historyPayments = ref([]);
const normalUsers = ref([]);
const isAdmin = computed(() => Number(data.user?.perm || 0) >= 10);
const paymentOptionGroups = computed(() => groupBillPaymentOptions(historyPayments.value, data.form.payment));
const statusSelectOptions = computed(() => mergeSelectableOptions(BILL_STATUS_PRESETS, data.form.status));

// 加载全部分类用于顶部双列筛选下拉菜单
const formRef = ref();
const groupedCategories = computed(() => groupCategoriesByType(data.allCategories));

const ensureNormalUsersLoaded = () => {
  if (!isAdmin.value || normalUsers.value.length) return Promise.resolve();
  return request.get('/users/all').then(res => {
    const list = Array.isArray(res.data) ? res.data : [];
    normalUsers.value = list.filter(u => !u.deregisterDeadline);
  }).catch(() => {});
};

const fetchDistinctPayments = () => {
  return request.get('/bills/payments').then(res => {
    historyPayments.value = Array.isArray(res.data) ? res.data : [];
  }).catch(() => {});
};

const ensurePaymentsLoaded = () => {
  if (!historyPayments.value.length) {
    fetchDistinctPayments();
  }
};

// 加载全部分类用于顶部双列筛选下拉菜单
const fetchAllCategories = () => {
  return request.get('/categories/all').then(res => {
    data.allCategories = res.data || [];
  }).catch(() => {});
};

const ensureCategoriesLoaded = () => {
  if (!data.allCategories.length) {
    fetchAllCategories();
  }
};

const isCategorySelected = (item) => {
  return Boolean(item) && data.category === item.name && data.type === item.type;
};

const selectCategoryFilter = (item) => {
  if (!item) return;
  data.category = item.name;
  data.type = item.type || '';
  categoryPopoverVisible.value = false;
  scheduleAutoSearch();
};

const clearCategoryFilter = () => {
  data.category = '';
  data.type = '';
  categoryPopoverVisible.value = false;
  scheduleAutoSearch();
};

// 记录手输日期文本以捕获并提示非法输入或区间倒置
let pendingRawDateInputs = null;
let lastValidDateRange = [];
let clearedByRangeIcon = false;
let lastDateWarnMsg = '';
let lastDateWarnAt = 0;

const warnDateOnce = (message) => {
  const now = Date.now();
  if (message === lastDateWarnMsg && now - lastDateWarnAt < 400) return;
  lastDateWarnMsg = message;
  lastDateWarnAt = now;
  ElMessage.warning(message);
};

const readDateDomInputs = () => {
  const inputs = dateRangeWrapRef.value?.querySelectorAll('input');
  if (!inputs || inputs.length < 2) return null;
  return [inputs[0].value ?? '', inputs[1].value ?? ''];
};

const syncDateDomInputs = (rangePair) => {
  nextTick(() => {
    const inputs = dateRangeWrapRef.value?.querySelectorAll('input');
    if (!inputs || inputs.length < 2) return;
    const [startVal, endVal] = Array.isArray(rangePair) && rangePair.length === 2
      ? rangePair
      : ['', ''];
    inputs[0].value = startVal;
    inputs[1].value = endVal;
  });
};

const handleDateMouseDownCapture = (event) => {
  const target = event?.target;
  clearedByRangeIcon = Boolean(target && typeof target.closest === 'function' && target.closest('.el-range__close-icon'));
};

const handleDateInputCapture = () => {
  clearedByRangeIcon = false;
  const vals = readDateDomInputs();
  if (vals) {
    pendingRawDateInputs = vals;
  }
};

const handleDateFocusOutCapture = (event) => {
  const nextTarget = event?.relatedTarget;
  if (dateRangeWrapRef.value && nextTarget && dateRangeWrapRef.value.contains(nextTarget)) {
    return;
  }
  if (!pendingRawDateInputs) return;
  const result = validateBillDateRange({
    rawStart: pendingRawDateInputs[0],
    rawEnd: pendingRawDateInputs[1],
  });
  if (!result.valid) {
    warnDateOnce(result.message);
  } else {
    pendingRawDateInputs = null;
  }
};

const handleDateEnterCapture = () => {
  const vals = readDateDomInputs();
  if (vals) {
    pendingRawDateInputs = vals;
  }
  handleSearch();
};

const getValidatedDateFilter = () => {
  const rawCandidate = pendingRawDateInputs;
  const result = rawCandidate
    ? validateBillDateRange({ rawStart: rawCandidate[0], rawEnd: rawCandidate[1] })
    : validateBillDateRange({ modelRange: data.dateRange });

  if (!result.valid) {
    warnDateOnce(result.message);
    return null;
  }
  return result;
};

const handleDateRangeChange = (nextVal) => {
  const guard = resolveDateChangeGuard({
    pendingRaw: pendingRawDateInputs,
    nextModelRange: nextVal,
    lastValidRange: lastValidDateRange,
    clearedByIcon: clearedByRangeIcon,
  });
  pendingRawDateInputs = null;
  clearedByRangeIcon = false;

  if (!guard.accepted) {
    data.dateRange = guard.rollbackRange;
    syncDateDomInputs(guard.rollbackRange);
    warnDateOnce(guard.message);
    return;
  }

  lastValidDateRange = [...guard.validRange];
  scheduleAutoSearch();
};

const load = () => {
  const dateValidation = getValidatedDateFilter();
  if (!dateValidation) return;

  const filterParams = buildBillQueryParams({
    keyword: data.keyword,
    category: data.category,
    type: data.type,
    startTime: dateValidation.startTime,
    endTime: dateValidation.endTime,
  });

  const seq = beginBillLoad();
  request.get('/bills', {
    params: {
      pageNum: data.pageNum,
      pageSize: data.pageSize,
      ...filterParams,
    }
  }).then(res => {
    data.tableData = res.data?.list || [];
    data.total = res.data?.total || 0;
    data.rows = [];
    data.ids = [];
  }).finally(() => {
    endBillLoad(seq);
  });
};

const autoFilterSearch = createDebouncedTask(() => {
  data.pageNum = 1;
  load();
}, 3000);

const scheduleAutoSearch = () => {
  autoFilterSearch.trigger();
};

const handleSearch = () => {
  autoFilterSearch.cancel();
  data.pageNum = 1;
  load();
};

const updateResponsiveLayout = () => {
  const scale = getChartFontScale();
  currentFontScale.value = scale;
  const containerEl = tableCardRef.value || billPageWrapRef.value;
  const width = containerEl?.clientWidth || 0;
  if (width > 0) {
    layoutMode.value = resolveBillLayoutMode({
      containerWidth: width,
      fontScale: scale,
      currentMode: layoutMode.value,
    });
    isCompactFilterRow.value = (width / scale) < 775;
    isCompactToolbarRow.value = (width / scale) < 550;
    isUltraNarrow.value = (width / scale) < 520;
    isMobileCardView.value = (width / scale) < 700;
  }
};

const isMobileRowSelected = (id) => data.ids.includes(id);

const isMobilePageAllSelected = computed(
  () => data.tableData.length > 0 && data.tableData.every((item) => data.ids.includes(item.id))
);

const isMobilePageIndeterminate = computed(() => {
  if (!data.tableData.length) return false;
  const count = data.tableData.filter((item) => data.ids.includes(item.id)).length;
  return count > 0 && count < data.tableData.length;
});

const toggleMobileCardRow = (row, checked) => {
  if (!row?.id) return;
  const exists = data.ids.includes(row.id);
  const shouldSelect = checked === undefined ? !exists : Boolean(checked);
  if (shouldSelect && !exists) {
    data.rows = [...data.rows, row];
    data.ids = [...data.ids, row.id];
  } else if (!shouldSelect && exists) {
    data.rows = data.rows.filter((item) => item.id !== row.id);
    data.ids = data.ids.filter((id) => id !== row.id);
  }
};

const toggleMobileSelectAll = (checked) => {
  if (checked) {
    data.rows = [...data.tableData];
    data.ids = data.tableData.map((item) => item.id);
  } else {
    data.rows = [];
    data.ids = [];
  }
};

let tableResizeObserver = null;
const handleFontSizeChange = () => {
  nextTick(updateResponsiveLayout);
};

load();
onMounted(() => {
  fetchAllCategories();
  fetchDistinctPayments();
  updateResponsiveLayout();
  if (typeof ResizeObserver !== 'undefined') {
    const target = tableCardRef.value || billPageWrapRef.value;
    if (target) {
      tableResizeObserver = new ResizeObserver(() => {
        updateResponsiveLayout();
      });
      tableResizeObserver.observe(target);
    }
  }
  window.addEventListener('font-size-change', handleFontSizeChange);
  const intent = String(route.query?.intent || '').trim();
  if (intent === 'create' || intent === 'import') {
    nextTick(() => {
      if (intent === 'create') {
        handleAdd();
      } else {
        importModalVisible.value = true;
      }
      router.replace({ path: '/main/bill' }).catch(() => {});
    });
  }
});

onBeforeUnmount(() => {
  autoFilterSearch.cancel();
  if (tableResizeObserver) {
    tableResizeObserver.disconnect();
    tableResizeObserver = null;
  }
  window.removeEventListener('font-size-change', handleFontSizeChange);
});

const reset = () => {
  autoFilterSearch.cancel();
  data.keyword = '';
  data.type = '';
  data.category = '';
  data.dateRange = [];
  lastValidDateRange = [];
  pendingRawDateInputs = null;
  clearedByRangeIcon = false;
  syncDateDomInputs([]);
  data.pageNum = 1;
  load();
};

const loadFormCategories = (billType, resetMissing = true) => {
  return request.get('/categories/all', {
    params: {
      type: billType || '支出'
    }
  }).then(res => {
    const list = res.data || [];
    data.categoryList = list;
    if (resetMissing && data.form.category && !list.some(c => c.name === data.form.category)) {
      data.form.category = '';
    }
  }).catch(() => {});
};

const handleRowClick = (row, column, event) => {
  if (!row) return;
  if (column?.type === 'selection' || String(column?.className || '').includes('bill-action-col')) {
    return;
  }
  const target = event?.target;
  if (target && typeof target.closest === 'function') {
    if (target.closest('.el-checkbox, .table-action-group, button, a')) {
      return;
    }
  }
  detailRow.value = JSON.parse(JSON.stringify(row));
  detailVisible.value = true;
};

const switchDetailToEdit = () => {
  if (isAdmin.value) return;
  const row = detailRow.value;
  detailVisible.value = false;
  if (row && row.id) {
    handleUpdate(row);
  }
};

const handleBillsMutated = () => {
  load();
  fetchDistinctPayments();
};

const handleAdd = () => {
  data.form = {
    userId: isAdmin.value ? null : data.user?.id,
    type: '支出',
    category: '',
    payee: '',
    detail: '',
    payment: '零钱',
    amount: '',
    status: '支付成功',
    comment: '',
    time: formatBillDateTimeInput(new Date()),
  };
  ensurePaymentsLoaded();
  ensureNormalUsersLoaded();
  loadFormCategories('支出', false);
  data.formVisible = true;
};

const handleUpdate = (row) => {
  if (isAdmin.value) {
    ElMessage.warning(t('bill.adminCannotEdit'));
    return;
  }
  const copy = JSON.parse(JSON.stringify(row));
  copy.type = copy.type === '收入' ? '收入' : '支出';
  copy.time = formatBillDateTimeInput(copy.time);
  copy.amount = copy.amount !== undefined && copy.amount !== null ? String(copy.amount) : '';
  if (copy.payment === '/') copy.payment = '';
  data.form = copy;
  ensurePaymentsLoaded();
  loadFormCategories(copy.type, false);
  data.formVisible = true;
};

const handleFormTypeChange = (nextType) => {
  if (data.form.type === nextType) return;
  data.form.type = nextType;
  if (!data.form.id) {
    if (nextType === '收入' && (!data.form.status || data.form.status === '支付成功')) {
      data.form.status = '已到账';
    } else if (nextType === '支出' && (!data.form.status || data.form.status === '已到账')) {
      data.form.status = '支付成功';
    }
  }
  loadFormCategories(nextType, true);
};

const handleDelete = async (id) => {
  if (isAdmin.value) {
    const reason = await promptGovernanceReason({
      title: t('bill.adminDelTitle'),
      message: t('bill.adminDelMsg'),
      confirmText: t('bill.adminDelConfirm'),
    });
    if (!reason) return;
    request.delete('/bills/' + id, { params: { reason } }).then(res => {
      if (res.code === 200) {
        if (detailVisible.value && detailRow.value?.id === id) {
          detailVisible.value = false;
        }
        ElMessage.success(t('bill.opSuccess'));
        handleBillsMutated();
      } else {
        ElMessage.error(res.msg);
      }
    });
    return;
  }
  ElMessageBox.confirm(t('bill.userDelMsg'), t('bill.delTitle'), {
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel'),
    type: 'warning',
  }).then(() => {
    request.delete('/bills/' + id).then(res => {
      if (res.code === 200) {
        if (detailVisible.value && detailRow.value?.id === id) {
          detailVisible.value = false;
        }
        ElMessage.success(t('bill.opSuccess'));
        handleBillsMutated();
      } else {
        ElMessage.error(res.msg);
      }
    });
  }).catch(() => {});
};

const handleSelectionChange = (rows) => {
  data.rows = rows;
  data.ids = rows.map(v => v.id);
};

const save = () => {
  if (savingBill.value) return;
  formRef.value.validate((valid) => {
    if (valid) {
      data.form.id ? update() : add();
    }
  });
};

const add = () => {
  if (savingBill.value) return;
  savingBill.value = true;
  request.post('/bills', buildBillSavePayload(data.form)).then(res => {
    if (res.code === 200) {
      data.formVisible = false;
      ElMessage.success(t('bill.opSuccess'));
      handleBillsMutated();
    } else {
      ElMessage.error(res.msg);
    }
  }).finally(() => {
    savingBill.value = false;
  });
};

const update = () => {
  if (savingBill.value) return;
  savingBill.value = true;
  const payload = buildBillSavePayload(data.form);
  request.put('/bills/' + payload.id, payload).then(res => {
    if (res.code === 200) {
      data.formVisible = false;
      ElMessage.success(t('bill.opSuccess'));
      handleBillsMutated();
    } else {
      ElMessage.error(res.msg);
    }
  }).finally(() => {
    savingBill.value = false;
  });
};

const delBatch = async () => {
  if (data.ids.length === 0) {
    ElMessage.warning(t('bill.selectBatchWarn'));
    return;
  }
  if (isAdmin.value) {
    const reason = await promptGovernanceReason({
      title: t('bill.adminBatchDelTitle'),
      message: t('bill.adminBatchDelMsg', { count: data.ids.length }),
      confirmText: t('bill.adminDelConfirm'),
    });
    if (!reason) return;
    request.delete('/bills/batch', { data: { ids: data.ids, reason } }).then(res => {
      if (res.code === 200) {
        ElMessage.success(t('bill.opSuccess'));
        handleBillsMutated();
      } else {
        ElMessage.error(res.msg);
      }
    });
    return;
  }
  ElMessageBox.confirm(t('bill.userBatchDelMsg'), t('bill.delTitle'), {
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel'),
    type: 'warning',
  }).then(() => {
    request.delete('/bills/batch', { data: data.ids }).then(res => {
      if (res.code === 200) {
        ElMessage.success(t('bill.opSuccess'));
        handleBillsMutated();
      } else {
        ElMessage.error(res.msg);
      }
    });
  }).catch(() => {});
};

const exportData = () => {
  const dateValidation = getValidatedDateFilter();
  if (!dateValidation) return;

  const searchParams = new URLSearchParams(
    buildBillQueryParams({
      keyword: data.keyword,
      category: data.category,
      type: data.type,
      startTime: dateValidation.startTime,
      endTime: dateValidation.endTime,
      ids: data.ids.join(','),
    })
  );
  if (data.user.token) {
    searchParams.set('token', data.user.token);
  }
  window.open(buildApiUrl(`/bills/export?${searchParams.toString()}`));
};

const dateShortcuts = computed(() => buildBillRangeShortcuts(undefined, currentLocaleRef.value));

const disabledDate = (time) => {
  return isBillDateDisabled(time);
};

const splitDateTime = (timeStr) => {
  if (!timeStr) return { date: '-', clock: '' };
  const formatted = formatLocalizedDate(timeStr, { ...localePrefsRef.value, withTime: true });
  const parts = String(formatted).split(' ');
  return { date: parts[0] || '', clock: parts[1] || '' };
};

const getCategoryClass = getCategoryPillClass;

const STATUS_TAXONOMY = [
  { type: 'warning', label: '部分退款', regex: /已退款\s*\([¥￥]?([0-9.]+)\)|部分退款|退差价/ },
  { type: 'warning', label: '全额退款', regex: /已全额退款|全额退款|对方已退还|已退还|退还成功/ },
  { type: 'warning', label: '已退款', regex: /已退款|退款成功/ },
  { type: 'warning', label: '等待确认', regex: /等待确认收货|待确认收货|待收货/ },
  { type: 'warning', label: '待处理', regex: /待处理|处理中|待付款|待确认|pending/i },
  { type: 'danger', label: '交易关闭', regex: /交易关闭|已关闭|超时未支付|超时关闭|订单取消|用户取消|已撤销/ },
  { type: 'danger', label: '支付失败', regex: /支付失败|扣款失败|对方已拒收|交易失败|扣款不足/ },
  { type: 'success', label: '已到账', regex: /已到账/ },
  { type: 'success', label: '存入成功', regex: /存入成功|已存入零钱|已存入/ }
];

const getStatusMeta = (statusStr, billType) => {
  const isIncome = billType === '收入';
  const raw = String(statusStr || '').trim();
  const locale = currentLocaleRef.value;
  if (!raw) {
    return { label: translateBillStatus(isIncome ? '已入账' : '支付成功', locale), type: 'success' };
  }
  for (const item of STATUS_TAXONOMY) {
    if (item.regex.test(raw)) {
      return { label: translateBillStatus(item.label, locale), type: item.type };
    }
  }
  if (/对方已收钱|已转账|转账成功|转账到/.test(raw)) {
    return { label: translateBillStatus(isIncome ? '收款成功' : '转账成功', locale), type: 'success' };
  }
  if (/支付成功|扣款成功|消费成功|交易成功|已完成/.test(raw)) {
    return { label: translateBillStatus(isIncome ? '已入账' : '支付成功', locale), type: 'success' };
  }
  return { label: translateBillStatus(raw, locale), type: 'success' };
};

const miniSvgMap = {
  wechat: `<svg viewBox="0 0 1024 1024" width="18" height="18" fill="none"><rect width="1024" height="1024" rx="240" fill="#22b331"/><path d="M743.8,284.1C724.6,270.2 692.5,246.3 663.6,233.4C634.7,220.4 600.8,213.0 573.7,207.8C549.1,203.2 529.3,202.1 504.3,203.2C477.2,204.5 439.9,209.2 414.4,214.9C391.9,220.0 374.0,227.8 354.1,237.0C334.2,246.1 316.1,254.9 297.3,268.8C277.3,283.5 253.3,304.3 236.7,323.4C220.6,341.9 210.1,360.8 199.7,380.8C189.3,400.8 180.0,418.7 175.7,441.2C171.3,463.7 172.2,490.7 174.3,513.4C176.5,535.9 181.3,554.7 188.4,574.6C195.4,594.6 204.0,612.8 215.8,630.9C227.6,649.0 243.0,665.4 258.0,681.0C273.0,696.5 296.1,710.1 304.1,722.5C310.2,731.8 306.7,742.5 304.9,753.5C302.7,767.3 292.9,793.4 290.8,804.0C289.9,808.2 292.6,815.7 292.6,815.7C292.6,815.7 300.4,817.4 304.1,815.4C317.5,808.0 357.3,780.7 371.7,772.4C377.4,769.1 382.4,766.1 389.0,766.4C406.6,767.2 449.5,775.0 475.2,776.7C498.5,778.3 518.8,778.1 540.1,776.8C561.5,775.4 583.1,772.5 601.0,768.9C617.4,765.5 630.3,762.4 645.4,755.3C667.3,745.0 703.6,727.7 729.4,708.6C755.1,689.5 779.2,665.2 796.7,643.0C813.2,622.2 823.4,601.0 832.3,578.3C841.3,555.5 846.5,526.5 849.4,509.3C851.3,497.8 850.6,488.6 849.2,477.0C847.1,460.9 843.7,432.9 837.4,414.4C831.2,396.5 811.9,368.5 811.9,368.5C811.9,368.5 802.9,368.4 798.9,370.9C733.2,410.1 493.3,560.4 425.8,599.0C418.2,603.3 409.3,601.1 401.6,597.6C393.9,594.0 385.0,587.2 380.5,577.9C367.7,551.1 334.5,465.9 326.3,439.8C324.5,434.1 328.6,427.5 332.5,424.4C336.4,421.2 343.9,418.3 349.0,421.4C364.2,430.5 406.6,467.3 421.7,477.7C426.6,481.2 432.5,482.4 437.6,482.8C442.5,483.2 446.6,482.1 451.2,480.0C507.6,454.2 713.9,357.6 769.4,330.8C773.1,329.0 776.1,325.3 777.4,322.6C778.6,320.2 778.6,317.2 776.8,315.2C771.1,308.6 757.0,293.7 743.8,284.1Z" fill="#ffffff"/></svg>`,
  alipay: `<svg viewBox="0 0 1024 1024" width="18" height="18" fill="none"><rect width="1024" height="1024" rx="240" fill="#f0f7ff" stroke="#1677ff" stroke-opacity="0.28" stroke-width="48"/><path d="M247.3,296.2C244.4,299.9 241.3,307.2 239.4,313.9C237.4,320.8 236.1,332.0 235.8,336.9C235.6,339.1 236.3,341.0 237.6,342.7C239.0,344.4 241.0,346.8 243.6,346.8C278.5,347.6 408.2,346.7 442.7,347.4C444.5,347.4 446.3,348.8 446.4,350.6C446.8,361.5 444.9,411.6 444.9,411.6C444.9,411.6 333.8,411.5 309.6,413.0C305.9,413.2 303.9,416.7 302.3,420.0C299.9,424.9 296.6,435.4 295.3,442.0C294.2,447.9 294.5,454.9 295.0,458.7C295.3,461.0 296.1,464.1 298.4,464.1C344.6,465.2 520.4,464.4 566.8,464.8C568.5,464.8 570.4,465.5 571.3,466.6C572.3,467.8 573.0,469.8 572.6,471.7C569.7,485.6 560.7,528.3 554.3,548.5C549.3,564.3 535.1,590.4 535.1,590.4C535.1,590.4 489.8,570.6 471.9,563.6C457.1,557.7 444.3,553.4 430.0,549.1C415.7,544.8 402.5,541.3 387.7,538.4C373.0,535.4 359.3,532.7 343.1,531.6C325.8,530.4 300.6,530.5 285.6,531.6C274.4,532.4 265.7,534.8 254.9,538.0C244.1,541.2 233.3,544.6 222.1,550.4C210.7,556.3 197.7,564.8 188.1,572.5C179.1,579.9 172.2,587.3 165.6,595.8C159.1,604.4 154.1,612.6 149.5,622.9C144.9,633.2 140.7,645.8 138.4,656.4C136.3,666.4 136.2,676.0 136.2,684.8C136.3,693.1 136.7,699.7 138.7,707.8C141.0,717.6 145.2,732.0 150.1,742.6C155.0,753.2 161.3,761.8 167.7,769.9C174.0,778.1 179.5,784.2 187.6,790.5C197.2,798.1 210.8,807.9 224.4,814.4C238.1,820.9 255.8,825.8 267.7,829.0C277.2,831.5 284.9,832.4 294.8,832.9C306.3,833.6 323.8,833.5 335.3,832.9C345.3,832.4 353.0,831.4 362.7,829.5C376.1,827.0 396.0,823.7 414.1,818.2C432.5,812.6 451.7,805.6 470.9,796.4C490.1,787.1 509.1,776.0 527.0,763.8C545.0,751.7 576.7,724.7 576.7,724.7C576.7,724.7 659.0,776.4 681.2,789.8C690.3,795.2 697.6,799.1 707.3,803.4C719.8,808.9 741.8,817.9 755.3,822.4C766.3,826.1 775.2,828.4 786.7,829.9C798.5,831.4 815.4,831.8 824.9,831.5C831.4,831.2 836.8,830.7 842.5,827.6C848.6,824.4 855.6,818.6 861.0,812.2C866.4,805.8 871.1,798.7 874.5,789.9C878.7,779.1 883.3,761.0 885.5,748.3C887.6,736.6 888.4,723.0 887.5,715.2C886.9,709.9 883.1,705.3 880.4,702.4C877.9,699.7 874.8,698.5 871.2,698.1C862.4,697.1 843.8,698.6 828.6,696.6C808.6,693.8 775.5,687.5 753.2,682.1C732.9,677.2 716.5,671.9 697.8,664.9C679.0,657.8 642.9,640.8 642.9,640.8C642.9,640.8 666.6,594.5 675.3,573.9C683.4,554.8 689.2,537.6 694.1,519.4C699.1,501.3 702.6,483.4 704.6,467.0C706.6,451.3 706.2,431.6 706.1,423.1C706.1,420.7 705.7,418.5 704.0,416.8C702.2,415.0 698.9,412.5 695.4,412.4C671.4,411.7 586.2,413.6 562.4,412.7C559.4,412.6 556.1,410.4 555.8,407.4C554.6,397.2 555.2,363.0 555.6,352.9C555.7,350.9 558.2,347.9 558.2,347.9C558.2,347.9 713.9,348.2 747.8,346.6C752.4,346.4 755.3,342.5 757.9,338.6C760.5,334.6 762.2,328.8 763.4,323.0C764.7,316.7 765.7,306.6 765.5,301.7C765.4,298.8 764.0,295.9 762.3,294.3C760.6,292.7 757.9,292.2 755.3,292.1C720.6,291.7 558.4,291.8 558.4,291.8C558.4,291.8 555.7,288.8 555.6,286.7C555.1,270.4 556.7,212.7 555.6,196.4C555.4,193.5 552.4,191.6 549.5,191.0C544.9,190.0 536.1,189.8 528.7,190.7C516.6,192.3 491.0,195.9 478.4,200.1C468.7,203.2 459.8,210.3 454.6,215.2C450.7,219.0 448.7,223.6 448.1,229.0C446.8,241.2 447.5,276.3 446.8,287.0C446.6,289.1 445.7,291.9 443.6,292.0C411.3,292.8 289.6,291.4 256.2,292.1C252.7,292.2 249.5,293.4 247.3,296.2Z M183.8,688.1C183.0,684.0 183.1,680.5 184.0,676.3C185.1,670.9 188.0,661.9 190.3,656.4C192.4,651.5 194.8,648.0 198.0,643.8C201.3,639.5 204.5,634.9 209.4,631.3C216.9,626.0 232.1,616.8 242.0,612.2C250.8,608.2 261.0,606.1 267.7,604.5C272.6,603.4 276.6,602.9 281.6,602.9C293.0,602.9 318.1,602.3 334.7,604.3C351.0,606.3 363.4,609.7 379.0,615.0C397.1,621.1 423.2,631.9 441.2,640.5C457.5,648.4 484.7,665.9 484.7,665.9C484.7,665.9 476.9,676.9 471.7,682.4C465.8,688.5 458.4,695.6 450.0,702.0C439.2,710.2 422.2,722.5 408.6,730.4C395.1,738.2 380.0,744.4 369.5,748.7C361.5,752.0 355.0,753.9 346.5,755.8C335.8,758.2 319.8,762.2 306.3,762.9C292.8,763.6 277.1,761.3 267.0,759.9C259.7,758.9 254.1,757.3 247.1,754.9C239.6,752.2 230.3,748.6 223.1,744.3C215.9,740.0 209.0,733.8 204.5,729.8C201.2,726.9 198.9,724.0 196.5,720.6C194.1,717.2 192.0,714.0 190.4,709.8C188.2,704.3 184.9,693.8 183.8,688.1Z" fill="#0068ff" fill-rule="evenodd" clip-rule="evenodd"/><path d="M684.8,543.7C684.8,543.7 671.0,578.1 663.3,594.2C655.7,610.2 644.8,630.2 639.9,638.0C638.7,639.8 636.3,640.4 634.3,639.8C627.8,637.9 602.0,626.7 602.0,626.7C602.0,626.7 599.5,629.1 599.3,630.9C598.7,635.3 597.7,647.4 598.3,652.6C598.7,656.3 600.5,658.8 602.6,661.8C608.8,670.7 622.9,689.8 635.0,705.1C648.2,721.8 668.1,746.3 680.4,760.2C689.3,770.4 696.7,778.0 707.0,787.0C717.4,796.0 741.6,813.6 741.6,813.6C741.6,813.6 721.2,806.8 710.3,801.8C697.7,795.9 682.3,788.2 667.4,779.2C644.8,765.5 593.6,731.2 577.4,721.7C575.7,720.7 573.6,721.9 572.0,723.2C565.7,728.5 540.2,752.5 540.2,752.5C540.2,752.5 565.9,731.0 572.3,726.3C574.0,725.0 576.0,723.6 577.8,724.6C596.3,735.4 654.3,774.3 681.2,789.7C700.2,800.6 718.0,808.6 736.3,815.5C754.6,822.4 773.7,827.4 788.7,830.1C801.4,832.5 814.9,832.3 824.6,831.5C832.5,830.9 839.2,829.7 845.9,825.7C852.6,821.8 858.8,815.6 864.1,808.2C869.5,800.6 874.4,791.5 877.6,781.1C881.5,768.6 885.8,746.9 887.1,734.5C888.1,725.0 888.0,714.2 885.5,708.0C883.2,702.6 878.1,699.4 872.2,698.3C862.5,696.3 844.0,698.7 828.3,696.6C808.2,693.9 775.9,687.7 753.9,682.4C733.8,677.5 717.8,672.1 699.1,665.4C680.5,658.7 653.7,647.6 644.2,642.8C642.3,641.8 642.1,639.0 642.9,637.1C647.1,628.0 661.8,604.6 668.9,588.7C676.0,573.0 684.8,543.7 684.8,543.7Z" fill="#78bcff"/></svg>`,
  bank: `<svg viewBox="0 0 24 24" width="18" height="18" fill="none"><rect width="24" height="24" rx="6" fill="#6366f1"/><rect x="4" y="7" width="16" height="10.5" rx="2" fill="#fff"/><rect x="4" y="8.8" width="16" height="2.2" fill="#c7d2fe"/><rect x="6.2" y="12.5" width="3.8" height="2.8" rx="0.6" fill="#f59e0b"/></svg>`,
  paypal: `<svg viewBox="0 0 24 24" width="18" height="18" fill="none"><rect width="24" height="24" rx="6" fill="#003087"/><path d="M11.2 8.2H15.2C17.2 8.2 18.4 9.3 18 11.4C17.6 13.7 16 14.9 13.8 14.9H12.1L11.4 18.8H8.9L10.7 8.6C10.7 8.4 10.9 8.2 11.2 8.2Z" fill="#38bdf8"/><path d="M8.6 5.8H13.4C15.6 5.8 16.9 7 16.5 9.2C16 11.7 14.3 13 11.8 13H9.8L8.9 17.8H6.1L8.1 6.2C8.1 6 8.4 5.8 8.6 5.8Z" fill="#fff"/></svg>`
};

const getPaymentMiniSvg = (paymentText) => {
  const text = String(paymentText || '').toLowerCase();
  if (text.includes('银行') || text.includes('储蓄卡') || text.includes('信用卡') || text.includes('借记卡') || text.includes('贷记卡') || text.includes('银联')) return miniSvgMap.bank;
  if (text.includes('微信') || text.includes('零钱')) return miniSvgMap.wechat;
  if (text.includes('支付宝') || text.includes('花呗') || text.includes('余额宝') || text.includes('账户余额')) return miniSvgMap.alipay;
  if (text.includes('paypal')) return miniSvgMap.paypal;
  return miniSvgMap.bank;
};
</script>

<style scoped>
.bill-page-wrap {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.num-font {
  font-family: var(--font-mono, monospace);
  font-variant-numeric: tabular-nums;
}

/* 1. 表面卡片统一容器 */
.surface-card {
  background: var(--bg-surface, var(--table-row-bg, #ffffff));
  border: 1px solid var(--border-subtle, var(--table-border-color, rgba(15, 23, 42, 0.08)));
  border-radius: 12px;
  box-shadow: var(--card-shadow, 0 4px 20px -4px rgba(15, 23, 42, 0.06));
}

/* 2. 顶部检索与操作统一控制卡片 */
.bill-control-card {
  padding: calc(13px * var(--app-font-scale, 1)) calc(16px * var(--app-font-scale, 1));
  display: flex;
  flex-direction: column;
  gap: calc(12px * var(--app-font-scale, 1));
}

.bill-control-card.is-ultra-narrow {
  padding: calc(11px * var(--app-font-scale, 1)) calc(12px * var(--app-font-scale, 1));
  gap: calc(10px * var(--app-font-scale, 1));
}

.control-filter-row {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  justify-content: flex-start;
  gap: calc(10px * var(--app-font-scale, 1));
  padding-bottom: calc(12px * var(--app-font-scale, 1));
  border-bottom: 1px solid var(--border-subtle, var(--table-divider, rgba(15, 23, 42, 0.06)));
}

.control-filter-row.is-wrapped {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: calc(8px * var(--app-font-scale, 1));
  align-items: center;
}

.filter-inputs-grid {
  flex: 0 1 auto;
  min-width: 0;
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  gap: calc(8px * var(--app-font-scale, 1));
}

.control-filter-row.is-wrapped .filter-inputs-grid {
  display: contents;
}

.control-filter-row.is-wrapped .filter-keyword-input,
.control-filter-row.is-wrapped .category-filter-trigger,
.control-filter-row.is-wrapped .filter-daterange-wrap {
  width: 100% !important;
  min-width: 0 !important;
  max-width: none !important;
}

.control-filter-row.is-wrapped .filter-query-actions {
  justify-self: start;
  width: auto;
}

@media (max-width: 560px) {
  .control-filter-row.is-wrapped {
    grid-template-columns: minmax(0, 1fr);
  }
}

.control-filter-row.is-wrapped.is-ultra-narrow {
  grid-template-columns: minmax(0, 1fr) auto;
}

.control-filter-row.is-wrapped.is-ultra-narrow .filter-keyword-input {
  grid-column: 1;
  grid-row: 1;
}

.control-filter-row.is-wrapped.is-ultra-narrow .filter-query-actions {
  grid-column: 2;
  grid-row: 1;
  justify-self: end;
}

.control-filter-row.is-wrapped.is-ultra-narrow .category-filter-trigger {
  grid-column: 1 / -1;
  grid-row: 2;
}

.control-filter-row.is-wrapped.is-ultra-narrow .filter-daterange-wrap {
  grid-column: 1 / -1;
  grid-row: 3;
}

.filter-keyword-input {
  flex: 0 1 calc(242px * var(--app-font-scale, 1));
  width: calc(242px * var(--app-font-scale, 1));
  min-width: calc(192px * var(--app-font-scale, 1));
}

.filter-daterange-wrap {
  flex: 0 1 calc(240px * var(--app-font-scale, 1));
  width: calc(240px * var(--app-font-scale, 1));
  min-width: calc(202px * var(--app-font-scale, 1));
}

.filter-inputs-grid :deep(.el-input),
.filter-inputs-grid :deep(.el-date-editor.el-input),
.filter-inputs-grid :deep(.el-date-editor.el-date-editor--daterange) {
  width: 100% !important;
  --el-date-editor-width: 100%;
  --el-date-editor-daterange-width: 100%;
  min-width: 0 !important;
}

.filter-inputs-grid :deep(.el-input:not(.el-input--small):not(.el-input--large) .el-input__wrapper),
.filter-inputs-grid :deep(.el-select:not(.el-select--small):not(.el-select--large) .el-select__wrapper),
.filter-inputs-grid :deep(.el-date-editor.el-input__wrapper) {
  width: 100% !important;
  min-height: calc(36px * var(--app-font-scale, 1)) !important;
  height: calc(36px * var(--app-font-scale, 1)) !important;
  padding: 0 calc(10px * var(--app-font-scale, 1)) !important;
  background-color: var(--bg-input, var(--el-fill-color-blank, #f8fafc)) !important;
  box-shadow: 0 0 0 1px var(--border-subtle, var(--table-border-color, rgba(15, 23, 42, 0.08))) inset !important;
  border-radius: 8px !important;
  transition: box-shadow 0.18s ease;
}

.filter-daterange-wrap :deep(.el-range-input) {
  width: 41% !important;
  min-width: 0;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--text-main, #0f172a);
}

.filter-daterange-wrap :deep(.el-range-separator) {
  flex: 0 0 auto;
  padding: 0 3px;
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--text-muted, #94a3b8);
}

.filter-inputs-grid :deep(.el-input__wrapper:hover),
.filter-inputs-grid :deep(.el-select__wrapper:hover),
.filter-inputs-grid :deep(.el-date-editor.el-input__wrapper:hover),
.category-filter-trigger:hover {
  box-shadow: 0 0 0 1px var(--border-strong, rgba(15, 23, 42, 0.14)) inset !important;
}

.filter-keyword-input :deep(.el-input__wrapper) {
  padding-right: calc(5px * var(--app-font-scale, 1)) !important;
}

.filter-keyword-input :deep(.el-input__suffix-inner) {
  display: inline-flex;
  align-items: center;
  gap: calc(4px * var(--app-font-scale, 1));
}

.filter-keyword-input :deep(.el-input__clear) {
  order: 1;
  margin-left: 0 !important;
}

.inline-search-btn {
  order: 2;
  height: calc(26px * var(--app-font-scale, 1));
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
  transition: filter 0.16s ease, transform 0.16s ease;
}

.inline-search-btn:hover {
  filter: brightness(1.08);
  transform: translateY(-0.5px);
}

.inline-search-btn:active {
  transform: scale(0.97);
}

.filter-inputs-grid :deep(.el-input__wrapper.is-focus),
.filter-inputs-grid :deep(.el-select__wrapper.is-focused),
.filter-inputs-grid :deep(.el-date-editor.is-active),
.category-filter-trigger.is-open {
  box-shadow: 0 0 0 1px var(--theme-primary, #1677ff) inset !important;
}

.category-filter-trigger {
  flex: 0 1 calc(172px * var(--app-font-scale, 1));
  width: calc(172px * var(--app-font-scale, 1));
  min-width: calc(138px * var(--app-font-scale, 1));
  height: calc(36px * var(--app-font-scale, 1));
  min-height: calc(36px * var(--app-font-scale, 1));
  padding: 0 calc(10px * var(--app-font-scale, 1));
  border: none;
  border-radius: 8px;
  background-color: var(--bg-input, var(--el-fill-color-blank, #f8fafc));
  box-shadow: 0 0 0 1px var(--border-subtle, var(--table-border-color, rgba(15, 23, 42, 0.08))) inset;
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  cursor: pointer;
  transition: box-shadow 0.18s ease;
  color: var(--text-regular, #334155);
  font-family: inherit;
  text-align: left;
  user-select: none;
}

.category-filter-trigger .trigger-main {
  min-width: 0;
  flex: 1;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  overflow: hidden;
}

.category-filter-trigger .trigger-placeholder {
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--el-text-color-placeholder, var(--text-muted, #94a3b8));
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.category-filter-trigger .trigger-cat-pill {
  padding: calc(1.5px * var(--app-font-scale, 1)) calc(7px * var(--app-font-scale, 1));
  font-size: calc(12px * var(--app-font-scale, 1));
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}

.category-filter-trigger .trigger-type-tag {
  font-size: calc(11px * var(--app-font-scale, 1));
  color: var(--text-muted, #94a3b8);
  flex-shrink: 0;
}

.category-filter-trigger .trigger-suffix {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  color: var(--text-muted, #94a3b8);
}

.category-filter-trigger .trigger-clear-icon {
  font-size: 14px;
  color: var(--text-muted, #94a3b8);
  transition: color 0.15s ease;
}

.category-filter-trigger .trigger-clear-icon:hover {
  color: var(--text-main, #0f172a);
}

.category-filter-trigger .trigger-arrow-icon {
  font-size: 13px;
  transition: transform 0.2s ease;
}

.category-filter-trigger .trigger-arrow-icon.is-rotated {
  transform: rotate(180deg);
}

.filter-query-actions {
  display: flex;
  align-items: center;
  gap: calc(8px * var(--app-font-scale, 1));
  flex-shrink: 0;
  flex-wrap: nowrap;
  white-space: nowrap;
}

.control-toolbar-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: nowrap;
  gap: calc(10px * var(--app-font-scale, 1));
  overflow: visible;
}

.control-toolbar-row.is-wrapped {
  flex-wrap: wrap;
}

.control-toolbar-row.is-wrapped .toolbar-left {
  flex: 1 1 auto;
  flex-wrap: wrap;
}

.control-toolbar-row.is-ultra-narrow {
  gap: calc(6px * var(--app-font-scale, 1));
}

.control-toolbar-row.is-ultra-narrow .toolbar-left {
  gap: calc(6px * var(--app-font-scale, 1));
}

.control-toolbar-row.is-ultra-narrow .kpi-strip {
  padding: 0 calc(10px * var(--app-font-scale, 1));
  gap: calc(6px * var(--app-font-scale, 1));
}

.kpi-strip {
  display: flex;
  align-items: center;
  height: calc(36px * var(--app-font-scale, 1));
  gap: calc(16px * var(--app-font-scale, 1));
  padding: 0 calc(14px * var(--app-font-scale, 1));
  border-radius: 8px;
  background: var(--bg-elevated, var(--table-row-alt-bg, #f8fafc));
  border: 1px solid var(--border-subtle, var(--table-border-color, rgba(15, 23, 42, 0.08)));
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--text-sub, #64748b);
  white-space: nowrap;
}

.kpi-item {
  display: flex;
  align-items: center;
  gap: calc(6px * var(--app-font-scale, 1));
}

.kpi-val {
  font-size: calc(13.5px * var(--app-font-scale, 1));
  font-weight: 700;
}

/* 3. 操作工具栏与按钮体系 */
.toolbar-left {
  display: flex;
  align-items: center;
  gap: calc(8px * var(--app-font-scale, 1));
  flex-wrap: nowrap;
  flex: 0 1 auto;
  min-width: 0;
  max-width: 100%;
  white-space: nowrap;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: calc(8px * var(--app-font-scale, 1));
  flex-wrap: nowrap;
  flex-shrink: 0;
  white-space: nowrap;
  margin-left: auto;
}

/* 动态随主题色联动的按钮渐变体系（高优先级对齐 36px * scale） */
.bill-control-card .btn-action.el-button:not(.el-button--small):not(.el-button--large) {
  border-radius: 8px !important;
  font-weight: 600 !important;
  font-size: calc(13.5px * var(--app-font-scale, 1)) !important;
  padding: 0 calc(12px * var(--app-font-scale, 1)) !important;
  height: calc(36px * var(--app-font-scale, 1)) !important;
  min-height: calc(36px * var(--app-font-scale, 1)) !important;
  border-width: 1px !important;
  border-style: solid !important;
  border-color: transparent;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1) !important;
  margin: 0 !important;
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
  white-space: nowrap;
  gap: calc(5px * var(--app-font-scale, 1)) !important;
}

.bill-control-card .btn-action.is-icon-only.el-button:not(.el-button--small):not(.el-button--large) {
  width: calc(36px * var(--app-font-scale, 1)) !important;
  min-width: calc(36px * var(--app-font-scale, 1)) !important;
  padding: 0 !important;
  gap: 0 !important;
  justify-content: center;
}

.bill-control-card .btn-action.is-icon-only :deep(> span:empty) {
  display: none !important;
}

.bill-control-card .btn-action.is-icon-only :deep([class*='el-icon'] + span) {
  margin-left: 0 !important;
}

.btn-action:hover {
  transform: translateY(-1px);
}

.btn-toolbar-reset {
  background: var(--bg-elevated, var(--table-row-alt-bg, #f8fafc)) !important;
  border-color: var(--border-strong, rgba(15, 23, 42, 0.14)) !important;
  color: var(--text-regular, #334155) !important;
}

.btn-toolbar-reset:hover {
  color: var(--text-main, #0f172a) !important;
  border-color: rgba(var(--theme-rgb, 37, 99, 235), 0.4) !important;
}

.btn-toolbar-create {
  background: linear-gradient(135deg, #10b981 0%, #059669 100%) !important;
  color: #ffffff !important;
  box-shadow: 0 3px 10px -2px rgba(16, 185, 129, 0.35), inset 0 1px 0 rgba(255, 255, 255, 0.18);
}

.btn-toolbar-create:hover {
  filter: brightness(1.07);
}

.btn-toolbar-delete {
  background: linear-gradient(135deg, #ef4444 0%, #b91c1c 100%) !important;
  color: #ffffff !important;
  box-shadow: 0 3px 10px -2px rgba(239, 68, 68, 0.34), inset 0 1px 0 rgba(255, 255, 255, 0.16);
}

.btn-toolbar-delete:hover {
  filter: brightness(1.07);
}

.btn-toolbar-import {
  background: linear-gradient(135deg, #0ea5e9 0%, #0369a1 100%) !important;
  border-color: transparent !important;
  color: #ffffff !important;
  box-shadow: 0 3px 10px -2px rgba(14, 165, 233, 0.36), inset 0 1px 0 rgba(255, 255, 255, 0.18) !important;
}

.btn-toolbar-import:hover {
  filter: brightness(1.07);
}

.btn-toolbar-export {
  background: linear-gradient(135deg, #6366f1 0%, #4338ca 100%) !important;
  border-color: transparent !important;
  color: #ffffff !important;
  box-shadow: 0 3px 10px -2px rgba(99, 102, 241, 0.35), inset 0 1px 0 rgba(255, 255, 255, 0.18) !important;
}

.btn-toolbar-export:hover {
  filter: brightness(1.07);
}

/* 4. 无竖线金融账单大表排版 */
.bill-table-card {
  overflow: hidden;
}

.custom-bill-table {
  width: 100%;
  border: none !important;
  border-radius: 0 !important;
  --el-table-border-color: var(--table-divider, rgba(15, 23, 42, 0.06));
  --el-table-bg-color: var(--table-row-bg, #ffffff);
  --el-table-tr-bg-color: var(--table-row-bg, #ffffff);
  --el-table-header-bg-color: var(--table-head-bg, #f8fafc);
  --el-table-row-hover-bg-color: var(--table-row-hover, #f1f6ff);
  background-color: transparent !important;
}

.custom-bill-table::before,
.custom-bill-table :deep(.el-table__inner-wrapper::before) {
  display: none !important;
}

.custom-bill-table :deep(.cell) {
  padding-left: 6px !important;
  padding-right: 6px !important;
}

.main-bill-table :deep(.cell) {
  padding-left: 5px !important;
  padding-right: 5px !important;
}

.custom-bill-table :deep(th.el-table__cell) {
  background: var(--table-head-bg, #f8fafc) !important;
  color: var(--text-sub, #64748b) !important;
  font-weight: 600 !important;
  font-size: calc(13.5px * var(--app-font-scale, 1)) !important;
  padding: calc(11px * var(--app-font-scale, 1)) 0 !important;
  border-bottom: 1px solid var(--border-subtle, rgba(15, 23, 42, 0.08)) !important;
  letter-spacing: 0.2px;
  white-space: nowrap;
}

.custom-bill-table :deep(td.el-table__cell) {
  background-color: var(--table-row-bg, #ffffff) !important;
  color: var(--text-regular, #334155);
  font-size: calc(13.5px * var(--app-font-scale, 1)) !important;
  padding: calc(10px * var(--app-font-scale, 1)) 0 !important;
  border-bottom: 1px solid var(--table-divider, rgba(15, 23, 42, 0.06)) !important;
  transition: background-color 0.15s ease;
}

.custom-bill-table.is-double-table :deep(td.el-table__cell) {
  padding: calc(9.5px * var(--app-font-scale, 1)) 0 !important;
}

.custom-bill-table :deep(.el-table__row:nth-child(even) > td.el-table__cell) {
  background-color: var(--table-row-stripe, #fafcff) !important;
}

.custom-bill-table :deep(.el-table__row:hover > td.el-table__cell),
.custom-bill-table :deep(.el-table__row.hover-row > td.el-table__cell) {
  background-color: var(--table-row-hover, #f1f6ff) !important;
}

.custom-bill-table :deep(th.el-table__cell.el-table-fixed-column--right) {
  background-color: var(--table-head-bg, #f8fafc) !important;
  box-shadow: -6px 0 12px -8px rgba(15, 23, 42, 0.14), 3px 0 0 0 var(--table-head-bg, #f8fafc);
}

.custom-bill-table :deep(td.el-table__cell.el-table-fixed-column--right) {
  background-color: var(--table-row-bg, #ffffff) !important;
  box-shadow: -6px 0 12px -8px rgba(15, 23, 42, 0.14), 3px 0 0 0 var(--table-row-bg, #ffffff);
}

.custom-bill-table :deep(.el-table__row:nth-child(even) > td.el-table__cell.el-table-fixed-column--right) {
  background-color: var(--table-row-stripe, #fafcff) !important;
  box-shadow: -6px 0 12px -8px rgba(15, 23, 42, 0.14), 3px 0 0 0 var(--table-row-stripe, #fafcff);
}

.custom-bill-table :deep(.el-table__row:hover > td.el-table__cell.el-table-fixed-column--right),
.custom-bill-table :deep(.el-table__row.hover-row > td.el-table__cell.el-table-fixed-column--right) {
  background-color: var(--table-row-hover, #f1f6ff) !important;
  box-shadow: -6px 0 12px -8px rgba(15, 23, 42, 0.14), 3px 0 0 0 var(--table-row-hover, #f1f6ff);
}

html.dark .custom-bill-table :deep(th.el-table__cell.el-table-fixed-column--right) {
  box-shadow: -8px 0 16px -8px rgba(2, 6, 23, 0.65), 3px 0 0 0 var(--table-head-bg, #121b2d);
}

html.dark .custom-bill-table :deep(td.el-table__cell.el-table-fixed-column--right) {
  box-shadow: -8px 0 16px -8px rgba(2, 6, 23, 0.65), 3px 0 0 0 var(--table-row-bg, #0c1322);
}

html.dark .custom-bill-table :deep(.el-table__row:nth-child(even) > td.el-table__cell.el-table-fixed-column--right) {
  box-shadow: -8px 0 16px -8px rgba(2, 6, 23, 0.65), 3px 0 0 0 var(--table-row-stripe, #101727);
}

html.dark .custom-bill-table :deep(.el-table__row:hover > td.el-table__cell.el-table-fixed-column--right),
html.dark .custom-bill-table :deep(.el-table__row.hover-row > td.el-table__cell.el-table-fixed-column--right) {
  box-shadow: -8px 0 16px -8px rgba(2, 6, 23, 0.65), 3px 0 0 0 var(--table-row-hover, #172138);
}

/* 时间容器与响应式排版 */
.cell-time-box {
  display: flex;
  align-items: center;
  gap: calc(6px * var(--app-font-scale, 1));
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--text-sub, #64748b);
  white-space: nowrap;
  line-height: 1.35;
}

.cell-time-box .time-date {
  color: var(--text-regular, #334155);
  font-weight: 500;
}

.cell-time-box .time-clock {
  color: var(--text-sub, #64748b);
}

.cell-time-box.is-double-line {
  flex-direction: column;
  align-items: flex-start;
  gap: 1px;
  line-height: 1.28;
}

.cell-time-box.is-double-line .time-date {
  font-size: calc(13px * var(--app-font-scale, 1));
}

.cell-time-box.is-double-line .time-clock {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--text-muted, #94a3b8);
}

/* 分类胶囊样式已提升至底部非 scoped 区块，与 Teleport 下拉菜单共享同一套色板 */

/* 商户与商品说明容器 */
.cell-merchant-product {
  display: flex;
  align-items: center;
  gap: calc(7px * var(--app-font-scale, 1));
  line-height: 1.4;
  overflow: hidden;
  white-space: nowrap;
}

.cell-merchant-product .cell-title {
  font-weight: 600;
  color: var(--text-main, #0f172a);
  font-size: calc(14px * var(--app-font-scale, 1));
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
}

.cell-merchant-product .cell-divider {
  color: var(--text-muted, #94a3b8);
  opacity: 0.45;
  font-size: calc(12px * var(--app-font-scale, 1));
  user-select: none;
  flex-shrink: 0;
}

.cell-merchant-product .cell-sub {
  font-size: calc(12.8px * var(--app-font-scale, 1));
  color: var(--text-sub, #64748b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
}

.cell-merchant-product.is-double-line {
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  white-space: normal;
}

.cell-merchant-product.is-double-line .cell-divider {
  display: none;
}

.cell-merchant-product.is-double-line .cell-sub {
  font-size: calc(12px * var(--app-font-scale, 1));
  line-height: 1.35;
  white-space: nowrap;
  max-width: 100%;
}

.cleaned-tag {
  display: inline-flex;
  align-items: center;
  padding: 1px calc(5px * var(--app-font-scale, 1));
  font-size: calc(11px * var(--app-font-scale, 1));
  font-weight: 600;
  border-radius: 4px;
  color: var(--theme-light, #60a5fa);
  background: rgba(var(--theme-rgb, 37, 99, 235), 0.14);
  border: 1px solid rgba(var(--theme-rgb, 37, 99, 235), 0.28);
  margin-left: 6px;
  cursor: help;
  line-height: 1.25;
  white-space: nowrap !important;
  flex-shrink: 0 !important;
}

html:not(.dark) .cleaned-tag {
  color: var(--theme-primary, #2563eb);
  background: rgba(var(--theme-rgb, 37, 99, 235), 0.09);
}

/* 收支类型徽标 */
.type-badge {
  display: inline-block;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  font-weight: 600;
  padding: 1px calc(6px * var(--app-font-scale, 1));
  border-radius: 4px;
}

.type-badge.is-expense {
  color: #f87171;
  background: rgba(239, 68, 68, 0.1);
}

.type-badge.is-income {
  color: #34d399;
  background: rgba(16, 185, 129, 0.1);
}

html:not(.dark) .type-badge.is-expense {
  color: #dc2626;
}

html:not(.dark) .type-badge.is-income {
  color: #059669;
}

/* 核心金额 */
.amount-main {
  font-weight: 700;
  font-size: calc(14.5px * var(--app-font-scale, 1));
  letter-spacing: -0.3px;
  white-space: nowrap;
}

/* 金额收支配色与状态徽标样式已提升至底部非 scoped 区块，与 append-to-body 账单悬浮窗共享 */

/* 支付方式徽标与 Mini SVG 图标 */
.payment-cell-badge {
  display: flex;
  align-items: center;
  gap: calc(5px * var(--app-font-scale, 1));
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--text-regular, #334155);
  min-width: 0;
  max-width: 100%;
}

.payment-label-text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.amount-sub {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--text-muted, #94a3b8);
  margin-top: 1px;
}

/* 交易状态与操作链接按钮容器：禁用省略号裁剪，避免状态胶囊右侧露出单个白点 */
.custom-bill-table :deep(td.bill-status-col > .cell),
.custom-bill-table :deep(td.bill-action-col > .cell) {
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: visible;
  text-overflow: clip;
}

.table-action-group {
  display: inline-flex;
  align-items: center;
  gap: calc(6px * var(--app-font-scale, 1));
  white-space: nowrap;
}

.main-bill-table.is-ultra-narrow-table .table-action-group {
  gap: calc(4px * var(--app-font-scale, 1));
}

.main-bill-table.is-ultra-narrow-table .action-link-btn {
  padding: calc(5px * var(--app-font-scale, 1)) calc(6px * var(--app-font-scale, 1));
}

.action-link-btn {
  display: inline-flex;
  align-items: center;
  gap: calc(3px * var(--app-font-scale, 1));
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 500;
  background: transparent;
  border: none;
  cursor: pointer;
  padding: calc(3px * var(--app-font-scale, 1)) calc(6px * var(--app-font-scale, 1));
  border-radius: 5px;
  transition: all 0.15s ease;
}

.action-link-btn.is-edit {
  color: var(--theme-light, #2563eb);
}

html:not(.dark) .action-link-btn.is-edit {
  color: var(--theme-primary, #2563eb);
}

.action-link-btn.is-edit:hover {
  background: rgba(var(--theme-rgb, 37, 99, 235), 0.14);
}

.action-link-btn.is-del {
  color: #ef4444;
}

.action-link-btn.is-del:hover {
  color: #f87171;
  background: rgba(239, 68, 68, 0.12);
}

/* 分页容器与暗色模式适配 */
.table-pagination-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: calc(12px * var(--app-font-scale, 1)) calc(18px * var(--app-font-scale, 1));
  background: var(--bg-surface, var(--table-row-bg, #ffffff));
  border-top: 1px solid var(--border-subtle, var(--table-divider, rgba(15, 23, 42, 0.06)));
  flex-wrap: wrap;
  gap: calc(12px * var(--app-font-scale, 1));
}

.table-pagination-row :deep(.el-pagination) {
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 6px;
  max-width: 100%;
}

.pagination-info {
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--text-sub, #64748b);
}

.pagination-info strong {
  color: var(--text-main, #0f172a);
  font-weight: 600;
}

html.dark :deep(.el-pagination.is-background .el-pager li),
html.dark :deep(.el-pagination.is-background .btn-prev),
html.dark :deep(.el-pagination.is-background .btn-next) {
  background-color: #141d31 !important;
  color: #94a3b8 !important;
  border: 1px solid rgba(148, 163, 184, 0.12);
  border-radius: 6px !important;
}

html.dark :deep(.el-pagination.is-background .el-pager li.is-active) {
  background: linear-gradient(135deg, var(--theme-grad-start, #3b82f6), var(--theme-grad-end, #1d4ed8)) !important;
  color: #ffffff !important;
  border-color: transparent !important;
}

.empty-table-placeholder {
  padding: calc(36px * var(--app-font-scale, 1)) calc(16px * var(--app-font-scale, 1));
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: calc(6px * var(--app-font-scale, 1));
}

.empty-table-title {
  font-size: calc(15px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--text-regular, #334155);
}

.empty-table-sub {
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--text-sub, #64748b);
}

/* 表格行可点击进入详情预览 */
.main-bill-table :deep(.el-table__body tr.el-table__row) {
  cursor: pointer;
}

/* 移动端账单卡片流（<700px 容器自动启用，避免长表横划） */
.mobile-bill-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 12px;
}

.mobile-bill-select-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 10px;
  border-radius: 10px;
  background: var(--bg-elevated, var(--table-row-alt-bg, #f8fafc));
  border: 1px solid var(--border-subtle, var(--table-divider, rgba(15, 23, 42, 0.08)));
}

.mobile-selected-hint {
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-color-primary);
}

.mobile-bill-card {
  border-radius: 12px;
  padding: 12px 13px;
  background: var(--bg-elevated, var(--table-row-alt-bg, #f8fafc));
  border: 1px solid var(--border-subtle, var(--table-border-color, rgba(15, 23, 42, 0.08)));
  display: flex;
  flex-direction: column;
  gap: 8px;
  cursor: pointer;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.mobile-bill-card.is-selected {
  border-color: var(--el-color-primary);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.08);
}

.mobile-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.mobile-card-badges {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.mobile-card-merchant {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 5px;
  min-width: 0;
  font-size: calc(13.5px * var(--app-font-scale, 1));
  line-height: 1.45;
}

.mobile-card-merchant .cell-title {
  font-weight: 600;
  color: var(--text-main, #0f172a);
}

.mobile-card-sub {
  color: var(--text-sub, #64748b);
  font-size: calc(12.5px * var(--app-font-scale, 1));
  word-break: break-word;
}

.mobile-card-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding-top: 6px;
  border-top: 1px dashed var(--border-subtle, var(--table-divider, rgba(15, 23, 42, 0.08)));
}

.mobile-card-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 10px;
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--text-muted, #94a3b8);
  min-width: 0;
}

@media (max-width: 560px) {
  .table-pagination-row {
    justify-content: center;
    padding: 12px;
  }

  .table-pagination-row :deep(.el-pagination) {
    justify-content: center;
  }
}

</style>

<style>
/* 表格与 Teleported 下拉菜单/append-to-body 账单弹窗共享实底容器、金额、状态、图标与分类色板 */
.el-dialog.bill-modal-dialog {
  --el-dialog-bg-color: var(--table-row-bg, #f6f9fe);
  background: var(--table-row-bg, #f6f9fe) !important;
  background-color: var(--table-row-bg, #f6f9fe) !important;
  background-image: none !important;
  backdrop-filter: none !important;
  -webkit-backdrop-filter: none !important;
  padding: 0 !important;
  overflow: hidden;
}

html.dark .el-dialog.bill-modal-dialog {
  --el-dialog-bg-color: var(--table-row-bg, #0c1322);
  background: var(--table-row-bg, #0c1322) !important;
  background-color: var(--table-row-bg, #0c1322) !important;
}

.el-dialog.bill-modal-dialog .el-dialog__header {
  padding: calc(14px * var(--app-font-scale, 1)) calc(20px * var(--app-font-scale, 1)) calc(12px * var(--app-font-scale, 1)) !important;
  margin-right: 0 !important;
  border-bottom: 1px solid var(--table-border-color, #d3e1f4);
}

.el-dialog.bill-modal-dialog .el-dialog__headerbtn {
  top: calc(10px * var(--app-font-scale, 1)) !important;
  right: calc(12px * var(--app-font-scale, 1)) !important;
  width: calc(32px * var(--app-font-scale, 1));
  height: calc(32px * var(--app-font-scale, 1));
}

.el-dialog.bill-modal-dialog .el-dialog__body {
  padding: calc(16px * var(--app-font-scale, 1)) calc(20px * var(--app-font-scale, 1)) !important;
}

.el-dialog.bill-modal-dialog .el-dialog__footer {
  padding: calc(12px * var(--app-font-scale, 1)) calc(20px * var(--app-font-scale, 1)) calc(14px * var(--app-font-scale, 1)) !important;
  border-top: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .el-dialog.bill-modal-dialog .el-dialog__header,
html.dark .el-dialog.bill-modal-dialog .el-dialog__footer {
  border-color: var(--table-border-color, #1e2c46);
}

:is(.bill-page-wrap, .bill-modal-dialog) .amount-expense {
  color: #f87171;
}

:is(.bill-page-wrap, .bill-modal-dialog) .amount-income {
  color: #34d399;
}

html:not(.dark) :is(.bill-page-wrap, .bill-modal-dialog) .amount-expense {
  color: #e11d48;
}

html:not(.dark) :is(.bill-page-wrap, .bill-modal-dialog) .amount-income {
  color: #059669;
}

@keyframes bill-status-pulse-green {
  0% { box-shadow: 0 0 0 0 rgba(16, 185, 129, 0.65); }
  70% { box-shadow: 0 0 0 4.5px rgba(16, 185, 129, 0); }
  100% { box-shadow: 0 0 0 0 rgba(16, 185, 129, 0); }
}

@keyframes bill-status-pulse-amber {
  0% { box-shadow: 0 0 0 0 rgba(245, 158, 11, 0.7); }
  70% { box-shadow: 0 0 0 4.5px rgba(245, 158, 11, 0); }
  100% { box-shadow: 0 0 0 0 rgba(245, 158, 11, 0); }
}

@keyframes bill-status-pulse-red {
  0% { box-shadow: 0 0 0 0 rgba(239, 68, 68, 0.7); }
  70% { box-shadow: 0 0 0 4.5px rgba(239, 68, 68, 0); }
  100% { box-shadow: 0 0 0 0 rgba(239, 68, 68, 0); }
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill {
  display: inline-flex;
  align-items: center;
  gap: calc(5px * var(--app-font-scale, 1));
  padding: calc(2.5px * var(--app-font-scale, 1)) calc(8px * var(--app-font-scale, 1));
  border-radius: 999px;
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  line-height: 1.3;
  white-space: nowrap;
  cursor: default;
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill .status-dot {
  width: calc(6.5px * var(--app-font-scale, 1));
  height: calc(6.5px * var(--app-font-scale, 1));
  border-radius: 50%;
  flex-shrink: 0;
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-success {
  background: rgba(16, 185, 129, 0.12);
  color: #34d399;
  border: 1px solid rgba(16, 185, 129, 0.24);
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-success .status-dot {
  background: #10b981;
  animation: bill-status-pulse-green 2.2s ease-out infinite;
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-warning {
  background: rgba(245, 158, 11, 0.12);
  color: #fbbf24;
  border: 1px solid rgba(245, 158, 11, 0.26);
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-warning .status-dot {
  background: #f59e0b;
  animation: bill-status-pulse-amber 2.2s ease-out infinite;
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-danger {
  background: rgba(239, 68, 68, 0.12);
  color: #f87171;
  border: 1px solid rgba(239, 68, 68, 0.24);
}

:is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-danger .status-dot {
  background: #ef4444;
  animation: bill-status-pulse-red 2.2s ease-out infinite;
}

html:not(.dark) :is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-success { color: #059669; }
html:not(.dark) :is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-warning { color: #d97706; }
html:not(.dark) :is(.bill-page-wrap, .bill-modal-dialog) .status-pill.status-danger { color: #dc2626; }

:is(.bill-page-wrap, .bill-modal-dialog) .payment-mini-icon {
  width: calc(20px * var(--app-font-scale, 1));
  height: calc(20px * var(--app-font-scale, 1));
  border-radius: 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

/* 方案A + 方案B 账单悬浮窗排版样式（随 append-to-body 挂在 body 下） */
.bill-modal-dialog .bill-dialog-header-title {
  display: inline-flex;
  align-items: center;
  gap: calc(10px * var(--app-font-scale, 1));
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--text-main, #0f172a);
}

.bill-modal-dialog .bill-dialog-id-badge {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
  color: var(--text-sub, #64748b);
}

.bill-modal-dialog .bill-detail-hero-card {
  padding: calc(14px * var(--app-font-scale, 1)) calc(16px * var(--app-font-scale, 1));
  border-radius: 12px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: calc(14px * var(--app-font-scale, 1));
}

html.dark .bill-modal-dialog .bill-detail-hero-card {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.bill-modal-dialog .bill-detail-hero-amount {
  font-size: calc(26px * var(--app-font-scale, 1));
  font-weight: 700;
  letter-spacing: -0.5px;
  line-height: 1.2;
}

.bill-modal-dialog .bill-detail-raw-amt {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--text-muted, #94a3b8);
  margin-top: 2px;
}

.bill-modal-dialog .bill-detail-hero-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 6px;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--text-sub, #64748b);
}

.bill-modal-dialog .bill-detail-kv-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: calc(12px * var(--app-font-scale, 1)) calc(14px * var(--app-font-scale, 1));
}

.bill-modal-dialog .bill-detail-kv-item {
  padding: calc(10px * var(--app-font-scale, 1)) calc(12px * var(--app-font-scale, 1));
  border-radius: 10px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .bill-modal-dialog .bill-detail-kv-item {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.bill-modal-dialog .bill-detail-span-2 {
  grid-column: span 2;
}

.bill-modal-dialog .bill-detail-kv-label {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--text-muted, #94a3b8);
  margin-bottom: 4px;
}

.bill-modal-dialog .bill-detail-kv-val {
  font-size: calc(13.5px * var(--app-font-scale, 1));
  color: var(--text-main, #0f172a);
  font-weight: 500;
  word-break: break-word;
  line-height: 1.45;
}

.bill-modal-dialog .bill-detail-kv-val.is-empty {
  color: var(--text-muted, #94a3b8);
  font-weight: 400;
}

.bill-modal-dialog .bill-detail-payment-val {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.bill-modal-dialog .bill-detail-raw-payee,
.bill-modal-dialog .bill-form-raw-hint {
  margin-top: 4px;
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--text-sub, #64748b);
  line-height: 1.35;
}

.bill-modal-dialog .bill-detail-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
}

.bill-modal-dialog .bill-detail-footer-right {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.bill-modal-dialog .bill-editor-form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: calc(12px * var(--app-font-scale, 1)) calc(16px * var(--app-font-scale, 1));
}

.bill-modal-dialog .bill-editor-form-grid.el-form .el-form-item {
  margin-bottom: 0 !important;
}

.bill-modal-dialog .bill-editor-form-grid.el-form .el-form-item__label {
  height: auto !important;
  min-height: 0 !important;
  line-height: 1.25 !important;
  padding: 0 !important;
  margin-bottom: calc(5px * var(--app-font-scale, 1)) !important;
  font-size: calc(12.5px * var(--app-font-scale, 1)) !important;
  font-weight: 500;
  color: var(--text-sub, #64748b) !important;
}

.bill-modal-dialog .bill-editor-form-grid.el-form .el-form-item__error {
  padding-top: 1px;
  font-size: calc(11px * var(--app-font-scale, 1));
  line-height: 1.1;
}

.bill-modal-dialog .bill-form-span-2 {
  grid-column: span 2;
}

.bill-modal-dialog .bill-type-switcher {
  width: 100%;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  padding: 3px;
  height: calc(34px * var(--app-font-scale, 1));
  box-sizing: border-box;
  border-radius: 9px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .bill-modal-dialog .bill-type-switcher {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.bill-modal-dialog .bill-type-opt {
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: var(--text-sub, #64748b);
  font-family: inherit;
  font-size: calc(13.5px * var(--app-font-scale, 1));
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
}

.bill-modal-dialog .bill-type-opt.is-active-expense {
  background: rgba(239, 68, 68, 0.12);
  color: #e11d48;
  border-color: rgba(239, 68, 68, 0.3);
}

html.dark .bill-modal-dialog .bill-type-opt.is-active-expense {
  background: rgba(244, 63, 94, 0.16);
  color: #fb7185;
  border-color: rgba(244, 63, 94, 0.34);
}

.bill-modal-dialog .bill-type-opt.is-active-income {
  background: rgba(16, 185, 129, 0.12);
  color: #059669;
  border-color: rgba(16, 185, 129, 0.3);
}

html.dark .bill-modal-dialog .bill-type-opt.is-active-income {
  background: rgba(16, 185, 129, 0.16);
  color: #34d399;
  border-color: rgba(16, 185, 129, 0.34);
}

.bill-modal-dialog .bill-amount-prefix {
  display: inline-flex;
  align-items: center;
  font-size: calc(15px * var(--app-font-scale, 1));
  font-weight: 700;
  line-height: 1;
}

.bill-modal-dialog .bill-amount-input.is-expense .bill-amount-prefix,
.bill-modal-dialog .bill-amount-input.is-expense .el-input__inner {
  color: #e11d48 !important;
}

html.dark .bill-modal-dialog .bill-amount-input.is-expense .bill-amount-prefix,
html.dark .bill-modal-dialog .bill-amount-input.is-expense .el-input__inner {
  color: #fb7185 !important;
}

.bill-modal-dialog .bill-amount-input.is-income .bill-amount-prefix,
.bill-modal-dialog .bill-amount-input.is-income .el-input__inner {
  color: #059669 !important;
}

html.dark .bill-modal-dialog .bill-amount-input.is-income .bill-amount-prefix,
html.dark .bill-modal-dialog .bill-amount-input.is-income .el-input__inner {
  color: #34d399 !important;
}

.bill-modal-dialog .bill-amount-input .el-input__inner {
  font-size: calc(16px * var(--app-font-scale, 1)) !important;
  font-weight: 700;
}

.bill-modal-dialog .editor-selected-pill {
  line-height: 1.3 !important;
  padding: 2px 8px !important;
}

.bill-editor-cat-popper .payment-opt-row,
.bill-modal-dialog .payment-opt-row,
.el-select-dropdown__item .payment-opt-row {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.el-select-dropdown__item .payment-opt-row .payment-mini-icon {
  width: calc(20px * var(--app-font-scale, 1));
  height: calc(20px * var(--app-font-scale, 1));
  border-radius: 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

/* 表格与 Teleported 下拉菜单/弹窗共享同一套分类胶囊色板 */
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill {
  display: inline-flex;
  align-items: center;
  padding: calc(2.5px * var(--app-font-scale, 1)) calc(8px * var(--app-font-scale, 1));
  border-radius: 6px;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  font-weight: 500;
  line-height: 1.45;
  white-space: nowrap;
  border: 1px solid transparent;
}

.bill-page-wrap .main-bill-table .cat-pill {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  vertical-align: middle;
}

.bill-page-wrap .main-bill-table .cat-pill .cat-pill-text {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bill-page-wrap .main-bill-table .cat-pill.is-double-line {
  padding: calc(3px * var(--app-font-scale, 1)) calc(7px * var(--app-font-scale, 1));
  line-height: 1.28;
  white-space: normal;
}

.bill-page-wrap .main-bill-table .cat-pill.is-double-line .cat-pill-text {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  white-space: normal;
  word-break: break-all;
  overflow-wrap: anywhere;
  text-align: center;
}

:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-food { background: rgba(249, 115, 22, 0.11); color: #fb923c; border-color: rgba(249, 115, 22, 0.2); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-transport { background: rgba(14, 165, 233, 0.11); color: #38bdf8; border-color: rgba(14, 165, 233, 0.2); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-shopping { background: rgba(236, 72, 153, 0.11); color: #f472b6; border-color: rgba(236, 72, 153, 0.2); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-finance { background: rgba(16, 185, 129, 0.11); color: #34d399; border-color: rgba(16, 185, 129, 0.2); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-health { background: rgba(244, 63, 94, 0.11); color: #fb7185; border-color: rgba(244, 63, 94, 0.2); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-utility { background: rgba(99, 102, 241, 0.11); color: #818cf8; border-color: rgba(99, 102, 241, 0.2); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-tech { background: rgba(6, 182, 212, 0.11); color: #22d3ee; border-color: rgba(6, 182, 212, 0.2); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-culture { background: rgba(139, 92, 246, 0.12); color: #a78bfa; border-color: rgba(139, 92, 246, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-secondhand { background: rgba(132, 204, 22, 0.12); color: #a3e635; border-color: rgba(132, 204, 22, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-transfer { background: rgba(168, 85, 247, 0.12); color: #c084fc; border-color: rgba(168, 85, 247, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-refund { background: rgba(245, 158, 11, 0.12); color: #fbbf24; border-color: rgba(245, 158, 11, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-0 { background: rgba(20, 184, 166, 0.12); color: #2dd4bf; border-color: rgba(20, 184, 166, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-1 { background: rgba(59, 130, 246, 0.12); color: #60a5fa; border-color: rgba(59, 130, 246, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-2 { background: rgba(234, 179, 8, 0.12); color: #facc15; border-color: rgba(234, 179, 8, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-3 { background: rgba(217, 70, 239, 0.12); color: #e879f9; border-color: rgba(217, 70, 239, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-4 { background: rgba(249, 115, 22, 0.12); color: #fdba74; border-color: rgba(249, 115, 22, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-5 { background: rgba(34, 197, 94, 0.12); color: #4ade80; border-color: rgba(34, 197, 94, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-6 { background: rgba(244, 63, 94, 0.12); color: #fda4af; border-color: rgba(244, 63, 94, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-7 { background: rgba(14, 165, 233, 0.12); color: #7dd3fc; border-color: rgba(14, 165, 233, 0.24); }
:is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.tag-cat { background: rgba(148, 163, 184, 0.12); color: var(--text-regular, #334155); border-color: rgba(148, 163, 184, 0.2); }

html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-food { color: #ea580c; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-transport { color: #0284c7; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-shopping { color: #db2777; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-finance { color: #059669; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-health { color: #e11d48; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-utility { color: #4f46e5; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-tech { color: #0891b2; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-culture { color: #7c3aed; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-secondhand { color: #4d7c0f; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-transfer { color: #9333ea; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-refund { color: #d97706; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-0 { color: #0f766e; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-1 { color: #2563eb; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-2 { color: #a16207; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-3 { color: #a21caf; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-4 { color: #c2410c; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-5 { color: #15803d; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-6 { color: #be123c; }
html:not(.dark) :is(.bill-page-wrap, .bill-category-popover, .bill-editor-cat-popper, .bill-modal-dialog) .cat-pill.cat-ext-7 { color: #0369a1; }

/* 账单分类双列胶囊下拉弹窗（强制实底不透背景） */
.el-popover.el-popper.bill-category-popover,
.el-popper.is-light.bill-category-popover {
  padding: 12px 14px !important;
  border-radius: 12px !important;
  --el-popover-bg-color: #ffffff !important;
  --el-bg-color-overlay: #ffffff !important;
  --el-fill-color-blank: #ffffff !important;
  background: #ffffff !important;
  background-color: #ffffff !important;
  background-image: none !important;
  backdrop-filter: none !important;
  -webkit-backdrop-filter: none !important;
  z-index: 3000 !important;
  border: 1px solid #cbd5e1 !important;
  box-shadow: 0 16px 38px -6px rgba(15, 23, 42, 0.2), 0 4px 12px rgba(15, 23, 42, 0.08) !important;
}

.el-popper.bill-category-popover.el-zoom-in-top-enter-active,
.el-popper.bill-category-popover.el-zoom-in-top-leave-active {
  transition-duration: 0.08s !important;
}

.el-popper.bill-category-popover .el-popper__arrow::before {
  background: #ffffff !important;
  background-color: #ffffff !important;
  border-color: #cbd5e1 !important;
}

html.dark .el-popover.el-popper.bill-category-popover,
html.dark .el-popper.is-light.bill-category-popover {
  --el-popover-bg-color: #111b2e !important;
  --el-bg-color-overlay: #111b2e !important;
  --el-fill-color-blank: #111b2e !important;
  background: #111b2e !important;
  background-color: #111b2e !important;
  border-color: rgba(148, 163, 184, 0.28) !important;
  box-shadow: 0 18px 42px rgba(2, 6, 23, 0.78) !important;
}

html.dark .el-popper.bill-category-popover .el-popper__arrow::before {
  background: #111b2e !important;
  background-color: #111b2e !important;
  border-color: rgba(148, 163, 184, 0.28) !important;
}

.bill-category-popover .category-popover-panel {
  background-color: #ffffff;
  border-radius: 8px;
}

html.dark .bill-category-popover .category-popover-panel {
  background-color: #111b2e;
}

.bill-category-popover .category-popover-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 9px;
  margin-bottom: 10px;
  border-bottom: 1px solid var(--border-subtle, rgba(15, 23, 42, 0.08));
}

.bill-category-popover .popover-title {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--text-sub, #64748b);
}

.bill-category-popover .popover-clear-btn {
  border: none;
  background: transparent;
  padding: 2px 6px;
  border-radius: 5px;
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-color-primary, #1677ff);
  cursor: pointer;
}

.bill-category-popover .popover-clear-btn:hover {
  background: rgba(var(--theme-rgb, 37, 99, 235), 0.1);
}

.bill-category-popover .category-columns-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.bill-category-popover .category-col.is-income-col {
  padding-left: 12px;
  border-left: 1px solid var(--border-subtle, rgba(15, 23, 42, 0.08));
}

.bill-category-popover .category-col-heading {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--text-regular, #334155);
  margin-bottom: 8px;
}

.bill-category-popover .col-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.bill-category-popover .category-col-heading.is-expense .col-dot {
  background: #f97316;
}

.bill-category-popover .category-col-heading.is-income .col-dot {
  background: #10b981;
}

.bill-category-popover .category-pill-list {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.bill-category-popover .category-pill-btn {
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  border-radius: 7px;
  transition: transform 0.14s ease, box-shadow 0.14s ease;
}

.bill-category-popover .category-pill-btn:hover {
  transform: translateY(-1px);
}

.bill-category-popover .category-pill-btn:hover .cat-pill {
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.09);
}

.bill-category-popover .category-pill-btn.is-selected .cat-pill {
  box-shadow: 0 0 0 1.5px var(--theme-primary, #1677ff);
}

.bill-category-popover .category-empty-tip {
  font-size: 12px;
  color: var(--text-muted, #94a3b8);
}

/* 双日历弹出框暗色头部与快捷键微调 */
html.dark .bill-daterange-popper .el-picker-panel__icon-btn {
  color: #cbd5e1;
}

html.dark .bill-daterange-popper .el-picker-panel__icon-btn:hover {
  color: var(--theme-light, #60a5fa);
}

@media (max-width: 600px) {
  .bill-modal-dialog .bill-detail-kv-grid,
  .bill-modal-dialog .bill-editor-form-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 10px;
  }

  .bill-modal-dialog .bill-detail-span-2,
  .bill-modal-dialog .bill-form-span-2 {
    grid-column: span 1;
  }

  .bill-modal-dialog .bill-detail-footer {
    flex-wrap: wrap;
  }

  .bill-modal-dialog .bill-detail-footer-right {
    margin-left: auto;
  }

  .bill-category-popover {
    max-width: calc(100vw - 24px) !important;
  }

  .bill-category-popover .category-columns-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .bill-category-popover .category-col.is-income-col {
    padding-left: 0;
    padding-top: 10px;
    border-left: none;
    border-top: 1px solid var(--border-subtle, rgba(15, 23, 42, 0.08));
  }
}
</style>
