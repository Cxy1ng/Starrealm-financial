<template>
  <div class="nb-editor-page">
    <PageSkeleton v-if="showSkeleton" variant="blog-editor" />
    <template v-else>
    <!-- 顶部吸顶操作 bar -->
    <div class="nb-page-topbar">
      <div class="topbar-left">
        <el-button plain @click="handleBack">
          <el-icon style="margin-right: 4px"><ArrowLeft /></el-icon>
          {{ isFromBlackRoom ? t('blog.editorPage.backToBlackRoom') : t('blog.editorPage.backToBlogList') }}
        </el-button>
        <span class="page-mode-pill" :class="{ 'is-republish': isHiddenRepublish }">
          {{ pageTitleLabel }}
        </span>
        <span v-if="draftSavedAt" class="draft-hint num-font">
          {{ t('blog.editorPage.draftSavedAt', { time: draftSavedAt }) }}
        </span>
      </div>

      <div class="topbar-actions">
        <el-button
            plain
            :loading="manualSaving"
            :disabled="loading || saving"
            @click="handleManualSave"
        >
          {{ t('blog.editorPage.manualSaveBtn') }}
        </el-button>

        <el-button
            plain
            :disabled="loading || saving || manualSaving"
            @click="handlePreviewDetail"
        >
          {{ t('blog.editorPage.previewBtn') }}
        </el-button>

        <el-button
            type="primary"
            class="publish-gradient-btn"
            :loading="saving"
            :disabled="loading || manualSaving"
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
        {{ t('blog.editorPage.blackRoomBanner', { reason: form.hideReason || t('blog.editorPage.defaultHideReason'), left: Math.max(0, 2 - (form.republishCount || 0)) }) }}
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
          <span>{{ t('blog.editorPage.draftPromptTitle', { title: pendingDraftData.title || t('blog.editorPage.untitledBlog'), time: pendingDraftData.savedAt }) }}</span>
          <div class="draft-banner-btns">
            <el-button size="small" type="primary" @click="restoreLocalDraft">{{ t('blog.editorPage.restoreDraftBtn') }}</el-button>
            <el-button size="small" link @click="discardLocalDraft">{{ t('blog.editorPage.discardDraftBtn') }}</el-button>
          </div>
        </div>
      </template>
    </el-alert>

    <!-- 双栏响应式主体（左沉浸写作画布，右视觉与发布配置面板） -->
    <div class="nb-editor-workspace">
      <div class="nb-canvas-column">
        <div class="title-card">
          <input
              v-model="form.title"
              type="text"
              maxlength="120"
              class="nb-headline-input"
              :placeholder="t('blog.editorPage.titlePh')"
              @input="markDirty"
          />
          <div class="title-sub-row">
            <span>{{ t('blog.editorPage.authorLabel', { name: currentUser.nickname || currentUser.username }) }}</span>
            <span class="num-font">{{ (form.title || '').length }} / 120</span>
          </div>
        </div>

        <BlogEditor
            v-model="form.content"
            @dirty="markDirty"
        />
      </div>

      <aside class="nb-side-column">
        <!-- 封面图设置（4:3 必填） -->
        <div class="side-panel-card">
          <div class="side-card-head">
            <div>
              <h4 class="side-card-title">{{ t('blog.editorPage.coverTitle') }} <span class="req-star">*</span></h4>
              <span class="side-card-sub">{{ t('blog.editorPage.coverSub') }}</span>
            </div>
            <el-button size="small" type="primary" plain @click="openCoverCropper">
              {{ form.cover ? t('blog.editorPage.coverReplaceBtn') : t('blog.editorPage.coverUploadBtn') }}
            </el-button>
          </div>

          <div class="cover-preview-frame" @click="openCoverCropper">
            <img
                v-if="form.cover"
                :src="coverLoadBroken ? blogCoverFallback : resolveBlogCoverSrc(form.cover)"
                :alt="t('blog.editorPage.coverAlt')"
                class="preview-cover-img"
                @error="coverLoadBroken = true"
            />
            <div v-else class="preview-empty-box">
              <el-icon :size="24"><Picture /></el-icon>
              <span>{{ t('blog.editorPage.coverEmptyClick') }}</span>
            </div>
          </div>

          <div class="preset-strip">
            <div class="preset-strip-head">
              <span class="preset-strip-label">{{ t('blog.editorPage.presetGradientLabel') }}</span>
              <span v-if="activeCoverPreset" class="preset-active-name">{{ t(`blog.presets.${activeCoverPreset.key}`) }}</span>
            </div>
            <div class="preset-swatch-grid">
              <button
                  v-for="preset in BLOG_VISUAL_PRESETS"
                  :key="`cover-${preset.key}`"
                  type="button"
                  class="preset-swatch-btn"
                  :class="{ active: form.cover === preset.token }"
                  :title="t(`blog.presets.${preset.key}`)"
                  @click="selectPresetCover(preset.token)"
              >
                <img
                    :src="preset.coverUrl"
                    :alt="t(`blog.presets.${preset.key}`)"
                    loading="lazy"
                    decoding="async"
                    class="preset-swatch-img"
                />
                <span v-if="form.cover === preset.token" class="swatch-check" :class="{ 'is-bright': !preset.isNeonDark }">✓</span>
              </button>
            </div>
          </div>
        </div>

        <!-- 展示页顶部背景图（21:9 可选） -->
        <div class="side-panel-card">
          <div class="side-card-head">
            <div>
              <h4 class="side-card-title">{{ t('blog.editorPage.bannerTitle') }}</h4>
              <span class="side-card-sub">{{ t('blog.editorPage.bannerSub') }}</span>
            </div>
            <div class="side-head-btns">
              <el-button
                  v-if="form.banner"
                  size="small"
                  type="danger"
                  link
                  @click="clearBanner"
              >
                {{ t('blog.editorPage.clearBtn') }}
              </el-button>
              <el-button size="small" plain @click="openBannerCropper">
                {{ form.banner ? t('blog.editorPage.bannerAdjustBtn') : t('blog.editorPage.bannerUploadBtn') }}
              </el-button>
            </div>
          </div>

          <div class="banner-preview-frame" :class="{ 'is-aurora': isBannerPreset }" @click="openBannerCropper">
            <img
                v-if="form.banner"
                :src="bannerLoadBroken ? blogCoverFallback : resolveBlogBannerSrc(form.banner)"
                :alt="t('blog.editorPage.bannerAlt')"
                class="preview-banner-img"
                @error="bannerLoadBroken = true"
            />
            <img
                v-else-if="form.cover"
                :src="coverLoadBroken ? blogCoverFallback : resolveBlogBannerSrc(form.cover)"
                :alt="t('blog.editorPage.bannerFallbackAlt')"
                class="preview-banner-fallback"
                :class="{ 'is-preset-cover': isCoverPreset || coverLoadBroken }"
                @error="coverLoadBroken = true"
            />
            <div v-else class="preview-empty-box is-banner">
              <el-icon :size="22"><Picture /></el-icon>
              <span>{{ t('blog.editorPage.bannerEmptyClick') }}</span>
            </div>

            <div
                v-if="form.banner || form.cover"
                class="banner-sim-overlay"
                :class="{
                  'is-bright-preset': isBannerPreset && !isBannerNeonDark,
                  'is-neon-preset': isBannerPreset && isBannerNeonDark,
                }"
            >
              <span class="sim-title">{{ form.title || t('blog.editorPage.simTitleFallback') }}</span>
              <span v-if="!form.banner" class="sim-fallback-tag">{{ t('blog.editorPage.simFallbackTag') }}</span>
            </div>
          </div>

          <div class="preset-strip">
            <div class="preset-strip-head">
              <span class="preset-strip-label">{{ t('blog.editorPage.presetGradientLabel') }}</span>
              <span v-if="activeBannerPreset" class="preset-active-name">{{ t(`blog.presets.${activeBannerPreset.key}`) }}</span>
            </div>
            <div class="preset-swatch-grid">
              <button
                  v-for="preset in BLOG_VISUAL_PRESETS"
                  :key="`banner-${preset.key}`"
                  type="button"
                  class="preset-swatch-btn"
                  :class="{ active: form.banner === preset.token }"
                  :title="t(`blog.presets.${preset.key}`)"
                  @click="selectPresetBanner(preset.token)"
              >
                <img
                    :src="preset.bannerUrl"
                    :alt="t(`blog.presets.${preset.key}`)"
                    loading="lazy"
                    decoding="async"
                    class="preset-swatch-img"
                />
                <span v-if="form.banner === preset.token" class="swatch-check" :class="{ 'is-bright': !preset.isNeonDark }">✓</span>
              </button>
            </div>
          </div>
        </div>

        <!-- 可见范围设置 -->
        <div class="side-panel-card">
          <h4 class="side-card-title" style="margin-bottom: 10px">{{ t('blog.editorPage.visibilityTitle') }}</h4>
          <div class="vis-radio-list">
            <label
                v-for="opt in BLOG_VISIBILITY_OPTIONS"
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
                <span class="vis-radio-name">{{ t(`blog.vis.${opt.value}.label`) }}</span>
                <el-tag size="small" :type="opt.tagType" effect="plain">{{ t(`blog.vis.${opt.value}.shortLabel`) }}</el-tag>
              </div>
              <div class="vis-radio-desc">{{ t(`blog.vis.${opt.value}.desc`) }}</div>
            </label>
          </div>
        </div>
      </aside>
    </div>
    </template>

    <!-- 封面图裁剪器 (4:3 -> 800x600) -->
    <ImageCropperDialog
        v-model="coverCropVisible"
        :title="t('blog.editorPage.cropCoverTitle')"
        ratio-text="4:3"
        :aspect-ratio="4 / 3"
        :output-width="800"
        :output-height="600"
        :initial-src="isBlogPresetGradient(form.cover) ? '' : (form.cover || '')"
        file-name-prefix="blog-cover"
        @uploaded="handleCoverUploaded"
    />

    <!-- 背景图裁剪器 (21:9 -> 1470x630) -->
    <ImageCropperDialog
        v-model="bannerCropVisible"
        :title="t('blog.editorPage.cropBannerTitle')"
        ratio-text="21:9"
        :aspect-ratio="21 / 9"
        :output-width="1470"
        :output-height="630"
        :initial-src="isBlogPresetGradient(form.banner || form.cover) ? '' : (form.banner || form.cover || '')"
        file-name-prefix="blog-banner"
        @uploaded="handleBannerUploaded"
    />
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ArrowLeft, Picture } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import request from '@/utils/request.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { clearBreadcrumbContext, resolveBreadcrumbKey, setBreadcrumbContext } from '@/utils/breadcrumb.js'
import {
  BLOG_VISIBILITY_OPTIONS,
  getBlogPresetGradient,
  isBlogPresetGradient,
} from '@/utils/blogMedia.js'
import {
  BLOG_VISUAL_PRESETS,
  getBlogCoverFallbackSrc,
  resolveBlogBannerSrc,
  resolveBlogCoverSrc,
} from '@/utils/blogMediaAssets.js'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import ImageCropperDialog from '@/components/ImageCropperDialog.vue'
import BlogEditor from '@/components/blog/BlogEditor.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const currentUser = ref(getStoredLoginUser())

