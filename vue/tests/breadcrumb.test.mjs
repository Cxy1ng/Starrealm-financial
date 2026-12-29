import test from 'node:test'
import assert from 'node:assert/strict'
import {
  buildBreadcrumbs,
  buildDocumentTitle,
  cacheBreadcrumbEntities,
  clearBreadcrumbContext,
  resolveBreadcrumbKey,
  resolveCachedEntityTitle,
  setBreadcrumbContext,
  breadcrumbState
} from '../src/utils/breadcrumb.js'

test('工作台总览与核心一级菜单面包屑精准对齐侧边栏及角色文案', () => {
  assert.deepEqual(buildBreadcrumbs({ name: 'home', isAdmin: false }), [
    { label: '星界', to: '/main/home' },
    { label: '工作台总览' }
  ])

  assert.deepEqual(buildBreadcrumbs({ name: 'bill', isAdmin: false }), [
    { label: '星界', to: '/main/home' },
    { label: '收支账单' }
  ])

  assert.deepEqual(buildBreadcrumbs({ name: 'bill', isAdmin: true }), [
    { label: '星界', to: '/main/home' },
    { label: '账单审核' }
  ])

  assert.deepEqual(buildBreadcrumbs({ name: 'charts', isAdmin: false }), [
    { label: '星界', to: '/main/home' },
    { label: '数据看板' }
  ])

  assert.deepEqual(buildBreadcrumbs({ name: 'siteAnalytics', isAdmin: true }), [
    { label: '星界', to: '/main/home' },
    { label: '数据看板' }
  ])

  assert.deepEqual(buildBreadcrumbs({ name: 'user', isAdmin: true }), [
    { label: '星界', to: '/main/home' },
    { label: '普通用户管理' }
  ])

  assert.deepEqual(buildBreadcrumbs({ name: 'detail', isAdmin: true }), [
    { label: '星界', to: '/main/home' },
    { label: '账户资产总览' }
  ])
})

test('个人中心与登录会话子页面支持父级返回路径', () => {
  assert.deepEqual(buildBreadcrumbs({ name: 'stats' }), [
    { label: '星界', to: '/main/home' },
    { label: '个人中心' }
  ])

  assert.deepEqual(buildBreadcrumbs({ name: 'sessions' }), [
    { label: '星界', to: '/main/home' },
    { label: '个人中心', to: '/main/stats' },
    { label: '登录设备与会话' }
  ])
})

test('存钱计划明细与理财博客详情/新建/编辑/预览页包含父路由及动态实体标题', () => {
  assert.deepEqual(
    buildBreadcrumbs({ name: 'planDetail', isAdmin: false, dynamicTitle: '购车基金' }),
    [
      { label: '星界', to: '/main/home' },
      { label: '存钱计划', to: '/main/plan' },
      { label: '购车基金' }
    ]
  )

  assert.deepEqual(buildBreadcrumbs({ name: 'blogNew' }), [
    { label: '星界', to: '/main/home' },
    { label: '理财博客', to: '/main/blog' },
    { label: '编辑器' }
  ])

  assert.deepEqual(
    buildBreadcrumbs({
      name: 'blogEdit',
      params: { id: '12' },
      dynamicTitle: '复利定投实践'
    }),
    [
      { label: '星界', to: '/main/home' },
      { label: '理财博客', to: '/main/blog' },
      { label: '复利定投实践', to: '/main/blog/12' },
      { label: '编辑器' }
    ]
  )

  assert.deepEqual(
    buildBreadcrumbs({
      name: 'blogEdit',
      params: { id: '12' },
      query: { from: 'blackroom' },
      dynamicTitle: '待整改文章'
    }),
    [
      { label: '星界', to: '/main/home' },
      { label: '小黑屋', to: '/main/black-room' },
      { label: '待整改文章', to: { path: '/main/blog/12', query: { from: 'blackroom' } } },
      { label: '编辑器' }
    ]
  )

  assert.deepEqual(
    buildBreadcrumbs({
      name: 'blogPreview',
      dynamicTitle: '草稿试读',
      previewReturnPath: '/main/blog/12/edit'
    }),
    [
      { label: '星界', to: '/main/home' },
      { label: '理财博客', to: '/main/blog' },
      { label: '编辑器', to: '/main/blog/12/edit' },
      { label: '草稿试读 · 展示预览' }
    ]
  )
})

test('resolveBreadcrumbKey 与动态上下文状态支持路由隔离及浏览器标题同步', () => {
  const key = resolveBreadcrumbKey({ name: 'planDetail', query: { planId: 8 } })
  assert.equal(key, 'planDetail:8')

  setBreadcrumbContext({ key, title: '旅行预算', previewReturnPath: '' })
  assert.equal(breadcrumbState.title, '旅行预算')

  clearBreadcrumbContext('planDetail:999')
  assert.equal(breadcrumbState.title, '旅行预算', '不匹配的清理 key 不应覆盖当前状态')

  clearBreadcrumbContext(key)
  assert.equal(breadcrumbState.title, '')

  const editCrumbs = buildBreadcrumbs({
    name: 'blogEdit',
    params: { id: '5' },
    dynamicTitle: '消费复盘'
  })
  assert.equal(buildDocumentTitle(editCrumbs), '星界 - 消费复盘 · 编辑器')
})

test('cacheBreadcrumbEntities 与 resolveCachedEntityTitle 支持跨列表与编辑/详情零闪烁复用', () => {
  cacheBreadcrumbEntities('blog', [{ id: 7, title: 'Second' }], 'title')
  cacheBreadcrumbEntities('plan', [{ id: 3, name: 'Plan' }], 'name')

  assert.equal(resolveCachedEntityTitle({ name: 'blogDetail', params: { id: '7' } }), 'Second')
  assert.equal(resolveCachedEntityTitle({ name: 'blogEdit', params: { id: '7' } }), 'Second')
  assert.equal(resolveCachedEntityTitle({ name: 'planDetail', query: { planId: '3' } }), 'Plan')

  setBreadcrumbContext({ key: 'blogDetail:7', title: 'Second Revised' })
  clearBreadcrumbContext('blogDetail:7')
  assert.equal(resolveCachedEntityTitle({ name: 'blogEdit', params: { id: '7' } }), 'Second Revised')
})
