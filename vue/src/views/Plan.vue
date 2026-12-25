<template>
  <div class="plan-page-wrap">
    <!-- 顶部检索与新建控制栏 -->
    <el-card class="plan-toolbar-card">
      <div class="table-search-row plan-search-bar">
        <el-input
          v-model="data.name"
          class="search-input"
          placeholder="搜索存钱计划名称"
          clearable
          :prefix-icon="Search"
          @keydown.enter.prevent="handleSearch"
          @clear="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">重置</el-button>
        <el-button
          v-if="data.user.role === 'USER'"
          type="success"
          :icon="Plus"
          class="btn-create-plan"
          @click="handleAdd"
        >
          新建计划
        </el-button>
      </div>
    </el-card>

    <!-- 计划卡片列表 -->
    <el-card style="margin-top: 10px" v-if="data.tableData.length" v-loading="loading">
      <div class="plan-cards-wrap">
        <div class="plan-cards-grid">
        <el-card
          v-for="item in data.tableData"
          :key="item.id"
          class="plan-card"
          shadow="hover"
          @click="router.push('/main/planDetail?planId=' + item.id)"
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
                  <img :src="fallbackCoverSrc" alt="封面加载失败占位图" class="plan-cover-fallback" />
                </template>
              </el-image>
            </div>

            <div class="plan-content">
              <div class="plan-header-row">
                <div class="plan-title" :title="item.name">{{ item.name }}</div>
                <div class="plan-header-meta">
                  <el-tag :type="statusTagType(item.status)" size="small">{{ item.status }}</el-tag>
                  <div class="plan-date num-font" :title="`执行周期 ${item.start || '-'} 至 ${item.end || '-'}`">
                    <el-icon><Calendar /></el-icon>
                    <span>截止 {{ item.end }}</span>
                  </div>
                </div>
              </div>

              <div class="plan-metrics-line num-font">
                <span class="saved-val">已攒 ¥{{ formatMoneyNumber(item.savedAmount || 0) }}</span>
                <span class="metric-sep">/</span>
                <span class="target-val">目标 ¥{{ formatMoneyNumber(item.money || 0) }}</span>
                <span class="detail-count-tag" v-if="item.detailCount > 0">· {{ item.detailCount }} 笔明细</span>
              </div>

              <BossProgressBar
                :percent="getRealPercent(item)"
                :from-percent="animMap[item.id]?.fromPct ?? getRealPercent(item)"
                :animate-trigger="animMap[item.id]?.trigger ?? 0"
              />

              <div class="plan-footer">
                <div class="plan-user-info">
                  <span class="plan-meta-item"><el-icon><User /></el-icon> {{ item.userName }}</span>
                  <span class="plan-meta-item num-font"><el-icon><Calendar /></el-icon> {{ item.date }}</span>
                </div>
                <div class="plan-actions">
                  <el-button
                    v-if="data.user.role === 'USER'"
                    size="small"
                    type="primary"
                    :disabled="isPlanExpired(item)"
                    :title="isPlanExpired(item) ? '该存钱计划已到期' : '从真实账单选取资金入账'"
                    @click.stop="openDepositModal(item)"
                  >
                    {{ isPlanExpired(item) ? '已结束' : '存一笔' }}
                  </el-button>
                  <el-button
                    v-if="data.user.role === 'USER'"
                    size="small"
                    :icon="Edit"
                    link
                    @click.stop="handleEdit(item)"
                  >
                    编辑
                  </el-button>
                  <el-button
                    v-if="data.user.perm >= 10"
                    size="small"
                    type="warning"
                    link
                    :disabled="!canAdminHideItem(item)"
                    :title="canAdminHideItem(item) ? '移入小黑屋等待用户修改' : '已达 2 次整改重发上限，不可再隐藏，请直接删除'"
                    @click.stop="handleHide(item)"
                  >
                    隐藏
                  </el-button>
                  <el-button
                    size="small"
                    :icon="Delete"
                    link
                    type="danger"
                    @click.stop="del(item.id)"
                  >
                    删除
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
    <el-card style="margin-top: 10px" v-else v-loading="loading">
      <el-card class="empty-placeholder-card" shadow="never">
        <div class="empty-card-inner">
          <div class="empty-card-title">暂无存钱计划</div>
          <div class="empty-card-sub">
            {{ data.user.role === 'USER' ? '点击上方「新建计划」创建您的第一个储蓄目标' : '当前没有任何存钱计划记录' }}
          </div>
          <el-button
            v-if="data.user.role === 'USER'"
            type="primary"
            size="small"
            style="margin-top: 8px"
            @click="handleAdd"
          >
            新建存钱计划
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
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Delete, Edit, Plus, Refresh, Search, User } from '@element-plus/icons-vue'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { canAdminHideItem, promptGovernanceReason } from '@/utils/governance.js'
import { formatMoneyNumber } from '@/utils/planMedia.js'
import { getPlanCoverFallbackSrc, resolvePlanCoverSrc } from '@/utils/planMediaAssets.js'
import BossProgressBar from '@/components/BossProgressBar.vue'
import PlanFormDialog from '@/components/plan/PlanFormDialog.vue'
import PlanDepositModal from '@/components/plan/PlanDepositModal.vue'

const router = useRouter()
const fallbackCoverSrc = getPlanCoverFallbackSrc()
const loading = ref(false)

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
  loading.value = true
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
      loading.value = false
    })
}

load()

const handleSearch = () => {
  data.pageNum = 1
  load()
}

const reset = () => {
  data.name = ''
  data.pageNum = 1
  load()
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
    ElMessage.warning('该存钱计划已结束过期，已停止存钱功能')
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
    ElMessage.warning('该计划已达到最多 2 次整改重发上限，不可再隐藏，请直接删除')
    return
  }
  const reason = await promptGovernanceReason({
    title: '隐藏存钱计划至小黑屋',
    message: `隐藏「${item.name}」后将通知用户整改重发（最多 2 次），请填写隐藏原因：`,
    confirmText: '确认隐藏',
  })
  if (!reason) return
  request.put(`/plans/${item.id}/hide`, { reason }).then((res) => {
    if (res.code === 200) {
      ElMessage.success('已移入小黑屋并通知用户')
      load()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  })
}

const del = async (id) => {
  if (data.user.perm >= 10) {
    const reason = await promptGovernanceReason({
      title: '管理员删除存钱计划确认',
      message: '删除该存钱计划将通知对应用户并保留 30 天冷静期，请填写删除理由：',
      confirmText: '确认删除',
    })
    if (!reason) return
    request.delete('/plans/' + id, { params: { reason } }).then((res) => {
      if (res.code === 200) {
        ElMessage.success('操作成功')
        load()
      } else {
        ElMessage.error(res.msg)
      }
    })
    return
  }
  ElMessageBox.confirm('确定删除该存钱计划吗？5 分钟内可在「陶片放逐」撤回。', '删除确认', {
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(() => {
      request.delete('/plans/' + id).then((res) => {
        if (res.code === 200) {
          ElMessage.success('操作成功')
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
.plan-search-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 10px;
}

.plan-search-bar .search-input {
  width: min(calc(260px * var(--app-font-scale, 1)), 100%);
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
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 10px;
}

.plan-title {
  flex: 1 1 calc(130px * var(--app-font-scale, 1));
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

.plan-header-meta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: calc(22.4px * var(--app-font-scale, 1));
  flex-shrink: 0;
  margin-left: auto;
  white-space: nowrap;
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
.target-val,
.detail-count-tag {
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