if (Number(currentUser.value?.perm || 0) >= 10 || currentUser.value?.role !== 'USER') {
  ElMessage.warning(t('blog.editorPage.adminBlockedWarn'))
  router.replace('/main/blog')
}

const isEditMode = computed(() => Boolean(route.params.id))
const isFromBlackRoom = computed(() => route.query.from === 'blackroom')
const isHiddenRepublish = computed(() => isEditMode.value && Number(form.isHidden || 0) === 1)

const loading = ref(false)
const { showSkeleton, beginLoad, endLoad } = useSkeletonBuffer({
  initialShow: Boolean(route.params.id)
})
const saving = ref(false)
const manualSaving = ref(false)
const dirty = ref(false)
const skipLeaveGuard = ref(false)
const draftSavedAt = ref('')
const pendingDraftData = ref(null)

const previewDraftStorageKey = computed(() => {
  const uid = currentUser.value?.id || 'guest'
  return `sr_blog_preview_draft_u${uid}`
})
const previewReturnFlagKey = computed(() => {
  const uid = currentUser.value?.id || 'guest'
  return `sr_blog_preview_returning_u${uid}`
})
const activeCoverPreset = computed(() => getBlogPresetGradient(form.cover))
const activeBannerPreset = computed(() => getBlogPresetGradient(form.banner))
const isCoverPreset = computed(() => Boolean(activeCoverPreset.value))
const effectiveBannerPreset = computed(() => getBlogPresetGradient(form.banner || form.cover || ''))
const isBannerPreset = computed(() => Boolean(effectiveBannerPreset.value))
const isBannerNeonDark = computed(() => Boolean(effectiveBannerPreset.value?.isNeonDark))

