<template>
  <div class="site-config-page">
    <el-card shadow="never" class="config-hero-card stagger-1">
      <div class="hero-head">
        <div class="hero-title-group">
          <div class="hero-icon-badge">
            <el-icon :size="22"><Setting /></el-icon>
          </div>
          <div>
            <h2 class="page-title">{{ t('admin.siteConfig.heroTitle') }}</h2>
            <p class="page-desc">
              {{ t('admin.siteConfig.heroDesc') }}
            </p>
          </div>
        </div>
        <div class="hero-actions">
          <el-button @click="handleRefreshConfigs" :loading="loading">
            <el-icon style="margin-right: 5px"><Refresh /></el-icon>{{ t('admin.siteConfig.refreshBtn') }}
          </el-button>
          <el-button type="primary" @click="saveConfigs" :loading="saving">
            <el-icon style="margin-right: 5px"><Check /></el-icon>{{ t('admin.siteConfig.saveAllBtn') }}
          </el-button>
        </div>
      </div>
    </el-card>

    <div class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="profile" />
      <template v-else>
    <el-row :gutter="18" class="stagger-2">
      <!-- Finexly 实时汇率 API 配置卡片 -->
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="config-section-card">
          <template #header>
            <div class="card-head-row">
              <div class="head-left">
                <el-icon class="head-icon"><Coin /></el-icon>
                <span class="head-title">{{ t('admin.siteConfig.finexlyTitle') }}</span>
              </div>
              <el-tag :type="statusMeta.finexly_api_key ? 'success' : 'warning'" size="small" effect="light">
                {{ statusMeta.finexly_api_key ? t('admin.siteConfig.configuredTag') : t('admin.siteConfig.pendingConfigTag') }}
              </el-tag>
            </div>
          </template>

          <el-form label-position="top" :model="form">
            <el-form-item :label="t('admin.siteConfig.finexlyKeyLabel')">
              <el-input
                  v-model="form.finexly_api_key"
                  type="password"
                  show-password
                  clearable
                  :placeholder="t('admin.siteConfig.finexlyKeyPh')"
              />
              <div class="field-help">
                {{ t('admin.siteConfig.finexlyHelp') }}
              </div>
            </el-form-item>

            <div class="test-bar">
              <el-button size="small" type="primary" plain :loading="testingRate" @click="testFinexlyRate">
                {{ t('admin.siteConfig.testRateBtn') }}
              </el-button>
              <span v-if="rateTestResult" class="test-result num-font">{{ rateTestResult }}</span>
            </div>
          </el-form>
        </el-card>
      </el-col>

      <!-- DeepSeek 公共接口与备用密钥配置卡片 -->
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="config-section-card">
          <template #header>
            <div class="card-head-row">
              <div class="head-left">
                <el-icon class="head-icon"><Cpu /></el-icon>
                <span class="head-title">{{ t('admin.siteConfig.deepseekTitle') }}</span>
              </div>
              <el-tag type="success" size="small" effect="light" round>
                {{ t('admin.siteConfig.byokTag') }}
              </el-tag>
            </div>
          </template>

          <!-- 个人中心同款金库级安全状态横幅 -->
          <div class="vault-status-banner is-active">
            <div class="vault-shield-icon">
              <el-icon :size="24"><CircleCheckFilled /></el-icon>
            </div>
            <div class="vault-status-text">
              <div class="vault-main-line">{{ t('admin.siteConfig.vaultHeadline') }}</div>
              <div class="vault-sub-line">
                {{ t('admin.siteConfig.vaultSubPrefix') }}
                <a href="https://platform.deepseek.com/" target="_blank" rel="noopener noreferrer" style="color: var(--el-color-primary); text-decoration: underline;">{{ t('admin.siteConfig.vaultSubLink') }}</a>
                {{ t('admin.siteConfig.vaultSubSuffix') }}
              </div>
            </div>
          </div>

          <el-form label-position="top" :model="form" style="margin-top: 16px;">
            <el-form-item :label="t('admin.siteConfig.baseUrlLabel')">
              <el-input
                  v-model="form.deepseek_base_url"
                  clearable
                  :placeholder="t('admin.siteConfig.baseUrlPh')"
              />
              <div class="field-help">
                {{ t('admin.siteConfig.baseUrlHelpPrefix') }}<code>https://api.deepseek.com</code>{{ t('admin.siteConfig.baseUrlHelpSuffix') }}
              </div>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>

    <!-- 第二行：用户默认头像配置 (左侧1:1锁定正方形比例截取框 + 右侧大中小场景预览) -->
    <el-row :gutter="18" class="stagger-3" style="margin-top: 18px;">
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="config-section-card">
          <template #header>
            <div class="card-head-row">
              <div class="head-left">
                <el-icon class="head-icon"><Avatar /></el-icon>
                <span class="head-title">{{ t('admin.siteConfig.defaultAvatarTitle') }}</span>
              </div>
              <el-tag :type="form.default_user_avatar ? 'success' : 'info'" size="small" effect="light" round>
                {{ form.default_user_avatar ? t('admin.siteConfig.avatarCustomTag') : t('admin.siteConfig.avatarBuiltinTag') }}
              </el-tag>
            </div>
          </template>

          <div class="avatar-editor-layout">
            <!-- 左侧：1:1 锁定正方形比例截取框 -->
            <div class="cropper-column">
              <div class="cropper-box-wrap">
                <canvas
                    ref="cropperCanvasRef"
                    width="220"
                    height="220"
                    class="cropper-canvas"
                    @mousedown="onCanvasMouseDown"
                    @mousemove="onCanvasMouseMove"
                    @mouseup="onCanvasMouseUp"
                    @mouseleave="onCanvasMouseUp"
                    @touchstart.passive="onCanvasTouchStart"
                    @touchmove.prevent="onCanvasTouchMove"
                    @touchend="onCanvasTouchEnd"
                    @wheel.prevent="onCanvasWheel"
                ></canvas>
                <div class="cropper-hint-badge">
                  <el-icon><Rank /></el-icon> {{ t('admin.siteConfig.cropperHintBadge') }}
                </div>
              </div>

              <!-- 缩放控制条 -->
              <div class="cropper-zoom-row">
                <el-icon class="zoom-icon-btn" :title="t('admin.siteConfig.zoomOutTitle')" @click="zoomOut"><ZoomOut /></el-icon>
                <el-slider
                    v-model="zoom"
                    :min="1"
                    :max="3"
                    :step="0.02"
                    :show-tooltip="false"
                    class="zoom-slider"
                    @input="drawCropper"
                />
                <el-icon class="zoom-icon-btn" :title="t('admin.siteConfig.zoomInTitle')" @click="zoomIn"><ZoomIn /></el-icon>
                <span class="zoom-val-text">{{ Math.round(zoom * 100) }}%</span>
              </div>

              <!-- 操作按钮行 -->
              <div class="cropper-btn-row">
                <el-upload
                    action="#"
                    :auto-upload="false"
                    :show-file-list="false"
                    :on-change="onFileSelected"
                    accept="image/*"
                >
                  <el-button size="small" type="primary" plain>
                    <el-icon style="margin-right: 4px;"><Upload /></el-icon>{{ t('admin.siteConfig.chooseLocalImgBtn') }}
                  </el-button>
                </el-upload>

                <el-button
                    v-if="isCroppedModified"
                    size="small"
                    type="success"
                    :loading="uploadingAvatar"
                    @click="applyAndUploadCropped"
                >
                  <el-icon style="margin-right: 4px;"><Check /></el-icon>{{ t('admin.siteConfig.applyUploadBtn') }}
                </el-button>

                <el-button
                    v-if="form.default_user_avatar"
                    size="small"
                    type="danger"
                    link
                    @click="resetToDefaultAvatar"
                >
                  {{ t('admin.siteConfig.resetBuiltinBtn') }}
                </el-button>
              </div>
            </div>

            <!-- 右侧：从大到小三种场景预览 + 单一按钮下拉切换身份流光 -->
            <div class="previews-column">
              <div class="previews-header">
                <div class="previews-title">
                  <el-icon class="title-icon"><View /></el-icon>
                  <span>{{ t('admin.siteConfig.previewsTitle') }}</span>
                </div>

                <!-- 头像框切换：单个按钮 + 下拉菜单 -->
                <el-dropdown trigger="click" @command="handleRoleCommand">
                  <el-button size="small" class="role-switch-dropdown-btn">
                    <span class="role-swatch-dot" :class="'swatch-' + previewRole"></span>
                    <span class="role-btn-text">{{ roleNameMap[previewRole] }}</span>
                    <el-icon class="el-icon--right"><ArrowDown /></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="user">
                        <div class="dropdown-role-item">
                          <span class="role-swatch-dot swatch-user"></span>
                          <span>{{ t('admin.siteConfig.roleUser') }}</span>
                        </div>
                      </el-dropdown-item>
                      <el-dropdown-item command="admin">
                        <div class="dropdown-role-item">
                          <span class="role-swatch-dot swatch-admin"></span>
                          <span>{{ t('admin.siteConfig.roleAdmin') }}</span>
                        </div>
                      </el-dropdown-item>
                      <el-dropdown-item command="super">
                        <div class="dropdown-role-item">
                          <span class="role-swatch-dot swatch-super"></span>
                          <span>{{ t('admin.siteConfig.roleSuper') }}</span>
                        </div>
                      </el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>

              <!-- 从大到小三行紧凑场景预览 -->
              <div class="previews-vertical-stack">
                <!-- 1. 大尺寸 (80px) -->
                <div class="preview-item-row">
                  <div
                      class="avatar-shimmer-ring preview-ring-large"
                      :class="previewRingClass"
                  >
                    <el-avatar
                        :src="displayAvatar"
                        class="preview-avatar-img"
                    >
                      <img v-if="croppedDataUrl || form.default_user_avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('admin.user.avatarFallbackAlt')" class="sr-img-fallback" />
                    </el-avatar>
                  </div>
                  <div class="preview-item-meta">
                    <div class="meta-headline">
                      <span class="meta-title">{{ t('admin.siteConfig.sceneHeroTitle') }}</span>
                      <span class="preview-badge badge-large">{{ t('admin.siteConfig.sceneHeroBadge') }}</span>
                    </div>
                    <span class="meta-desc">{{ t('admin.siteConfig.sceneHeroDesc') }}</span>
                  </div>
                </div>

                <!-- 2. 中尺寸 (48px) -->
                <div class="preview-item-row">
                  <div
                      class="avatar-shimmer-ring preview-ring-medium"
                      :class="previewRingClass"
                  >
                    <el-avatar
                        :src="displayAvatar"
                        class="preview-avatar-img"
                    >
                      <img v-if="croppedDataUrl || form.default_user_avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('admin.user.avatarFallbackAlt')" class="sr-img-fallback" />
                    </el-avatar>
                  </div>
                  <div class="preview-item-meta">
                    <div class="meta-headline">
                      <span class="meta-title">{{ t('admin.siteConfig.sceneTableTitle') }}</span>
                      <span class="preview-badge badge-medium">{{ t('admin.siteConfig.sceneTableBadge') }}</span>
                    </div>
                    <span class="meta-desc">{{ t('admin.siteConfig.sceneTableDesc') }}</span>
                  </div>
                </div>

                <!-- 3. 小尺寸 (34px) -->
                <div class="preview-item-row">
                  <div
                      class="avatar-shimmer-ring preview-ring-small"
                      :class="previewRingClass"
                  >
                    <el-avatar
                        :src="displayAvatar"
                        class="preview-avatar-img"
                    >
                      <img v-if="croppedDataUrl || form.default_user_avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('admin.user.avatarFallbackAlt')" class="sr-img-fallback" />
                    </el-avatar>
                  </div>
                  <div class="preview-item-meta">
                    <div class="meta-headline">
                      <span class="meta-title">{{ t('admin.siteConfig.sceneTopTitle') }}</span>
                      <span class="preview-badge badge-small">{{ t('admin.siteConfig.sceneTopBadge') }}</span>
                    </div>
                    <span class="meta-desc">{{ t('admin.siteConfig.sceneTopDesc') }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div class="field-help" style="margin-top: 14px;">
            {{ t('admin.siteConfig.avatarHelpTip') }}
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 第三行：全站 AI 模型显示映射管理（支持管理员一键从端点拉取自动生成并持久化下发全站） -->
    <el-row class="stagger-3" style="margin-top: 18px;">
      <el-col :span="24">
        <el-card shadow="never" class="config-section-card">
          <template #header>
            <div class="card-head-row">
              <div class="head-left">
                <el-icon class="head-icon"><Cpu /></el-icon>
                <span class="head-title">{{ t('admin.siteConfig.mappingCardTitle') }}</span>
              </div>
              <el-tag :type="mappingsIsDefault ? 'info' : 'success'" size="small" effect="light" round>
                {{ mappingsIsDefault ? t('admin.siteConfig.mappingDefaultTag') : t('admin.siteConfig.mappingCustomTag') }}
              </el-tag>
            </div>
          </template>

          <div class="mapping-toolbar">
            <el-input
                v-model="mappingSyncApiKey"
                type="password"
                show-password
                clearable
                :placeholder="t('admin.siteConfig.mappingKeyPh')"
                class="mapping-key-input"
            />
            <div class="mapping-toolbar-btns">
              <el-button
                  type="primary"
                  :loading="syncingMappings"
                  @click="syncModelMappings"
              >
                <el-icon v-if="!syncingMappings" style="margin-right: 4px;"><Refresh /></el-icon>
                {{ t('admin.siteConfig.syncMappingsBtn') }}
              </el-button>
              <el-button plain @click="addMappingRow">
                {{ t('admin.siteConfig.addMappingBtn') }}
              </el-button>
              <el-button plain :loading="savingMappings" @click="resetModelMappings">
                {{ t('admin.siteConfig.resetMappingBtn') }}
              </el-button>
              <el-button type="success" :loading="savingMappings" @click="saveModelMappings">
                <el-icon style="margin-right: 4px;"><Check /></el-icon>{{ t('admin.siteConfig.saveMappingBtn') }}
              </el-button>
            </div>
          </div>

          <div class="field-help" style="margin-bottom: 12px;">
            {{ t('admin.siteConfig.mappingHelp', { endpoint: form.deepseek_base_url || 'https://api.deepseek.com' }) }}
          </div>

          <el-table :data="modelMappings" size="small" border class="mapping-table" max-height="360">
            <el-table-column :label="t('admin.siteConfig.colPattern')" min-width="155">
              <template #default="{ row }">
                <el-input v-model="row.pattern" size="small" :placeholder="t('admin.siteConfig.patternPh')" />
              </template>
            </el-table-column>
            <el-table-column :label="t('admin.siteConfig.colMatchType')" width="110">
              <template #default="{ row }">
                <el-select v-model="row.matchType" size="small" style="width: 100%;">
                  <el-option :label="t('admin.siteConfig.matchExact')" value="exact" />
                  <el-option :label="t('admin.siteConfig.matchPrefix')" value="prefix" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column :label="t('admin.siteConfig.colDisplayName')" min-width="150">
              <template #default="{ row }">
                <el-input v-model="row.displayName" size="small" :placeholder="t('admin.siteConfig.displayNamePh')" />
              </template>
            </el-table-column>
            <el-table-column :label="t('admin.siteConfig.colBadge')" width="108">
              <template #default="{ row }">
                <el-input v-model="row.badge" size="small" :placeholder="t('admin.siteConfig.badgePh')" />
              </template>
            </el-table-column>
            <el-table-column :label="t('admin.siteConfig.colDashed')" min-width="175">
              <template #default="{ row }">
                <el-input v-model="row.dashedLabel" size="small" :placeholder="t('admin.siteConfig.dashedPh')" />
              </template>
            </el-table-column>
            <el-table-column :label="t('admin.siteConfig.colBrand')" width="152">
              <template #default="{ row }">
                <div class="mapping-brand-cell">
                  <AiModelLogo :brand="row.brandKey" :model-id="row.pattern" :size="16" tone="color" />
                  <el-select v-model="row.brandKey" size="small" style="flex: 1; min-width: 0;">
                    <el-option
                        v-for="b in brandOptions"
                        :key="b.value"
                        :label="b.label"
                        :value="b.value"
                    />
                  </el-select>
                </div>
              </template>
            </el-table-column>
            <el-table-column :label="t('admin.siteConfig.colActions')" width="84" align="center" fixed="right">
              <template #default="{ $index }">
                <el-button type="danger" link size="small" @click="removeMappingRow($index)">{{ t('admin.siteConfig.deleteRowBtn') }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
      </template>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { Setting, Refresh, Check, Coin, Cpu, CircleCheckFilled, Avatar, Upload, View, ArrowDown, ZoomIn, ZoomOut, Rank } from '@element-plus/icons-vue'
import defaultAvatar from '@/assets/avatar.jpg'
import { IMAGE_FALLBACK_SRC } from '@/utils/imageFallback.js'
import request from '@/utils/request.js'
import AiModelLogo from '@/components/AiModelLogo.vue'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import { notifyAiConfigChanged, setSiteModelMappings } from '@/utils/aiModel.js'
import { localePrefsRef } from '@/i18n/index.js'
import { formatLocalizedDate } from '@/utils/localePrefs.js'

const { t } = useI18n()

const BRAND_CODES = [
  'deepseek', 'gemini', 'gpt', 'claude', 'grok', 'glm', 'qwen',
  'hunyuan', 'kimi', 'doubao', 'minimax', 'meta', 'mistral',
  'perplexity', 'wenxin', 'stepfun', 'generic'
]

const brandOptions = computed(() =>
  BRAND_CODES.map((value) => ({
    value,
    label: t(`admin.siteConfig.brands.${value}`)
  }))
)

const loading = ref(false)
const saving = ref(false)
const testingRate = ref(false)
const rateTestResult = ref('')
const modelMappings = ref([])
const mappingsIsDefault = ref(true)
const mappingSyncApiKey = ref('')
const syncingMappings = ref(false)
const savingMappings = ref(false)

const cropperCanvasRef = ref(null)
const previewRole = ref('user')
const zoom = ref(1)
const panX = ref(0)
const panY = ref(0)
const isCroppedModified = ref(false)
const uploadingAvatar = ref(false)
const croppedDataUrl = ref('')

const roleNameMap = computed(() => ({
  user: t('admin.siteConfig.roleUser'),
  admin: t('admin.siteConfig.roleAdmin'),
  super: t('admin.siteConfig.roleSuper')
}))

const previewRingClass = computed(() => {
  if (previewRole.value === 'super') return 'ring-super-admin'
  if (previewRole.value === 'admin') return 'ring-admin'
  return 'ring-user'
})

const handleRoleCommand = (cmd) => {
  previewRole.value = cmd
}

const displayAvatar = computed(() => {
  return croppedDataUrl.value || form.default_user_avatar || defaultAvatar
})

let activeImg = null
let baseScale = 1
let isDragging = false
let dragStartX = 0
let dragStartY = 0
let panStartX = 0
let panStartY = 0
let exportCanvas = null

const CANVAS_SIZE = 220
const EXPORT_SIZE = 256

const initCropperImage = (src) => {
  if (!src) src = defaultAvatar
  const img = new Image()
  img.crossOrigin = 'anonymous'
  img.onload = () => {
    activeImg = img
    baseScale = Math.max(CANVAS_SIZE / img.width, CANVAS_SIZE / img.height)
    zoom.value = 1
    panX.value = 0
    panY.value = 0
    drawCropper()
  }
  img.onerror = () => {
    if (src !== defaultAvatar) {
      initCropperImage(defaultAvatar)
    }
  }
  img.src = src
}

const drawCropper = () => {
  const canvas = cropperCanvasRef.value
  if (!canvas || !activeImg) return
  const ctx = canvas.getContext('2d')

  const s = baseScale * zoom.value
  const dw = activeImg.width * s
  const dh = activeImg.height * s

  // 边界约束：禁止露白，锁定正方形 1:1 区域完全被图片覆盖
  const maxPanX = Math.max(0, (dw - CANVAS_SIZE) / 2)
  const maxPanY = Math.max(0, (dh - CANVAS_SIZE) / 2)
  panX.value = Math.max(-maxPanX, Math.min(maxPanX, panX.value))
  panY.value = Math.max(-maxPanY, Math.min(maxPanY, panY.value))

  const dx = (CANVAS_SIZE - dw) / 2 + panX.value
  const dy = (CANVAS_SIZE - dh) / 2 + panY.value

  // 1. 清空主画布并绘制图片
  ctx.clearRect(0, 0, CANVAS_SIZE, CANVAS_SIZE)
  ctx.drawImage(activeImg, dx, dy, dw, dh)

  // 2. 绘制 1:1 锁定正方形比例辅助九宫格
  ctx.save()
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.28)'
  ctx.lineWidth = 1
  ctx.setLineDash([4, 4])
  const step = CANVAS_SIZE / 3
  ctx.beginPath()
  ctx.moveTo(step, 0); ctx.lineTo(step, CANVAS_SIZE)
  ctx.moveTo(step * 2, 0); ctx.lineTo(step * 2, CANVAS_SIZE)
  ctx.moveTo(0, step); ctx.lineTo(CANVAS_SIZE, step)
  ctx.moveTo(0, step * 2); ctx.lineTo(CANVAS_SIZE, step * 2)
  ctx.stroke()

  // 3. 绘制四角高亮瞄准标
  ctx.setLineDash([])
  ctx.strokeStyle = '#3b82f6'
  ctx.lineWidth = 2.5
  const cornerLen = 14
  ctx.beginPath()
  ctx.moveTo(0, cornerLen); ctx.lineTo(0, 0); ctx.lineTo(cornerLen, 0)
  ctx.moveTo(CANVAS_SIZE - cornerLen, 0); ctx.lineTo(CANVAS_SIZE, 0); ctx.lineTo(CANVAS_SIZE, cornerLen)
  ctx.moveTo(CANVAS_SIZE, CANVAS_SIZE - cornerLen); ctx.lineTo(CANVAS_SIZE, CANVAS_SIZE); ctx.lineTo(CANVAS_SIZE - cornerLen, CANVAS_SIZE)
  ctx.moveTo(cornerLen, CANVAS_SIZE); ctx.lineTo(0, CANVAS_SIZE); ctx.lineTo(0, CANVAS_SIZE - cornerLen)
  ctx.stroke()
  ctx.restore()

  // 4. 同步无网格高清裁切结果至 offscreen canvas，供右侧大中小预览实时联动
  if (!exportCanvas) {
    exportCanvas = document.createElement('canvas')
    exportCanvas.width = EXPORT_SIZE
    exportCanvas.height = EXPORT_SIZE
  }
  const expCtx = exportCanvas.getContext('2d')
  expCtx.clearRect(0, 0, EXPORT_SIZE, EXPORT_SIZE)
  const ratio = EXPORT_SIZE / CANVAS_SIZE
  const expDw = dw * ratio
  const expDh = dh * ratio
  const expDx = (EXPORT_SIZE - expDw) / 2 + panX.value * ratio
  const expDy = (EXPORT_SIZE - expDh) / 2 + panY.value * ratio
  expCtx.drawImage(activeImg, expDx, expDy, expDw, expDh)
  croppedDataUrl.value = exportCanvas.toDataURL('image/jpeg', 0.92)
}

// 鼠标拖拽平移
const onCanvasMouseDown = (e) => {
  isDragging = true
  dragStartX = e.clientX
  dragStartY = e.clientY
  panStartX = panX.value
  panStartY = panY.value
}
const onCanvasMouseMove = (e) => {
  if (!isDragging) return
  panX.value = panStartX + (e.clientX - dragStartX)
  panY.value = panStartY + (e.clientY - dragStartY)
  isCroppedModified.value = true
  drawCropper()
}
const onCanvasMouseUp = () => {
  isDragging = false
}

// 触摸屏拖拽
const onCanvasTouchStart = (e) => {
  if (e.touches.length === 1) {
    isDragging = true
    dragStartX = e.touches[0].clientX
    dragStartY = e.touches[0].clientY
    panStartX = panX.value
    panStartY = panY.value
  }
}
const onCanvasTouchMove = (e) => {
  if (!isDragging || e.touches.length !== 1) return
  panX.value = panStartX + (e.touches[0].clientX - dragStartX)
  panY.value = panStartY + (e.touches[0].clientY - dragStartY)
  isCroppedModified.value = true
  drawCropper()
}
const onCanvasTouchEnd = () => {
  isDragging = false
}

// 滚轮缩放
const onCanvasWheel = (e) => {
  const delta = e.deltaY > 0 ? -0.05 : 0.05
  zoom.value = Math.max(1, Math.min(3, Number((zoom.value + delta).toFixed(2))))
  isCroppedModified.value = true
  drawCropper()
}

const zoomIn = () => {
  zoom.value = Math.min(3, Number((zoom.value + 0.1).toFixed(2)))
  isCroppedModified.value = true
  drawCropper()
}
const zoomOut = () => {
  zoom.value = Math.max(1, Number((zoom.value - 0.1).toFixed(2)))
  isCroppedModified.value = true
  drawCropper()
}

// 选择本地图片
const onFileSelected = (uploadFile) => {
  const file = uploadFile.raw
  if (!file) return
  if (!file.type.startsWith('image/')) {
    ElMessage.error(t('admin.siteConfig.errSelectImage'))
    return
  }
  const reader = new FileReader()
  reader.onload = (e) => {
    initCropperImage(e.target.result)
    isCroppedModified.value = true
    ElMessage.info(t('admin.siteConfig.infoImageLoaded'))
  }
  reader.readAsDataURL(file)
}

// 确认并上传截取后的头像
const applyAndUploadCropped = async () => {
  if (!exportCanvas) return
  uploadingAvatar.value = true
  exportCanvas.toBlob(async (blob) => {
    if (!blob) {
      uploadingAvatar.value = false
      return
    }
    try {
      const formData = new FormData()
      formData.append('file', blob, 'default-avatar.jpg')
      const res = await request.post('/files/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      })
      if (res.code === 200 && res.data) {
        form.default_user_avatar = res.data
        isCroppedModified.value = false
        ElMessage.success(t('admin.siteConfig.cropUploadSuccess'))
      } else {
        ElMessage.error(res.msg || t('admin.siteConfig.cropUploadFail'))
      }
    } catch (err) {
      ElMessage.error(t('admin.siteConfig.cropUploadErr'))
    } finally {
      uploadingAvatar.value = false
    }
  }, 'image/jpeg', 0.92)
}

// 恢复内置系统默认头像
const resetToDefaultAvatar = () => {
  form.default_user_avatar = ''
  isCroppedModified.value = false
  initCropperImage(defaultAvatar)
  ElMessage.success(t('admin.siteConfig.resetAvatarToast'))
}

const form = reactive({
  finexly_api_key: '',
  deepseek_base_url: 'https://api.deepseek.com',
  default_user_avatar: ''
})

const handleDefaultAvatarSuccess = (res) => {
  if (res.code === 200 && res.data) {
    form.default_user_avatar = res.data
    ElMessage.success(t('admin.siteConfig.avatarUploadToast'))
  } else {
    ElMessage.error(res.msg || t('admin.siteConfig.uploadFail'))
  }
}

const statusMeta = reactive({
  finexly_api_key: false
})

const loadConfigs = async () => {
  loading.value = true
  try {
    const res = await request.get('/site-configs')
    if (res.code === 200 && Array.isArray(res.data)) {
      for (const item of res.data) {
        if (item.configKey in form) {
          form[item.configKey] = item.configValue || ''
        }
        if (item.configKey in statusMeta) {
          statusMeta[item.configKey] = !!item.hasValue
        }
      }
    } else {
      ElMessage.error(res.msg || t('admin.siteConfig.loadConfigErr'))
    }
  } finally {
    loading.value = false
  }
}

const saveConfigs = async () => {
  if (isCroppedModified.value) {
    await applyAndUploadCropped()
  }
  saving.value = true
  try {
    const res = await request.put('/site-configs', {
      finexly_api_key: form.finexly_api_key,
      deepseek_base_url: form.deepseek_base_url || 'https://api.deepseek.com',
      default_user_avatar: form.default_user_avatar || ''
    })
    if (res.code === 200) {
      ElMessage.success(t('admin.siteConfig.saveConfigsSuccess'))
      await loadConfigs()
      initCropperImage(form.default_user_avatar || defaultAvatar)
    } else {
      ElMessage.error(res.msg || t('admin.siteConfig.saveFail'))
    }
  } finally {
    saving.value = false
  }
}

const testFinexlyRate = async () => {
  testingRate.value = true
  rateTestResult.value = ''
  try {
    const res = await request.get('/exchange/rate', { params: { from: 'USD', to: 'CNY' } })
    if (res.code === 200 && res.data) {
      const formattedTime = res.data.updateTime
        ? formatLocalizedDate(res.data.updateTime, { ...localePrefsRef.value, withTime: true })
        : '-'
      rateTestResult.value = `1 USD = ${res.data.rate} CNY (${formattedTime})`
      ElMessage.success(t('admin.siteConfig.rateSuccess'))
    } else {
      rateTestResult.value = res.msg || t('admin.siteConfig.rateCallFail')
      ElMessage.warning(res.msg || t('admin.siteConfig.rateQueryFail'))
    }
  } catch (e) {
    rateTestResult.value = t('admin.siteConfig.rateReqErr')
  } finally {
    testingRate.value = false
  }
}

const loadModelMappings = async () => {
  try {
    const res = await request.get('/site-configs/model-mappings')
    if (res.code === 200 && res.data) {
      modelMappings.value = Array.isArray(res.data.mappings) ? res.data.mappings : []
      mappingsIsDefault.value = !!res.data.isDefault
      setSiteModelMappings(modelMappings.value)
    }
  } catch {
    // 忽略局部加载失败
  }
}

const addMappingRow = () => {
  modelMappings.value.unshift({
    pattern: '',
    matchType: 'exact',
    displayName: '',
    badge: '',
    dashedLabel: '',
    brandKey: 'generic'
  })
}

const removeMappingRow = (index) => {
  modelMappings.value.splice(index, 1)
}

const syncModelMappings = async () => {
  syncingMappings.value = true
  try {
    const res = await request.post('/site-configs/model-mappings/sync', {
      baseUrl: form.deepseek_base_url || 'https://api.deepseek.com',
      ...(mappingSyncApiKey.value.trim() ? { apiKey: mappingSyncApiKey.value.trim() } : {})
    })
    if (res.code === 200 && res.data) {
      modelMappings.value = Array.isArray(res.data.mappings) ? res.data.mappings : []
      mappingsIsDefault.value = !!res.data.isDefault
      setSiteModelMappings(modelMappings.value)
      notifyAiConfigChanged({ mappingsUpdated: true })
      ElMessage.success(
        t('admin.siteConfig.syncMappingsSuccess', {
          fetched: res.data.fetchedCount || 0,
          added: res.data.addedCount || 0
        })
      )
    } else {
      ElMessage.error(res.msg || t('admin.siteConfig.syncMappingsFail'))
    }
  } finally {
    syncingMappings.value = false
  }
}

const saveModelMappings = async () => {
  const validRows = modelMappings.value.filter((r) => r && String(r.pattern || '').trim())
  if (!validRows.length) {
    ElMessage.warning(t('admin.siteConfig.minOneMappingWarn'))
    return
  }
  savingMappings.value = true
  try {
    const res = await request.put('/site-configs/model-mappings', { mappings: validRows })
    if (res.code === 200 && res.data) {
      modelMappings.value = Array.isArray(res.data.mappings) ? res.data.mappings : []
      mappingsIsDefault.value = !!res.data.isDefault
      setSiteModelMappings(modelMappings.value)
      notifyAiConfigChanged({ mappingsUpdated: true })
      ElMessage.success(t('admin.siteConfig.saveMappingsSuccess'))
    } else {
      ElMessage.error(res.msg || t('admin.siteConfig.saveMappingsFail'))
    }
  } finally {
    savingMappings.value = false
  }
}

const resetModelMappings = async () => {
  savingMappings.value = true
  try {
    const res = await request.post('/site-configs/model-mappings/reset')
    if (res.code === 200 && res.data) {
      modelMappings.value = Array.isArray(res.data.mappings) ? res.data.mappings : []
      mappingsIsDefault.value = true
      setSiteModelMappings(modelMappings.value)
      notifyAiConfigChanged({ mappingsUpdated: true })
      ElMessage.success(t('admin.siteConfig.resetMappingsSuccess'))
    } else {
      ElMessage.error(res.msg || t('admin.siteConfig.resetMappingsFail'))
    }
  } finally {
    savingMappings.value = false
  }
}

const { showSkeleton, isRefreshing, wrapLoad } = useSkeletonBuffer()

const handleRefreshConfigs = () => {
  wrapLoad(() => loadConfigs())
}

onMounted(() => {
  wrapLoad(() => Promise.all([loadConfigs(), loadModelMappings()]))
})
</script>

<style scoped>
.site-config-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.config-hero-card {
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.12), rgba(var(--theme-rgb), 0.03)) !important;
}

