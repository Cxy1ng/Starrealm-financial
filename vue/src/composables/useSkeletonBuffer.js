import { onBeforeUnmount, readonly, ref } from 'vue'
import {
  DEFAULT_SKELETON_DELAY_MS,
  DEFAULT_SKELETON_MIN_VISIBLE_MS,
  createSkeletonBufferController
} from '@/utils/skeletonBuffer.js'

/**
 * 全站页面通用骨架屏防闪烁缓冲组合式函数
 * - 首次进入页面调用 beginLoad()（默认 immediate=true），从第 0 帧即呈现骨架避免闪出空版或 ¥0.00 占位；
 * - 后续刷新或筛选调用 beginLoad({ immediate: false })，超过 100ms 才介入；
 * - 一旦骨架屏显现，至少平稳驻留 240ms 再淡出交接给真实页面。
 *
 * @param {object} [options]
 * @param {boolean} [options.initialShow] 挂载前是否默认处于首屏骨架态
 * @param {number} [options.delayMs] 慢请求显现延迟阈值
 * @param {number} [options.minVisibleMs] 最短平稳驻留时长
 */
export function useSkeletonBuffer({
  initialShow = true,
  delayMs = DEFAULT_SKELETON_DELAY_MS,
  minVisibleMs = DEFAULT_SKELETON_MIN_VISIBLE_MS
} = {}) {
  const showSkeleton = ref(Boolean(initialShow))
  const isRefreshing = ref(false)
  const hasLoadedOnce = ref(false)

  const controller = createSkeletonBufferController({
    initialVisible: initialShow,
    delayMs,
    minVisibleMs,
    onChange: ({ visible, active }) => {
      showSkeleton.value = visible
      isRefreshing.value = active
    }
  })

  /**
   * 开启一轮加载缓冲
   * @param {{ immediate?: boolean }} [params] 未显式传 immediate 时，仅在首次尚未加载完成时立即呈现骨架屏
   * @returns {number} 本次请求序号
   */
  const beginLoad = ({ immediate } = {}) => {
    const useImmediate = typeof immediate === 'boolean' ? immediate : !hasLoadedOnce.value
    return controller.begin({ immediate: useImmediate })
  }

  /**
   * 结束加载缓冲并记录已完成首屏加载
   * @param {number} [seq]
   */
  const endLoad = (seq) => {
    hasLoadedOnce.value = true
    controller.end(seq)
  }

  /**
   * 包装异步加载函数并自动执行缓冲开始与结束
   * @template T
   * @param {() => Promise<T>} task
   * @param {{ immediate?: boolean }} [params]
   * @returns {Promise<T>}
   */
  const wrapLoad = async (task, params = {}) => {
    const seq = beginLoad(params)
    try {
      return await task()
    } finally {
      endLoad(seq)
    }
  }

  onBeforeUnmount(() => {
    controller.dispose()
  })

  return {
    showSkeleton: readonly(showSkeleton),
    isRefreshing: readonly(isRefreshing),
    hasLoadedOnce: readonly(hasLoadedOnce),
    beginLoad,
    endLoad,
    wrapLoad
  }
}
