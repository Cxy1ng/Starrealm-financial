import { createRouter, createWebHistory } from 'vue-router'
import { getStoredLoginUser } from '@/utils/auth.js'
import { i18n } from '@/i18n/index.js'
import { getLocalePrefs } from '@/utils/localePrefs.js'
import { buildDocumentTitle } from '@/utils/breadcrumb.js'
import {
  createSkeletonBufferController,
  resolveRouteSkeletonVariant,
  routeSkeletonState
} from '@/utils/skeletonBuffer.js'

// 轻量顶部路由跳转流光加载进度条
let progressEl = null
let progressTimer = null

function startRouteProgress() {
  if (typeof document === 'undefined') return
  if (!progressEl) {
    progressEl = document.createElement('div')
    progressEl.id = 'route-progress-bar'
    document.body.appendChild(progressEl)
  }
  clearTimeout(progressTimer)
  progressEl.style.opacity = '1'
  progressEl.style.width = '18%'
  requestAnimationFrame(() => {
    if (progressEl) progressEl.style.width = '72%'
  })
}

function finishRouteProgress() {
  if (!progressEl) return
  progressEl.style.width = '100%'
  progressTimer = setTimeout(() => {
    if (progressEl) {
      progressEl.style.opacity = '0'
      setTimeout(() => {
        if (progressEl) progressEl.style.width = '0%'
      }, 260)
    }
  }, 180)
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', redirect: '/login'},
    { path: '/main' ,redirect: '/main/home', component: () => import('../views/MainFrame.vue'), children: [
        { path: 'home', name: 'home', meta:{ title: '星界 - 工作台总览', titleKey: 'routes.home' }, component: () => import('../views/Home.vue')},
        { path: 'user', name: 'user', meta:{ title: '星界 - 普通用户管理', titleKey: 'routes.user' }, component: () => import('../views/User.vue')},
        { path: 'admin', name: 'admin', meta:{ title: '星界 - 管理员管理', titleKey: 'routes.admin' }, component: () => import('../views/Admin.vue')},
        { path: 'stats', name: 'stats', meta:{ title: '星界 - 个人中心', titleKey: 'routes.personal' }, component: () => import('../views/Personal.vue')},
        { path: 'sessions', name: 'sessions', meta:{ title: '星界 - 登录设备与会话', titleKey: 'routes.loginSessions' }, component: () => import('../views/LoginSessions.vue')},
        { path: 'stats/password', name: 'password', redirect: { path: '/main/stats', query: { action: 'pwd' } }},
        { path: 'detail', name: 'detail', meta:{ title: '星界 - 账户资产总览', titleKey: 'routes.detail' }, component: () => import('../views/AccountDetail.vue')},
        { path: 'category', name: 'category', meta:{ title: '星界 - 收支分类字典', titleKey: 'routes.category' }, component: () => import('../views/Category.vue')},
        { path: 'notice', name: 'notice', meta:{ title: '星界 - 系统公告', titleKey: 'routes.notice' }, component: () => import('../views/Notice.vue')},
        { path: 'siteConfig', name: 'siteConfig', meta:{ title: '星界 - 网站公共配置', titleKey: 'routes.siteConfig' }, component: () => import('../views/SiteConfig.vue')},
        { path: 'blog', name: 'blog', meta:{ title: '星界 - 理财博客', titleKey: 'routes.blog' }, component: () => import('../views/Blog.vue')},
        { path: 'blog/new', name: 'blogNew', meta:{ title: '星界 - 编辑器', titleKey: 'routes.blogNew' }, component: () => import('../views/BlogEditorPage.vue')},
        { path: 'blog/preview', name: 'blogPreview', meta:{ title: '星界 - 展示预览', titleKey: 'routes.blogPreview' }, component: () => import('../views/BlogDetail.vue')},
        { path: 'blog/:id/edit', name: 'blogEdit', meta:{ title: '星界 - 编辑器', titleKey: 'routes.blogEdit' }, component: () => import('../views/BlogEditorPage.vue')},
        { path: 'blog/:id', name: 'blogDetail', meta:{ title: '星界 - 博客详情', titleKey: 'routes.blogDetail' }, component: () => import('../views/BlogDetail.vue')},
        { path: 'plan', name: 'plan', meta:{ title: '星界 - 存钱计划', titleKey: 'routes.plan' }, component: () => import('../views/Plan.vue')},
        { path: 'planDetail', name: 'planDetail', meta:{ title: '星界 - 存钱计划明细', titleKey: 'routes.planDetail' }, component: () => import('../views/PlanDetail.vue')},
        { path: 'black-room', name: 'blackRoom', meta:{ title: '星界 - 小黑屋', titleKey: 'routes.blackRoom' }, component: () => import('../views/BlackRoom.vue')},
        { path: 'exile-logs', name: 'exileLogs', meta:{ title: '星界 - 陶片放逐', titleKey: 'routes.exileLogs' }, component: () => import('../views/ExileLogs.vue')},
        { path: 'notifications', name: 'notifications', meta:{ title: '星界 - 消息通知', titleKey: 'nav.notificationsTitle' }, component: () => import('../views/Notifications.vue')},
        { path: 'AIAnalysis', name: 'AIAnalysis', meta:{ title: '星界 - AI 智能分析', titleKey: 'routes.aiAnalysis', lockPageScroll: true}, component: () => import('../views/AIAnalysis.vue')},
        { path: 'charts', name: 'charts', meta:{ title: '星界 - 数据看板', titleKey: 'routes.charts', role: 'USER'}, component: () => import('../views/UserDashboard.vue')},
        { path: 'site-analytics', name: 'siteAnalytics', meta:{ title: '星界 - 数据看板', titleKey: 'routes.siteAnalytics', requireAdmin: true}, component: () => import('../views/AdminSiteAnalytics.vue')},
        { path: 'bill', name: 'bill', meta:{ title: '星界 - 收支账单', titleKey: 'routes.bill' }, component: () => import('../views/Bill.vue')},
    ]},
    { path: '/login',name: 'login', meta:{ title: '星界 - 登录', titleKey: 'routes.login' }, component: () => import('../views/Login.vue')},
    { path: '/register',name: 'register', meta:{ title: '星界 - 注册', titleKey: 'routes.register' }, component: () => import('../views/Register.vue')},
    { path: '/404',name: 'NotFound', meta:{title: '页面迷路了...', titleKey: 'routes.notFound' }, component: () => import('../views/404.vue')},
    { path: '/:pathMatch(.*)', redirect: '/404' }
  ]
})

