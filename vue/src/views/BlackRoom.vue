<template>
  <div class="gov-page-wrap">
    <el-card>
      <div class="table-search-row blackroom-toolbar">
        <el-radio-group v-model="activeTab" @change="handleTabChange">
          <el-radio-button value="plan">存钱计划（{{ planTotal }}）</el-radio-button>
          <el-radio-button value="blog">理财博客（{{ blogTotal }}）</el-radio-button>
        </el-radio-group>

        <el-input
          v-model="filters.keyword"
          class="search-input"
          :placeholder="activeTab === 'plan' ? '输入计划名称筛选' : '输入博客标题筛选'"
          clearable
          :prefix-icon="Search"
          @keyup.enter="loadActive(1)"
          @clear="loadActive(1)"
        />

        <el-input
          v-if="isAdmin"
          v-model="filters.userName"
          class="blackroom-user-input"
          placeholder="输入归属用户名分组筛选"
          clearable
          @keyup.enter="loadActive(1)"
          @clear="loadActive(1)"
        />

        <el-button type="primary" :icon="Search" @click="loadActive(1)">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="resetFilters">重置</el-button>
      </div>
    </el-card>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      style="margin-top: 10px"
      :title="
        isAdmin
          ? '「小黑屋」存放被管理员隐藏待整改的存钱计划与理财博客。可按用户筛选查看、审核恢复展示或填写理由直接删除。'
          : '被管理员隐藏的存钱计划或理财博客会进入「小黑屋」。您可修改内容后重新发布（每条最多重发 2 次；满 2 次后不可再隐藏，仅能删除）。'
      "
    />

    <!-- 存钱计划列表 -->
    <el-card style="margin-top: 10px" v-if="activeTab === 'plan'" class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="7" />
      <template v-else>
      <el-table :data="planList" border style="width: 100%">
        <template #empty>
          <div class="gov-empty-inline">「小黑屋」中暂无被隐藏的存钱计划</div>
        </template>
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column v-if="isAdmin" prop="userName" label="归属用户" width="130" show-overflow-tooltip />
        <el-table-column prop="name" label="计划名称" min-width="150" show-overflow-tooltip />
        <el-table-column label="目标金额" width="115" align="right" class-name="num-font">
          <template #default="{ row }">¥{{ row.money }}</template>
        </el-table-column>
        <el-table-column prop="hideReason" label="隐藏原因" min-width="190" show-overflow-tooltip />
        <el-table-column prop="hiddenBy" label="操作管理员" width="115" show-overflow-tooltip />
        <el-table-column label="隐藏时间" width="165" class-name="num-font">
          <template #default="{ row }">{{ formatTime(row.hiddenTime) }}</template>
        </el-table-column>
        <el-table-column label="整改重发次数" width="125" align="center">
          <template #default="{ row }">
            <el-tag :type="getRemainingRepublishes(row) === 0 ? 'danger' : 'warning'" size="small">
              已用 {{ row.republishCount || 0 }} / 2 次
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" align="center" fixed="right">
          <template #default="{ row }">
            <div class="table-action-group">
              <template v-if="!isAdmin">
                <el-button
                  link
                  type="primary"
                  :disabled="getRemainingRepublishes(row) === 0"
                  :title="getRemainingRepublishes(row) === 0 ? '已达 2 次修改重发上限，无法再次发布' : '修改后重新发布'"
                  @click="openRepublishPlan(row)"
                >
                  修改重发
                </el-button>
                <el-button link type="danger" @click="handleDeleteItem('plan', row)">删除</el-button>
              </template>
              <template v-else>
                <el-button link type="success" @click="handleRestoreItem('plan', row)">审核恢复</el-button>
                <el-button link type="danger" @click="handleDeleteItem('plan', row)">删除</el-button>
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
      <el-table :data="blogList" border style="width: 100%">
        <template #empty>
          <div class="gov-empty-inline">「小黑屋」中暂无被隐藏的理财博客</div>
        </template>
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column v-if="isAdmin" prop="userName" label="归属用户" width="130" show-overflow-tooltip />
        <el-table-column prop="title" label="博客标题" min-width="160" show-overflow-tooltip />
        <el-table-column label="正文预览" width="100" align="center">
          <template #default="{ row }">
            <el-button size="small" @click="previewContent(row)">查看</el-button>
          </template>
        </el-table-column>
        <el-table-column prop="hideReason" label="隐藏原因" min-width="190" show-overflow-tooltip />
        <el-table-column prop="hiddenBy" label="操作管理员" width="115" show-overflow-tooltip />
        <el-table-column label="隐藏时间" width="165" class-name="num-font">
          <template #default="{ row }">{{ formatTime(row.hiddenTime) }}</template>
        </el-table-column>
        <el-table-column label="整改重发次数" width="125" align="center">
          <template #default="{ row }">
            <el-tag :type="getRemainingRepublishes(row) === 0 ? 'danger' : 'warning'" size="small">
              已用 {{ row.republishCount || 0 }} / 2 次
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" align="center" fixed="right">
          <template #default="{ row }">
            <div class="table-action-group">
              <template v-if="!isAdmin">
                <el-button
                  link
                  type="primary"
                  :disabled="getRemainingRepublishes(row) === 0"
                  :title="getRemainingRepublishes(row) === 0 ? '已达 2 次修改重发上限，无法再次发布' : '修改后重新发布'"
                  @click="openRepublishBlog(row)"
                >
                  修改重发
                </el-button>
                <el-button link type="danger" @click="handleDeleteItem('blog', row)">删除</el-button>
              </template>
              <template v-else>
                <el-button link type="success" @click="handleRestoreItem('blog', row)">审核恢复</el-button>
                <el-button link type="danger" @click="handleDeleteItem('blog', row)">删除</el-button>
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
        <el-button @click="previewVisible = false">关闭</el-button>
        <el-button v-if="previewBlogId" type="primary" @click="goBlogDetailPage">
          在新展示页查看完整版式
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { getRemainingRepublishes, promptGovernanceReason } from '@/utils/governance.js'
import { setBreadcrumbContext } from '@/utils/breadcrumb.js'
import BlogRichViewer from '@/components/blog/BlogRichViewer.vue'
import PlanFormDialog from '@/components/plan/PlanFormDialog.vue'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'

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
const previewTitle = ref('博客正文预览')
const previewHtml = ref('')
const previewBlogId = ref(null)

