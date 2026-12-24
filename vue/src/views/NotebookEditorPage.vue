<template>
  <div class="nb-editor-page">
    <!-- 顶部吸顶操作 bar -->
    <div class="nb-page-topbar">
      <div class="topbar-left">
        <el-button plain @click="handleBack">
          <el-icon style="margin-right: 4px"><ArrowLeft /></el-icon>
          {{ isFromBlackRoom ? '返回小黑屋' : '返回日记列表' }}
        </el-button>
        <span class="page-mode-pill" :class="{ 'is-republish': isHiddenRepublish }">
          {{ pageTitleLabel }}
        </span>
        <span v-if="draftSavedAt" class="draft-hint num-font">
          本地草稿已暂存 · {{ draftSavedAt }}
        </span>
      </div>

      <div class="topbar-actions">
        <el-button
            v-if="isEditMode && form.id"
            plain
            :disabled="saving"
            @click="goDetailPreview"
        >
          查看展示页
        </el-button>

        <el-button
            type="primary"
            class="publish-gradient-btn"
            :loading="saving"
            :disabled="loading"
            @click="handleSubmit"
        >
          {{ submitButtonText }}
        </el-button>
      </div>
    </div>

    <!-- 小黑屋整改横幅 -->
    <el-alert
        v-if="isHiddenRepublish"
        type="warning"
        show-icon
        :closable="false"
        class="blackroom-banner"
    >
      <template #title>
        该日记当前处于「小黑屋」整改状态（隐藏原因：{{ form.hideReason || '内容待整改' }}）· 剩余可重新发布次数：{{ Math.max(0, 2 - (form.republishCount || 0)) }} / 2 次
      </template>
    </el-alert>

    <!-- 草稿恢复提示 -->
    <el-alert
        v-if="pendingDraftData"
        type="info"
        show-icon
        :closable="false"
        class="draft-restore-banner"
    >
      <template #title>
        <div class="draft-banner-row">
          <span>检测到上次未发布的本地草稿「{{ pendingDraftData.title || '无标题日记' }}」（{{ pendingDraftData.savedAt }}）</span>
          <div class="draft-banner-btns">
            <el-button size="small" type="primary" @click="restoreLocalDraft">恢复草稿</el-button>
            <el-button size="small" link @click="discardLocalDraft">丢弃</el-button>
          </div>
        </div>
      </template>
    </el-alert>

    <!-- 双栏响应式主体（左沉浸写作画布，右视觉与发布配置面板） -->
    <div v-loading="loading" class="nb-editor-workspace">
      <div class="nb-canvas-column">
        <div class="title-card">
          <input
              v-model="form.title"
              type="text"
              maxlength="120"
              class="nb-headline-input"
              placeholder="请输入日记标题（必填，如：12月收支复盘与基金定投笔记）"
              @input="markDirty"
          />
          <div class="title-sub-row">
            <span>作者：{{ currentUser.nickname || currentUser.username }}</span>
            <span class="num-font">{{ (form.title || '').length }} / 120</span>
          </div>
        </div>

        <NotebookEditor
            v-model="form.content"
            @dirty="markDirty"
        />
      </div>

      <aside class="nb-side-column">
        <!-- 封面图设置（4:3 必填） -->
        <div class="side-panel-card">
          <div class="side-card-head">
            <div>
              <h4 class="side-card-title">日记封面图 <span class="req-star">*</span></h4>
              <span class="side-card-sub">列表卡片封面 · 比例 4:3</span>
            </div>
            <el-button size="small" type="primary" plain @click="openCoverCropper">
              {{ form.cover ? '更换 / 裁剪' : '上传并裁剪' }}
            </el-button>
          </div>

          <div class="cover-preview-frame" @click="openCoverCropper">
            <img v-if="form.cover" :src="form.cover" alt="日记封面" class="preview-cover-img" />
            <div v-else class="preview-empty-box">
              <el-icon :size="24"><Picture /></el-icon>
              <span>点击上传 4:3 封面图</span>
            </div>
          </div>
        </div>

        <!-- 展示页顶部背景图（21:9 可选） -->
        <div class="side-panel-card">
          <div class="side-card-head">
            <div>
              <h4 class="side-card-title">展示页背景图</h4>
              <span class="side-card-sub">详情页顶部横幅 · 比例 21:9（可选）</span>
            </div>
            <div class="side-head-btns">
              <el-button
                  v-if="form.banner"
                  size="small"
                  type="danger"
                  link
                  @click="clearBanner"
              >
                清除
              </el-button>
              <el-button size="small" plain @click="openBannerCropper">
                {{ form.banner ? '调整' : '上传裁剪' }}
              </el-button>
            </div>
          </div>

          <div class="banner-preview-frame" @click="openBannerCropper">
            <img v-if="form.banner" :src="form.banner" alt="展示页背景图" class="preview-banner-img" />
            <img
                v-else-if="form.cover"
                :src="form.cover"
                alt="默认复用封面模糊背景"
                class="preview-banner-fallback"
            />
            <div v-else class="preview-empty-box is-banner">
              <el-icon :size="22"><Picture /></el-icon>
              <span>上传 21:9 背景大图</span>
            </div>

            <div v-if="form.banner || form.cover" class="banner-sim-overlay">
              <span class="sim-title">{{ form.title || '展示页标题效果预览' }}</span>
              <span v-if="!form.banner" class="sim-fallback-tag">未传背景图：展示页将模糊复用封面</span>
            </div>
          </div>
        </div>

        <!-- 可见范围设置 -->
        <div class="side-panel-card">
          <h4 class="side-card-title" style="margin-bottom: 10px">可见范围</h4>
          <div class="vis-radio-list">
            <label
                v-for="opt in NOTEBOOK_VISIBILITY_OPTIONS"
                :key="opt.value"
                class="vis-radio-card"
                :class="{ active: form.visibility === opt.value }"
            >
              <input
                  v-model="form.visibility"
                  type="radio"
                  :value="opt.value"
                  style="display: none"
                  @change="markDirty"
              />
              <div class="vis-radio-top">
                <span class="vis-radio-name">{{ opt.label }}</span>
                <el-tag size="small" :type="opt.tagType" effect="plain">{{ opt.shortLabel }}</el-tag>
              </div>
              <div class="vis-radio-desc">{{ opt.desc }}</div>
            </label>
          </div>
        </div>
      </aside>
    </div>

    <!-- 封面图裁剪器 (4:3 -> 800x600) -->
    <ImageCropperDialog
        v-model="coverCropVisible"
        title="裁剪日记封面图 (4:3)"
        ratio-text="4:3"
        :aspect-ratio="4 / 3"
        :output-width="800"
        :output-height="600"
        :initial-src="form.cover || ''"
        file-name-prefix="notebook-cover"
        @uploaded="handleCoverUploaded"
    />

    <!-- 背景图裁剪器 (21:9 -> 1470x630) -->
    <ImageCropperDialog
        v-model="bannerCropVisible"
        title="裁剪展示页顶部背景图 (21:9)"
        ratio-text="21:9"
        :aspect-ratio="21 / 9"
        :output-width="1470"
        :output-height="630"
        :initial-src="form.banner || form.cover || ''"
        file-name-prefix="notebook-banner"
        @uploaded="handleBannerUploaded"
    />
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Picture } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { NOTEBOOK_VISIBILITY_OPTIONS } from '@/utils/notebookMedia.js'
import ImageCropperDialog from '@/components/ImageCropperDialog.vue'
import NotebookEditor from '@/components/notebook/NotebookEditor.vue'

