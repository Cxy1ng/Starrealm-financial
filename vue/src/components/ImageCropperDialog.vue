<template>
  <el-dialog
      :model-value="modelValue"
      :title="displayTitle"
      width="min(calc(560px * var(--app-font-scale, 1)), 92vw)"
      :close-on-click-modal="false"
      append-to-body
      destroy-on-close
      @update:model-value="$emit('update:modelValue', $event)"
  >
    <div class="cropper-dialog-body">
      <div class="cropper-stage-wrap">
        <canvas
            ref="canvasRef"
            :width="boxWidth"
            :height="boxHeight"
            class="cropper-canvas"
            :style="{ width: boxWidth + 'px', height: boxHeight + 'px' }"
            @mousedown="onMouseDown"
            @mousemove="onMouseMove"
            @mouseup="onMouseUp"
            @mouseleave="onMouseUp"
            @touchstart.prevent="onTouchStart"
            @touchmove.prevent="onTouchMove"
            @touchend="onTouchEnd"
            @wheel.prevent="onWheel"
        />
        <div v-if="!imageLoaded" class="cropper-empty-mask" @click="triggerFileSelect">
          <el-icon :size="28"><Picture /></el-icon>
          <span>{{ t('cropper.emptyHint', { ratio: ratioText }) }}</span>
        </div>
      </div>

      <div class="cropper-controls-row">
        <el-upload
            ref="uploadRef"
            :auto-upload="false"
            :show-file-list="false"
            accept="image/jpeg,image/png,image/gif,image/webp"
            :on-change="onFileSelected"
        >
          <el-button plain>
            <el-icon style="margin-right: 4px"><Upload /></el-icon>
            {{ imageLoaded ? t('cropper.changeImage') : t('cropper.chooseImage') }}
          </el-button>
        </el-upload>

        <div class="cropper-zoom-bar">
          <el-button circle class="cropper-zoom-btn" :disabled="!imageLoaded || zoom <= 1" @click="adjustZoom(-0.12)">-</el-button>
          <el-slider
              v-model="zoom"
              :min="1"
              :max="3"
              :step="0.02"
              :disabled="!imageLoaded"
              :show-tooltip="false"
              class="cropper-zoom-slider"
              @input="drawCropper"
          />
          <el-button circle class="cropper-zoom-btn" :disabled="!imageLoaded || zoom >= 3" @click="adjustZoom(0.12)">+</el-button>
          <span class="zoom-val num-font">{{ zoom.toFixed(2) }}x</span>
        </div>
      </div>

      <div class="cropper-tip">
        {{ t('cropper.dragTip', { w: outputWidth, h: outputHeight }) }}
      </div>
    </div>

    <template #footer>
      <div class="cropper-footer">
        <el-button @click="$emit('update:modelValue', false)">{{ t('common.cancel') }}</el-button>
        <el-button
            type="primary"
            :loading="uploading"
            :disabled="!imageLoaded"
            @click="confirmCropAndUpload"
        >
          {{ t('cropper.confirmUpload') }}
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Picture, Upload } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request.js'
import { clampCropPan } from '@/utils/blogMedia.js'

const { t } = useI18n()

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  ratioText: { type: String, default: '4:3' },
  aspectRatio: { type: Number, default: 4 / 3 },
  outputWidth: { type: Number, default: 800 },
  outputHeight: { type: Number, default: 600 },
  initialSrc: { type: String, default: '' },
  fileNamePrefix: { type: String, default: 'blog-image' },
})

const displayTitle = computed(() => props.title || t('cropper.defaultTitle'))

const emit = defineEmits(['update:modelValue', 'uploaded'])

const canvasRef = ref(null)
const uploadRef = ref(null)
const zoom = ref(1)
const panX = ref(0)
const panY = ref(0)
const imageLoaded = ref(false)
const uploading = ref(false)
const viewportWidth = ref(typeof window !== 'undefined' ? window.innerWidth : 1024)

const boxWidth = computed(() => Math.min(440, Math.max(240, viewportWidth.value - 88)))
const boxHeight = computed(() => Math.max(140, Math.round(boxWidth.value / Math.max(0.4, props.aspectRatio))))

