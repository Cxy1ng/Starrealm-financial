<template>
  <div class="gov-page-wrap">
    <el-card>
      <div class="table-search-row gov-filter-row">
        <el-select
          v-model="filters.isRead"
          clearable
          placeholder="全部阅读状态"
          class="notif-filter-select"
          @change="load(1)"
        >
          <el-option label="仅看未读" :value="0" />
          <el-option label="仅看已读" :value="1" />
        </el-select>

        <el-select
          v-model="filters.module"
          clearable
          placeholder="全部业务模块"
          class="notif-filter-select"
          @change="load(1)"
        >
          <el-option label="账单流水" value="BILL" />
          <el-option label="存钱计划" value="PLAN" />
          <el-option label="理财博客" value="BLOG" />
          <el-option label="普通用户" value="USER" />
          <el-option label="管理员" value="ADMIN" />
        </el-select>

        <el-button type="primary" :icon="Search" @click="load(1)">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="resetFilters">重置</el-button>

        <div class="gov-filter-spacer"></div>

        <el-button type="success" plain :disabled="unreadCount === 0" @click="markAllRead">
          全部标为已读
        </el-button>
        <el-button type="danger" plain @click="clearRead">
          清空已读消息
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
                <span v-if="item.isRead !== 1" class="notif-unread-dot" aria-label="未读"></span>
                <el-tag size="small" :type="getModuleTagType(item.module)" effect="light">
                  {{ formatAuditModuleLabel(item.module) }}
                </el-tag>
                <el-tag size="small" type="info" effect="plain">
                  {{ formatAuditActionLabel(item.action) }}
                </el-tag>
                <span class="notif-title">{{ item.title }}</span>
              </div>
              <span class="notif-time num-font">{{ formatTime(item.createTime) }}</span>
            </div>

            <div class="notif-content">{{ item.content || '-' }}</div>

            <div v-if="item.reason" class="notif-reason-box">
              操作理由：{{ item.reason }}
            </div>

            <div class="notif-card-foot">
              <span class="notif-sender">
                来自：{{ item.senderName || '系统' }}
                <template v-if="item.senderRole">（{{ formatSenderRole(item.senderRole) }}）</template>
              </span>

              <div class="notif-actions">
                <el-button
                  v-if="item.action === 'HIDE' || item.action === 'REPUBLISH'"
                  link
                  type="primary"
                  @click="router.push('/main/black-room')"
                >
                  前往小黑屋
                </el-button>
                <el-button
                  v-else-if="item.action === 'DELETE' || item.action === 'BATCH_DELETE' || item.action === 'ROLLBACK'"
                  link
                  type="primary"
                  @click="router.push('/main/exile-logs')"
                >
                  查看陶片放逐
                </el-button>
                <el-button
                  v-else-if="item.module === 'BILL'"
                  link
                  type="primary"
                  @click="router.push('/main/bill')"
                >
                  查看账单
                </el-button>
                <el-button
                  v-if="item.isRead !== 1"
                  link
                  type="success"
                  @click="markOneRead(item)"
                >
                  标为已读
                </el-button>
                <el-button link type="danger" @click="deleteOne(item.id)">
                  删除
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
        <div class="gov-empty-title">暂无站内消息通知</div>
        <div class="gov-empty-sub">当管理员或系统对您名下记录执行代管、隐藏、删除、回滚或安全审核时，通知将实时送达此处。</div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import request from '@/utils/request.js'
import { formatAuditModuleLabel, formatAuditActionLabel } from '@/utils/governance.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'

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
      ElMessage.error(pageRes.msg || '加载消息列表失败')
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
    ElMessage.error(res.msg || '操作失败')
  }
}

const markAllRead = async () => {
  const res = await request.put('/notifications/read-all')
  if (res.code === 200) {
    ElMessage.success('已全部标记为已读')
    emitSummaryRefresh()
    load()
  } else {
    ElMessage.error(res.msg || '操作失败')
  }
}

const deleteOne = async (id) => {
  const res = await request.delete(`/notifications/${id}`)
  if (res.code === 200) {
    ElMessage.success('已删除通知')
    emitSummaryRefresh()
    load()
  } else {
    ElMessage.error(res.msg || '删除失败')
  }
}

const clearRead = () => {
  ElMessageBox.confirm('确定清空所有已读消息记录吗？', '清空确认', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(async () => {
      const res = await request.delete('/notifications/read')
      if (res.code === 200) {
        ElMessage.success('已清空已读消息')
        emitSummaryRefresh()
        load(1)
      } else {
        ElMessage.error(res.msg || '清空失败')
      }
    })
    .catch(() => {})
}

const formatTime = (t) => (t ? dayjs(t).format('YYYY-MM-DD HH:mm:ss') : '-')

const formatSenderRole = (role) => {
  if (role === 'SUPER_ADMIN') return '超级管理员'
  if (role === 'ADMIN') return '管理员'
  if (role === 'USER') return '用户'
  return '系统'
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