const route = useRoute()
const router = useRouter()
const currentUser = ref(getStoredLoginUser())

if (Number(currentUser.value?.perm || 0) >= 10 || currentUser.value?.role !== 'USER') {
  ElMessage.warning('管理员账户仅支持审核与查看日记，无法新建或编辑个人日记')
  router.replace('/main/notebook')
}

const isEditMode = computed(() => Boolean(route.params.id))
const isFromBlackRoom = computed(() => route.query.from === 'blackroom')
const isHiddenRepublish = computed(() => isEditMode.value && Number(form.isHidden || 0) === 1)

const loading = ref(false)
const saving = ref(false)
const dirty = ref(false)
const skipLeaveGuard = ref(false)
const draftSavedAt = ref('')
const pendingDraftData = ref(null)

const coverCropVisible = ref(false)
const bannerCropVisible = ref(false)

const form = reactive({
  id: null,
  title: '',
  cover: '',
  banner: '',
  visibility: 'PRIVATE',
  content: '',
  isHidden: 0,
  hideReason: '',
  republishCount: 0,
})

const draftStorageKey = computed(() => {
  const uid = currentUser.value?.id || 'guest'
  return isEditMode.value
    ? `sr_notebook_draft_edit_${route.params.id}_u${uid}`
    : `sr_notebook_draft_new_u${uid}`
})

const pageTitleLabel = computed(() => {
  if (isHiddenRepublish.value) return '小黑屋整改重发'
  return isEditMode.value ? '编辑理财日记' : '撰写新日记'
})

const submitButtonText = computed(() => {
  if (isHiddenRepublish.value) return '保存并重新发布'
  return isEditMode.value ? '保存修改' : '发布日记'
})

let draftTimer = null
const markDirty = () => {
  dirty.value = true
  if (draftTimer) clearTimeout(draftTimer)
  draftTimer = setTimeout(saveLocalDraft, 700)
}

