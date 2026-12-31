<template>
  <el-dialog
    :model-value="modelValue"
    :title="dialogTitle"
    width="min(calc(760px * var(--app-font-scale, 1)), 94vw)"
    class="plan-modern-dialog"
    :close-on-click-modal="false"
    append-to-body
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-alert
      v-if="isRepublish && initialPlan?.hideReason"
      type="warning"
      :closable="false"
      show-icon
      style="margin-bottom: 14px"
      :title="t('plan.form.hideReasonPrefix', { reason: initialPlan.hideReason })"
    />

    <div class="plan-dialog-layout">
      <!-- 左侧：4:3 封面预览、裁剪上传与默认预设底图选择 -->
      <div class="plan-cover-column">
        <div class="section-label">
          <span>{{ t('plan.form.coverLabel') }} <em class="req-star">*</em></span>
          <el-button size="small" plain :icon="Crop" @click="cropperVisible = true">
            {{ t('plan.form.cropUploadBtn') }}
          </el-button>
        </div>

        <div class="cover-preview-stage">
          <el-image
            :key="previewSrc"
            :src="previewSrc"
            fit="cover"
            class="cover-preview-img"
          >
            <template #error>
              <img :src="fallbackSrc" :alt="t('plan.coverFallbackAlt')" class="cover-fallback-img" />
            </template>
          </el-image>
        </div>

        <div class="preset-label-row">
          <span>{{ t('plan.form.presetLabel') }}</span>
          <span class="preset-hint">{{ t('plan.form.presetRatio') }}</span>
        </div>

        <div class="preset-thumb-grid">
          <button
            v-for="preset in PLAN_COVER_PRESETS"
            :key="preset.token"
            type="button"
            class="preset-thumb-btn"
            :class="{ 'is-active': form.cover === preset.token }"
            :title="t(`plan.presets.${preset.key}`)"
            @click="selectPresetCover(preset.token)"
          >
            <img
              :src="preset.coverUrl"
              :alt="t(`plan.presets.${preset.key}`)"
              loading="lazy"
              decoding="async"
              class="preset-thumb-img"
            />
            <span class="preset-thumb-name">{{ t(`plan.presets.${preset.key}`) }}</span>
          </button>
        </div>
      </div>

      <!-- 右侧：计划名称、目标金额与执行周期 -->
      <div class="plan-form-column">
        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="plan-compact-form"
        >
          <el-form-item :label="t('plan.form.nameLabel')" prop="name">
            <el-input
              v-model="form.name"
              :placeholder="t('plan.form.namePh')"
              maxlength="40"
              show-word-limit
              clearable
            />
          </el-form-item>

          <el-form-item :label="t('plan.form.targetUnitLabel', { currency: localePrefsRef.currency })" prop="money">
            <el-input
              v-model="form.money"
              :placeholder="t('plan.form.targetPh')"
              clearable
            >
              <template #prefix>
                <span class="num-font money-prefix">{{ currencySymbol }}</span>
              </template>
            </el-input>
            <div class="quick-money-row">
              <span class="quick-label">{{ t('plan.form.quickAmountLabel') }}</span>
              <button
                v-for="amt in QUICK_AMOUNTS"
                :key="amt"
                type="button"
                class="quick-amt-chip num-font"
                :class="{ 'is-active': String(form.money) === String(amt) }"
                @click="form.money = String(amt)"
              >
                {{ formatQuickMoney(amt) }}
              </button>
            </div>
          </el-form-item>

          <el-form-item :label="t('plan.form.periodLabel')" prop="dateRange">
            <el-date-picker
              v-model="form.dateRange"
              type="daterange"
              :range-separator="t('plan.form.rangeSep')"
              :start-placeholder="t('plan.form.startPh')"
              :end-placeholder="t('plan.form.endPh')"
              value-format="YYYY-MM-DD"
              format="YYYY-MM-DD"
              :disabled-date="isDateDisabled"
              :unlink-panels="true"
              style="width: 100%"
            />
          </el-form-item>

          <div class="plan-calc-summary" v-if="periodSummary">
            <div class="calc-stat">
              <span class="calc-k">{{ t('plan.form.cycleDaysLabel') }}</span>
              <strong class="calc-v num-font">{{ t('plan.form.daysUnit', { days: periodSummary.days }) }}</strong>
            </div>
            <div class="calc-divider"></div>
            <div class="calc-stat">
              <span class="calc-k">{{ t('plan.form.dailyTargetLabel') }}</span>
              <strong class="calc-v num-font">{{ periodSummary.dailyAvg }}</strong>
            </div>
          </div>
        </el-form>
      </div>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="emit('update:modelValue', false)">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">
          {{ isRepublish ? t('plan.form.republishBtn') : isEdit ? t('plan.form.saveBtn') : t('plan.form.createSubmitBtn') }}
        </el-button>
      </div>
    </template>

    <ImageCropperDialog
      v-model="cropperVisible"
      :title="t('plan.form.cropDialogTitle')"
      ratio-text="4:3"
      :aspect-ratio="4 / 3"
      :output-width="800"
      :output-height="600"
      :initial-src="cropperInitialSrc"
      file-name-prefix="plan-cover"
      @uploaded="handleCoverUploaded"
    />
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Crop } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request.js'
import ImageCropperDialog from '@/components/ImageCropperDialog.vue'
import { localePrefsRef } from '@/i18n/index.js'
import { formatCurrencyAmount, getCurrencySymbol } from '@/utils/localePrefs.js'
import {
  DEFAULT_PLAN_COVER_TOKEN,
  isValidPlanCover,
  parsePlanYmd,
} from '@/utils/planMedia.js'
import {
  PLAN_COVER_PRESETS,
  getPlanCoverFallbackSrc,
  resolvePlanCoverSrc,
} from '@/utils/planMediaAssets.js'

