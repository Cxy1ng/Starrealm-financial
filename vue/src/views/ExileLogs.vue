<template>
  <div class="gov-page-wrap">
    <el-card>
      <div class="table-search-row exile-toolbar">
        <el-input
          v-model="filters.keyword"
          class="search-input"
          placeholder="搜索摘要 / 理由 / 操作人 / 用户名"
          clearable
          :prefix-icon="Search"
          @keyup.enter="load(1)"
          @clear="load(1)"
        />

        <el-select
          v-model="filters.module"
          clearable
          placeholder="全部模块"
          class="exile-filter-select"
          @change="load(1)"
        >
          <el-option label="账单流水" value="BILL" />
          <el-option label="存钱计划" value="PLAN" />
          <el-option label="存钱明细" value="PLAN_DETAIL" />
          <el-option label="理财博客" value="BLOG" />
          <el-option v-if="isAdmin" label="普通用户" value="USER" />
          <el-option v-if="isAdmin" label="管理员" value="ADMIN" />
        </el-select>

        <el-select
          v-model="filters.rollbackStatus"
          clearable
          placeholder="全部状态"
          class="exile-filter-select"
          @change="load(1)"
        >
          <el-option label="生效中 / 冷静期" value="NONE" />
          <el-option label="已撤回 / 已回滚" value="ROLLED_BACK" />
          <el-option label="已物理清理" value="EXPIRED_PURGED" />
        </el-select>

        <el-button type="primary" :icon="Search" @click="load(1)">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="resetFilters">重置</el-button>

        <el-button
          v-if="isSuperAdmin"
          type="warning"
          :disabled="selectedIds.length === 0"
          @click="handleBatchRollback"
        >
          批量冷静期回滚（{{ selectedIds.length }}）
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
        <div v-if="!tableData.length" class="gov-empty-inline">暂无符合条件的「陶片放逐」审计记录</div>
        <div v-for="row in tableData" :key="row.id" class="mobile-exile-card">
          <div class="mobile-exile-head">
            <div class="mobile-exile-tags">
              <el-checkbox
                v-if="isSuperAdmin"
                :model-value="selectedIds.includes(row.id)"
                :disabled="!canRollbackRow(row)"
                @change="(checked) => toggleMobileExileRow(row.id, checked)"
              />
              <el-tag size="small" effect="plain">{{ formatAuditModuleLabel(row.module) }}</el-tag>
              <el-tag size="small" :type="getActionTagType(row.action)" effect="light">
                {{ formatAuditActionLabel(row.action) }}
              </el-tag>
            </div>
            <el-tag :type="getStatusTagType(row.rollbackStatus)" size="small">
              {{ formatRollbackStatusLabel(row.rollbackStatus) }}
            </el-tag>
          </div>
          <div class="mobile-exile-summary">{{ row.summary || '-' }}</div>
          <div v-if="row.reason" class="mobile-exile-reason">理由：{{ row.reason }}</div>
          <div class="mobile-exile-meta num-font">
            <span>{{ formatTime(row.createTime) }}</span>
            <span>操作人：{{ row.operatorName || 'system' }}</span>
            <span v-if="isAdmin && row.targetUserName">账户：{{ row.targetUserName }}</span>
          </div>
          <div class="mobile-exile-actions">
            <el-button
              v-if="canRollbackRow(row)"
              link
              type="warning"
              @click="handleSingleRollback(row)"
            >
              {{ isSuperAdmin ? '回滚' : '撤回' }}
            </el-button>
            <el-button
              v-if="row.beforeSnapshot || row.afterSnapshot"
              link
              type="primary"
              @click="openSnapshot(row)"
            >
              快照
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
          <div class="gov-empty-inline">暂无符合条件的「陶片放逐」审计记录</div>
        </template>

        <el-table-column
          v-if="isSuperAdmin"
          type="selection"
          width="46"
          align="center"
          :selectable="(row) => canRollbackRow(row)"
        />
        <el-table-column prop="id" label="ID" width="68" align="center" class-name="num-font" />
        <el-table-column label="操作时间" width="160" class-name="num-font">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="模块" width="98" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ formatAuditModuleLabel(row.module) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="动作" width="105" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="getActionTagType(row.action)" effect="light">
              {{ formatAuditActionLabel(row.action) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="变更摘要" min-width="210" show-overflow-tooltip />
        <el-table-column prop="reason" label="操作理由" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.reason || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="130" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.operatorName || 'system' }}
          </template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="影响账户" width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.targetUserName || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="isAdmin" prop="clientIp" label="来源 IP" width="125" class-name="num-font" show-overflow-tooltip />
        <el-table-column label="冷静期状态" width="130" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusTagType(row.rollbackStatus)" size="small">
              {{ formatRollbackStatusLabel(row.rollbackStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <div class="table-action-group">
              <el-button
                v-if="canRollbackRow(row)"
                link
                type="warning"
                @click="handleSingleRollback(row)"
              >
                {{ isSuperAdmin ? '回滚' : '撤回' }}
              </el-button>
              <el-button
                v-if="row.beforeSnapshot || row.afterSnapshot"
                link
                type="primary"
                @click="openSnapshot(row)"
              >
                快照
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
      title="变更前后数据快照"
      width="min(calc(680px * var(--app-font-scale, 1)), 92vw)"
      append-to-body
      destroy-on-close
    >
      <div class="snapshot-grid">
        <div class="snapshot-box" v-if="snapshotBefore">
          <div class="snapshot-title">变更前快照</div>
          <pre class="snapshot-pre">{{ snapshotBefore }}</pre>
        </div>
        <div class="snapshot-box" v-if="snapshotAfter">
          <div class="snapshot-title">变更后快照</div>
          <pre class="snapshot-pre">{{ snapshotAfter }}</pre>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import {
  canClientShowRollback,
  formatAuditActionLabel,
  formatAuditModuleLabel,
  formatRollbackStatusLabel,
} from '@/utils/governance.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'

const currentUser = ref(getStoredLoginUser())
const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()
const perm = computed(() => Number(currentUser.value?.perm || 0))
const isAdmin = computed(() => perm.value >= 10)
const isSuperAdmin = computed(() => perm.value === 15)

const bannerText = computed(() => {
  if (isSuperAdmin.value) {
    return '超级管理员全站审计台账：支持在 30 天冷静期内对可逆操作执行单项或批量无损回滚。'
  }
  if (isAdmin.value) {
    return '管理员只读审计台账：可查看全站操作留痕与理由；回滚与抹除仅限超级管理员操作。'
  }
  return '仅展示您的个人账务操作记录：本人自助操作支持在 5 分钟内撤回，管理员操作仅支持查看详情。'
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

const formatTime = (t) => (t ? dayjs(t).format('YYYY-MM-DD HH:mm:ss') : '-')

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
      ElMessage.error(res.msg || '加载审计日志失败')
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
  const title = isSuperAdmin.value ? '确认执行冷静期回滚' : '确认撤回操作'
  const msg = isSuperAdmin.value
    ? `确认将操作「${row.summary}」无损回滚至变更前状态吗？`
    : `确认在 5 分钟误操作窗口内撤回「${row.summary}」吗？`
  ElMessageBox.confirm(msg, title, {
    confirmButtonText: isSuperAdmin.value ? '确认回滚' : '确认撤回',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(async () => {
      const res = await request.post(`/audit-logs/${row.id}/rollback`)
      if (res.code === 200) {
        ElMessage.success(isSuperAdmin.value ? '冷静期回滚成功' : '已撤回该操作')
        window.dispatchEvent(new CustomEvent('sr-notifications-refresh'))
        load()
      } else {
        ElMessage.error(res.msg || '回滚失败')
      }
    })
    .catch(() => {})
}

const handleBatchRollback = () => {
  if (!selectedIds.value.length) return
  ElMessageBox.confirm(`确认批量回滚选中的 ${selectedIds.value.length} 条冷静期操作记录吗？`, '批量回滚确认', {
    confirmButtonText: '确认批量回滚',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(async () => {
      const res = await request.post('/audit-logs/rollback/batch', selectedIds.value)
      if (res.code === 200) {
        const { successCount = 0, skippedCount = 0 } = res.data || {}
        ElMessage.success(`批量回滚完成：成功 ${successCount} 条` + (skippedCount ? `，跳过 ${skippedCount} 条` : ''))
        selectedIds.value = []
        window.dispatchEvent(new CustomEvent('sr-notifications-refresh'))
        load()
      } else {
        ElMessage.error(res.msg || '批量回滚失败')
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
  if (action === 'DELETE' || action === 'BATCH_DELETE' || action === 'BAN') return 'danger'
  if (action === 'HIDE' || action === 'ROLLBACK' || action === 'AI_BAN') return 'warning'
  if (action === 'RESTORE' || action === 'UNBAN' || action === 'REPUBLISH') return 'success'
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
