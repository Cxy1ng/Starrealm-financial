import { reactive } from 'vue'

const ENTITY_CACHE_STORAGE_KEY = 'sr_breadcrumb_entity_titles'

function readPersistedEntityCache() {
  if (typeof sessionStorage === 'undefined') return {}
  try {
    const raw = sessionStorage.getItem(ENTITY_CACHE_STORAGE_KEY)
    const parsed = raw ? JSON.parse(raw) : null
    return parsed && typeof parsed === 'object' ? parsed : {}
  } catch {
    return {}
  }
}

function persistEntityCache(cacheObj) {
  if (typeof sessionStorage === 'undefined') return
  try {
    sessionStorage.setItem(ENTITY_CACHE_STORAGE_KEY, JSON.stringify(cacheObj))
  } catch {}
}

/**
 * 动态面包屑上下文状态（由详情/编辑页注入实体标题，按路由键隔离避免切换串台）
 */
export const breadcrumbState = reactive({
  key: '',
  title: '',
  previewReturnPath: ''
})

/**
 * 轻量实体标题缓存（用于跨列表/详情/编辑/刷新时在第 0 帧即匹配已知实体名称）
 */
export const breadcrumbEntityCache = reactive(readPersistedEntityCache())

function extractEntityCacheKey(contextKey) {
  const key = String(contextKey || '')
  if (key.startsWith('blogDetail:')) return `blog:${key.slice('blogDetail:'.length)}`
  if (key.startsWith('blogEdit:')) return `blog:${key.slice('blogEdit:'.length)}`
  if (key.startsWith('planDetail:')) return `plan:${key.slice('planDetail:'.length)}`
  return ''
}

/**
 * 写入单个实体标题缓存
 * @param {string} entityKey 例如 blog:7 / plan:3
 * @param {string} title
 */
export function cacheBreadcrumbEntityTitle(entityKey, title) {
  const cleanKey = String(entityKey || '').trim()
  const cleanTitle = String(title || '').trim()
  if (!cleanKey || !cleanTitle) return
  if (breadcrumbEntityCache[cleanKey] !== cleanTitle) {
    breadcrumbEntityCache[cleanKey] = cleanTitle
    persistEntityCache(breadcrumbEntityCache)
  }
}

/**
 * 批量缓存列表接口返回的实体标题（减少进入详情/编辑页时的首帧过渡切换）
 * @param {'blog' | 'plan'} entityType
 * @param {Array<Record<string, any>>} list
 * @param {string} [labelField]
 */
export function cacheBreadcrumbEntities(entityType, list, labelField = 'title') {
  if (!entityType || !Array.isArray(list) || list.length === 0) return
  let changed = false
  for (const item of list) {
    if (!item?.id) continue
    const label = String(item[labelField] || '').trim()
    if (!label) continue
    const cacheKey = `${entityType}:${item.id}`
    if (breadcrumbEntityCache[cacheKey] !== label) {
      breadcrumbEntityCache[cacheKey] = label
      changed = true
    }
  }
  if (changed) {
    persistEntityCache(breadcrumbEntityCache)
  }
}

/**
 * 读取路由对应的预缓存实体名称
 * @param {{ name?: string, params?: Record<string, any>, query?: Record<string, any> } | null | undefined} route
 * @returns {string}
 */
export function resolveCachedEntityTitle(route) {
  if (!route) return ''
  const name = String(route.name || '')
  if ((name === 'blogDetail' || name === 'blogEdit') && route.params?.id) {
    return breadcrumbEntityCache[`blog:${route.params.id}`] || ''
  }
  if (name === 'planDetail' && route.query?.planId) {
    return breadcrumbEntityCache[`plan:${route.query.planId}`] || ''
  }
  return ''
}

/**
 * 为当前路由生成用于动态标题匹配的唯一隔离键
 * @param {{ name?: string, path?: string, params?: Record<string, any>, query?: Record<string, any> } | null | undefined} route
 * @returns {string}
 */
export function resolveBreadcrumbKey(route) {
  if (!route) return ''
  const name = String(route.name || '')
  if (name === 'planDetail') {
    return `planDetail:${route.query?.planId || ''}`
  }
  if (name === 'blogDetail') {
    return `blogDetail:${route.params?.id || ''}`
  }
  if (name === 'blogEdit') {
    return `blogEdit:${route.params?.id || ''}`
  }
  if (name === 'blogPreview') {
    return 'blogPreview'
  }
  return name || String(route.path || '')
}

/**
 * 写入当前页面对应的动态面包屑标题或预览返回路径
 * @param {{ key: string, title?: string, previewReturnPath?: string }} payload
 */
export function setBreadcrumbContext({ key, title = '', previewReturnPath = '' }) {
  const cleanKey = String(key || '')
  const cleanTitle = String(title || '').trim()
  breadcrumbState.key = cleanKey
  breadcrumbState.title = cleanTitle
  breadcrumbState.previewReturnPath = String(previewReturnPath || '').trim()
  const entityKey = extractEntityCacheKey(cleanKey)
  if (entityKey && cleanTitle) {
    cacheBreadcrumbEntityTitle(entityKey, cleanTitle)
  }
}

/**
 * 清理指定路由键的动态面包屑上下文（切走页面时调用）
 * @param {string} key
 */