const saveLocalDraft = () => {
  if (loading.value || !dirty.value) return
  try {
    const timeLabel = dayjs().format('HH:mm:ss')
    localStorage.setItem(
      draftStorageKey.value,
      JSON.stringify({
        title: form.title,
        cover: form.cover,
        banner: form.banner,
        visibility: form.visibility,
        content: form.content,
        savedAt: timeLabel,
      })
    )
    draftSavedAt.value = timeLabel
  } catch {
    // 忽略本地存储空间受限
  }
}

const checkLocalDraft = () => {
  pendingDraftData.value = null
  try {
    const raw = localStorage.getItem(draftStorageKey.value)
    if (!raw) return
    const parsed = JSON.parse(raw)
    if (parsed && (parsed.title || parsed.content || parsed.cover || parsed.banner)) {
      pendingDraftData.value = parsed
    }
  } catch {
    localStorage.removeItem(draftStorageKey.value)
  }
}

const restoreLocalDraft = () => {
  if (!pendingDraftData.value) return
  form.title = pendingDraftData.value.title || form.title
  form.cover = pendingDraftData.value.cover || form.cover
  form.banner = pendingDraftData.value.banner !== undefined ? pendingDraftData.value.banner : form.banner
  form.visibility = pendingDraftData.value.visibility || form.visibility
  form.content = pendingDraftData.value.content || form.content
  draftSavedAt.value = pendingDraftData.value.savedAt || ''
  pendingDraftData.value = null
  dirty.value = true
  ElMessage.success('已恢复本地暂存草稿')
}

const discardLocalDraft = () => {
  pendingDraftData.value = null
  try {
    localStorage.removeItem(draftStorageKey.value)
  } catch {}
}

const loadNotebookForEdit = async () => {
  const id = route.params.id
  if (!id) {
    Object.assign(form, {
      id: null,
      title: '',
      cover: '',
      banner: '',
      visibility: 'PRIVATE',
      content: '',
      isHidden: 0,
      hideReason: '',
      republishCount: 0,
    })
    dirty.value = false
    draftSavedAt.value = ''
    checkLocalDraft()
    return
  }

  loading.value = true
  try {
    const res = await request.get(`/notebooks/${id}`)
    if (res?.code === 200 && res.data) {
      const d = res.data
      Object.assign(form, {
        id: d.id,
        title: d.title || '',
        cover: d.cover || '',
        banner: d.banner || '',
        visibility: d.visibility || 'PRIVATE',
        content: d.content || '',
        isHidden: d.isHidden || 0,
        hideReason: d.hideReason || '',
        republishCount: d.republishCount || 0,
      })
      dirty.value = false
      draftSavedAt.value = ''
      checkLocalDraft()
    } else {
      ElMessage.error(res?.msg || '加载日记信息失败')
      skipLeaveGuard.value = true
      router.replace('/main/notebook')
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || '无法加载该日记或无访问权限')
    skipLeaveGuard.value = true
    router.replace('/main/notebook')
  } finally {
    loading.value = false
  }
}

watch(
  () => route.params.id,
  () => {
    loadNotebookForEdit()
  },
  { immediate: true }
)

const openCoverCropper = () => {
  coverCropVisible.value = true
}

const openBannerCropper = () => {
  bannerCropVisible.value = true
}

const handleCoverUploaded = (url) => {
  form.cover = url
  markDirty()
}

const handleBannerUploaded = (url) => {
  form.banner = url
  markDirty()
}

const clearBanner = () => {
  form.banner = ''
  markDirty()
}

const handleSubmit = async () => {
  if (!form.title || !form.title.trim()) {
    ElMessage.warning('请输入日记标题')
    return
  }
  if (!form.cover) {
    ElMessage.warning('请先上传并裁剪日记封面图')
    return
  }
  saving.value = true
  try {
    const payload = {
      id: form.id,
      title: form.title.trim(),
      cover: form.cover,
      banner: form.banner || '',
      visibility: form.visibility || 'PRIVATE',
      content: form.content || '',
    }
    let res
    if (isHiddenRepublish.value) {
      res = await request.put(`/notebooks/${form.id}/republish`, payload)
    } else if (isEditMode.value) {
      res = await request.put(`/notebooks/${form.id}`, payload)
    } else {
      res = await request.post('/notebooks', payload)
    }

    if (res?.code === 200) {
      discardLocalDraft()
      dirty.value = false
      skipLeaveGuard.value = true
      ElMessage.success(isHiddenRepublish.value ? '整改内容已提交并重新发布' : isEditMode.value ? '日记保存成功' : '日记发布成功')
      if (isFromBlackRoom.value) {
        router.push('/main/black-room')
      } else if (isEditMode.value && form.id) {
        router.push(`/main/notebook/${form.id}`)
      } else {
        router.push('/main/notebook')
      }
    } else {
      ElMessage.error(res?.msg || '保存失败')
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || err?.message || '提交失败')
  } finally {
    saving.value = false
  }
}

