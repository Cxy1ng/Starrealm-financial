import { onBeforeUnmount, onMounted } from 'vue'

export const STALL_CHECK_INTERVAL_MS = 1200
export const STALL_PLAY_RETRY_MS = 2400
export const STALL_RELOAD_THRESHOLD_MS = 5000
export const MAX_VIDEO_RETRY_COUNT = 3
const NETWORK_LOADING = 2

/**
 * 纯状态判定：根据当前播放进度、缓冲网络态和卡顿持续时长，决定恢复策略
 * 便于在无 DOM 环境下独立进行边界单元测试
 * @returns {'none' | 'play' | 'reload'} 恢复动作类型
 */
export function evaluateVideoStallAction({
  paused,
  readyState,
  networkState = 0,
  stalledMs,
  recoveryAttempts,
  maxAttempts = MAX_VIDEO_RETRY_COUNT
}) {
  if (recoveryAttempts >= maxAttempts) {
    return 'none'
  }
  if (paused && readyState >= 2) {
    return 'play'
  }
  // 浏览器仍在积极拉流 (networkState === 2) 且刚卡住时，先给缓冲留足余地，不轻易掐断重连
  const reloadGateMs = networkState === NETWORK_LOADING ? STALL_RELOAD_THRESHOLD_MS : STALL_PLAY_RETRY_MS
  if (stalledMs >= reloadGateMs && readyState < 3) {
    return 'reload'
  }
  if (stalledMs >= STALL_PLAY_RETRY_MS && readyState >= 3) {
    return 'play'
  }
  return 'none'
}

/**
 * 背景循环视频防卡停、自恢复与高性能保活 Composable
 * 解决大体积 60fps MP4 在静态服务 Range 断流、浏览器后台休眠、或硬寻址冲突时停住不恢复的问题。
 * 原生 loop 已支持无缝回绕，严禁在 timeupdate 末尾手动强行 seek 导致解码冲刷。
 * @param {import('vue').Ref<HTMLVideoElement | null>} videoRef `<video>` 模板引用
 */