export function clearBreadcrumbContext(key) {
  if (!key || breadcrumbState.key === key) {
    breadcrumbState.key = ''
    breadcrumbState.title = ''
    breadcrumbState.previewReturnPath = ''
  }
}

/**
 * 构建符合全站业务归属与回溯直觉的多级面包屑列表
 * @param {object} options
 * @param {string} [options.name] 当前路由 name
 * @param {string} [options.path] 当前路由 path
 * @param {Record<string, any>} [options.params] 路由动态参数
 * @param {Record<string, any>} [options.query] 路由查询参数
 * @param {string} [options.metaTitle] 路由 meta.title 兜底标题
 * @param {boolean} [options.isAdmin] 当前账号是否为管理员
 * @param {string} [options.dynamicTitle] 动态加载的实体名称（如计划名、博客标题）
 * @param {string} [options.previewReturnPath] 博客预览模式的返回编辑页路径
 * @returns {Array<{ label: string, to?: string | { path: string, query?: Record<string, any> } }>}
 */
export function buildBreadcrumbs({
  name = '',
  path = '',
  params = {},
  query = {},
  metaTitle = '',
  isAdmin = false,
  dynamicTitle = '',
  previewReturnPath = ''
} = {}) {
  const root = { label: '星界', to: '/main/home' }
  const cleanDynamic = String(dynamicTitle || '').trim()
  const fromBlackRoom = query?.from === 'blackroom'

  const staticRoutes = {
    home: '工作台总览',
    bill: isAdmin ? '账单审核' : '收支账单',
    charts: '数据看板',
    siteAnalytics: '数据看板',
    AIAnalysis: 'AI 智能分析',
    plan: isAdmin ? '存钱计划审核' : '存钱计划',
    blog: isAdmin ? '理财博客审核' : '理财博客',
    blackRoom: '小黑屋',
    exileLogs: '陶片放逐',
    notifications: '消息通知',
    user: '普通用户管理',
    admin: '管理员管理',
    siteConfig: '网站公共配置',
    notice: '系统公告',
    detail: '账户资产总览',
    category: '收支分类字典',
    stats: '个人中心'
  }

  if (staticRoutes[name]) {
    return [root, { label: staticRoutes[name] }]
  }

  if (name === 'sessions') {
    return [
      root,
      { label: '个人中心', to: '/main/stats' },
      { label: '登录设备与会话' }
    ]
  }

  if (name === 'planDetail') {
    return [
      root,
      { label: isAdmin ? '存钱计划审核' : '存钱计划', to: '/main/plan' },
      { label: cleanDynamic || '存钱计划明细' }
    ]
  }

  if (name === 'blogNew') {
    return [
      root,
      { label: '理财博客', to: '/main/blog' },
      { label: '编辑器' }
    ]
  }

  if (name === 'blogEdit') {
    const parent = fromBlackRoom
      ? { label: '小黑屋', to: '/main/black-room' }
      : { label: '理财博客', to: '/main/blog' }
    const items = [root, parent]
    const id = params?.id
    if (id && cleanDynamic) {
      items.push({
        label: cleanDynamic,
        to: fromBlackRoom
          ? { path: `/main/blog/${id}`, query: { from: 'blackroom' } }
          : `/main/blog/${id}`
      })
    }
    items.push({ label: '编辑器' })
    return items
  }

  if (name === 'blogPreview') {
    const parent = fromBlackRoom
      ? { label: '小黑屋', to: '/main/black-room' }
      : { label: '理财博客', to: '/main/blog' }
    const editorReturn = String(previewReturnPath || '').startsWith('/main/blog/')
      ? String(previewReturnPath)
      : '/main/blog/new'
    return [
      root,
      parent,
      { label: '编辑器', to: editorReturn },
      { label: cleanDynamic ? `${cleanDynamic} · 展示预览` : '展示预览' }
    ]
  }

  if (name === 'blogDetail') {
    const parent = fromBlackRoom
      ? { label: '小黑屋', to: '/main/black-room' }
      : { label: isAdmin ? '理财博客审核' : '理财博客', to: '/main/blog' }
    return [
      root,
      parent,
      { label: cleanDynamic || '博客详情' }
    ]
  }

  const fallbackLabel = String(metaTitle || '').replace(/^星界\s*-\s*/, '').trim() || '当前页面'
  if (path === '/main/home') {
    return [root, { label: '工作台总览' }]
  }
  return [root, { label: fallbackLabel }]
}

/**
 * 依据当前面包屑末端节点生成同步的浏览器文档标题
 * @param {Array<{ label: string }>} breadcrumbs
 * @param {string} [fallbackMetaTitle]
 * @returns {string}
 */
export function buildDocumentTitle(breadcrumbs, fallbackMetaTitle = '星界') {
  if (!Array.isArray(breadcrumbs) || breadcrumbs.length === 0) {
    return fallbackMetaTitle || '星界'
  }
  const tail = breadcrumbs[breadcrumbs.length - 1]
  if (!tail?.label) {
    return fallbackMetaTitle || '星界'
  }
  if (tail.label === '编辑器' && breadcrumbs.length >= 2) {
    const prev = breadcrumbs[breadcrumbs.length - 2]?.label
    if (prev && prev !== '理财博客' && prev !== '小黑屋') {
      return `星界 - ${prev} · 编辑器`
    }
  }
  return `星界 - ${tail.label}`
}
