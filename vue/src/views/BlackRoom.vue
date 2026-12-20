<template>
  <div class="gov-page-wrap">
    <el-card>
      <div class="table-search-row blackroom-toolbar">
        <el-radio-group v-model="activeTab" @change="handleTabChange">
          <el-radio-button value="plan">存钱计划（{{ planTotal }}）</el-radio-button>
          <el-radio-button value="notebook">理财日记（{{ notebookTotal }}）</el-radio-button>
        </el-radio-group>

        <el-input
          v-model="filters.keyword"
          class="search-input"
          :placeholder="activeTab === 'plan' ? '输入计划名称筛选' : '输入日记标题筛选'"
          clearable
          :prefix-icon="Search"
          @keyup.enter="loadActive(1)"
          @clear="loadActive(1)"
        />

        <el-input
          v-if="isAdmin"
          v-model="filters.userName"
          style="width: 190px"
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
          ? '「小黑屋」存放被管理员隐藏待整改的存钱计划与理财日记。可按用户筛选查看、审核恢复展示或填写理由直接删除。'
          : '被管理员隐藏的存钱计划或理财日记会进入「小黑屋」。您可修改内容后重新发布（每条最多重发 2 次；满 2 次后不可再隐藏，仅能删除）。'
      "
    />

    <!-- 存钱计划列表 -->
    <el-card style="margin-top: 10px" v-if="activeTab === 'plan'" v-loading="loading">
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
    </el-card>

    <!-- 理财日记列表 -->
    <el-card style="margin-top: 10px" v-else v-loading="loading">
      <el-table :data="notebookList" border style="width: 100%">
        <template #empty>
          <div class="gov-empty-inline">「小黑屋」中暂无被隐藏的理财日记</div>
        </template>
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column v-if="isAdmin" prop="userName" label="归属用户" width="130" show-overflow-tooltip />
        <el-table-column prop="title" label="日记标题" min-width="160" show-overflow-tooltip />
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
                  @click="openRepublishNotebook(row)"
                >
                  修改重发
                </el-button>
                <el-button link type="danger" @click="handleDeleteItem('notebook', row)">删除</el-button>
              </template>
              <template v-else>
                <el-button link type="success" @click="handleRestoreItem('notebook', row)">审核恢复</el-button>
                <el-button link type="danger" @click="handleDeleteItem('notebook', row)">删除</el-button>
              </template>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="gov-pagination">
        <el-pagination
          @current-change="loadNotebooks"
          @size-change="loadNotebooks"
          v-model:current-page="notebookPage.pageNum"
          v-model:page-size="notebookPage.pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="notebookTotal"
        />
      </div>
    </el-card>

    <!-- 用户整改重发：存钱计划编辑弹窗 -->
    <el-dialog
      v-model="planEditVisible"
      title="修改并重发存钱计划"
      width="min(calc(540px * var(--app-font-scale, 1)), 92vw)"
      :close-on-click-modal="false"
      append-to-body
      destroy-on-close
    >
      <el-alert
        v-if="planForm.hideReason"
        type="warning"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
        :title="`隐藏原因：${planForm.hideReason}`"
      />
      <el-form ref="planFormRef" :model="planForm" :rules="planRules" label-width="auto">
        <el-form-item label="计划名称" prop="name">
          <el-input v-model="planForm.name" />
        </el-form-item>
        <el-form-item label="总金额" prop="money">
          <el-input v-model="planForm.money" />
        </el-form-item>
        <el-form-item label="开始日期" prop="start">
          <el-date-picker value-format="YYYY-MM-DD" v-model="planForm.start" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束日期" prop="end">
          <el-date-picker value-format="YYYY-MM-DD" v-model="planForm.end" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="planEditVisible = false">取消</el-button>
        <el-button type="primary" @click="submitRepublishPlan">确认重发</el-button>
      </template>
    </el-dialog>

    <!-- 用户整改重发：理财日记编辑弹窗 -->
    <el-dialog
      v-model="nbEditVisible"
      title="修改并重发理财日记"
      width="min(calc(760px * var(--app-font-scale, 1)), 92vw)"
      :close-on-click-modal="false"
      append-to-body
      destroy-on-close
    >
      <el-alert
        v-if="nbForm.hideReason"
        type="warning"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
        :title="`隐藏原因：${nbForm.hideReason}`"
      />
      <el-form ref="nbFormRef" :model="nbForm" :rules="nbRules" label-width="auto">
        <el-form-item label="日记标题" prop="title">
          <el-input v-model="nbForm.title" />
        </el-form-item>
        <el-form-item label="日记内容">
          <Toolbar style="border-bottom: 1px solid var(--w-e-toolbar-border-color); width: 100%" :editor="editorRef" mode="default" />
          <Editor style="height: 280px; width: 100%; overflow-y: hidden" v-model="nbForm.content" :default-config="editorConfig" mode="default" @onCreated="handleEditorCreated" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="nbEditVisible = false">取消</el-button>
        <el-button type="primary" @click="submitRepublishNotebook">确认重发</el-button>
      </template>
    </el-dialog>

    <!-- 正文只读预览弹窗 -->
    <el-dialog v-model="previewVisible" :title="previewTitle" width="min(calc(760px * var(--app-font-scale, 1)), 92vw)" append-to-body destroy-on-close>
      <div v-html="previewHtml" style="max-height: 420px; overflow-y: auto; padding: 0 12px"></div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Editor, Toolbar } from '@wangeditor/editor-for-vue'
