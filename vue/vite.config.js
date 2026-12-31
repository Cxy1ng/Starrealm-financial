import { fileURLToPath, URL } from 'node:url'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import ElementPlus from 'unplugin-element-plus/vite'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    ElementPlus({
      useSource: true,
    }),
    AutoImport({
      resolvers: [ElementPlusResolver({ importStyle: 'sass' })],
    }),
    Components({
      resolvers: [ElementPlusResolver({ importStyle: 'sass' })],
    })
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  optimizeDeps: {
    include: [
      'vue',
      'vue-router',
      'vue-i18n',
      'axios',
      'dayjs',
      'echarts/core',
      'echarts/charts',
      'echarts/components',
      'echarts/features',
      'echarts/renderers',
      '@vueuse/core',
      '@element-plus/icons-vue',
      'element-plus/es/locale/lang/zh-cn',
      'markdown-it'
    ]
  },
  server: {
    warmup: {
      clientFiles: [
        './src/main.js',
        './src/App.vue',
        './src/router/index.js',
        './src/views/Login.vue',
        './src/views/Register.vue',
        './src/views/404.vue',
        './src/views/MainFrame.vue',
        './src/views/Home.vue',
        './src/views/User.vue',
        './src/views/Admin.vue',
        './src/views/Bill.vue',
        './src/views/Plan.vue',
        './src/views/PlanDetail.vue',
        './src/views/Blog.vue',
        './src/views/BlogDetail.vue',
        './src/views/BlogEditorPage.vue',
        './src/views/AIAnalysis.vue',
        './src/views/UserDashboard.vue',
        './src/views/AdminSiteAnalytics.vue',
        './src/views/Personal.vue',
        './src/views/LoginSessions.vue',
        './src/views/ExileLogs.vue',
        './src/views/BlackRoom.vue',
        './src/views/Notifications.vue',
        './src/views/SiteConfig.vue',
        './src/views/Notice.vue',
        './src/views/Category.vue',
        './src/views/AccountDetail.vue'
      ]
    }
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/zrender')) return 'vendor-zrender'
          if (id.includes('node_modules/echarts/lib/chart')) return 'vendor-echarts-charts'
          if (id.includes('node_modules/echarts')) return 'vendor-echarts'
        }
      }
    }
  },
  css: {
    preprocessorOptions: {
      scss: {
        additionalData: `@use "@/assets/index.scss" as *;`,
        api: 'modern-compiler'
      }
    }
  }
})
