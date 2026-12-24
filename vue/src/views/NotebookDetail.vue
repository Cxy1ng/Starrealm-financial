<template>
  <div v-loading="loading" class="nb-detail-page">
    <template v-if="notebook">
      <!-- 顶部 Hero 大背景头图区：带标题、作者信息与快捷小工具按钮 -->
      <section
          class="nb-hero-banner"
          :class="{
            'is-bright-hero': isBrightPresetHero,
            'is-neon-hero': isNeonPresetHero,
          }"
      >
        <div
            v-if="heroBgUrl"
            class="nb-hero-bg-layer"
            :class="{ 'is-blurred-fallback': !notebook.banner && !presetHero }"
            :style="{ backgroundImage: `url('${heroBgUrl}')` }"
        ></div>
        <div v-else class="nb-hero-bg-gradient"></div>
        <div
            class="nb-hero-scrim"
            :class="{
              'is-bright': isBrightPresetHero,
              'is-neon': isNeonPresetHero,
            }"
        ></div>

        <!-- 顶部小工具栏 -->
        <div class="nb-hero-toolbar">
          <div class="toolbar-left">
            <button v-if="isPreviewMode" type="button" class="glass-pill-btn" @click="returnFromPreview">
              <el-icon><ArrowLeft /></el-icon>
              <span>返回继续编辑</span>
            </button>
            <button v-else type="button" class="glass-pill-btn" @click="goBack">
              <el-icon><ArrowLeft /></el-icon>
              <span>{{ isFromBlackRoom ? '返回小黑屋' : '返回日记' }}</span>
            </button>
          </div>

          <div class="toolbar-right">
            <span v-if="isPreviewMode" class="hero-vis-badge">预览模式 · 未保存草稿不会立即发布</span>

            <!-- 作者本人工具：设置可见范围 / 进入编辑页 / 删除 -->
            <template v-else-if="isAuthor && !isAdmin">
              <el-dropdown trigger="click" @command="handleChangeVisibility">
                <button type="button" class="glass-pill-btn" :disabled="updatingVis">
                  <el-icon><View /></el-icon>
                  <span>{{ visibilityMeta.label }}</span>
                  <el-icon><ArrowDown /></el-icon>
                </button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item
                        v-for="opt in NOTEBOOK_VISIBILITY_OPTIONS"
                        :key="opt.value"
                        :command="opt.value"
                        :disabled="opt.value === (notebook.visibility || 'PRIVATE')"
                    >
                      <span>{{ opt.label }}</span>
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>

              <button type="button" class="glass-pill-btn is-primary" @click="goEdit">
                <el-icon><Edit /></el-icon>
                <span>{{ Number(notebook.isHidden) === 1 ? '整改编辑' : '编辑日记' }}</span>
              </button>

              <button type="button" class="glass-pill-btn is-danger" @click="handleDelete">
                <el-icon><Delete /></el-icon>
                <span>删除</span>
              </button>
            </template>

            <!-- 管理员治理工具（严禁管理员编辑他人日记，仅可隐藏或删除） -->
            <template v-else-if="isAdmin">
              <button
                  v-if="Number(notebook.isHidden || 0) === 0"
                  type="button"
                  class="glass-pill-btn is-warning"
                  :disabled="!canAdminHideItem(notebook)"
                  :title="canAdminHideItem(notebook) ? '移入小黑屋等待用户修改' : '已达 2 次整改上限，不可再隐藏'"
                  @click="handleAdminHide"
              >
                <el-icon><Lock /></el-icon>
                <span>移入小黑屋</span>
              </button>

              <button type="button" class="glass-pill-btn is-danger" @click="handleDelete">
                <el-icon><Delete /></el-icon>
                <span>删除</span>
              </button>
            </template>
          </div>
        </div>

        <!-- 底部标题与作者栏 -->
        <div class="nb-hero-footer">
          <div class="hero-badges-row">
            <span class="hero-vis-badge">{{ visibilityMeta.label }}</span>
            <span v-if="Number(notebook.isHidden) === 1" class="hero-hidden-badge">小黑屋整改中</span>
          </div>
          <h1 class="nb-hero-title">{{ notebook.title }}</h1>
          <div class="nb-hero-meta-row">
            <div class="author-chip">
              <el-avatar :size="30" :src="notebook.userAvatar || avatarFallback" />
              <span class="author-name">{{ notebook.userNickname || notebook.userName || '匿名用户' }}</span>
            </div>
            <span class="meta-sep">·</span>
            <span class="num-font">发布于 {{ notebook.date }}</span>
            <template v-if="formattedUpdatedAt">
              <span class="meta-sep">·</span>
              <span class="num-font">更新于 {{ formattedUpdatedAt }}</span>
            </template>
            <span class="meta-sep">·</span>
            <span class="num-font">约 {{ readingStats.charCount }} 字 · 阅读 {{ readingStats.readMinutes }} 分钟</span>
          </div>
        </div>
      </section>

      <!-- 小黑屋整改警示条 -->
      <el-alert
          v-if="Number(notebook.isHidden) === 1"
          type="warning"
          show-icon
          :closable="false"
          class="nb-detail-alert"
      >
        <template #title>
          该日记已被移入小黑屋（原因：{{ notebook.hideReason || '待整改' }}），当前重发进度 {{ notebook.republishCount || 0 }} / 2 次
        </template>
      </el-alert>

      <!-- 正文阅读区 -->
      <article class="nb-article-card">
        <NotebookRichViewer :content="notebook.content" />
      </article>

      <!-- 正文页脚互动工具区与评论预留区（当前由 NOTEBOOK_SOCIAL_PREVIEW_ENABLED 开关默认隐藏，社交模块开放后一键启用） -->
      <template v-if="showSocialModules && !isPreviewMode">
        <section class="nb-footer-actions-card">
          <div class="footer-stats-left">
            <span class="stat-chip num-font">
              <el-icon><View /></el-icon>
              <span>浏览 {{ notebook.viewCount || 0 }}</span>
            </span>
            <button
                type="button"
                class="interact-pill-btn"
                :class="{ active: notebook.currentReaction === 'LIKE' }"
                @click="handleToggleReaction('LIKE')"
            >
              <span>👍 赞 {{ notebook.likeCount || 0 }}</span>
            </button>
            <button
                type="button"
                class="interact-pill-btn is-dislike"
                :class="{ active: notebook.currentReaction === 'DISLIKE' }"
                @click="handleToggleReaction('DISLIKE')"
            >
              <span>👎 踩 {{ notebook.dislikeCount || 0 }}</span>
            </button>
          </div>

          <div class="footer-stats-right">
            <button
                type="button"
                class="interact-pill-btn is-fav"
                :class="{ active: Boolean(notebook.favorited) }"
                @click="handleToggleFavorite"
            >
              <el-icon><Star /></el-icon>
              <span>{{ notebook.favorited ? '已收藏' : '收藏' }} {{ notebook.favoriteCount || 0 }}</span>
            </button>
            <button
                v-if="!isAuthor && !isAdmin"
                type="button"
                class="interact-pill-btn is-report"
                :disabled="Boolean(notebook.reported)"
                @click="reportDialogVisible = true"
            >
              <el-icon><Warning /></el-icon>
              <span>{{ notebook.reported ? '已举报' : '举报' }}</span>
            </button>
          </div>
        </section>

        <!-- 评论区预留位置（暂不展示评论数据流） -->
        <section class="nb-comment-slot-card">
          <div class="comment-slot-head">
            <span class="comment-slot-title">评论区</span>
            <span class="comment-slot-badge">预留位置</span>
          </div>
          <div class="comment-slot-body">
            评论功能暂未开启，后续随平台社交互动模块一并上线。
          </div>
        </section>
      </template>

      <NotebookReportDialog
          v-model="reportDialogVisible"
          :notebook-id="notebook.id"
          :notebook-title="notebook.title"
          @submitted="handleReportSubmitted"
      />
    </template>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowDown, ArrowLeft, Delete, Edit, Lock, Star, View, Warning } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import avatarFallback from '@/assets/avatar.jpg'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { canAdminHideItem, promptGovernanceReason } from '@/utils/governance.js'
