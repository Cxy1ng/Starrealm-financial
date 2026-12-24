<template>
  <el-dialog
      :model-value="modelValue"
      title="举报理财日记"
      width="min(calc(500px * var(--app-font-scale, 1)), 92vw)"
      :close-on-click-modal="false"
      append-to-body
      destroy-on-close
      @update:model-value="$emit('update:modelValue', $event)"
  >
    <div class="report-dialog-body">
      <div class="report-target-tip">请选择您举报《{{ notebookTitle || '该日记' }}》的具体原因（可多选）：</div>
      <el-checkbox-group v-model="selectedTags" class="report-tag-group">
        <el-checkbox
            v-for="opt in NOTEBOOK_REPORT_REASON_OPTIONS"
            :key="opt"
            :value="opt"
            :label="opt"
            border
            class="report-check-item"
        />
      </el-checkbox-group>

      <div class="report-detail-wrap">
        <div class="report-detail-label">补充说明（{{ requiresDetail ? '建议填写具体说明' : '可选' }}）</div>
        <el-input
            v-model="reasonDetail"
            type="textarea"
            :rows="3"
            maxlength="300"
            show-word-limit
            placeholder="请简要说明问题所在，便于管理员核实处理"
        />
      </div>
    </div>

    <template #footer>
      <div class="report-footer">
        <el-button @click="$emit('update:modelValue', false)">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="handleSubmit">提交举报</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request.js'
import { NOTEBOOK_REPORT_REASON_OPTIONS } from '@/utils/notebookMedia.js'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  notebookId: { type: [Number, String], required: true },
  notebookTitle: { type: String, default: '' },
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
    ElMessage.warning('请至少选择一项举报理由或填写补充说明')
    return
  }
  submitting.value = true
  try {
    const res = await request.post(`/notebooks/${props.notebookId}/report`, {
      reasonTags: selectedTags.value,
      reasonDetail: reasonDetail.value.trim(),
    })
    if (res?.code === 200) {
      ElMessage.success('举报已提交，管理员将尽快核查')
      emit('submitted', res.data)
      emit('update:modelValue', false)
    } else {
      ElMessage.error(res?.msg || '举报提交失败')
    }
  } catch (err) {
    ElMessage.error(err?.response?.data?.msg || err?.message || '举报提交失败')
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
