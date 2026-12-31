<template>
  <div class="gov-page-wrap">
    <el-card>
      <div class="table-search-row gov-filter-row">
        <el-select
          v-model="filters.isRead"
          clearable
          :placeholder="t('notifications.readAllPh')"
          class="notif-filter-select"
          @change="load(1)"
        >
          <el-option :label="t('notifications.unreadOnly')" :value="0" />
          <el-option :label="t('notifications.readOnly')" :value="1" />
        </el-select>

        <el-select
          v-model="filters.module"
          clearable
          :placeholder="t('notifications.moduleAllPh')"
          class="notif-filter-select"
          @change="load(1)"
        >
          <el-option :label="formatAuditModuleLabel('BILL', currentLocaleRef)" value="BILL" />
          <el-option :label="formatAuditModuleLabel('PLAN', currentLocaleRef)" value="PLAN" />
          <el-option :label="formatAuditModuleLabel('BLOG', currentLocaleRef)" value="BLOG" />
          <el-option :label="formatAuditModuleLabel('USER', currentLocaleRef)" value="USER" />
          <el-option :label="formatAuditModuleLabel('ADMIN', currentLocaleRef)" value="ADMIN" />
        </el-select>

        <el-button type="primary" :icon="Search" @click="load(1)">{{ t('notifications.searchBtn') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="resetFilters">{{ t('notifications.resetBtn') }}</el-button>

        <div class="gov-filter-spacer"></div>

        <el-button type="success" plain :disabled="unreadCount === 0" @click="markAllRead">
          {{ t('notifications.markAllReadBtn') }}
        </el-button>
        <el-button type="danger" plain @click="clearRead">
          {{ t('notifications.clearReadBtn') }}
        </el-button>
      </div>
    </el-card>

    <el-card style="margin-top: 10px" class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="5" :columns="4" />
      <template v-else-if="list.length">
        <div class="notif-list">
          <div
            v-for="item in list"
            :key="item.id"
            class="notif-card"
            :class="{ 'is-unread': item.isRead !== 1 }"
          >
            <div class="notif-card-head">
              <div class="notif-title-line">
                <span v-if="item.isRead !== 1" class="notif-unread-dot" :aria-label="t('notifications.unreadAria')"></span>
                <el-tag size="small" :type="getModuleTagType(item.module)" effect="light">
                  {{ formatAuditModuleLabel(item.module, currentLocaleRef) }}
                </el-tag>
                <el-tag size="small" type="info" effect="plain">
                  {{ formatAuditActionLabel(item.action, currentLocaleRef) }}
                </el-tag>
                <span class="notif-title">{{ item.title }}</span>
              </div>
              <span class="notif-time num-font">{{ formatTime(item.createTime) }}</span>
            </div>

            <div class="notif-content">{{ item.content || '-' }}</div>

            <div v-if="item.reason" class="notif-reason-box">
              {{ t('notifications.reasonPrefix', { reason: item.reason }) }}
            </div>

            <div class="notif-card-foot">
              <span class="notif-sender">
                {{ t('notifications.fromPrefix', { name: item.senderName || formatSenderRole('SYSTEM') }) }}
                <template v-if="item.senderRole"> ({{ formatSenderRole(item.senderRole) }})</template>
              </span>

              <div class="notif-actions">
                <el-button
                  v-if="item.action === 'HIDE' || item.action === 'REPUBLISH'"
                  link
                  type="primary"
                  @click="router.push('/main/black-room')"
                >
                  {{ t('notifications.goBlackRoom') }}
                </el-button>
                <el-button
                  v-else-if="item.action === 'DELETE' || item.action === 'BATCH_DELETE' || item.action === 'ROLLBACK'"
                  link
                  type="primary"
                  @click="router.push('/main/exile-logs')"
                >
                  {{ t('notifications.goExileLogs') }}
                </el-button>
                <el-button
                  v-else-if="item.module === 'BILL'"
                  link
                  type="primary"
                  @click="router.push('/main/bill')"
                >
                  {{ t('notifications.goBills') }}
                </el-button>
                <el-button
                  v-if="item.isRead !== 1"
                  link
                  type="success"
                  @click="markOneRead(item)"
                >
                  {{ t('notifications.markReadBtn') }}
                </el-button>
                <el-button link type="danger" @click="deleteOne(item.id)">
                  {{ t('notifications.deleteBtn') }}
                </el-button>
              </div>
            </div>
          </div>
        </div>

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

      <div v-else class="gov-empty">
        <div class="gov-empty-title">{{ t('notifications.emptyTitle') }}</div>
        <div class="gov-empty-sub">{{ t('notifications.emptySub') }}</div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request.js'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import { formatLocalizedDate } from '@/utils/localePrefs.js'
import { formatAuditModuleLabel, formatAuditActionLabel } from '@/utils/governance.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'

const { t } = useI18n()
const router = useRouter()
const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()
const list = ref([])
const total = ref(0)
const unreadCount = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)

const filters = reactive({
  isRead: null,
  module: '',
})

const emitSummaryRefresh = () => {
  window.dispatchEvent(new CustomEvent('sr-notifications-refresh'))
}

const load = async (targetPage) => {
  if (typeof targetPage === 'number') {
    pageNum.value = targetPage
  }
  const seq = beginLoad()
  try {
    const [pageRes, summaryRes] = await Promise.all([
      request.get('/notifications', {
        params: {
          pageNum: pageNum.value,
          pageSize: pageSize.value,
          isRead: filters.isRead,
          module: filters.module || undefined,
        },
      }),
      request.get('/notifications/summary'),
    ])
    if (pageRes.code === 200) {
      list.value = pageRes.data?.list || []
      total.value = pageRes.data?.total || 0
    } else {
      ElMessage.error(pageRes.msg || t('notifications.loadFailed'))
    }
    if (summaryRes.code === 200) {
      unreadCount.value = summaryRes.data?.unreadCount || 0
    }
  } finally {
    endLoad(seq)
  }
}

const resetFilters = () => {
  filters.isRead = null
  filters.module = ''
  load(1)
}

const markOneRead = async (item) => {
  const res = await request.put(`/notifications/${item.id}/read`)
  if (res.code === 200) {
    item.isRead = 1
    unreadCount.value = Math.max(0, unreadCount.value - 1)
    emitSummaryRefresh()
    if (filters.isRead === 0) {
      load()
    }
  } else {
    ElMessage.error(res.msg || t('notifications.opFailed'))
  }
}

const markAllRead = async () => {
  const res = await request.put('/notifications/read-all')
  if (res.code === 200) {
    ElMessage.success(t('notifications.markAllSuccess'))
    emitSummaryRefresh()
    load()
  } else {
    ElMessage.error(res.msg || t('notifications.opFailed'))
  }
}

const deleteOne = async (id) => {
  const res = await request.delete(`/notifications/${id}`)
  if (res.code === 200) {
    ElMessage.success(t('notifications.delSuccess'))
    emitSummaryRefresh()
    load()
  } else {
    ElMessage.error(res.msg || t('notifications.delFailed'))
  }
}

const clearRead = () => {
  ElMessageBox.confirm(t('notifications.clearConfirmMsg'), t('notifications.clearConfirmTitle'), {
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel'),
    type: 'warning',
  })
    .then(async () => {
      const res = await request.delete('/notifications/read')
      if (res.code === 200) {
        ElMessage.success(t('notifications.clearSuccess'))
        emitSummaryRefresh()
        load(1)
      } else {
        ElMessage.error(res.msg || t('notifications.clearFailed'))
      }
    })
    .catch(() => {})
}

const formatTime = (tVal) => (tVal ? formatLocalizedDate(tVal, { ...localePrefsRef.value, withTime: true }) : '-')

const formatSenderRole = (role) => {
  if (role === 'SUPER_ADMIN') return t('notifications.roles.SUPER_ADMIN')
  if (role === 'ADMIN') return t('notifications.roles.ADMIN')
  if (role === 'USER') return t('notifications.roles.USER')
  return t('notifications.roles.SYSTEM')
}

const getModuleTagType = (module) => {
  if (module === 'USER' || module === 'ADMIN') return 'danger'
  if (module === 'PLAN' || module === 'BLOG') return 'warning'
  return 'primary'
}

onMounted(() => load(1))
</script>

<style scoped>
.gov-filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.gov-filter-spacer {
  flex: 1;
}
.notif-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.notif-card {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--el-border-color-light);
  background: var(--el-fill-color-blank);
  transition: border-color 0.2s ease, background-color 0.2s ease;
}
.notif-card.is-unread {
  border-color: rgba(var(--theme-rgb), 0.4);
  background: rgba(var(--theme-rgb), 0.04);
}
.notif-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.notif-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.notif-unread-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #ef4444;
  flex-shrink: 0;
}
.notif-title {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}
.notif-time {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.notif-content {
  margin-top: 8px;
  font-size: 13.5px;
  line-height: 1.55;
  color: var(--el-text-color-regular);
}
.notif-reason-box {
  margin-top: 8px;
  padding: 7px 11px;
  border-radius: 8px;
  background: var(--el-fill-color-light);
  font-size: 12.5px;
  color: var(--el-text-color-primary);
  border-left: 3px solid var(--el-color-warning);
}
.notif-card-foot {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.notif-sender {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.notif-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.gov-pagination {
  margin-top: 16px;
}
.gov-empty {
  padding: 46px 16px;
  text-align: center;
}
.gov-empty-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}
.gov-empty-sub {
  margin-top: 6px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.notif-filter-select {
  width: 156px;
}
@media (max-width: 640px) {
  .gov-filter-spacer {
    display: none;
  }
  .notif-card {
    padding: 12px;
  }
}
</style>