const coverCropVisible = ref(false)
const bannerCropVisible = ref(false)
const blogCoverFallback = getBlogCoverFallbackSrc()
const coverLoadBroken = ref(false)
const bannerLoadBroken = ref(false)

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

watch(() => form.cover, () => {
  coverLoadBroken.value = false
})

watch(() => form.banner, () => {
  bannerLoadBroken.value = false
})

const draftStorageKey = computed(() => {
  const uid = currentUser.value?.id || 'guest'
  return isEditMode.value
    ? `sr_blog_draft_edit_${route.params.id}_u${uid}`
    : `sr_blog_draft_new_u${uid}`
})

const pageTitleLabel = computed(() => {
  if (isHiddenRepublish.value) return t('blog.editorPage.modeRepublish')
  return isEditMode.value ? t('blog.editorPage.modeEdit') : t('blog.editorPage.modeCreate')
})

const submitButtonText = computed(() => {
  if (isHiddenRepublish.value) return t('blog.editorPage.submitRepublish')
  return isEditMode.value ? t('blog.editorPage.submitEdit') : t('blog.editorPage.submitCreate')
})

let draftTimer = null
const markDirty = () => {
  dirty.value = true
  if (draftTimer) clearTimeout(draftTimer)
  draftTimer = setTimeout(saveLocalDraft, 700)
}

