<template>
  <el-config-provider :locale="elementLocaleRef">
    <RouterView v-slot="{ Component }">
      <Transition name="root-fade" mode="out-in">
        <component :is="Component" />
      </Transition>
    </RouterView>
    <GlobalSplashOverlay />
  </el-config-provider>
</template>

<script setup>
import { useDark } from '@vueuse/core'
import { useRouter } from 'vue-router'
import { elementLocaleRef } from '@/i18n/index.js'
import GlobalSplashOverlay from '@/components/GlobalSplashOverlay.vue'
import { useThemePalette } from '@/utils/theme.js'
import { useSplashTransition } from '@/composables/useSplashTransition.js'

const isDark = useDark()
const router = useRouter()
const { activeThemeKey, applyThemePalette } = useThemePalette()
const { startBootTransition } = useSplashTransition()

// 根组件第一时间注入主题 CSS 变量并启动首屏方案五护航动效
applyThemePalette(activeThemeKey.value, isDark.value)
startBootTransition(router.isReady())
</script>

<style>
html, body {
  margin: 0;
  padding: 0;
  min-height: 100dvh;
  overflow-x: hidden;
}

.root-fade-enter-active,
.root-fade-leave-active {
  transition: opacity 0.28s cubic-bezier(0.22, 1, 0.36, 1), transform 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}

.root-fade-enter-from {
  opacity: 0;
  transform: scale(0.992);
}

.root-fade-leave-to {
  opacity: 0;
  transform: scale(1.005);
}
</style>
