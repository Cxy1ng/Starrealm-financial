<template>
  <el-dialog
      :model-value="modelValue"
      @update:model-value="$emit('update:modelValue', $event)"
      :title="activeTab === 'agreement' ? t('legal.agreementDialogTitle') : t('legal.privacyDialogTitle')"
      width="min(calc(680px * var(--app-font-scale, 1)), 92vw)"
      top="6vh"
      class="legal-doc-dialog"
      append-to-body
      destroy-on-close
  >
    <div class="legal-tab-bar">
      <button
          type="button"
          class="legal-tab-btn"
          :class="{ active: activeTab === 'agreement' }"
          @click="$emit('update:activeTab', 'agreement')"
      >
        {{ t('legal.agreementTab') }}
      </button>
      <button
          type="button"
          class="legal-tab-btn"
          :class="{ active: activeTab === 'privacy' }"
          @click="$emit('update:activeTab', 'privacy')"
      >
        {{ t('legal.privacyTab') }}
      </button>
    </div>

    <div v-if="activeTab === 'agreement'" class="legal-doc-body">
      <div class="legal-meta">{{ t('legal.agreementMeta') }}</div>
      <template v-for="(section, sIdx) in agreementSections" :key="`ag-${sIdx}`">
        <h4>{{ rt(section.heading) }}</h4>
        <p v-for="(para, pIdx) in section.paragraphs" :key="`ag-${sIdx}-${pIdx}`">
          {{ rt(para) }}
        </p>
      </template>
    </div>

    <div v-else class="legal-doc-body">
      <div class="legal-meta">{{ t('legal.privacyMeta') }}</div>
      <template v-for="(section, sIdx) in privacySections" :key="`pr-${sIdx}`">
        <h4>{{ rt(section.heading) }}</h4>
        <p v-for="(para, pIdx) in section.paragraphs" :key="`pr-${sIdx}-${pIdx}`">
          {{ rt(para) }}
        </p>
      </template>
    </div>

    <template #footer>
      <div class="legal-dialog-footer">
        <el-button @click="$emit('update:modelValue', false)">{{ t('legal.closeBtn') }}</el-button>
        <el-button type="primary" @click="$emit('agree')">{{ t('legal.agreeBtn') }}</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'

const { t, tm, rt } = useI18n()

defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  activeTab: {
    type: String,
    default: 'agreement'
  }
})

defineEmits(['update:modelValue', 'update:activeTab', 'agree'])

const agreementSections = computed(() => {
  const list = tm('legal.agreementSections')
  return Array.isArray(list) ? list : []
})

const privacySections = computed(() => {
  const list = tm('legal.privacySections')
  return Array.isArray(list) ? list : []
})
</script>

<style scoped>
.legal-tab-bar {
  display: inline-flex;
  gap: 6px;
  padding: 4px;
  border-radius: 10px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
  margin-bottom: 14px;
}

.legal-tab-btn {
  border: none;
  background: transparent;
  padding: 6px 16px;
  border-radius: 7px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #64748b);
  cursor: pointer;
  transition: all 0.2s ease;
}

.legal-tab-btn.active {
  background: var(--el-color-primary, #1677ff);
  color: #ffffff;
  box-shadow: 0 2px 6px rgba(var(--theme-rgb, 22, 119, 255), 0.25);
}

.legal-doc-body {
  max-height: 56vh;
  overflow-y: auto;
  padding: 4px 10px 8px 4px;
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--el-text-color-regular, #334155);
}

.legal-meta {
  font-size: 12px;
  color: var(--el-text-color-secondary, #64748b);
  padding: 8px 12px;
  border-radius: 8px;
  background: var(--table-row-alt-bg, #eef4fc);
  border-left: 3px solid var(--el-color-primary, #1677ff);
  margin-bottom: 14px;
}

.legal-doc-body h4 {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--el-text-color-primary, #0f172a);
  margin: 14px 0 6px;
}

.legal-doc-body p {
  margin: 0 0 8px;
  text-align: justify;
}

.legal-doc-body code {
  padding: 1px 5px;
  border-radius: 4px;
  background: rgba(148, 163, 184, 0.18);
  font-family: monospace;
  font-size: 12.5px;
}

.legal-dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
