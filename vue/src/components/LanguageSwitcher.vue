<template>
  <el-popover
    v-model:visible="popoverVisible"
    placement="bottom-end"
    :width="232"
    trigger="click"
    popper-class="lang-switcher-popover"
  >
    <template #reference>
      <button
        type="button"
        :class="triggerClass"
        :title="triggerTitle"
        :aria-label="triggerTitle"
      >
        <FlagIcon :locale="currentLocale" :width="flagWidth" :height="flagHeight" />
      </button>
    </template>

    <div class="lang-pop-panel">
      <div class="lang-pop-head">
        <span class="lang-pop-title">{{ t('common.language') }}</span>
        <span class="lang-pop-sub">i18n</span>
      </div>

      <div class="lang-pop-list">
        <button
          v-for="opt in LOCALE_OPTIONS"
          :key="opt.key"
          type="button"
          class="lang-pop-item"
          :class="{ 'is-active': opt.key === currentLocale }"
          @click="handleSelectLocale(opt.key)"
        >
          <span class="lang-item-left">
            <FlagIcon :locale="opt.key" :width="20" :height="14" />
            <span class="lang-item-name">{{ opt.nativeLabel }}</span>
          </span>
          <el-icon v-if="opt.key === currentLocale" class="lang-item-check" :size="15">
            <Check />
          </el-icon>
        </button>
      </div>

      <div v-if="showRegionShortcut" class="lang-pop-foot">
        <span class="lang-curr-tag num-font">{{ currencyTagText }}</span>
        <button type="button" class="lang-more-btn" @click="goRegionSettings">
          {{ t('common.regionAndCurrency') }} →
        </button>
      </div>
    </div>
  </el-popover>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { Check } from '@element-plus/icons-vue'
import FlagIcon from '@/components/FlagIcon.vue'
import { LOCALE_OPTIONS, getCurrencyMeta } from '@/utils/localePrefs.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import request from '@/utils/request.js'
import { currentLocaleRef, localePrefsRef, setAppLocale } from '@/i18n/index.js'

const props = defineProps({
  variant: {
    type: String,
    default: 'header' // 'header' | 'auth'
  },
  showRegionShortcut: {
    type: Boolean,
    default: false
  }
})

const { t } = useI18n()
const router = useRouter()
const popoverVisible = ref(false)

const currentLocale = computed(() => currentLocaleRef.value)
const activeOpt = computed(() => LOCALE_OPTIONS.find((item) => item.key === currentLocale.value) || LOCALE_OPTIONS[0])
const triggerClass = computed(() => (props.variant === 'auth' ? 'lang-auth-btn' : 'header-icon-btn lang-header-btn'))
const flagWidth = computed(() => (props.variant === 'auth' ? 19 : 20))
const flagHeight = computed(() => (props.variant === 'auth' ? 13.5 : 14))
const triggerTitle = computed(() => `${t('common.switchLanguage')} (${activeOpt.value.nativeLabel})`)

const currencyTagText = computed(() => {
  const meta = getCurrencyMeta(localePrefsRef.value?.currency)
  return `${meta.code} (${meta.symbol})`
})

const handleSelectLocale = async (targetKey) => {
  popoverVisible.value = false
  if (targetKey === currentLocale.value) return
  const user = getStoredLoginUser()
  const requestClient = user && user.token ? request : null
  await setAppLocale(targetKey, { requestClient })
}

const goRegionSettings = () => {
  popoverVisible.value = false
  router.push({ path: '/main/stats', hash: '#region-settings' })
}
</script>

<style scoped>
.lang-header-btn {
  position: relative;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid rgba(var(--theme-rgb), 0.2);
  background: rgba(var(--theme-rgb), 0.07);
  color: var(--el-text-color-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  padding: 0;
  flex-shrink: 0;
  transition: all 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

.lang-header-btn:hover {
  transform: translateY(-1.5px) scale(1.04);
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  box-shadow: 0 6px 16px -3px rgba(var(--theme-rgb), 0.28);
}

.lang-auth-btn {
  position: relative;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-alt-bg, #eef4fc);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  padding: 0;
  transition: transform 0.18s ease, border-color 0.18s ease, background-color 0.18s ease, box-shadow 0.18s ease;
}

html.dark .lang-auth-btn {
  border-color: var(--table-border-color, #1e2c46);
  background: rgba(15, 23, 42, 0.72);
}

.lang-auth-btn:hover {
  transform: translateY(-1.5px);
  border-color: var(--el-color-primary);
  background: var(--table-hover-bg, #dbe8fa);
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.22);
}

html.dark .lang-auth-btn:hover {
  background: rgba(var(--theme-rgb), 0.16);
}

.lang-pop-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.lang-pop-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 6px;
  border-bottom: 1px dashed var(--el-border-color-lighter);
}

.lang-pop-title {
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.lang-pop-sub {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.lang-pop-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.lang-pop-item {
  width: 100%;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-primary);
  border-radius: 9px;
  padding: 8px 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  cursor: pointer;
  font-size: calc(13px * var(--app-font-scale, 1));
  transition: background-color 0.16s ease, border-color 0.16s ease, color 0.16s ease;
}

.lang-pop-item:hover {
  background: var(--el-fill-color-light);
}

.lang-pop-item.is-active {
  background: rgba(var(--theme-rgb), 0.12);
  border-color: rgba(var(--theme-rgb), 0.34);
  color: var(--el-color-primary);
  font-weight: 600;
}

.lang-item-left {
  display: inline-flex;
  align-items: center;
  gap: 9px;
}

.lang-item-check {
  color: var(--el-color-primary);
}

.lang-pop-foot {
  margin-top: 2px;
  padding-top: 8px;
  border-top: 1px dashed var(--el-border-color-lighter);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: calc(11.5px * var(--app-font-scale, 1));
}

.lang-curr-tag {
  color: var(--el-text-color-secondary);
  font-weight: 600;
}

.lang-more-btn {
  appearance: none;
  border: none;
  background: transparent;
  color: var(--el-color-primary);
  font-size: inherit;
  font-weight: 600;
  cursor: pointer;
  padding: 0;
}

.lang-more-btn:hover {
  text-decoration: underline;
}
</style>