const { t } = useI18n()
const currencySymbol = computed(() => getCurrencySymbol(localePrefsRef.value.currency))
const formatQuickMoney = (amt) => formatCurrencyAmount(amt, { ...localePrefsRef.value, decimals: 0 })

const QUICK_AMOUNTS = [1000, 3000, 5000, 10000, 50000]

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  mode: { type: String, default: 'create' }, // 'create' | 'edit' | 'republish'
  initialPlan: { type: Object, default: () => ({}) },
})

const emit = defineEmits(['update:modelValue', 'saved'])

const formRef = ref(null)
const cropperVisible = ref(false)
const submitting = ref(false)

const form = reactive({
  id: null,
  name: '',
  cover: DEFAULT_PLAN_COVER_TOKEN,
  money: '',
  dateRange: [],
  planMode: 'SOLO',
  maxMembers: 10,
  joinPolicy: 'APPROVAL',
})

const isEdit = computed(() => props.mode === 'edit' || (props.mode !== 'republish' && Boolean(form.id)))
const isRepublish = computed(() => props.mode === 'republish')
const dialogTitle = computed(() => {
  if (isRepublish.value) return t('plan.form.republishTitle')
  return isEdit.value ? t('plan.form.editTitle') : t('plan.form.createTitle')
})

const fallbackSrc = getPlanCoverFallbackSrc()
const previewSrc = computed(() => resolvePlanCoverSrc(form.cover))
const cropperInitialSrc = computed(() => {
  const raw = String(form.cover || '').trim()
  return raw && !raw.startsWith('gradient:') ? raw : ''
})

const isDateDisabled = (cellDate) => {
  if (isEdit.value || isRepublish.value) return false
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return cellDate.getTime() < today.getTime()
}

const validateDateRange = (_rule, value, callback) => {
  if (!Array.isArray(value) || value.length !== 2 || !value[0] || !value[1]) {
    callback(new Error(t('plan.form.ruleRangeRequired')))
    return
  }
  const startDt = parsePlanYmd(value[0])
  const endDt = parsePlanYmd(value[1])
  if (!startDt || !endDt) {
    callback(new Error(t('plan.form.ruleDateFormat')))
    return
  }
  if (!isEdit.value && !isRepublish.value) {
    const today = new Date()
    today.setHours(0, 0, 0, 0)
    if (startDt.getTime() < today.getTime()) {
      callback(new Error(t('plan.form.ruleStartToday')))
      return
    }
  }
  if (startDt.getTime() >= endDt.getTime()) {
    callback(new Error(t('plan.form.ruleStartBeforeEnd')))
    return
  }
  callback()
}

const validateMoney = (_rule, value, callback) => {
  const str = String(value ?? '').trim()
  if (!str) {
    callback(new Error(t('plan.form.ruleMoneyRequired')))
    return
  }
  if (!/^(0|[1-9]\d*)(\.\d{1,2})?$/.test(str) || Number(str) <= 0) {
    callback(new Error(t('plan.form.ruleMoneyValid')))
    return
  }
  callback()
}

const rules = computed(() => ({
  name: [{ required: true, whitespace: true, message: t('plan.form.ruleNameRequired'), trigger: 'blur' }],
  money: [{ required: true, validator: validateMoney, trigger: 'blur' }],
  dateRange: [{ required: true, validator: validateDateRange, trigger: 'change' }],
}))

const periodSummary = computed(() => {
  if (!Array.isArray(form.dateRange) || form.dateRange.length !== 2) return null
  const startDt = parsePlanYmd(form.dateRange[0])
  const endDt = parsePlanYmd(form.dateRange[1])
  if (!startDt || !endDt || endDt.getTime() <= startDt.getTime()) return null
  const days = Math.round((endDt.getTime() - startDt.getTime()) / 86400_000) + 1
  const target = Number(form.money)
  const dailyAvg = Number.isFinite(target) && target > 0
    ? t('plan.form.dailyUnit', { amount: formatCurrencyAmount(target / days, localePrefsRef.value) })
    : '--'
  return { days, dailyAvg }
})