const handleWindowResize = () => {
  if (typeof window === 'undefined') return
  viewportWidth.value = window.innerWidth
  nextTick(drawCropper)
}

onMounted(() => {
  if (typeof window !== 'undefined') {
    window.addEventListener('resize', handleWindowResize)
  }
})

onBeforeUnmount(() => {
  if (typeof window !== 'undefined') {
    window.removeEventListener('resize', handleWindowResize)
  }
})

let activeImg = null
let dragging = false
let dragStartX = 0
let dragStartY = 0
let panStartX = 0
let panStartY = 0

const triggerFileSelect = () => {
  const input = uploadRef.value?.$el?.querySelector('input[type="file"]')
  if (input) input.click()
}

const loadImageSource = (src) => {
  if (!src) {
    activeImg = null
    imageLoaded.value = false
    nextTick(clearPreviewCanvas)
    return
  }
  const img = new Image()
  img.crossOrigin = 'anonymous'
  img.onload = () => {
    activeImg = img
    zoom.value = 1
    panX.value = 0
    panY.value = 0
    imageLoaded.value = true
    nextTick(drawCropper)
  }
  img.onerror = () => {
    activeImg = null
    imageLoaded.value = false
  }
  img.src = src
}

const clearPreviewCanvas = () => {
  const canvas = canvasRef.value
  if (!canvas) return
  const ctx = canvas.getContext('2d')
  ctx.clearRect(0, 0, boxWidth.value, boxHeight.value)
}

const drawCropper = () => {
  const canvas = canvasRef.value
  if (!canvas || !activeImg) return
  const ctx = canvas.getContext('2d')
  const w = boxWidth.value
  const h = boxHeight.value
  const geom = clampCropPan({
    imgWidth: activeImg.width,
    imgHeight: activeImg.height,
    boxWidth: w,
    boxHeight: h,
    zoom: zoom.value,
    panX: panX.value,
    panY: panY.value,
  })
  panX.value = geom.panX
  panY.value = geom.panY

  ctx.clearRect(0, 0, w, h)
  ctx.drawImage(activeImg, geom.dx, geom.dy, geom.drawWidth, geom.drawHeight)

  // 九宫格构图辅助线与四角准星
  ctx.save()
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.34)'
  ctx.lineWidth = 1
  ctx.setLineDash([4, 4])
  ctx.beginPath()
  ctx.moveTo(w / 3, 0); ctx.lineTo(w / 3, h)
  ctx.moveTo((w * 2) / 3, 0); ctx.lineTo((w * 2) / 3, h)
  ctx.moveTo(0, h / 3); ctx.lineTo(w, h / 3)
  ctx.moveTo(0, (h * 2) / 3); ctx.lineTo(w, (h * 2) / 3)
  ctx.stroke()

  ctx.setLineDash([])
  ctx.strokeStyle = '#3b82f6'
  ctx.lineWidth = 2.5
  const c = 14
  ctx.beginPath()
  ctx.moveTo(0, c); ctx.lineTo(0, 0); ctx.lineTo(c, 0)
  ctx.moveTo(w - c, 0); ctx.lineTo(w, 0); ctx.lineTo(w, c)
  ctx.moveTo(w, h - c); ctx.lineTo(w, h); ctx.lineTo(w - c, h)
  ctx.moveTo(c, h); ctx.lineTo(0, h); ctx.lineTo(0, h - c)
  ctx.stroke()
  ctx.restore()
}

const onMouseDown = (e) => {
  if (!imageLoaded.value) return
  dragging = true
  dragStartX = e.clientX
  dragStartY = e.clientY
  panStartX = panX.value
  panStartY = panY.value
}
const onMouseMove = (e) => {
  if (!dragging) return
  panX.value = panStartX + (e.clientX - dragStartX)
  panY.value = panStartY + (e.clientY - dragStartY)
  drawCropper()
}
const onMouseUp = () => {
  dragging = false
}