.hero-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
}

.hero-title-group {
  display: flex;
  align-items: center;
  gap: 14px;
}

.hero-icon-badge {
  width: 46px;
  height: 46px;
  border-radius: 13px;
  background: linear-gradient(135deg, var(--theme-primary), var(--theme-secondary));
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(var(--theme-rgb), 0.28);
}

.page-title {
  margin: 0 0 4px 0;
  font-size: 20px;
  font-weight: 700;
}

.page-desc {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.hero-actions {
  display: flex;
  gap: 10px;
}

.config-section-card {
  height: 100%;
}

.card-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.head-icon {
  color: var(--el-color-primary);
  font-size: 18px;
}

.head-title {
  font-size: 15px;
  font-weight: 700;
}

.field-help {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}

.test-bar {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--el-border-color-light);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.test-result {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--el-color-primary);
}
.vault-status-banner {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 12px;
  background: rgba(245, 158, 11, 0.09);
  border: 1px solid rgba(245, 158, 11, 0.28);
  margin-bottom: 6px;
  transition: all 0.25s ease;
}

.vault-status-banner.is-active {
  background: rgba(16, 185, 129, 0.08);
  border-color: rgba(16, 185, 129, 0.26);
}

.vault-shield-icon {
  color: #f59e0b;
  margin-top: 1px;
  flex-shrink: 0;
}