import {
  NOTEBOOK_SOCIAL_PREVIEW_ENABLED,
  NOTEBOOK_VISIBILITY_OPTIONS,
  estimateReadingStats,
  getNotebookPresetGradient,
  getVisibilityMeta,
} from '@/utils/notebookMedia.js'
import { resolveNotebookBannerSrc } from '@/utils/notebookMediaAssets.js'
import NotebookRichViewer from '@/components/notebook/NotebookRichViewer.vue'
import NotebookReportDialog from '@/components/notebook/NotebookReportDialog.vue'

const route = useRoute()
const router = useRouter()
const currentUser = ref(getStoredLoginUser())

const showSocialModules = NOTEBOOK_SOCIAL_PREVIEW_ENABLED
const loading = ref(false)
const updatingVis = ref(false)
const notebook = ref(null)
const reportDialogVisible = ref(false)
const previewReturnPath = ref('/main/notebook/new')

const isPreviewMode = computed(() => route.name === 'notebookPreview')
const isAdmin = computed(() => Number(currentUser.value?.perm || 0) >= 10)
const isFromBlackRoom = computed(() => route.query.from === 'blackroom')
const isAuthor = computed(() => {
  if (!notebook.value || !currentUser.value || isAdmin.value) return false
  return Number(notebook.value.userId) === Number(currentUser.value.id)
})

