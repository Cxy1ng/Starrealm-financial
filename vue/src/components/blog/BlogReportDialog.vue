<template>
  <el-dialog
      :model-value="modelValue"
      :title="t('blog.report.dialogTitle')"
      width="min(calc(500px * var(--app-font-scale, 1)), 92vw)"
      :close-on-click-modal="false"
      append-to-body
      destroy-on-close
      @update:model-value="$emit('update:modelValue', $event)"
  >
    <div class="report-dialog-body">
      <div class="report-target-tip">{{ t('blog.report.targetPrompt', { title: blogTitle || t('blog.report.fallbackBlogName') }) }}</div>
      <el-checkbox-group v-model="selectedTags" class="report-tag-group">
        <el-checkbox
            v-for="(opt, idx) in BLOG_REPORT_REASON_OPTIONS"
            :key="opt"
            :value="opt"
            :label="t(`blog.report.reasons.${idx}`)"
            border
            class="report-check-item"
        />
      </el-checkbox-group>

      <div class="report-detail-wrap">
        <div class="report-detail-label">{{ t('blog.report.detailLabel', { hint: requiresDetail ? t('blog.report.detailHintRequired') : t('blog.report.detailHintOptional') }) }}</div>
        <el-input
            v-model="reasonDetail"
            type="textarea"
            :rows="3"
            maxlength="300"
            show-word-limit
            :placeholder="t('blog.report.detailPh')"
        />
      </div>
    </div>

    <template #footer>
      <div class="report-footer">
        <el-button @click="$emit('update:modelValue', false)">{{ t('common.cancel') }}</el-button>
        <el-button type="danger" :loading="submitting" @click="handleSubmit">{{ t('blog.report.submitBtn') }}</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import request from '@/utils/request.js'
import { BLOG_REPORT_REASON_OPTIONS } from '@/utils/blogMedia.js'

const { t } = useI18n()

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  blogId: { type: [Number, String], required: true },
  blogTitle: { type: String, default: '' },
})

const emit = defineEmits(['update:modelValue', 'submitted'])

const selectedTags = ref([])
const reasonDetail = ref('')
const submitting = ref(false)

const requiresDetail = computed(() => selectedTags.value.includes('其他原因'))

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      selectedTags.value = []
      reasonDetail.value = ''
    }
  }
)

const handleSubmit = async () => {
  if (selectedTags.value.length === 0 && !reasonDetail.value.trim()) {
    ElMessage.warning(t('blog.report.warnEmpty'))
    return
  }
  submitting.value = true
  try {
    const res = await request.post(`/blogs/${props.blogId}/report`, {
      reasonTags: selectedTags.value,
      reasonDetail: reasonDetail.value.trim(),
    })
    if (res?.code === 200) {
      ElMessage.success(t('blog.report.submittedToast'))
      emit('submitted', res.data)
      emit('update:modelValue', false)
    } else {
      ElMessage.error(res?.msg || t('blog.report.submitFailed'))
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || err?.message || t('blog.report.submitFailed'))
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.report-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.report-target-tip {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.report-tag-group {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.report-check-item {
  margin-right: 0 !important;
  width: 100%;
}

.report-detail-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}

.report-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
