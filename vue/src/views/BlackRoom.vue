<template>
  <div class="gov-page-wrap">
    <el-card>
      <div class="table-search-row blackroom-toolbar">
        <el-radio-group v-model="activeTab" @change="handleTabChange">
          <el-radio-button value="plan">{{ t('gov.blackRoom.tabPlan', { count: planTotal }) }}</el-radio-button>
          <el-radio-button value="blog">{{ t('gov.blackRoom.tabBlog', { count: blogTotal }) }}</el-radio-button>
        </el-radio-group>

        <el-input
          v-model="filters.keyword"
          class="search-input"
          :placeholder="activeTab === 'plan' ? t('gov.blackRoom.planSearchPh') : t('gov.blackRoom.blogSearchPh')"
          clearable
          :prefix-icon="Search"
          @keyup.enter="loadActive(1)"
          @clear="loadActive(1)"
        />

        <el-input
          v-if="isAdmin"
          v-model="filters.userName"
          class="blackroom-user-input"
          :placeholder="t('gov.blackRoom.userSearchPh')"
          clearable
          @keyup.enter="loadActive(1)"
          @clear="loadActive(1)"
        />

        <el-button type="primary" :icon="Search" @click="loadActive(1)">{{ t('gov.blackRoom.searchBtn') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="resetFilters">{{ t('gov.blackRoom.resetBtn') }}</el-button>
      </div>
    </el-card>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      style="margin-top: 10px"
      :title="isAdmin ? t('gov.blackRoom.adminBanner') : t('gov.blackRoom.userBanner')"
    />

    <!-- 存钱计划列表 -->
    <el-card style="margin-top: 10px" v-if="activeTab === 'plan'" class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="7" />
      <template v-else>
      <el-table :data="planList" border style="width: 100%" class="blackroom-table">
        <template #empty>
          <div class="gov-empty-inline">{{ t('gov.blackRoom.emptyPlan') }}</div>
        </template>
        <el-table-column prop="id" :label="t('gov.blackRoom.colId')" width="48" align="center" />
        <el-table-column v-if="isAdmin" prop="userName" :label="t('gov.blackRoom.colUser')" width="105" show-overflow-tooltip />
        <el-table-column prop="name" :label="t('gov.blackRoom.colPlanName')" min-width="108" show-overflow-tooltip />
        <el-table-column :label="t('gov.blackRoom.colTargetAmount')" width="102" align="right" class-name="num-font">
          <template #default="{ row }">{{ formatCurrencyAmount(row.money, localePrefsRef) }}</template>
        </el-table-column>
        <el-table-column prop="hideReason" :label="t('gov.blackRoom.colHideReason')" min-width="105" show-overflow-tooltip />
        <el-table-column prop="hiddenBy" :label="t('gov.blackRoom.colHiddenBy')" width="94" show-overflow-tooltip />
        <el-table-column :label="t('gov.blackRoom.colHiddenTime')" width="124" class-name="num-font">
          <template #default="{ row }">
            <div class="br-time-stack">
              <span>{{ formatTimeParts(row.hiddenTime).date }}</span>
              <span v-if="formatTimeParts(row.hiddenTime).clock" class="br-time-clock">{{ formatTimeParts(row.hiddenTime).clock }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('gov.blackRoom.colRepublishCount')" width="114" align="center">
          <template #default="{ row }">
            <el-tag :type="getRemainingRepublishes(row) === 0 ? 'danger' : 'warning'" size="small">
              {{ t('gov.blackRoom.usedRepublish', { count: row.republishCount || 0 }) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('gov.blackRoom.colActions')" width="150" align="center">
          <template #default="{ row }">
            <div class="table-action-group">
              <template v-if="!isAdmin">
                <el-button
                  link
                  type="primary"
                  :disabled="getRemainingRepublishes(row) === 0"
                  :title="getRemainingRepublishes(row) === 0 ? t('gov.blackRoom.republishLimitTip') : t('gov.blackRoom.republishActionTip')"
                  @click="openRepublishPlan(row)"
                >
                  {{ t('gov.blackRoom.republishBtn') }}
                </el-button>
                <el-button link type="danger" @click="handleDeleteItem('plan', row)">{{ t('gov.blackRoom.deleteBtn') }}</el-button>
              </template>
              <template v-else>
                <el-button link type="success" @click="handleRestoreItem('plan', row)">{{ t('gov.blackRoom.restoreBtn') }}</el-button>
                <el-button link type="danger" @click="handleDeleteItem('plan', row)">{{ t('gov.blackRoom.deleteBtn') }}</el-button>
              </template>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="gov-pagination">
        <el-pagination
          @current-change="loadPlans"
          @size-change="loadPlans"
          v-model:current-page="planPage.pageNum"
          v-model:page-size="planPage.pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="planTotal"
        />
      </div>
      </template>
    </el-card>

    <!-- 理财博客列表 -->
    <el-card style="margin-top: 10px" v-else class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="7" />
      <template v-else>
      <el-table :data="blogList" border style="width: 100%" class="blackroom-table">
        <template #empty>
          <div class="gov-empty-inline">{{ t('gov.blackRoom.emptyBlog') }}</div>
        </template>
        <el-table-column prop="id" :label="t('gov.blackRoom.colId')" width="48" align="center" />
        <el-table-column v-if="isAdmin" prop="userName" :label="t('gov.blackRoom.colUser')" width="105" show-overflow-tooltip />
        <el-table-column prop="title" :label="t('gov.blackRoom.colBlogTitle')" min-width="108" show-overflow-tooltip />
        <el-table-column :label="t('gov.blackRoom.colContentPreview')" width="88" align="center">
          <template #default="{ row }">
            <el-button size="small" @click="previewContent(row)">{{ t('gov.blackRoom.viewBtn') }}</el-button>
          </template>
        </el-table-column>
        <el-table-column prop="hideReason" :label="t('gov.blackRoom.colHideReason')" min-width="105" show-overflow-tooltip />
        <el-table-column prop="hiddenBy" :label="t('gov.blackRoom.colHiddenBy')" width="94" show-overflow-tooltip />
        <el-table-column :label="t('gov.blackRoom.colHiddenTime')" width="124" class-name="num-font">
          <template #default="{ row }">
            <div class="br-time-stack">
              <span>{{ formatTimeParts(row.hiddenTime).date }}</span>
              <span v-if="formatTimeParts(row.hiddenTime).clock" class="br-time-clock">{{ formatTimeParts(row.hiddenTime).clock }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('gov.blackRoom.colRepublishCount')" width="114" align="center">
          <template #default="{ row }">
            <el-tag :type="getRemainingRepublishes(row) === 0 ? 'danger' : 'warning'" size="small">
              {{ t('gov.blackRoom.usedRepublish', { count: row.republishCount || 0 }) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('gov.blackRoom.colActions')" width="150" align="center">
          <template #default="{ row }">
            <div class="table-action-group">
              <template v-if="!isAdmin">
                <el-button
                  link
                  type="primary"
                  :disabled="getRemainingRepublishes(row) === 0"
                  :title="getRemainingRepublishes(row) === 0 ? t('gov.blackRoom.republishLimitTip') : t('gov.blackRoom.republishActionTip')"
                  @click="openRepublishBlog(row)"
                >
                  {{ t('gov.blackRoom.republishBtn') }}
                </el-button>
                <el-button link type="danger" @click="handleDeleteItem('blog', row)">{{ t('gov.blackRoom.deleteBtn') }}</el-button>
              </template>
              <template v-else>
                <el-button link type="success" @click="handleRestoreItem('blog', row)">{{ t('gov.blackRoom.restoreBtn') }}</el-button>
                <el-button link type="danger" @click="handleDeleteItem('blog', row)">{{ t('gov.blackRoom.deleteBtn') }}</el-button>
              </template>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="gov-pagination">
        <el-pagination
          @current-change="loadBlogs"
          @size-change="loadBlogs"
          v-model:current-page="blogPage.pageNum"
          v-model:page-size="blogPage.pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="blogTotal"
        />
      </div>
      </template>
    </el-card>

    <!-- 用户整改重发：与主页面共用的现代化存钱计划弹窗 -->
    <PlanFormDialog
      v-model="planEditVisible"
      mode="republish"
      :initial-plan="planForm"
      @saved="loadPlans"
    />

    <!-- 正文只读预览弹窗 -->
    <el-dialog v-model="previewVisible" :title="previewTitle" width="min(calc(820px * var(--app-font-scale, 1)), 92vw)" append-to-body destroy-on-close>
      <div style="max-height: 520px; overflow-y: auto; padding: 0 12px">
        <BlogRichViewer :content="previewHtml" />
      </div>
      <template #footer>
        <el-button @click="previewVisible = false">{{ t('common.close') }}</el-button>
        <el-button v-if="previewBlogId" type="primary" @click="goBlogDetailPage">
          {{ t('gov.blackRoom.viewFullDetailBtn') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { getRemainingRepublishes, promptGovernanceReason } from '@/utils/governance.js'
import { setBreadcrumbContext } from '@/utils/breadcrumb.js'
import { localePrefsRef } from '@/i18n/index.js'
import { formatCurrencyAmount, formatLocalizedDate } from '@/utils/localePrefs.js'
import BlogRichViewer from '@/components/blog/BlogRichViewer.vue'
import PlanFormDialog from '@/components/plan/PlanFormDialog.vue'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'

const { t } = useI18n()
const router = useRouter()
const currentUser = ref(getStoredLoginUser())
const isAdmin = computed(() => Number(currentUser.value?.perm || 0) >= 10)
const { showSkeleton, isRefreshing, beginLoad, endLoad, wrapLoad } = useSkeletonBuffer()

const activeTab = ref('plan')
const loading = ref(false)
const filters = reactive({ keyword: '', userName: '' })

const planList = ref([])
const planTotal = ref(0)
const planPage = reactive({ pageNum: 1, pageSize: 10 })

const blogList = ref([])
const blogTotal = ref(0)
const blogPage = reactive({ pageNum: 1, pageSize: 10 })

const planEditVisible = ref(false)
const planForm = ref({})

const previewVisible = ref(false)
const previewTitle = ref(t('gov.blackRoom.previewDefaultTitle'))
const previewHtml = ref('')
const previewBlogId = ref(null)

const formatTime = (tVal) => (tVal ? formatLocalizedDate(tVal, { ...localePrefsRef.value, withTime: true }) : '-')

const formatTimeParts = (tVal) => {
  const full = formatTime(tVal)
  if (!full || full === '-') return { date: '-', clock: '' }
  const idx = full.indexOf(' ')
  if (idx === -1) return { date: full, clock: '' }
  return { date: full.slice(0, idx), clock: full.slice(idx + 1) }
}

const loadPlans = async (page, manageBuffer = true) => {
  if (typeof page === 'number') planPage.pageNum = page
  const seq = manageBuffer ? beginLoad() : null
  try {
    const res = await request.get('/plans/black-room', {
      params: {
        pageNum: planPage.pageNum,
        pageSize: planPage.pageSize,
        name: filters.keyword || undefined,
        userName: isAdmin.value && filters.userName ? filters.userName : undefined,
      },
    })
    if (res.code === 200) {
      planList.value = res.data?.list || []
      planTotal.value = res.data?.total || 0
    }
  } finally {
    if (manageBuffer) endLoad(seq)
  }
}

const loadBlogs = async (page, manageBuffer = true) => {
  if (typeof page === 'number') blogPage.pageNum = page
  const seq = manageBuffer ? beginLoad() : null
  try {
    const res = await request.get('/blogs/black-room', {
      params: {
        pageNum: blogPage.pageNum,
        pageSize: blogPage.pageSize,
        title: filters.keyword || undefined,
        userName: isAdmin.value && filters.userName ? filters.userName : undefined,
      },
    })
    if (res.code === 200) {
      blogList.value = res.data?.list || []
      blogTotal.value = res.data?.total || 0
    }
  } finally {
    if (manageBuffer) endLoad(seq)
  }
}

const loadAllCounts = async () => {
  await wrapLoad(() => Promise.all([loadPlans(undefined, false), loadBlogs(undefined, false)]))
}

const loadActive = (page) => {
  if (activeTab.value === 'plan') return loadPlans(page)
  return loadBlogs(page)
}

const handleTabChange = () => {
  loadActive(1)
}

const resetFilters = () => {
  filters.keyword = ''
  filters.userName = ''
  loadAllCounts()
}

const openRepublishPlan = (row) => {
  planForm.value = JSON.parse(JSON.stringify(row || {}))
  planEditVisible.value = true
}

const openRepublishBlog = (row) => {
  if (!row?.id) return
  if (row.title) {
    setBreadcrumbContext({ key: `blogEdit:${row.id}`, title: row.title })
  }
  router.push({ path: `/main/blog/${row.id}/edit`, query: { from: 'blackroom' } })
}

const previewContent = (row) => {
  previewBlogId.value = row?.id || null
  previewTitle.value = row.title || t('gov.blackRoom.previewDefaultTitle')
  previewHtml.value = row.content || `<p>${t('gov.blackRoom.emptyPreviewHtml')}</p>`
  previewVisible.value = true
}

const goBlogDetailPage = () => {
  if (!previewBlogId.value) return
  const targetId = previewBlogId.value
  const matched = blogList.value.find((item) => Number(item.id) === Number(targetId))
  if (matched?.title) {
    setBreadcrumbContext({ key: `blogDetail:${targetId}`, title: matched.title })
  }
  previewVisible.value = false
  router.push({ path: `/main/blog/${targetId}`, query: { from: 'blackroom' } })
}

const handleRestoreItem = async (kind, row) => {
  const itemName = kind === 'plan' ? row.name : row.title
  const reason = await promptGovernanceReason({
    title: t('gov.blackRoom.restoreTitle'),
    message: t('gov.blackRoom.restoreMsg', { name: itemName }),
    defaultValue: t('gov.blackRoom.restoreDefaultReason'),
    confirmText: t('gov.blackRoom.restoreConfirm'),
    type: 'info',
  })
  if (!reason) return
  const url = kind === 'plan' ? `/plans/${row.id}/restore` : `/blogs/${row.id}/restore`
  const res = await request.put(url, { reason })
  if (res.code === 200) {
    ElMessage.success(t('gov.blackRoom.restoreSuccess'))
    loadAllCounts()
  } else {
    ElMessage.error(res.msg || t('gov.blackRoom.restoreFailed'))
  }
}

const handleDeleteItem = async (kind, row) => {
  const url = kind === 'plan' ? `/plans/${row.id}` : `/blogs/${row.id}`
  const itemName = kind === 'plan' ? row.name : row.title
  if (isAdmin.value) {
    const reason = await promptGovernanceReason({
      title: t('gov.blackRoom.adminDelTitle'),
      message: t('gov.blackRoom.adminDelMsg', { name: itemName }),
      confirmText: t('gov.blackRoom.adminDelConfirm'),
    })
    if (!reason) return
    const res = await request.delete(url, { params: { reason } })
    if (res.code === 200) {
      ElMessage.success(t('gov.blackRoom.adminDelSuccess'))
      loadAllCounts()
    } else {
      ElMessage.error(res.msg || t('gov.blackRoom.delFailed'))
    }
  } else {
    ElMessageBox.confirm(t('gov.blackRoom.userDelMsg'), t('gov.blackRoom.delTitle'), {
      confirmButtonText: t('gov.blackRoom.adminDelConfirm'),
      cancelButtonText: t('common.cancel'),
      type: 'warning',
    })
      .then(async () => {
        const res = await request.delete(url)
        if (res.code === 200) {
          ElMessage.success(t('gov.blackRoom.userDelSuccess'))
          loadAllCounts()
        } else {
          ElMessage.error(res.msg || t('gov.blackRoom.delFailed'))
        }
      })
      .catch(() => {})
  }
}

onMounted(loadAllCounts)
</script>

<style scoped>
.blackroom-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.blackroom-user-input {
  width: 190px;
}
.gov-pagination {
  margin-top: 15px;
}
.gov-empty-inline {
  padding: 28px 12px;
  color: var(--el-text-color-secondary);
}
.blackroom-table :deep(.el-table__cell > .cell) {
  padding-left: 8px;
  padding-right: 8px;
}
.blackroom-table .table-action-group {
  gap: 6px;
  flex-wrap: nowrap;
}
.br-time-stack {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
  font-size: 12px;
}
.br-time-clock {
  color: var(--el-text-color-secondary);
  font-size: 11px;
}
@media (max-width: 640px) {
  .blackroom-user-input {
    width: 100%;
  }
}
</style>