const resetFromProps = () => {
  const src = props.initialPlan || {}
  form.id = src.id ?? null
  form.name = src.name || ''
  form.cover = String(src.cover || '').trim() || DEFAULT_PLAN_COVER_TOKEN
  form.money = src.money !== undefined && src.money !== null ? String(src.money) : ''
  form.dateRange = src.start && src.end ? [src.start, src.end] : []
  form.planMode = src.planMode || 'SOLO'
  form.maxMembers = src.maxMembers || 10
  form.joinPolicy = src.joinPolicy || 'APPROVAL'
}

watch(
  () => [props.modelValue, props.initialPlan],
  ([visible]) => {
    if (visible) {
      resetFromProps()
      formRef.value?.clearValidate?.()
    }
  },
  { immediate: true }
)

const selectPresetCover = (token) => {
  form.cover = token
}

const handleCoverUploaded = (url) => {
  if (url) {
    form.cover = url
  }
}

const submitForm = async () => {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!isValidPlanCover(form.cover)) {
    ElMessage.warning(t('plan.form.warnNoCover'))
    return
  }

  const payload = {
    name: form.name.trim(),
    cover: form.cover.trim(),
    money: Number(form.money),
    start: form.dateRange[0],
    end: form.dateRange[1],
    planMode: form.planMode,
    maxMembers: form.maxMembers,
    joinPolicy: form.joinPolicy,
  }
  if (form.id) {
    payload.id = form.id
  }

  submitting.value = true
  try {
    let res
    if (isRepublish.value && form.id) {
      res = await request.put(`/plans/${form.id}/republish`, payload)
    } else if (form.id) {
      res = await request.put(`/plans/${form.id}`, payload)
    } else {
      res = await request.post('/plans', payload)
    }
    if (res.code === 200) {
      ElMessage.success(isRepublish.value ? t('plan.form.republishSuccess') : t('plan.form.saveSuccess'))
      emit('update:modelValue', false)
      emit('saved')
    } else {
      ElMessage.error(res.msg || t('plan.form.saveFailed'))
    }
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.plan-dialog-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 1.15fr);
  gap: 20px;
  align-items: start;
}

@media (max-width: 720px) {
  .plan-dialog-layout {
    grid-template-columns: minmax(0, 1fr);
  }
}

.plan-cover-column {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.section-label,
.preset-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.req-star {
  color: var(--el-color-danger, #ef4444);
  font-style: normal;
}

.preset-label-row {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}

.preset-hint {
  font-weight: 400;
  font-size: calc(11.5px * var(--app-font-scale, 1));
}

.cover-preview-stage {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: #0b1120;
}

.cover-preview-img,
.cover-fallback-img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.preset-thumb-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
}

.preset-thumb-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border-radius: 8px;
  border: 1.5px solid transparent;
  background: transparent;
  cursor: pointer;
  transition: border-color 0.2s ease, transform 0.16s ease;
}

.preset-thumb-btn:hover {
  transform: translateY(-1px);
  border-color: var(--el-color-primary-light-5, #60a5fa);
}

.preset-thumb-btn.is-active {
  border-color: var(--el-color-primary, #1677ff);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.1);
}

.preset-thumb-img {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
  border-radius: 5px;
  display: block;
}

.preset-thumb-name {
  font-size: calc(10.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

.plan-compact-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.plan-compact-form :deep(.el-form-item__label) {
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  padding-bottom: 6px;
  line-height: 1.3;
}

.money-prefix {
  font-weight: 700;
  color: var(--el-color-primary);
}

.quick-money-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.quick-label {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.quick-amt-chip {
  padding: 2px 8px;
  border-radius: 6px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #f8fbff);
  color: var(--el-text-color-regular);
  font-size: calc(11.5px * var(--app-font-scale, 1));
  cursor: pointer;
  transition: all 0.16s ease;
}

html.dark .quick-amt-chip {
  background: rgba(15, 23, 42, 0.72);
  border-color: rgba(148, 163, 184, 0.24);
}

.quick-amt-chip:hover,
.quick-amt-chip.is-active {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.1);
}

.plan-calc-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--table-head-bg, #eef4ff);
  border: 1px solid var(--table-border-color, #d3e1f4);
  margin-top: 4px;
}

html.dark .plan-calc-summary {
  background: rgba(15, 23, 42, 0.65);
  border-color: rgba(148, 163, 184, 0.2);
}

.calc-stat {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
}

.calc-k {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.calc-v {
  font-size: calc(14px * var(--app-font-scale, 1));
  color: var(--el-text-color-primary);
}

.calc-divider {
  width: 1px;
  height: 28px;
  background: var(--table-border-color, #cbd5e1);
  margin: 0 14px;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
