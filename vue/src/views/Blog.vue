<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.title"
            class="search-input"
            placeholder="输入博客标题以查询"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-select
            v-model="data.visibility"
            clearable
            placeholder="全部可见范围"
            class="blog-visibility-select"
            @change="handleSearch"
        >
          <el-option
              v-for="opt in BLOG_VISIBILITY_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
          />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">重置</el-button>
        <el-button
            type="success"
            :icon="Plus"
            v-if="data.user.role === 'USER'"
            @click="goCreatePage"
        >
          新建博客
        </el-button>
        <el-button
            type="danger"
            :icon="Delete"
            :disabled="!data.ids.length"
            v-if="data.user.perm >= 10"
            @click="delBatch"
        >
          批量删除
        </el-button>
      </div>
    </el-card>

    <!-- 普通用户博客列表（点击进入独立展示页 / 独立编辑页） -->
    <template v-if="data.user.role === 'USER'">
      <PageSkeleton v-if="showSkeleton" variant="cards" :card-count="4" style="margin-top: 10px" />
      <el-card style="margin-top: 10px" v-else class="sr-table-shell">
        <div v-if="isRefreshing" class="sr-refresh-indicator"></div>
        <template v-if="data.tableData.length">
        <el-row :gutter="16">
        <el-col
            v-for="item in data.tableData"
            :key="item.id"
            :xs="24"
            :sm="24"
            :md="12"
            :lg="12"
            style="margin-bottom: 16px"
        >
          <el-card class="card-content" shadow="hover">
            <div class="card-body">
              <div class="card-cover-wrap" @click="goDetailPage(item.id)">
                <el-image
                    :key="item.cover || 'empty-' + item.id"
                    :src="resolveBlogCoverSrc(item.cover) || blogCoverFallback"
                    fit="cover"
                    class="card-image"
                >
                  <template #error>
                    <img :src="blogCoverFallback" alt="封面加载失败占位图" class="blog-cover-fallback" />
                  </template>
                </el-image>
                <span class="cover-vis-badge" :class="`is-${(item.visibility || 'PRIVATE').toLowerCase()}`">
                  {{ getVisibilityMeta(item.visibility).shortLabel }}
                </span>
              </div>
              <div class="card-main">
                <div class="card-title line1" :title="item.title" @click="goDetailPage(item.id)">
                  {{ item.title }}
                </div>
                <div class="card-excerpt line2">{{ getExcerpt(item.content) }}</div>
                <div class="card-info">
                  <span class="card-meta-item"><el-icon><User /></el-icon> {{ item.userNickname || item.userName }}</span>
                  <span class="card-meta-item num-font"><el-icon><Calendar /></el-icon> {{ item.date }}</span>
                </div>
                <div class="card-actions">
                  <el-button @click="goDetailPage(item.id)" :icon="Document" link>阅读详情</el-button>
                  <el-button @click="goEditPage(item.id)" :icon="Edit" type="primary" link>编辑</el-button>
                  <el-button @click="handleDelete(item.id)" :icon="Delete" type="danger" link>删除</el-button>
                </div>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>

        <div v-if="data.tableData.length && data.total > 0" style="margin-top: 4px">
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
        </template>

        <el-card v-else class="empty-placeholder-card" shadow="never">
          <div class="empty-card-inner">
            <div class="empty-card-title">暂无理财博客</div>
            <div class="empty-card-sub">当前还没有任何理财博客，点击上方「新建博客」记录您的第一篇理财心得吧</div>
            <el-button type="primary" size="small" style="margin-top: 8px" @click="goCreatePage">
              新建理财博客
            </el-button>
          </div>
        </el-card>
      </el-card>
    </template>

    <!-- 管理员审核管理表格（严禁管理员编辑，点击查看跳转独立展示页） -->
    <el-card style="margin-top: 10px" v-else-if="data.user.perm >= 10" class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="7" />
      <template v-else>
      <el-table
          :data="data.tableData"
          :table-layout="'auto'"
          style="width: 100%"
          border
          @selection-change="handleSelectionChange"
      >
        <template #empty>
          <div class="empty-table-placeholder">
            <div class="empty-card-title">表格是空的 · 暂无理财博客数据</div>
            <div class="empty-card-sub">当前没有任何用户的理财博客记录</div>
          </div>
        </template>
        <el-table-column type="selection" width="55" align="center" sortable />
        <el-table-column prop="id" label="ID" width="76" align="center" sortable />
        <el-table-column prop="userName" label="归属用户" width="120" show-overflow-tooltip />
        <el-table-column label="封面" width="136" align="center">
          <template #default="scope">
            <el-image
                :key="scope.row.cover || 'empty-' + scope.row.id"
                :src="resolveBlogCoverSrc(scope.row.cover) || blogCoverFallback"
                style="width: 104px; height: 64px; border-radius: 6px"
                fit="cover"
            >
              <template #error>
                <img :src="blogCoverFallback" alt="封面加载失败占位图" class="blog-cover-fallback" />
              </template>
            </el-image>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="170" show-overflow-tooltip />
        <el-table-column label="可见范围" width="108" align="center">
          <template #default="scope">
            <el-tag size="small" :type="getVisibilityMeta(scope.row.visibility).tagType" effect="plain">
              {{ getVisibilityMeta(scope.row.visibility).shortLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="内容详情" width="118" align="center">
          <template #default="scope">
            <el-button size="small" @click="goDetailPage(scope.row.id)">查看详情</el-button>
          </template>
        </el-table-column>
        <el-table-column label="整改重发" width="95" align="center">
          <template #default="scope">
            <el-tag size="small" :type="(scope.row.republishCount || 0) >= 2 ? 'danger' : 'info'">
              {{ scope.row.republishCount || 0 }} / 2
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="160" fixed="right">
          <template #default="scope">
            <div class="table-action-group">
              <el-button
                  link
                  type="warning"
                  :disabled="!canAdminHideItem(scope.row)"
                  :title="canAdminHideItem(scope.row) ? '移入小黑屋等待用户修改' : '已达 2 次整改重发上限，不可再隐藏，请直接删除'"
                  @click="handleHide(scope.row)"
              >
                隐藏
              </el-button>
              <el-button
                  link
                  type="danger"
                  @click="handleDelete(scope.row.id)"
                  :icon="Delete"
              >
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div style="margin-top: 15px">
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
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Search, Document, Refresh, User, Calendar } from '@element-plus/icons-vue'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { canAdminHideItem, promptGovernanceReason } from '@/utils/governance.js'
import {
  BLOG_VISIBILITY_OPTIONS,
  getVisibilityMeta,
  splitBlogContentSegments,
} from '@/utils/blogMedia.js'
import { getBlogCoverFallbackSrc, resolveBlogCoverSrc } from '@/utils/blogMediaAssets.js'
import { cacheBreadcrumbEntities, setBreadcrumbContext } from '@/utils/breadcrumb.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'

const router = useRouter()
const blogCoverFallback = getBlogCoverFallbackSrc()
const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()

const data = reactive({
  user: getStoredLoginUser(),
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  title: '',
  visibility: '',
  ids: [],
})

const getExcerpt = (html) => {
  const segs = splitBlogContentSegments(html)
  const parts = []
  for (const s of segs) {
    if (s.type === 'html') {
      const text = s.html.replace(/<[^>]+>/g, ' ').replace(/&nbsp;/gi, ' ').replace(/\s+/g, ' ').trim()
      if (text) parts.push(text)
    } else if (s.type === 'music-card') {
      parts.push(`[音乐: ${s.attrs.title}]`)
    } else if (s.type === 'video-card') {
      parts.push(`[视频: ${s.attrs.title}]`)
    }
  }
  const merged = parts.join(' ').trim()
  return merged || '暂无文字摘要，点击进入展示页查看详情'
}

const load = () => {
  const seq = beginLoad()
  request
    .get('/blogs', {
      params: {
        pageNum: data.pageNum,
        pageSize: data.pageSize,
        title: data.title || undefined,
        visibility: data.visibility || undefined,
      },
    })
    .then((res) => {
      if (res.code === 200) {
        data.tableData = res.data.list || []
        data.total = res.data.total || 0
        cacheBreadcrumbEntities('blog', data.tableData, 'title')
      } else {
        ElMessage.error(res.msg)
      }
    })
    .finally(() => {
      endLoad(seq)
    })
}
load()

const handleSearch = () => {
  data.pageNum = 1
  load()
}

const reset = () => {
  data.title = ''
  data.visibility = ''
  data.pageNum = 1
  load()
}

const goCreatePage = () => {
  router.push('/main/blog/new')
}

const goDetailPage = (id) => {
  if (!id) return
  const matched = data.tableData.find((item) => Number(item.id) === Number(id))
  if (matched?.title) {
    setBreadcrumbContext({ key: `blogDetail:${id}`, title: matched.title })
  }
  router.push(`/main/blog/${id}`)
}

const goEditPage = (id) => {
  if (!id) return
  const matched = data.tableData.find((item) => Number(item.id) === Number(id))
  if (matched?.title) {
    setBreadcrumbContext({ key: `blogEdit:${id}`, title: matched.title })
  }
  router.push(`/main/blog/${id}/edit`)
}

const handleHide = async (row) => {
  if (!canAdminHideItem(row)) {
    ElMessage.warning('该博客已达到最多 2 次整改重发上限，不可再隐藏，请直接删除')
    return
  }
  const reason = await promptGovernanceReason({
    title: '隐藏理财博客至小黑屋',
    message: `隐藏「${row.title}」后将通知用户整改重发（最多 2 次），请填写隐藏原因：`,
    confirmText: '确认隐藏',
  })
  if (!reason) return
  request.put(`/blogs/${row.id}/hide`, { reason }).then((res) => {
    if (res.code === 200) {
      ElMessage.success('已移入小黑屋并通知用户')
      load()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  })
}

const handleDelete = async (id) => {
  if (data.user.perm >= 10) {
    const reason = await promptGovernanceReason({
      title: '管理员删除理财博客确认',
      message: '删除该理财博客将通知对应用户并保留 30 天冷静期，请填写删除理由：',
      confirmText: '确认删除',
    })
    if (!reason) return
    request.delete('/blogs/' + id, { params: { reason } }).then((res) => {
      if (res.code === 200) {
        ElMessage.success('操作成功')
        load()
      } else {
        ElMessage.error(res.msg)
      }
    })
    return
  }
  ElMessageBox.confirm('确定删除这篇理财博客吗？5 分钟内可在「陶片放逐」撤回。', '删除确认', {
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(() => {
      request.delete('/blogs/' + id).then((res) => {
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

const handleSelectionChange = (rows) => {
  data.ids = rows.map((row) => row.id)
}

const delBatch = async () => {
  if (data.ids.length === 0) {
    ElMessage.warning('请至少选择一条博客记录')
    return
  }
  if (data.user.perm >= 10) {
    const reason = await promptGovernanceReason({
      title: '管理员批量删除理财博客确认',
      message: `确认删除选中的 ${data.ids.length} 篇博客吗？将向相关用户发送通知并填写审计理由：`,
      confirmText: '确认删除',
    })
    if (!reason) return
    request.delete('/blogs/batch', { data: { ids: data.ids, reason } }).then((res) => {
      if (res.code === 200) {
        ElMessage.success('操作成功')
        load()
      } else {
        ElMessage.error(res.msg)
      }
    })
    return
  }
  ElMessageBox.confirm('确定删除选中的理财博客吗？5 分钟内可在「陶片放逐」撤回。', '删除确认', {
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(() => {
      request.delete('/blogs/batch', { data: data.ids }).then((res) => {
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
</script>

<style scoped>
.card-content {
  display: flex;
  flex-direction: column;
}

.card-body {
  display: flex;
  gap: 14px;
  align-items: stretch;
}

.card-cover-wrap {
  position: relative;
  width: 152px;
  aspect-ratio: 4 / 3;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  cursor: pointer;
}

.card-image {
  width: 100%;
  height: 100%;
  display: block;
}

.cover-vis-badge {
  position: absolute;
  left: 7px;
  top: 7px;
  font-size: 11px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  color: #ffffff;
  background: rgba(15, 23, 42, 0.72);
  backdrop-filter: blur(6px);
}

.cover-vis-badge.is-public {
  background: rgba(16, 185, 129, 0.85);
}

.cover-vis-badge.is-friends {
  background: rgba(245, 158, 11, 0.88);
}

.card-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 6px;
}

.card-title {
  font-size: calc(17px * var(--app-font-scale, 1));
  font-weight: 700;
  cursor: pointer;
}

.card-title:hover {
  color: var(--el-color-primary);
}

.card-excerpt {
  font-size: calc(13px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card-info {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 14px;
}

.card-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.card-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.card-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 768px) {
  .card-body {
    flex-direction: column;
  }

  .card-cover-wrap {
    width: 100%;
  }
}

.empty-placeholder-card {
  border-style: dashed !important;
}

.empty-card-inner,
.empty-table-placeholder {
  padding: 40px 16px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  text-align: center;
}

.empty-card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.empty-card-sub {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.blog-cover-fallback {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.blog-visibility-select {
  width: calc(150px * var(--app-font-scale, 1));
}
</style>