const saveLocalDraft = (force = false) => {
  if (loading.value || (!force && !dirty.value)) return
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

const applyPreviewReturnIfNeeded = () => {
  try {
    const returning = sessionStorage.getItem(previewReturnFlagKey.value)
    if (!returning) return false
    sessionStorage.removeItem(previewReturnFlagKey.value)
    const raw = sessionStorage.getItem(previewDraftStorageKey.value)
    if (!raw) return false
    const parsed = JSON.parse(raw)
    if (!parsed?.blog || parsed.returnPath !== route.fullPath) return false
    const b = parsed.blog
    form.title = parsed.rawTitle !== undefined ? parsed.rawTitle : (b.title || '')
    form.cover = b.cover || ''
    form.banner = b.banner || ''
    form.visibility = b.visibility || 'PRIVATE'
    form.content = parsed.rawContent !== undefined ? parsed.rawContent : (b.content || '')
    pendingDraftData.value = null
    dirty.value = Boolean(parsed.wasDirty)
    return true
  } catch {
    return false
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
  ElMessage.success(t('blog.editorPage.draftRestoredToast'))
}

const discardLocalDraft = () => {
  pendingDraftData.value = null
  try {
    localStorage.removeItem(draftStorageKey.value)
  } catch {}
}

const loadBlogForEdit = async () => {
  const id = route.params.id
  if (!id) {
    endLoad()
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
    if (!applyPreviewReturnIfNeeded()) {
      checkLocalDraft()
    }
    return
  }

  const seq = beginLoad({ immediate: true })
  loading.value = true
  try {
    const res = await request.get(`/blogs/${id}`)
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
      if (!applyPreviewReturnIfNeeded()) {
        checkLocalDraft()
      }
    } else {
      ElMessage.error(res?.msg || t('blog.editorPage.loadEditFailed'))
      skipLeaveGuard.value = true
      router.replace('/main/blog')
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || t('blog.editorPage.noEditPermission'))
    skipLeaveGuard.value = true
    router.replace('/main/blog')
  } finally {
    loading.value = false
    endLoad(seq)
  }
}

watch(
  () => route.params.id,
  () => {
    loadBlogForEdit()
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

const selectPresetCover = (token) => {
  form.cover = token
  markDirty()
}

const selectPresetBanner = (token) => {
  form.banner = token
  markDirty()
}

const handleManualSave = async () => {
  if (isEditMode.value && !isHiddenRepublish.value && form.id) {
    if (!form.title || !form.title.trim()) {
      ElMessage.warning(t('blog.editorPage.titleRequiredWarn'))
      return
    }
    if (!form.cover) {
      ElMessage.warning(t('blog.editorPage.coverOrPresetWarn'))
      return
    }
    manualSaving.value = true
    try {
      const res = await request.put(`/blogs/${form.id}`, {
        id: form.id,
        title: form.title.trim(),
        cover: form.cover,
        banner: form.banner || '',
        visibility: form.visibility || 'PRIVATE',
        content: form.content || '',
      })
      if (res?.code === 200) {
        discardLocalDraft()
        dirty.value = false
        draftSavedAt.value = dayjs().format('HH:mm:ss')
        ElMessage.success(t('blog.editorPage.manualSavedToast'))
      } else {
        ElMessage.error(res?.msg || t('blog.editorPage.saveFailed'))
      }
    } catch (err) {
      ElMessage.error(err?.response?.data?.msg || err?.message || t('blog.editorPage.saveFailed'))
    } finally {
      manualSaving.value = false
    }
    return
  }

  saveLocalDraft(true)
  ElMessage.success(isHiddenRepublish.value ? t('blog.editorPage.draftSavedRepublishToast') : t('blog.editorPage.draftSavedLocalToast'))
}

const handlePreviewDetail = () => {
  if (dirty.value) {
    saveLocalDraft(true)
  }
  try {
    sessionStorage.setItem(
      previewDraftStorageKey.value,
      JSON.stringify({
        returnPath: route.fullPath,
        wasDirty: dirty.value,
        rawTitle: form.title,
        rawContent: form.content,
        blog: {
          id: form.id || null,
          title: (form.title || '').trim() || t('blog.editorPage.unnamedBlog'),
          cover: form.cover || '',
          banner: form.banner || '',
          visibility: form.visibility || 'PRIVATE',
          content: form.content || `<p>${t('blog.editorPage.emptyPreviewContent')}</p>`,
          userId: currentUser.value?.id,
          userName: currentUser.value?.username,
          userNickname: currentUser.value?.nickname || currentUser.value?.username,
          userAvatar: currentUser.value?.avatar || '',
          date: dayjs().format('YYYY-MM-DD'),
          updatedAt: new Date().toISOString(),
        },
      })
    )
    skipLeaveGuard.value = true
    setBreadcrumbContext({
      key: 'blogPreview',
      title: (form.title || '').trim() || t('blog.editorPage.unnamedBlog'),
      previewReturnPath: route.fullPath
    })
    router.push('/main/blog/preview')
  } catch {
    ElMessage.error(t('blog.editorPage.previewStorageErr'))
  }
}

const handleSubmit = async () => {
  if (!form.title || !form.title.trim()) {
    ElMessage.warning(t('blog.editorPage.titleRequiredWarn'))
    return
  }
  if (!form.cover) {
    ElMessage.warning(t('blog.editorPage.coverRequiredWarn'))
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
      res = await request.put(`/blogs/${form.id}/republish`, payload)
    } else if (isEditMode.value) {
      res = await request.put(`/blogs/${form.id}`, payload)
    } else {
      res = await request.post('/blogs', payload)
    }

    if (res?.code === 200) {
      discardLocalDraft()
      try {
        sessionStorage.removeItem(previewDraftStorageKey.value)
        sessionStorage.removeItem(previewReturnFlagKey.value)
      } catch {}
      dirty.value = false
      skipLeaveGuard.value = true
      ElMessage.success(isHiddenRepublish.value ? t('blog.editorPage.republishSuccessToast') : isEditMode.value ? t('blog.editorPage.editSuccessToast') : t('blog.editorPage.createSuccessToast'))
      if (isFromBlackRoom.value) {
        router.push('/main/black-room')
      } else if (isEditMode.value && form.id) {
        router.push(`/main/blog/${form.id}`)
      } else {
        router.push('/main/blog')
      }
    } else {
      ElMessage.error(res?.msg || t('blog.editorPage.saveFailed'))
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || err?.message || t('blog.editorPage.submitFailed'))
  } finally {
    saving.value = false
  }
}

const handleBack = () => {
  router.push(isFromBlackRoom.value ? '/main/black-room' : '/main/blog')
}

onBeforeRouteLeave(async () => {
  if (skipLeaveGuard.value || !dirty.value) {
    return true
  }
  try {
    await ElMessageBox.confirm(
      t('blog.editorPage.leaveConfirmMsg'),
      t('blog.editorPage.leaveConfirmTitle'),
      { confirmButtonText: t('blog.editorPage.leaveConfirmBtn'), cancelButtonText: t('blog.editorPage.leaveCancelBtn'), type: 'warning' }
    )
    return true
  } catch {
    return false
  }
})

let lastBreadcrumbKey = ''
watch(
  [() => route.name, () => route.params.id, () => form.title],
  () => {
    if (route.name !== 'blogNew' && route.name !== 'blogEdit') return
    lastBreadcrumbKey = resolveBreadcrumbKey(route)
    setBreadcrumbContext({
      key: lastBreadcrumbKey,
      title: isEditMode.value ? (form.title || '') : ''
    })
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  if (draftTimer) clearTimeout(draftTimer)
  clearBreadcrumbContext(lastBreadcrumbKey)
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

.preview-banner-fallback.is-preset-cover {
  filter: none;
  transform: none;
}

.banner-preview-frame.is-aurora {
  background: transparent;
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

.banner-sim-overlay.is-bright-preset {
  background: linear-gradient(180deg, rgba(255, 255, 255, 0) 35%, rgba(255, 255, 255, 0.38) 100%);
}

.banner-sim-overlay.is-neon-preset {
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.06) 30%, rgba(15, 23, 42, 0.42) 100%);
}

.sim-title {
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  text-shadow: 0 1px 6px rgba(15, 23, 42, 0.32);
}

.banner-sim-overlay.is-bright-preset .sim-title {
  color: #0f172a;
  text-shadow: 0 1px 6px rgba(255, 255, 255, 0.72);
}

.sim-fallback-tag {
  color: rgba(241, 245, 249, 0.9);
  font-size: 11px;
}

.banner-sim-overlay.is-bright-preset .sim-fallback-tag {
  color: #334155;
}

.preset-strip {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.preset-strip-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.preset-strip-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.preset-active-name {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--el-color-primary);
}

.preset-swatch-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 7px;
}

.preset-swatch-btn {
  position: relative;
  height: 28px;
  border-radius: 8px;
  border: 1.5px solid rgba(15, 23, 42, 0.14);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.32);
  cursor: pointer;
  padding: 0;
  overflow: hidden;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.16s ease, box-shadow 0.16s ease, border-color 0.16s ease;
}

.preset-swatch-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  pointer-events: none;
}

html.dark .preset-swatch-btn {
  border-color: rgba(255, 255, 255, 0.2);
}

.preset-swatch-btn:hover {
  transform: translateY(-1px);
  border-color: var(--el-color-primary);
}

.preset-swatch-btn.active {
  border-color: #ffffff;
  box-shadow: 0 0 0 2px var(--el-color-primary), inset 0 1px 0 rgba(255, 255, 255, 0.38);
}

.swatch-check {
  position: relative;
  z-index: 1;
  color: #ffffff;
  font-size: 12px;
  font-weight: 800;
  text-shadow: 0 1px 4px rgba(15, 23, 42, 0.55);
}

.swatch-check.is-bright {
  color: #0f172a;
  text-shadow: 0 1px 4px rgba(255, 255, 255, 0.85);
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