const effectiveBanner = computed(() => notebook.value?.banner || notebook.value?.cover || '')
const presetHero = computed(() => getNotebookPresetGradient(effectiveBanner.value))
const isBrightPresetHero = computed(() => Boolean(presetHero.value && !presetHero.value.isNeonDark))
const isNeonPresetHero = computed(() => Boolean(presetHero.value && presetHero.value.isNeonDark))
const heroBgUrl = computed(() => resolveNotebookBannerSrc(effectiveBanner.value))
const visibilityMeta = computed(() => getVisibilityMeta(notebook.value?.visibility))
const readingStats = computed(() => estimateReadingStats(notebook.value?.content || ''))
const formattedUpdatedAt = computed(() => {
  if (!notebook.value?.updatedAt) return ''
  return dayjs(notebook.value.updatedAt).format('YYYY-MM-DD HH:mm')
})

const loadDetail = async () => {
  if (isPreviewMode.value) {
    const uid = currentUser.value?.id || 'guest'
    try {
      const raw = sessionStorage.getItem(`sr_notebook_preview_draft_u${uid}`)
      if (raw) {
        const parsed = JSON.parse(raw)
        if (parsed?.notebook) {
          notebook.value = parsed.notebook
          previewReturnPath.value = parsed.returnPath || '/main/notebook/new'
          return
        }
      }
    } catch {}
    ElMessage.info('暂无草稿预览内容，已返回编辑页')
    router.replace('/main/notebook/new')
    return
  }

  const id = route.params.id
  if (!id) return
  loading.value = true
  try {
    const res = await request.get(`/notebooks/${id}`)
    if (res?.code === 200 && res.data) {
      notebook.value = res.data
      if (showSocialModules) {
        request.post(`/notebooks/${id}/view`).then((vr) => {
          if (vr?.code === 200 && vr.data?.viewCount !== undefined && notebook.value) {
            notebook.value.viewCount = vr.data.viewCount
          }
        }).catch(() => {})
      }
    } else {
      ElMessage.error(res?.msg || '日记不存在或无权限访问')
      router.replace('/main/notebook')
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || '日记加载失败或无访问权限')
    router.replace('/main/notebook')
  } finally {
    loading.value = false
  }
}

watch(
  () => [route.name, route.params.id],
  () => {
    loadDetail()
  },
  { immediate: true }
)

const goBack = () => {
  router.push(isFromBlackRoom.value ? '/main/black-room' : '/main/notebook')
}

const returnFromPreview = () => {
  const uid = currentUser.value?.id || 'guest'
  try {
    sessionStorage.setItem(`sr_notebook_preview_returning_u${uid}`, '1')
  } catch {}
  router.push(previewReturnPath.value || '/main/notebook/new')
}

const goEdit = () => {
  if (!notebook.value?.id) return
  const query = isFromBlackRoom.value || Number(notebook.value.isHidden) === 1 ? { from: 'blackroom' } : {}
  router.push({ path: `/main/notebook/${notebook.value.id}/edit`, query })
}

const handleChangeVisibility = async (nextVis) => {
  if (!notebook.value?.id) return
  updatingVis.value = true
  try {
    const res = await request.put(`/notebooks/${notebook.value.id}/visibility`, { visibility: nextVis })
    if (res?.code === 200) {
      notebook.value.visibility = res.data?.visibility || nextVis
      ElMessage.success(`已调整为「${getVisibilityMeta(notebook.value.visibility).label}」`)
    } else {
      ElMessage.error(res?.msg || '修改可见范围失败')
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || '修改可见范围失败')
  } finally {
    updatingVis.value = false
  }
}

const handleAdminHide = async () => {
  if (!notebook.value) return
  if (!canAdminHideItem(notebook.value)) {
    ElMessage.warning('该日记已达到最多 2 次整改重发上限，不可再隐藏')
    return
  }
  const reason = await promptGovernanceReason({
    title: '隐藏理财日记至小黑屋',
    message: `隐藏「${notebook.value.title}」后将通知作者整改重发（最多 2 次），请填写隐藏原因：`,
    confirmText: '确认隐藏',
  })
  if (!reason) return
  const res = await request.put(`/notebooks/${notebook.value.id}/hide`, { reason })
  if (res?.code === 200) {
    ElMessage.success('已移入小黑屋并通知作者')
    loadDetail()
  } else {
    ElMessage.error(res?.msg || '操作失败')
  }
}