import '@wangeditor/editor/dist/css/style.css'
import dayjs from 'dayjs'
import request from '@/utils/request.js'
import { buildApiUrl } from '@/utils/apiBase.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { getRemainingRepublishes, promptGovernanceReason } from '@/utils/governance.js'

const currentUser = ref(getStoredLoginUser())
const isAdmin = computed(() => Number(currentUser.value?.perm || 0) >= 10)

const activeTab = ref('plan')
const loading = ref(false)
const filters = reactive({ keyword: '', userName: '' })

const planList = ref([])
const planTotal = ref(0)
const planPage = reactive({ pageNum: 1, pageSize: 10 })

const notebookList = ref([])
const notebookTotal = ref(0)
const notebookPage = reactive({ pageNum: 1, pageSize: 10 })

const planEditVisible = ref(false)
const planFormRef = ref()
const planForm = reactive({})
const planRules = {
  name: [{ required: true, message: '请输入计划名称', trigger: 'blur' }],
  money: [
    { required: true, message: '请输入总金额', trigger: 'blur' },
    { pattern: /^(0|[1-9]\d*)(\.\d{1,2})?$/, message: '请输入最多两位小数的正数', trigger: 'blur' },
  ],
  start: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  end: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
}

const nbEditVisible = ref(false)
const nbFormRef = ref()
const nbForm = reactive({})
const nbRules = {
  title: [{ required: true, message: '请输入日记标题', trigger: 'blur' }],
}

const editorRef = shallowRef()
const editorConfig = {
  enableHtml: true,
  MENU_CONF: {
    uploadImage: {
      headers: { token: currentUser.value?.token },
      server: buildApiUrl('/files/wang/upload'),
      fieldName: 'file',
    },
  },
}
const handleEditorCreated = (editor) => {
  editorRef.value = editor
}
onBeforeUnmount(() => {
  editorRef.value?.destroy?.()
})

const previewVisible = ref(false)
const previewTitle = ref('日记正文预览')
const previewHtml = ref('')

const formatTime = (t) => (t ? dayjs(t).format('YYYY-MM-DD HH:mm:ss') : '-')

const loadPlans = async (page) => {
  if (typeof page === 'number') planPage.pageNum = page
  loading.value = true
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
    loading.value = false
  }
}

const loadNotebooks = async (page) => {
  if (typeof page === 'number') notebookPage.pageNum = page
  loading.value = true
  try {
    const res = await request.get('/notebooks/black-room', {
      params: {
        pageNum: notebookPage.pageNum,
        pageSize: notebookPage.pageSize,
        title: filters.keyword || undefined,
        userName: isAdmin.value && filters.userName ? filters.userName : undefined,
      },
    })
    if (res.code === 200) {
      notebookList.value = res.data?.list || []
      notebookTotal.value = res.data?.total || 0
    }
  } finally {
    loading.value = false
  }
}

const loadAllCounts = async () => {
  await Promise.all([loadPlans(), loadNotebooks()])
}

const loadActive = (page) => {
  if (activeTab.value === 'plan') return loadPlans(page)
  return loadNotebooks(page)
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
  Object.assign(planForm, JSON.parse(JSON.stringify(row)))
  planEditVisible.value = true
}

const submitRepublishPlan = () => {
  planFormRef.value.validate(async (valid) => {
    if (!valid) return
    const res = await request.put(`/plans/${planForm.id}/republish`, {
      name: planForm.name,
      cover: planForm.cover,
      money: planForm.money,
      start: planForm.start,
      end: planForm.end,
    })
    if (res.code === 200) {
      ElMessage.success('修改并重发成功')
      planEditVisible.value = false
      loadPlans()
    } else {
      ElMessage.error(res.msg || '重发失败')
    }
  })
}

const openRepublishNotebook = (row) => {
  Object.assign(nbForm, JSON.parse(JSON.stringify(row)))
  nbEditVisible.value = true
}

const submitRepublishNotebook = () => {
  nbFormRef.value.validate(async (valid) => {
    if (!valid) return
    const res = await request.put(`/notebooks/${nbForm.id}/republish`, {
      title: nbForm.title,
      cover: nbForm.cover,
      content: nbForm.content,
    })
    if (res.code === 200) {
      ElMessage.success('修改并重发成功')
      nbEditVisible.value = false
      loadNotebooks()
    } else {
      ElMessage.error(res.msg || '重发失败')
    }
  })
}

const previewContent = (row) => {
  previewTitle.value = row.title || '日记正文预览'
  previewHtml.value = row.content || '<p>暂无正文内容</p>'
  previewVisible.value = true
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
  const url = kind === 'plan' ? `/plans/${row.id}/restore` : `/notebooks/${row.id}/restore`
  const res = await request.put(url, { reason })
  if (res.code === 200) {
    ElMessage.success('已审核恢复')
    loadAllCounts()
  } else {
    ElMessage.error(res.msg || '恢复失败')
  }
}

const handleDeleteItem = async (kind, row) => {
  const url = kind === 'plan' ? `/plans/${row.id}` : `/notebooks/${row.id}`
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
.gov-pagination {
  margin-top: 15px;
}
.gov-empty-inline {
  padding: 28px 12px;
  color: var(--el-text-color-secondary);
}
</style>