export function useLoopingVideo(videoRef) {
  let isUnmounted = false
  let watchdogTimer = null
  let retryTimer = null
  let lastVideoTime = -1
  let lastAdvanceTs = 0
  let recoveryAttempts = 0
  let errorRetries = 0
  let pendingSeekTime = null

  const applyBaseAttributes = (el) => {
    if (!el) return
    el.muted = true
    el.defaultMuted = true
    el.loop = true
    el.playsInline = true
  }

  const safePlay = () => {
    const el = videoRef.value
    if (!el || isUnmounted) return
    if (typeof document !== 'undefined' && document.hidden) return
    applyBaseAttributes(el)
    if (el.paused) {
      el.play().catch(() => {})
    }
  }

  const reloadAtSafePosition = (el) => {
    if (!el || isUnmounted) return
    const dur = Number.isFinite(el.duration) ? el.duration : 0
    const curr = Number.isFinite(el.currentTime) ? el.currentTime : 0
    // 若接近片尾直接从头续播，避免末尾关键帧重复卡死
    pendingSeekTime = dur > 0 && dur - curr <= 0.6 ? 0 : curr
    el.load()
    safePlay()
  }

  const handleLoadedMetadata = () => {
    const el = videoRef.value
    if (!el || isUnmounted) return
    if (pendingSeekTime !== null) {
      const target = pendingSeekTime
      pendingSeekTime = null
      if (target > 0.2 && Number.isFinite(el.duration) && target < el.duration - 0.6) {
        try {
          el.currentTime = target
        } catch {
          // 忽略浏览器早期状态不允许 seek 的异常
        }
      }
    }
    safePlay()
  }

  const handleReadyPlay = () => {
    safePlay()
  }

  const handlePlaying = () => {
    const el = videoRef.value
    recoveryAttempts = 0
    errorRetries = 0
    lastAdvanceTs = Date.now()
    lastVideoTime = el ? el.currentTime : 0
  }

  // 仅更新喂狗心跳，绝不做任何 currentTime = 0 的硬寻址干扰原生 loop
  const handleTimeProgress = () => {
    const el = videoRef.value
    if (!el || isUnmounted) return
    const current = Number.isFinite(el.currentTime) ? el.currentTime : 0
    if (Math.abs(current - lastVideoTime) > 0.01) {
      lastVideoTime = current
      lastAdvanceTs = Date.now()
      recoveryAttempts = 0
    }
  }

  const handlePause = () => {
    const el = videoRef.value
    if (!el || isUnmounted || el.ended) return
    if (typeof document !== 'undefined' && document.hidden) return
    requestAnimationFrame(() => safePlay())
  }

  const handleEnded = () => {
    // 原生 loop=true 下通常不触发 ended，此处仅作为极端 WebView 的兜底续播
    const el = videoRef.value
    if (!el || isUnmounted) return
    try {
      el.currentTime = 0
    } catch {
      // ignore
    }
    safePlay()
  }

  const handleError = () => {
    const el = videoRef.value
    if (!el || isUnmounted || errorRetries >= MAX_VIDEO_RETRY_COUNT) return
    errorRetries += 1
    clearTimeout(retryTimer)
    retryTimer = setTimeout(() => {
      if (!isUnmounted) {
        reloadAtSafePosition(videoRef.value)
      }
    }, errorRetries * 800)
  }

  const handleVisibilityChange = () => {
    if (typeof document !== 'undefined' && !document.hidden) {
      lastAdvanceTs = Date.now()
      safePlay()
    }
  }

  const handleSplashComplete = () => {
    lastAdvanceTs = Date.now()
    safePlay()
  }

  const runWatchdog = () => {
    const el = videoRef.value
    if (!el || isUnmounted) return
    if (typeof document !== 'undefined' && document.hidden) return

    const now = Date.now()
    const current = Number.isFinite(el.currentTime) ? el.currentTime : 0

    if (!el.paused && Math.abs(current - lastVideoTime) > 0.01) {
      lastVideoTime = current
      lastAdvanceTs = now
      recoveryAttempts = 0
      return
    }

    const stalledMs = lastAdvanceTs > 0 ? now - lastAdvanceTs : 0
    const action = evaluateVideoStallAction({
      paused: el.paused,
      readyState: el.readyState,
      networkState: el.networkState,
      stalledMs,
      recoveryAttempts
    })

    if (action === 'play') {
      recoveryAttempts += 1
      safePlay()
    } else if (action === 'reload') {
      recoveryAttempts += 1
      lastAdvanceTs = now
      reloadAtSafePosition(el)
    }
  }

  const boundEvents = [
    ['loadedmetadata', handleLoadedMetadata],
    ['loadeddata', handleReadyPlay],
    ['canplay', handleReadyPlay],
    ['canplaythrough', handleReadyPlay],
    ['playing', handlePlaying],
    ['timeupdate', handleTimeProgress],
    ['pause', handlePause],
    ['ended', handleEnded],
    ['error', handleError]
  ]

  onMounted(() => {
    const el = videoRef.value
    lastAdvanceTs = Date.now()
    if (el) {
      applyBaseAttributes(el)
      boundEvents.forEach(([evt, fn]) => el.addEventListener(evt, fn))
      safePlay()
    }
    if (typeof document !== 'undefined') {
      document.addEventListener('visibilitychange', handleVisibilityChange)
    }
    if (typeof window !== 'undefined') {
      window.addEventListener('sr-splash-complete', handleSplashComplete)
    }
    watchdogTimer = setInterval(runWatchdog, STALL_CHECK_INTERVAL_MS)
  })

  onBeforeUnmount(() => {
    isUnmounted = true
    clearInterval(watchdogTimer)
    clearTimeout(retryTimer)
    const el = videoRef.value
    if (el) {
      boundEvents.forEach(([evt, fn]) => el.removeEventListener(evt, fn))
    }
    if (typeof document !== 'undefined') {
      document.removeEventListener('visibilitychange', handleVisibilityChange)
    }
    if (typeof window !== 'undefined') {
      window.removeEventListener('sr-splash-complete', handleSplashComplete)
    }
  })

  return {
    ensureVideoPlaying: safePlay
  }
}