const handleDelete = async () => {
  if (!notebook.value?.id) return
  if (isAdmin.value) {
    const reason = await promptGovernanceReason({
      title: '管理员删除理财日记确认',
      message: '删除该理财日记将通知对应用户并保留 30 天冷静期，请填写删除理由：',
      confirmText: '确认删除',
    })
    if (!reason) return
    const res = await request.delete(`/notebooks/${notebook.value.id}`, { params: { reason } })
    if (res?.code === 200) {
      ElMessage.success('已删除日记')
      goBack()
    } else {
      ElMessage.error(res?.msg || '删除失败')
    }
    return
  }

  try {
    await ElMessageBox.confirm('确定删除这篇理财日记吗？5 分钟内可在「陶片放逐」撤回。', '删除确认', {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'warning',
    })
    const res = await request.delete(`/notebooks/${notebook.value.id}`)
    if (res?.code === 200) {
      ElMessage.success('删除成功')
      goBack()
    } else {
      ElMessage.error(res?.msg || '删除失败')
    }
  } catch {}
}

const handleToggleReaction = async (type) => {
  if (!notebook.value?.id) return
  const res = await request.post(`/notebooks/${notebook.value.id}/reaction`, { type })
  if (res?.code === 200 && res.data) {
    notebook.value.currentReaction = res.data.currentReaction
    notebook.value.likeCount = res.data.likeCount
    notebook.value.dislikeCount = res.data.dislikeCount
  } else {
    ElMessage.error(res?.msg || '操作失败')
  }
}

const handleToggleFavorite = async () => {
  if (!notebook.value?.id) return
  const res = await request.post(`/notebooks/${notebook.value.id}/favorite`)
  if (res?.code === 200 && res.data) {
    notebook.value.favorited = res.data.favorited
    notebook.value.favoriteCount = res.data.favoriteCount
  } else {
    ElMessage.error(res?.msg || '操作失败')
  }
}

const handleReportSubmitted = (data) => {
  if (!notebook.value) return
  notebook.value.reported = true
  if (data?.reportCount !== undefined) {
    notebook.value.reportCount = data.reportCount
  }
}
</script>