.vault-status-banner.is-active .vault-shield-icon {
  color: #10b981;
}

.vault-status-text {
  flex: 1;
}

.vault-main-line {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  margin-bottom: 4px;
}

.vault-sub-line {
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}

.avatar-editor-layout {
  display: flex;
  align-items: flex-start;
  gap: 18px;
  flex-wrap: wrap;
  padding: 14px;
  background: var(--el-fill-color-light);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 12px;
  width: 100%;
  box-sizing: border-box;
}

.cropper-column {
  flex: 0 0 220px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}

.cropper-box-wrap {
  width: 220px;
  height: 220px;
  position: relative;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.15);
  background: #0b1120;
}

.cropper-canvas {
  width: 220px;
  height: 220px;
  display: block;
  cursor: grab;
}

.cropper-canvas:active {
  cursor: grabbing;
}

.cropper-hint-badge {
  position: absolute;
  bottom: 6px;
  left: 50%;
  transform: translateX(-50%);
  background: rgba(0, 0, 0, 0.65);
  backdrop-filter: blur(4px);
  color: #e2e8f0;
  font-size: 10px;
  padding: 2px 8px;
  border-radius: 999px;
  pointer-events: none;
  white-space: nowrap;
  display: flex;
  align-items: center;
  gap: 4px;
}