const onTouchStart = (e) => {
  if (!imageLoaded.value || e.touches.length !== 1) return
  dragging = true
  dragStartX = e.touches[0].clientX
  dragStartY = e.touches[0].clientY
  panStartX = panX.value
  panStartY = panY.value
}
const onTouchMove = (e) => {
  if (!dragging || e.touches.length !== 1) return
  panX.value = panStartX + (e.touches[0].clientX - dragStartX)
  panY.value = panStartY + (e.touches[0].clientY - dragStartY)
  drawCropper()
}
const onTouchEnd = () => {
  dragging = false
}

const adjustZoom = (delta) => {
  zoom.value = Math.max(1, Math.min(3, Number((zoom.value + delta).toFixed(2))))
  drawCropper()
}

const onWheel = (e) => {
  if (!imageLoaded.value) return
  adjustZoom(e.deltaY > 0 ? -0.06 : 0.06)
}

const onFileSelected = (uploadFile) => {
  const file = uploadFile?.raw
  if (!file) return
  if (!['image/jpeg', 'image/png', 'image/gif', 'image/webp'].includes(file.type)) {
    ElMessage.error(t('cropper.invalidType'))
    return
  }
  const reader = new FileReader()
  reader.onload = (ev) => {
    loadImageSource(ev.target.result)
  }
  reader.readAsDataURL(file)
}

const confirmCropAndUpload = () => {
  if (!activeImg) return
  uploading.value = true
  const outCanvas = document.createElement('canvas')
  outCanvas.width = props.outputWidth
  outCanvas.height = props.outputHeight
  const geom = clampCropPan({
    imgWidth: activeImg.width,
    imgHeight: activeImg.height,
    boxWidth: boxWidth.value,
    boxHeight: boxHeight.value,
    zoom: zoom.value,
    panX: panX.value,
    panY: panY.value,
  })
  const scaleRatio = props.outputWidth / boxWidth.value
  const outCtx = outCanvas.getContext('2d')
  outCtx.drawImage(
    activeImg,
    geom.dx * scaleRatio,
    geom.dy * scaleRatio,
    geom.drawWidth * scaleRatio,
    geom.drawHeight * scaleRatio
  )
  outCanvas.toBlob(
    async (blob) => {
      if (!blob) {
        uploading.value = false
        ElMessage.error(t('cropper.uploadFailed'))
        return
      }
      try {
        const fd = new FormData()
        fd.append('file', blob, `${props.fileNamePrefix}.jpg`)
        const res = await request.post('/files/upload', fd, {
          headers: { 'Content-Type': 'multipart/form-data' },
        })
        if (res.code === 200 && res.data) {
          ElMessage.success(t('cropper.uploadSuccess'))
          emit('uploaded', res.data)
          emit('update:modelValue', false)
        } else {
          ElMessage.error(res.msg || t('cropper.uploadFailed'))
        }
      } catch {
        ElMessage.error(t('cropper.uploadFailed'))
      } finally {
        uploading.value = false
      }
    },
    'image/jpeg',
    0.92
  )
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      nextTick(() => loadImageSource(props.initialSrc))
    }
  }
)
</script>

<style scoped>
.cropper-dialog-body {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.cropper-stage-wrap {
  position: relative;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: rgba(15, 23, 42, 0.08);
  max-width: 100%;
}

html.dark .cropper-stage-wrap {
  border-color: var(--table-border-color, #1e2c46);
  background: rgba(2, 6, 23, 0.65);
}

.cropper-canvas {
  display: block;
  max-width: 100%;
  cursor: grab;
  touch-action: none;
}

.cropper-canvas:active {
  cursor: grabbing;
}

.cropper-empty-mask {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  cursor: pointer;
  padding: 16px;
  text-align: center;
}

.cropper-empty-mask:hover {
  color: var(--el-color-primary);
}

.cropper-controls-row {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
}

.cropper-zoom-bar {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.cropper-zoom-btn {
  width: 36px;
  height: 36px;
  padding: 0;
  font-size: 16px;
}

.cropper-zoom-slider {
  width: min(140px, 36vw);
}

@media (max-width: 520px) {
  .cropper-controls-row {
    justify-content: center;
  }

  .cropper-footer {
    width: 100%;
    justify-content: stretch;
  }

  .cropper-footer .el-button {
    flex: 1;
  }
}

.zoom-val {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  min-width: 40px;
  text-align: right;
}

.cropper-tip {
  width: 100%;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.cropper-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
