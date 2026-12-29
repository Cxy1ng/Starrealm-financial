import test from 'node:test'
import assert from 'node:assert/strict'
import {
  createSkeletonBufferController,
  resolveRouteSkeletonVariant
} from '../src/utils/skeletonBuffer.js'

function createFakeClock() {
  let now = 1000
  let nextId = 1
  const timers = new Map()

  return {
    nowFn: () => now,
    scheduleTimer: (fn, ms) => {
      const id = nextId++
      timers.set(id, { fn, runAt: now + Math.max(0, ms) })
      return id
    },
    cancelTimer: (id) => {
      timers.delete(id)
    },
    advanceBy: (ms) => {
      const target = now + ms
      while (true) {
        let nextEntry = null
        for (const [id, task] of timers.entries()) {
          if (task.runAt <= target && (!nextEntry || task.runAt < nextEntry.task.runAt)) {
            nextEntry = { id, task }
          }
        }
        if (!nextEntry) break
        timers.delete(nextEntry.id)
        now = nextEntry.task.runAt
        nextEntry.task.fn()
      }
      now = target
    }
  }
}

test('首屏冷加载 immediate=true 立即展示骨架，极快返回也保底平稳停留至 minVisibleMs', () => {
  const clock = createFakeClock()
  const ctrl = createSkeletonBufferController({
    initialVisible: true,
    delayMs: 100,
    minVisibleMs: 240,
    scheduleTimer: clock.scheduleTimer,
    cancelTimer: clock.cancelTimer,
    nowFn: clock.nowFn
  })

  const seq = ctrl.begin({ immediate: true })
  assert.equal(ctrl.getState().visible, true)

  clock.advanceBy(30)
  ctrl.end(seq)
  assert.equal(ctrl.getState().active, false)
  assert.equal(ctrl.getState().visible, true, '30ms 结束时未满 240ms，骨架屏应继续平稳停留')

  clock.advanceBy(200)
  assert.equal(ctrl.getState().visible, true, '累计 230ms 时仍应保留')

  clock.advanceBy(15)
  assert.equal(ctrl.getState().visible, false, '超过 240ms 后自动交接关闭')
})

test('二次慢加载在 delayMs 内返回完全不显示骨架，超过阈值显现并驻留满 minVisibleMs', () => {
  const clock = createFakeClock()
  const ctrl = createSkeletonBufferController({
    initialVisible: false,
    delayMs: 100,
    minVisibleMs: 240,
    scheduleTimer: clock.scheduleTimer,
    cancelTimer: clock.cancelTimer,
    nowFn: clock.nowFn
  })

  // 场景 A：45ms 极快返回 -> 零闪烁
  const fastSeq = ctrl.begin({ immediate: false })
  clock.advanceBy(45)
  ctrl.end(fastSeq)
  clock.advanceBy(200)
  assert.equal(ctrl.getState().visible, false)

  // 场景 B：150ms 慢请求 -> 100ms 时触发显现，150ms 结束时延迟至 340ms 再关闭
  const slowSeq = ctrl.begin({ immediate: false })
  clock.advanceBy(90)
  assert.equal(ctrl.getState().visible, false)
  clock.advanceBy(15)
  assert.equal(ctrl.getState().visible, true, '超过 100ms 延迟阈值后显现骨架屏')
  clock.advanceBy(45)
  ctrl.end(slowSeq)
  assert.equal(ctrl.getState().visible, true, '此时仅显现了 45ms，需补足 240ms 驻留')
  clock.advanceBy(195)
  assert.equal(ctrl.getState().visible, false)
})

test('并发乱序请求只认最新序号且 dispose 能阻止后续状态变更', () => {
  const clock = createFakeClock()
  const ctrl = createSkeletonBufferController({
    initialVisible: false,
    delayMs: 100,
    minVisibleMs: 240,
    scheduleTimer: clock.scheduleTimer,
    cancelTimer: clock.cancelTimer,
    nowFn: clock.nowFn
  })

  const seq1 = ctrl.begin({ immediate: true })
  const seq2 = ctrl.begin({ immediate: true })
  ctrl.end(seq1)
  assert.equal(ctrl.getState().active, true, '旧请求结束不得提前关闭新请求状态')

  ctrl.end(seq2)
  clock.advanceBy(250)
  assert.equal(ctrl.getState().visible, false)

  ctrl.begin({ immediate: true })
  ctrl.dispose()
  assert.equal(ctrl.getState().visible, false)
})

test('resolveRouteSkeletonVariant 准确映射全站所有页面骨架形态', () => {
  assert.equal(resolveRouteSkeletonVariant({ name: 'home' }, false), 'dashboard')
  assert.equal(resolveRouteSkeletonVariant({ name: 'home' }, true), 'admin-dashboard')
  assert.equal(resolveRouteSkeletonVariant({ name: 'charts' }, false), 'charts')
  assert.equal(resolveRouteSkeletonVariant({ name: 'siteAnalytics' }, true), 'charts')
  assert.equal(resolveRouteSkeletonVariant({ name: 'plan' }, false), 'cards')
  assert.equal(resolveRouteSkeletonVariant({ name: 'blog' }, false), 'cards')
  assert.equal(resolveRouteSkeletonVariant({ name: 'blog' }, true), 'table')
  assert.equal(resolveRouteSkeletonVariant({ name: 'planDetail' }), 'plan-detail')
  assert.equal(resolveRouteSkeletonVariant({ name: 'blogDetail' }), 'blog-detail')
  assert.equal(resolveRouteSkeletonVariant({ name: 'blogPreview' }), 'blog-detail')
  assert.equal(resolveRouteSkeletonVariant({ name: 'blogEdit' }), 'blog-editor')
  assert.equal(resolveRouteSkeletonVariant({ name: 'stats' }), 'profile')
  assert.equal(resolveRouteSkeletonVariant({ name: 'AIAnalysis' }), 'chat')
  assert.equal(resolveRouteSkeletonVariant({ name: 'bill' }), 'table')
  assert.equal(resolveRouteSkeletonVariant({ name: 'sessions' }), 'table')
})