.cropper-zoom-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 8px;
}

.zoom-icon-btn {
  font-size: 14px;
  color: var(--el-text-color-secondary);
  cursor: pointer;
  transition: color 0.2s;
}

.zoom-icon-btn:hover {
  color: var(--el-color-primary);
}

.zoom-slider {
  flex: 1;
}

.zoom-val-text {
  font-size: 11px;
  font-family: monospace;
  color: var(--el-text-color-secondary);
  width: 32px;
  text-align: right;
}

.cropper-btn-row {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  flex-wrap: wrap;
}

.previews-column {
  flex: 1;
  min-width: 240px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.previews-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px dashed var(--el-border-color-lighter);
}

.previews-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.title-icon {
  color: var(--el-color-primary);
  font-size: 16px;
}

.role-switch-dropdown-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 6px;
}

.role-swatch-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.swatch-user {
  background: #2563eb;
  box-shadow: 0 0 6px rgba(37, 99, 235, 0.6);
}

.swatch-admin {
  background: #059669;
  box-shadow: 0 0 6px rgba(5, 150, 105, 0.6);
}

.swatch-super {
  background: #d97706;
  box-shadow: 0 0 6px rgba(217, 119, 6, 0.6);
}

.dropdown-role-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.previews-vertical-stack {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preview-item-row {
  display: flex;
  align-items: center;
  gap: 14px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 10px 14px;
  width: 100%;
  box-sizing: border-box;
  transition: all 0.22s ease;
}

.preview-item-row:hover {
  border-color: rgba(var(--theme-rgb), 0.35);
  box-shadow: 0 3px 12px -3px rgba(var(--theme-rgb), 0.12);
  transform: translateX(2px);
}

.preview-ring-large {
  width: calc(80px * var(--app-font-scale, 1)) !important;
  height: calc(80px * var(--app-font-scale, 1)) !important;
  min-width: calc(80px * var(--app-font-scale, 1)) !important;
  min-height: calc(80px * var(--app-font-scale, 1)) !important;
  max-width: calc(80px * var(--app-font-scale, 1)) !important;
  max-height: calc(80px * var(--app-font-scale, 1)) !important;
  padding: 3px !important;
}

.preview-ring-medium {
  width: calc(48px * var(--app-font-scale, 1)) !important;
  height: calc(48px * var(--app-font-scale, 1)) !important;
  min-width: calc(48px * var(--app-font-scale, 1)) !important;
  min-height: calc(48px * var(--app-font-scale, 1)) !important;
  max-width: calc(48px * var(--app-font-scale, 1)) !important;
  max-height: calc(48px * var(--app-font-scale, 1)) !important;
  padding: 2.5px !important;
}

.preview-ring-small {
  width: calc(34px * var(--app-font-scale, 1)) !important;
  height: calc(34px * var(--app-font-scale, 1)) !important;
  min-width: calc(34px * var(--app-font-scale, 1)) !important;
  min-height: calc(34px * var(--app-font-scale, 1)) !important;
  max-width: calc(34px * var(--app-font-scale, 1)) !important;
  max-height: calc(34px * var(--app-font-scale, 1)) !important;
  padding: 2px !important;
}

.preview-avatar-img {
  width: 100% !important;
  height: 100% !important;
  border-radius: 50% !important;
  display: block !important;
}

.preview-item-meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1;
}

