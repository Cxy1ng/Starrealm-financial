<template>
  <div class="gov-page-wrap">
    <el-card>
      <div class="table-search-row exile-toolbar">
        <el-input
          v-model="filters.keyword"
          class="search-input"
          :placeholder="t('gov.exile.searchPh')"
          clearable
          :prefix-icon="Search"
          @keyup.enter="load(1)"
          @clear="load(1)"
        />

        <el-select
          v-model="filters.module"
          clearable
          :placeholder="t('gov.exile.moduleAllPh')"
          class="exile-filter-select"
          @change="load(1)"
        >
          <el-option :label="formatAuditModuleLabel('BILL', currentLocaleRef)" value="BILL" />
          <el-option :label="formatAuditModuleLabel('PLAN', currentLocaleRef)" value="PLAN" />
          <el-option :label="formatAuditModuleLabel('PLAN_DETAIL', currentLocaleRef)" value="PLAN_DETAIL" />
          <el-option :label="formatAuditModuleLabel('BLOG', currentLocaleRef)" value="BLOG" />
          <el-option :label="formatAuditModuleLabel('AUTH', currentLocaleRef)" value="AUTH" />
          <el-option v-if="isAdmin" :label="formatAuditModuleLabel('USER', currentLocaleRef)" value="USER" />
          <el-option v-if="isAdmin" :label="formatAuditModuleLabel('ADMIN', currentLocaleRef)" value="ADMIN" />
        </el-select>

        <el-select
          v-model="filters.rollbackStatus"
          clearable
          :placeholder="t('gov.exile.statusAllPh')"
          class="exile-filter-select"
          @change="load(1)"
        >
          <el-option :label="t('gov.exile.statusNone')" value="NONE" />
          <el-option :label="t('gov.exile.statusRolledBack')" value="ROLLED_BACK" />
          <el-option :label="t('gov.exile.statusPurged')" value="EXPIRED_PURGED" />
        </el-select>

        <el-button type="primary" :icon="Search" @click="load(1)">{{ t('gov.exile.searchBtn') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="resetFilters">{{ t('gov.exile.resetBtn') }}</el-button>

        <el-button
          v-if="isSuperAdmin"
          type="warning"
          :disabled="selectedIds.length === 0"
          @click="handleBatchRollback"
        >
          {{ t('gov.exile.batchRollbackBtn', { count: selectedIds.length }) }}
        </el-button>
      </div>
    </el-card>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      style="margin-top: 10px"
      :title="bannerText"
    />

    <el-card style="margin-top: 10px" class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="8" :columns="7" />
      <template v-else>
      <div v-if="isMobileExile" class="mobile-exile-list">
        <div v-if="!tableData.length" class="gov-empty-inline">{{ t('gov.exile.emptyText') }}</div>
        <div v-for="row in tableData" :key="row.id" class="mobile-exile-card">
          <div class="mobile-exile-head">
            <div class="mobile-exile-tags">
              <el-checkbox
                v-if="isSuperAdmin"
                :model-value="selectedIds.includes(row.id)"
                :disabled="!canRollbackRow(row)"
                @change="(checked) => toggleMobileExileRow(row.id, checked)"
              />
              <el-tag size="small" effect="plain">{{ formatAuditModuleLabel(row.module, currentLocaleRef) }}</el-tag>
              <el-tag size="small" :type="getActionTagType(row.action)" effect="light">
                {{ formatAuditActionLabel(row.action, currentLocaleRef) }}
              </el-tag>
            </div>
            <el-tag :type="getStatusTagType(row.rollbackStatus)" size="small">
              {{ formatRollbackStatusLabel(row.rollbackStatus, currentLocaleRef) }}
            </el-tag>
          </div>
          <div class="mobile-exile-summary">{{ row.summary || '-' }}</div>
          <div v-if="row.reason" class="mobile-exile-reason">{{ t('gov.exile.reasonPrefix', { reason: row.reason }) }}</div>
          <div class="mobile-exile-meta num-font">
            <span>{{ formatTime(row.createTime) }}</span>
            <span>{{ t('gov.exile.operatorPrefix', { name: row.operatorName || 'system' }) }}</span>
            <span v-if="isAdmin && row.targetUserName">{{ t('gov.exile.targetAccountPrefix', { name: row.targetUserName }) }}</span>
          </div>
          <div class="mobile-exile-actions">
            <el-button
              v-if="canRollbackRow(row)"
              link
              type="warning"
              @click="handleSingleRollback(row)"
            >
              {{ isSuperAdmin ? t('gov.exile.rollbackBtn') : t('gov.exile.revokeBtn') }}
            </el-button>
            <el-button
              v-if="row.beforeSnapshot || row.afterSnapshot"
              link
              type="primary"
              @click="openSnapshot(row)"
            >
              {{ t('gov.exile.snapshotBtn') }}
            </el-button>
          </div>
        </div>
      </div>

      <el-table
        v-else
        :data="tableData"
        border
        style="width: 100%"
        @selection-change="handleSelectionChange"
      >
        <template #empty>
          <div class="gov-empty-inline">{{ t('gov.exile.emptyText') }}</div>
        </template>

        <el-table-column
          v-if="isSuperAdmin"
          type="selection"
          width="46"
          align="center"
          :selectable="(row) => canRollbackRow(row)"
        />
        <el-table-column prop="id" :label="t('gov.exile.colId')" width="68" align="center" class-name="num-font" />
        <el-table-column :label="t('gov.exile.colTime')" width="175" class-name="num-font">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column :label="t('gov.exile.colModule')" min-width="115" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ formatAuditModuleLabel(row.module, currentLocaleRef) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('gov.exile.colAction')" min-width="140" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="getActionTagType(row.action)" effect="light">
              {{ formatAuditActionLabel(row.action, currentLocaleRef) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="summary" :label="t('gov.exile.colSummary')" min-width="210" show-overflow-tooltip />
        <el-table-column prop="reason" :label="t('gov.exile.colReason')" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.reason || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('gov.exile.colOperator')" min-width="135" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.operatorName || 'system' }}
          </template>
        </el-table-column>
        <el-table-column v-if="isAdmin" :label="t('gov.exile.colTargetUser')" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.targetUserName || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="isAdmin" prop="clientIp" :label="t('gov.exile.colClientIp')" width="125" class-name="num-font" show-overflow-tooltip />
        <el-table-column :label="t('gov.exile.colStatus')" min-width="155" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusTagType(row.rollbackStatus)" size="small">
              {{ formatRollbackStatusLabel(row.rollbackStatus, currentLocaleRef) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('gov.exile.colActions')" width="160" align="center" fixed="right">
          <template #default="{ row }">
            <div class="table-action-group">
              <el-button
                v-if="canRollbackRow(row)"
                link
                type="warning"
                @click="handleSingleRollback(row)"
              >
                {{ isSuperAdmin ? t('gov.exile.rollbackBtn') : t('gov.exile.revokeBtn') }}
              </el-button>
              <el-button
                v-if="row.beforeSnapshot || row.afterSnapshot"
                link
                type="primary"
                @click="openSnapshot(row)"
              >
                {{ t('gov.exile.snapshotBtn') }}
              </el-button>
              <span v-if="!canRollbackRow(row) && !row.beforeSnapshot && !row.afterSnapshot" class="text-muted">-</span>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="gov-pagination">
        <el-pagination
          @current-change="load"
          @size-change="load"
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
        />
      </div>
      </template>
    </el-card>

    <!-- 快照详情弹窗 -->
    <el-dialog
      v-model="snapshotVisible"
      :title="t('gov.exile.snapshotDialogTitle')"
      width="min(calc(680px * var(--app-font-scale, 1)), 92vw)"
      append-to-body
      destroy-on-close
    >
      <div class="snapshot-grid">
        <div class="snapshot-box" v-if="snapshotBefore">
          <div class="snapshot-title">{{ t('gov.exile.snapshotBeforeTitle') }}</div>
          <pre class="snapshot-pre">{{ snapshotBefore }}</pre>
        </div>
        <div class="snapshot-box" v-if="snapshotAfter">
          <div class="snapshot-title">{{ t('gov.exile.snapshotAfterTitle') }}</div>
          <pre class="snapshot-pre">{{ snapshotAfter }}</pre>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import { formatLocalizedDate } from '@/utils/localePrefs.js'
import {
  canClientShowRollback,
  formatAuditActionLabel,
  formatAuditModuleLabel,
  formatRollbackStatusLabel,
} from '@/utils/governance.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'

const { t } = useI18n()
const currentUser = ref(getStoredLoginUser())
const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()
const perm = computed(() => Number(currentUser.value?.perm || 0))
const isAdmin = computed(() => perm.value >= 10)
const isSuperAdmin = computed(() => perm.value === 15)

const bannerText = computed(() => {
  if (isSuperAdmin.value) {
    return t('gov.exile.superBanner')
  }
  if (isAdmin.value) {
    return t('gov.exile.adminBanner')
  }
  return t('gov.exile.userBanner')
})

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const selectedIds = ref([])

const exileMobileMedia =
  typeof window !== 'undefined' && typeof window.matchMedia === 'function'
    ? window.matchMedia('(max-width: 720px)')
    : null
const isMobileExile = ref(Boolean(exileMobileMedia?.matches))

const handleExileMediaChange = (event) => {
  isMobileExile.value = Boolean(event?.matches)
}

const toggleMobileExileRow = (id, checked) => {
  if (!id) return
  if (checked && !selectedIds.value.includes(id)) {
    selectedIds.value = [...selectedIds.value, id]
  } else if (!checked) {
    selectedIds.value = selectedIds.value.filter((item) => item !== id)
  }
}

const filters = reactive({
  keyword: '',
  module: '',
  rollbackStatus: '',
})

const snapshotVisible = ref(false)
const snapshotBefore = ref('')
const snapshotAfter = ref('')

const formatTime = (tVal) => (tVal ? formatLocalizedDate(tVal, { ...localePrefsRef.value, withTime: true }) : '-')

const canRollbackRow = (row) => canClientShowRollback(row, currentUser.value)

const load = async (targetPage) => {
  if (typeof targetPage === 'number') pageNum.value = targetPage
  const seq = beginLoad()
  try {
    const res = await request.get('/audit-logs', {
      params: {
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        keyword: filters.keyword || undefined,
        module: filters.module || undefined,
        rollbackStatus: filters.rollbackStatus || undefined,
      },
    })
    if (res.code === 200) {
      tableData.value = res.data?.list || []
      total.value = res.data?.total || 0
      selectedIds.value = []
    } else {
      ElMessage.error(res.msg || t('gov.exile.loadFailed'))
    }
  } finally {
    endLoad(seq)
  }
}

const resetFilters = () => {
  filters.keyword = ''
  filters.module = ''
  filters.rollbackStatus = ''
  load(1)
}

const handleSelectionChange = (rows) => {
  selectedIds.value = rows.map((r) => r.id)
}

const handleSingleRollback = (row) => {
  const title = isSuperAdmin.value ? t('gov.exile.superRollbackTitle') : t('gov.exile.userRevokeTitle')
  const msg = isSuperAdmin.value
    ? t('gov.exile.superRollbackMsg', { summary: row.summary })
    : t('gov.exile.userRevokeMsg', { summary: row.summary })
  ElMessageBox.confirm(msg, title, {
    confirmButtonText: isSuperAdmin.value ? t('gov.exile.superRollbackConfirm') : t('gov.exile.userRevokeConfirm'),
    cancelButtonText: t('common.cancel'),
    type: 'warning',
  })
    .then(async () => {
      const res = await request.post(`/audit-logs/${row.id}/rollback`)
      if (res.code === 200) {
        ElMessage.success(isSuperAdmin.value ? t('gov.exile.superRollbackSuccess') : t('gov.exile.userRevokeSuccess'))
        window.dispatchEvent(new CustomEvent('sr-notifications-refresh'))
        load()
      } else {
        ElMessage.error(res.msg || t('gov.exile.rollbackFailed'))
      }
    })
    .catch(() => {})
}

const handleBatchRollback = () => {
  if (!selectedIds.value.length) return
  ElMessageBox.confirm(t('gov.exile.batchRollbackMsg', { count: selectedIds.value.length }), t('gov.exile.batchRollbackTitle'), {
    confirmButtonText: t('gov.exile.batchRollbackConfirm'),
    cancelButtonText: t('common.cancel'),
    type: 'warning',
  })
    .then(async () => {
      const res = await request.post('/audit-logs/rollback/batch', selectedIds.value)
      if (res.code === 200) {
        const { successCount = 0, skippedCount = 0 } = res.data || {}
        ElMessage.success(
          t('gov.exile.batchRollbackDone', { ok: successCount }) +
            (skippedCount ? t('gov.exile.batchRollbackSkipped', { skip: skippedCount }) : '')
        )
        selectedIds.value = []
        window.dispatchEvent(new CustomEvent('sr-notifications-refresh'))
        load()
      } else {
        ElMessage.error(res.msg || t('gov.exile.batchRollbackFailed'))
      }
    })
    .catch(() => {})
}

const formatSnapshotJson = (raw) => {
  if (!raw) return ''
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

const openSnapshot = (row) => {
  snapshotBefore.value = formatSnapshotJson(row.beforeSnapshot)
  snapshotAfter.value = formatSnapshotJson(row.afterSnapshot)
  snapshotVisible.value = true
}

const getActionTagType = (action) => {
  if (
    action === 'DELETE' ||
    action === 'BATCH_DELETE' ||
    action === 'BAN' ||
    action === 'DEREGISTER_PURGED' ||
    action === 'DEREGISTER_REQUEST'
  ) {
    return 'danger'
  }
  if (
    action === 'HIDE' ||
    action === 'ROLLBACK' ||
    action === 'AI_BAN' ||
    action === 'AI_DOWNGRADE' ||
    action === 'DOWNGRADE' ||
    action === 'REVOKE_SESSION' ||
    action === 'REVOKE_OTHER_SESSIONS'
  ) {
    return 'warning'
  }
  if (
    action === 'RESTORE' ||
    action === 'UNBAN' ||
    action === 'AI_UNBAN' ||
    action === 'REPUBLISH' ||
    action === 'DEREGISTER_CANCEL'
  ) {
    return 'success'
  }
  return 'primary'
}

const getStatusTagType = (status) => {
  if (status === 'ROLLED_BACK') return 'warning'
  if (status === 'EXPIRED_PURGED') return 'info'
  return 'success'
}

onMounted(() => {
  exileMobileMedia?.addEventListener('change', handleExileMediaChange)
  load(1)
})

onBeforeUnmount(() => {
  exileMobileMedia?.removeEventListener('change', handleExileMediaChange)
})
</script>

<style scoped>
.exile-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.exile-filter-select {
  width: 145px;
}
.mobile-exile-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.mobile-exile-card {
  padding: 12px 13px;
  border-radius: 10px;
  border: 1px solid var(--el-border-color-light);
  background: var(--el-fill-color-blank);
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.mobile-exile-head,
.mobile-exile-tags {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px;
}
.mobile-exile-summary {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  word-break: break-word;
}
.mobile-exile-reason {
  font-size: 12.5px;
  color: var(--el-text-color-regular);
  background: var(--el-fill-color-light);
  padding: 6px 9px;
  border-radius: 6px;
}
.mobile-exile-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.mobile-exile-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 6px;
  border-top: 1px dashed var(--el-border-color-lighter);
}
.gov-pagination {
  margin-top: 15px;
}
.gov-empty-inline {
  padding: 28px 12px;
  color: var(--el-text-color-secondary);
}
.text-muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.snapshot-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  gap: 12px;
}
.snapshot-box {
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--el-fill-color-light);
}
.snapshot-title {
  font-weight: 700;
  font-size: 13px;
  margin-bottom: 6px;
}
.snapshot-pre {
  margin: 0;
  font-size: 12px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