let activeRouteSkeletonSeq = null
const routeSkeletonController = createSkeletonBufferController({
  initialVisible: false,
  delayMs: 100,
  minVisibleMs: 240,
  onChange: ({ visible }) => {
    routeSkeletonState.visible = visible
  }
})

router.beforeEach((to, from, next) => {
  startRouteProgress()
  const locale = getLocalePrefs().locale
  const appName = i18n.global?.te?.('routes.appName') ? i18n.global.t('routes.appName') : '星界'
  if (to.meta?.titleKey && i18n.global?.te?.(to.meta.titleKey)) {
    const label = i18n.global.t(to.meta.titleKey)
    document.title = to.name === 'NotFound' ? label : `${appName} - ${label}`
  } else {
    document.title = buildDocumentTitle([], to.meta.title || appName, locale)
  }

  // 读取并校验 JWT 有效期（过期或无效会被就地清理并返回空对象）
  const user = getStoredLoginUser()
  const loggedIn = Boolean(user && user.token)

  if (loggedIn && to.path.startsWith('/main') && from.path && from.path !== to.path) {
    routeSkeletonState.variant = resolveRouteSkeletonVariant(to, Number(user?.perm || 0) >= 10)
    activeRouteSkeletonSeq = routeSkeletonController.begin({ immediate: false })
  }

  // 未登录或 token 已失效时直接拦截受保护页面，避免先渲染主页再跳回登录页
  if (to.path.startsWith('/main') && !loggedIn) {
    if (activeRouteSkeletonSeq !== null) {
      routeSkeletonController.end(activeRouteSkeletonSeq)
      activeRouteSkeletonSeq = null
    }
    return next({ path: '/login', replace: true })
  }

  // 在已持有有效登录态的情况下进入登录/注册页面，自动重定向到系统主页
  if ((to.path === '/login' || to.path === '/register') && loggedIn) {
    if (activeRouteSkeletonSeq !== null) {
      routeSkeletonController.end(activeRouteSkeletonSeq)
      activeRouteSkeletonSeq = null
    }
    return next('/main/home')
  }

  // 强制改密全局路由守卫（防 F12 绕过）：若用户处于初始密码待重置状态，限制在主页完成改密，禁止跳转到其他业务页面
  if (loggedIn && user.needChangePwd === 1 && to.path !== '/main/home' && to.path !== '/login') {
    if (activeRouteSkeletonSeq !== null) {
      routeSkeletonController.end(activeRouteSkeletonSeq)
      activeRouteSkeletonSeq = null
    }
    return next('/main/home')
  }

  // 数据看板角色路由隔离
  if (loggedIn && to.meta?.requireAdmin && Number(user?.perm || 0) < 10) {
    if (activeRouteSkeletonSeq !== null) {
      routeSkeletonController.end(activeRouteSkeletonSeq)
      activeRouteSkeletonSeq = null
    }
    return next('/main/home')
  }
  if (loggedIn && to.meta?.role === 'USER' && Number(user?.perm || 0) >= 10) {
    if (activeRouteSkeletonSeq !== null) {
      routeSkeletonController.end(activeRouteSkeletonSeq)
      activeRouteSkeletonSeq = null
    }
    return next('/main/site-analytics')
  }

  next()
})

router.afterEach(() => {
  finishRouteProgress()
  if (activeRouteSkeletonSeq !== null) {
    routeSkeletonController.end(activeRouteSkeletonSeq)
    activeRouteSkeletonSeq = null
  }
})

router.onError(() => {
  finishRouteProgress()
  if (activeRouteSkeletonSeq !== null) {
    routeSkeletonController.end(activeRouteSkeletonSeq)
    activeRouteSkeletonSeq = null
  }
})

export default router