<style scoped>
.nb-detail-page {
  max-width: 960px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.nb-hero-banner {
  position: relative;
  min-height: 320px;
  border-radius: 20px;
  overflow: hidden;
  border: 1px solid var(--table-border-color, #d3e1f4);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 20px 26px 26px;
  background: #0f172a;
  box-shadow: 0 20px 44px -14px rgba(15, 23, 42, 0.28);
}

html.dark .nb-hero-banner {
  border-color: var(--table-border-color, #1e2c46);
}

.nb-hero-bg-layer,
.nb-hero-bg-gradient,
.nb-hero-scrim {
  position: absolute;
  inset: 0;
}

.nb-hero-bg-layer {
  background-size: cover;
  background-position: center;
  transition: transform 0.5s ease;
}

.nb-hero-bg-layer.is-blurred-fallback {
  filter: blur(18px) saturate(1.15);
  transform: scale(1.12);
}

.nb-hero-bg-gradient {
  background: radial-gradient(circle at 20% 20%, rgba(var(--theme-rgb, 22, 119, 255), 0.55), #0f172a 75%);
}

.nb-hero-scrim {
  background: linear-gradient(
    180deg,
    rgba(8, 14, 28, 0.34) 0%,
    rgba(8, 14, 28, 0.45) 45%,
    rgba(8, 14, 28, 0.88) 100%
  );
}

.nb-hero-scrim.is-bright {
  background: linear-gradient(
    180deg,
    rgba(255, 255, 255, 0.02) 0%,
    rgba(255, 255, 255, 0.16) 58%,
    rgba(255, 255, 255, 0.46) 100%
  );
}

.nb-hero-scrim.is-neon {
  background: linear-gradient(
    180deg,
    rgba(8, 14, 28, 0.08) 0%,
    rgba(8, 14, 28, 0.16) 55%,
    rgba(8, 14, 28, 0.42) 100%
  );
}

.nb-hero-banner.is-bright-hero {
  background: #f8fafc;
}

.nb-hero-banner.is-bright-hero .nb-hero-title {
  color: #0f172a;
  text-shadow: 0 1px 10px rgba(255, 255, 255, 0.72);
}

.nb-hero-banner.is-bright-hero .nb-hero-meta-row {
  color: #334155;
}

.nb-hero-banner.is-bright-hero .author-name {
  color: #0f172a;
}

.nb-hero-banner.is-bright-hero .hero-vis-badge {
  color: #0f172a;
  background: rgba(255, 255, 255, 0.74);
  border-color: rgba(15, 23, 42, 0.14);
}

.nb-hero-banner.is-bright-hero .glass-pill-btn:not(.is-primary):not(.is-danger):not(.is-warning) {
  color: #0f172a;
  background: rgba(255, 255, 255, 0.76);
  border-color: rgba(15, 23, 42, 0.14);
}

.nb-hero-banner.is-bright-hero .glass-pill-btn:not(.is-primary):not(.is-danger):not(.is-warning):hover:not(:disabled) {
  background: rgba(255, 255, 255, 0.94);
  border-color: rgba(15, 23, 42, 0.28);
}

.nb-hero-banner.is-neon-hero .nb-hero-title {
  text-shadow: 0 2px 14px rgba(8, 14, 28, 0.45);
}

.nb-hero-toolbar,
.nb-hero-footer {
  position: relative;
  z-index: 2;
}

.nb-hero-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}

.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.glass-pill-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  background: rgba(15, 23, 42, 0.54);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  color: #f8fafc;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.2s ease;
}

.glass-pill-btn:hover:not(:disabled) {
  background: rgba(15, 23, 42, 0.78);
  border-color: rgba(255, 255, 255, 0.52);
  transform: translateY(-1px);
}

.glass-pill-btn.is-primary {
  background: linear-gradient(135deg, var(--theme-primary), var(--theme-secondary));
  border-color: transparent;
}

.glass-pill-btn.is-warning {
  background: rgba(217, 119, 6, 0.78);
  border-color: rgba(251, 191, 36, 0.45);
}

.glass-pill-btn.is-danger {
  background: rgba(220, 38, 38, 0.72);
  border-color: rgba(248, 113, 113, 0.45);
}

.glass-pill-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.nb-hero-footer {
  margin-top: 48px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.hero-badges-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.hero-vis-badge,
.hero-hidden-badge {
  font-size: 12px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  color: #f8fafc;
  background: rgba(255, 255, 255, 0.18);
  border: 1px solid rgba(255, 255, 255, 0.26);
  backdrop-filter: blur(8px);
}

.hero-hidden-badge {
  background: rgba(245, 158, 11, 0.85);
  border-color: transparent;
}

.nb-hero-title {
  margin: 0;
  font-size: calc(28px * var(--app-font-scale, 1));
  font-weight: 800;
  line-height: 1.3;
  color: #ffffff;
  text-shadow: 0 2px 12px rgba(0, 0, 0, 0.45);
}

.nb-hero-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 10px;
  font-size: 13px;
  color: rgba(241, 245, 249, 0.9);
}

.author-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.author-name {
  font-weight: 600;
  color: #ffffff;
}

.meta-sep {
  opacity: 0.5;
}

.nb-article-card {
  padding: 30px 36px;
  border-radius: 20px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  box-shadow: 0 12px 32px -12px rgba(15, 23, 42, 0.1);
}

html.dark .nb-article-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.nb-footer-actions-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  padding: 16px 24px;
  border-radius: 16px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
}

html.dark .nb-footer-actions-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.footer-stats-left,
.footer-stats-right {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.stat-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  padding: 0 6px;
}

.interact-pill-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-alt-bg, #f8fafc);
  color: var(--el-text-color-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

html.dark .interact-pill-btn {
  background: #101829;
  border-color: var(--table-border-color, #1e2c46);
}

.interact-pill-btn.active {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.12);
}

.interact-pill-btn.is-fav.active {
  border-color: #f59e0b;
  color: #d97706;
  background: rgba(245, 158, 11, 0.14);
}

.nb-comment-slot-card {
  padding: 20px 24px;
  border-radius: 16px;
  border: 1px dashed var(--table-border-color, #cbd5e1);
  background: var(--table-row-bg, #ffffff);
}

html.dark .nb-comment-slot-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.comment-slot-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.comment-slot-title {
  font-size: 15px;
  font-weight: 700;
}

.comment-slot-badge {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(148, 163, 184, 0.16);
  color: var(--el-text-color-secondary);
}

.comment-slot-body {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
</style>