const handleBack = () => {
  router.push(isFromBlackRoom.value ? '/main/black-room' : '/main/notebook')
}

const goDetailPreview = () => {
  if (form.id) {
    router.push(`/main/notebook/${form.id}`)
  }
}

onBeforeRouteLeave(async () => {
  if (skipLeaveGuard.value || !dirty.value) {
    return true
  }
  try {
    await ElMessageBox.confirm(
      '当前日记尚有未提交的修改（已暂存本地草稿），确认直接离开编辑页吗？',
      '未保存提醒',
      { confirmButtonText: '确认离开', cancelButtonText: '继续编辑', type: 'warning' }
    )
    return true
  } catch {
    return false
  }
})

onBeforeUnmount(() => {
  if (draftTimer) clearTimeout(draftTimer)
})
</script>

<style scoped>
.nb-editor-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 1320px;
  margin: 0 auto;
}

.nb-page-topbar {
  position: sticky;
  top: -20px;
  z-index: 25;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
  padding: 12px 18px;
  border-radius: 16px;
  background: var(--mica-bg-light, rgba(255, 255, 255, 0.88));
  backdrop-filter: blur(18px) saturate(180%);
  -webkit-backdrop-filter: blur(18px) saturate(180%);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: 0 8px 24px -8px rgba(15, 23, 42, 0.12);
}

html.dark .nb-page-topbar {
  background: rgba(12, 19, 34, 0.9);
  border-color: var(--table-border-color, #1e2c46);
}

.topbar-left,
.topbar-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.page-mode-pill {
  font-size: 13px;
  font-weight: 700;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.1);
  color: var(--el-color-primary);
}

.page-mode-pill.is-republish {
  background: rgba(245, 158, 11, 0.14);
  color: #d97706;
}

.draft-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.publish-gradient-btn {
  background: linear-gradient(135deg, var(--theme-primary), var(--theme-secondary)) !important;
  border: none !important;
  font-weight: 600;
}

.draft-banner-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
}

.draft-banner-btns {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.nb-editor-workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 330px;
  gap: 20px;
  align-items: start;
}

@media (max-width: 1180px) {
  .nb-editor-workspace {
    grid-template-columns: minmax(0, 1fr);
  }
}

.nb-canvas-column {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.title-card {
  padding: 20px 24px 16px;
  border-radius: 16px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
}

html.dark .title-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.nb-headline-input {
  width: 100%;
  border: none;
  outline: none;
  background: transparent;
  color: var(--el-text-color-primary);
  font-size: calc(24px * var(--app-font-scale, 1));
  font-weight: 800;
  line-height: 1.35;
}

.nb-headline-input::placeholder {
  color: var(--el-text-color-placeholder);
  font-weight: 600;
}

.title-sub-row {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--table-border-color, #e2e8f0);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

html.dark .title-sub-row {
  border-top-color: var(--table-border-color, #1e2c46);
}

.nb-side-column {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.side-panel-card {
  padding: 16px 18px;
  border-radius: 16px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
}

html.dark .side-panel-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.side-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.side-card-title {
  margin: 0;
  font-size: 14.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.req-star {
  color: #ef4444;
}

.side-card-sub {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.side-head-btns {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.cover-preview-frame {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: 12px;
  overflow: hidden;
  border: 1px dashed var(--table-border-color, #cbd5e1);
  background: var(--table-row-alt-bg, #f8fafc);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}

html.dark .cover-preview-frame {
  background: #0f172a;
  border-color: var(--table-border-color, #1e2c46);
}

.preview-cover-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.banner-preview-frame {
  position: relative;
  width: 100%;
  aspect-ratio: 21 / 9;
  border-radius: 12px;
  overflow: hidden;
  border: 1px dashed var(--table-border-color, #cbd5e1);
  background: #0f172a;
  cursor: pointer;
}

.preview-banner-img,
.preview-banner-fallback {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.preview-banner-fallback {
  filter: blur(10px) saturate(1.1);
  transform: scale(1.12);
}

.banner-sim-overlay {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.15) 0%, rgba(15, 23, 42, 0.82) 100%);
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  gap: 2px;
}

.sim-title {
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sim-fallback-tag {
  color: rgba(226, 232, 240, 0.86);
  font-size: 11px;
}

.preview-empty-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12.5px;
  height: 100%;
}

.preview-empty-box.is-banner {
  position: relative;
  z-index: 2;
  color: rgba(241, 245, 249, 0.82);
}

.vis-radio-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.vis-radio-card {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  cursor: pointer;
  transition: all 0.18s ease;
}

.vis-radio-card.active {
  border-color: var(--el-color-primary);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.08);
}

.vis-radio-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.vis-radio-name {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.vis-radio-desc {
  margin-top: 3px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