.meta-headline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
}

.preview-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 1.5px 8px;
  border-radius: 999px;
  letter-spacing: 0.02em;
}

.badge-large {
  background: rgba(99, 102, 241, 0.12);
  color: #6366f1;
}

html.dark .badge-large {
  background: rgba(99, 102, 241, 0.22);
  color: #818cf8;
}

.badge-medium {
  background: rgba(16, 185, 129, 0.12);
  color: #10b981;
}

html.dark .badge-medium {
  background: rgba(16, 185, 129, 0.22);
  color: #34d399;
}

.badge-small {
  background: rgba(245, 158, 11, 0.12);
  color: #d97706;
}

html.dark .badge-small {
  background: rgba(245, 158, 11, 0.22);
  color: #fbbf24;
}

.meta-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.meta-desc {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
  line-height: 1.3;
}

.mapping-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 12px;
  margin-bottom: 8px;
}

.mapping-key-input {
  flex: 1 1 280px;
  min-width: 220px;
}

.mapping-toolbar-btns {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.mapping-toolbar-btns :deep(.el-button + .el-button) {
  margin-left: 0;
}

.mapping-brand-cell {
  display: flex;
  align-items: center;
  gap: 6px;
}

.site-config-page :deep(.el-form--label-top .el-form-item__label) {
  white-space: normal !important;
  line-height: 1.4 !important;
  height: auto !important;
}

@media (max-width: 720px) {
  .hero-head {
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
  }

  .hero-actions {
    width: 100%;
    flex-wrap: wrap;
  }

  .test-bar {
    flex-wrap: wrap;
  }

  .mapping-key-input {
    flex: 1 1 100%;
    min-width: 0;
  }
}
</style>