import { reactive } from 'vue'

export const DEFAULT_SKELETON_DELAY_MS = 100
export const DEFAULT_SKELETON_MIN_VISIBLE_MS = 240

/**
 * 路由切换异步分包加载期间的全局缓冲状态
 */
export const routeSkeletonState = reactive({
  visible: false,
  variant: 'table'
})

/**
 * 创建带「延迟显隐防闪 + 最短平稳驻留」双阈值机制的骨架屏缓冲控制器
 * @param {object} [options]
 * @param {boolean} [options.initialVisible] 初始是否显示骨架屏
 * @param {number} [options.delayMs] 慢请求触发骨架屏前的延迟阈值（ms）
 * @param {number} [options.minVisibleMs] 骨架屏一旦显示后保底平稳驻留的最短时长（ms）
 * @param {(fn: () => void, ms: number) => any} [options.scheduleTimer] 定时器调度函数
 * @param {(id: any) => void} [options.cancelTimer] 定时器取消函数
 * @param {() => number} [options.nowFn] 获取当前时间戳的函数
 * @param {(state: { visible: boolean, active: boolean }) => void} [options.onChange] 状态变更回调
 */
export function createSkeletonBufferController({
  initialVisible = false,
  delayMs = DEFAULT_SKELETON_DELAY_MS,
  minVisibleMs = DEFAULT_SKELETON_MIN_VISIBLE_MS,
  scheduleTimer = setTimeout,
  cancelTimer = clearTimeout,
  nowFn = () => Date.now(),
  onChange = null
} = {}) {
  let visible = Boolean(initialVisible)
  let active = false
  let activeSeq = 0
  let shownAt = visible ? nowFn() : 0
  let delayTimer = null
  let minStayTimer = null
  let disposed = false

  const clearTimers = () => {
    if (delayTimer !== null) {
      cancelTimer(delayTimer)
      delayTimer = null
    }
    if (minStayTimer !== null) {
      cancelTimer(minStayTimer)
      minStayTimer = null
    }
  }

  const notify = () => {
    if (!disposed && typeof onChange === 'function') {
      onChange({ visible, active })
    }
  }

  /**
   * 开始一次加载缓冲周期
   * @param {{ immediate?: boolean }} [params] immediate=true 时立即呈现骨架屏，否则在超过 delayMs 后再呈现
   * @returns {number} 本次请求序号（供 end 匹配防乱序）
   */
  const begin = ({ immediate = false } = {}) => {
    if (disposed) return -1
    activeSeq += 1
    const seq = activeSeq
    active = true
    clearTimers()

    if (immediate) {
      if (!visible) {
        visible = true
        shownAt = nowFn()
      } else if (!shownAt) {
        shownAt = nowFn()
      }
      notify()
      return seq
    }

    if (visible) {
      notify()
      return seq
    }

    if (delayMs <= 0) {
      visible = true
      shownAt = nowFn()
      notify()
      return seq
    }

    delayTimer = scheduleTimer(() => {
      delayTimer = null
      if (disposed || !active || seq !== activeSeq) return
      visible = true
      shownAt = nowFn()
      notify()
    }, delayMs)

    notify()
    return seq
  }

  /**
   * 结束当前（或指定序号）加载周期；若骨架屏已展示且不足 minVisibleMs，延迟补足后再平稳隐藏
   * @param {number} [seq] 若传入旧请求序号则安全忽略
   */
  const end = (seq = activeSeq) => {
    if (disposed) return
    if (seq !== undefined && seq !== null && seq !== activeSeq) {
      return
    }
    active = false
    if (delayTimer !== null) {
      cancelTimer(delayTimer)
      delayTimer = null
    }

    if (!visible) {
      notify()
      return
    }

    const elapsed = Math.max(0, nowFn() - shownAt)
    const remaining = minVisibleMs - elapsed
    if (remaining > 0) {
      if (minStayTimer !== null) {
        cancelTimer(minStayTimer)
      }
      const closeSeq = activeSeq
      minStayTimer = scheduleTimer(() => {
        minStayTimer = null
        if (disposed || active || closeSeq !== activeSeq) return
        visible = false
        shownAt = 0
        notify()
      }, remaining)
      notify()
      return
    }

    visible = false
    shownAt = 0
    notify()
  }

  const dispose = () => {
    disposed = true
    active = false
    visible = false
    clearTimers()
  }

  return {
    begin,
    end,
    dispose,
    getState: () => ({ visible, active, seq: activeSeq })
  }
}

/**
 * 依据目标路由解析匹配的骨架屏布局变体名称
 * @param {{ name?: string, path?: string } | null | undefined} route
 * @param {boolean} [isAdmin]
 * @returns {'dashboard'|'admin-dashboard'|'charts'|'cards'|'table'|'plan-detail'|'blog-detail'|'blog-editor'|'profile'|'chat'}
 */
export function resolveRouteSkeletonVariant(route, isAdmin = false) {
  const name = String(route?.name || '')
  if (name === 'home') return isAdmin ? 'admin-dashboard' : 'dashboard'
  if (name === 'charts' || name === 'siteAnalytics') return 'charts'
  if (name === 'plan') return 'cards'
  if (name === 'blog') return isAdmin ? 'table' : 'cards'
  if (name === 'planDetail') return 'plan-detail'
  if (name === 'blogDetail' || name === 'blogPreview') return 'blog-detail'
  if (name === 'blogNew' || name === 'blogEdit') return 'blog-editor'
  if (name === 'stats') return 'profile'
  if (name === 'AIAnalysis') return 'chat'
  return 'table'
}