const formatTime = (t) => (t ? dayjs(t).format('YYYY-MM-DD HH:mm:ss') : '-')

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
  previewTitle.value = row.title || '博客正文预览'
  previewHtml.value = row.content || '<p>暂无正文内容</p>'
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
  const reason = await promptGovernanceReason({
    title: '审核恢复展示',
    message: `确认从小黑屋恢复「${kind === 'plan' ? row.name : row.title}」吗？恢复后不消耗用户重发次数：`,
    defaultValue: '内容已核验符合规范，予以恢复',
    confirmText: '确认恢复',
    type: 'info',
  })
  if (!reason) return
  const url = kind === 'plan' ? `/plans/${row.id}/restore` : `/blogs/${row.id}/restore`
  const res = await request.put(url, { reason })
  if (res.code === 200) {
    ElMessage.success('已审核恢复')
    loadAllCounts()
  } else {
    ElMessage.error(res.msg || '恢复失败')
  }
}

const handleDeleteItem = async (kind, row) => {
  const url = kind === 'plan' ? `/plans/${row.id}` : `/blogs/${row.id}`
  if (isAdmin.value) {
    const reason = await promptGovernanceReason({
      title: '管理员删除确认',
      message: `删除「${kind === 'plan' ? row.name : row.title}」将通知用户并保留 30 天冷静期，请填写删除理由：`,
      confirmText: '确认删除',
    })
    if (!reason) return
    const res = await request.delete(url, { params: { reason } })
    if (res.code === 200) {
      ElMessage.success('已删除，并发送通知给当事人')
      loadAllCounts()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } else {
    ElMessageBox.confirm('确认删除此条隐藏记录吗？5 分钟内可在「陶片放逐」撤回。', '删除确认', {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
      .then(async () => {
        const res = await request.delete(url)
        if (res.code === 200) {
          ElMessage.success('已删除')
          loadAllCounts()
        } else {
          ElMessage.error(res.msg || '删除失败')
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
@media (max-width: 640px) {
  .blackroom-user-input {
    width: 100%;
  }
}
</style>
