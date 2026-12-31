import { readonly, ref } from 'vue'
import { getLocalePrefs, normalizeLocaleCode } from '../utils/localePrefs.js'

const SPLASH_HINTS_I18N = {
  boot: {
    'zh-CN': '正在唤醒星界工作台…',
    'en-US': 'Waking up Star Realm workspace...',
    'ja-JP': 'ワークスペースを起動しています…',
    'de-DE': 'Arbeitsbereich wird gestartet…'
  },
  login: {
    'zh-CN': '身份核验通过，正在进入星界…',
    'en-US': 'Verified. Entering Star Realm...',
    'ja-JP': '認証完了。星界へ移動します…',
    'de-DE': 'Verifiziert. Star Realm wird geladen…'
  },
  logout: {
    'zh-CN': '正在安全擦除本地会话…',
    'en-US': 'Clearing local session safely...',
    'ja-JP': 'セッションを安全に消去しています…',
    'de-DE': 'Sitzung wird sicher beendet…'
  }
}

/**
 * 方案五「卫星旋切塑形」三种触发场景与双节奏时序配置
 * - boot: 首屏冷启动 / 页面刷新（完整 ~2.1s，允许点击或 Esc 跳过，中心向外扩散揭幕）
 * - login: 登录成功进入系统主页（紧凑 ~1.25s，不可跳过，中心向外扩散揭幕）
 * - logout: 主动退出登录 / 改密或注销返回登录页（紧凑 ~1.25s，不可跳过，由外向中心收束退场）
 */
export const SPLASH_SCENES = {
  boot: {
    mode: 'boot',
    direction: 'expand',
    allowSkip: true,
    hint: '正在唤醒星界工作台…',
    timing: {
      planetMs: 450,
      coreDelay: 240,
      coreDur: 280,
      wingDelay: 410,
      wingDur: 260,
      rotDelay: 680,
      rotDur: 500,
      titleDelay: 0.98,
      titleDur: 0.65,
      subDelay: 1.12,
      hintDelay: 1.22,
      minDurationMs: 2100
    }
  },
  login: {
    mode: 'login',
    direction: 'expand',
    allowSkip: false,
    hint: '身份核验通过，正在进入星界…',
    timing: {
      planetMs: 260,
      coreDelay: 120,
      coreDur: 180,
      wingDelay: 220,
      wingDur: 180,
      rotDelay: 380,
      rotDur: 340,
      titleDelay: 0.54,
      titleDur: 0.42,
      subDelay: 0.62,
      hintDelay: 0.68,
      minDurationMs: 1250
    }
  },
  logout: {
    mode: 'logout',
    direction: 'contract',
    allowSkip: false,
    hint: '正在安全擦除本地会话…',
    timing: {
      planetMs: 260,
      coreDelay: 120,
      coreDur: 180,
      wingDelay: 220,
      wingDur: 180,
      rotDelay: 380,
      rotDur: 340,
      titleDelay: 0.54,
      titleDur: 0.42,
      subDelay: 0.62,
      hintDelay: 0.68,
      minDurationMs: 1250
    }
  }
}

export const SPLASH_MAX_TIMEOUT_MS = 5000
export const REDUCED_MOTION_MIN_MS = 350
export const SPLASH_COVER_FADE_MS = 140
export const SPLASH_EXIT_CONTRACT_MS = 720
export const SPLASH_EXIT_EXPAND_MS = 680

const START_ANGLE = -22
const END_ANGLE = 29

/**
 * 获取场景配置（未知模式统一回退至 boot，保证健壮性）
 * @param {'boot' | 'login' | 'logout'} mode 转场场景标识
 */
export function getSplashSceneConfig(mode) {
  const scene = SPLASH_SCENES[mode] || SPLASH_SCENES.boot
  const lang = normalizeLocaleCode(getLocalePrefs().locale)
  const hint = SPLASH_HINTS_I18N[scene.mode]?.[lang] || scene.hint
  return { ...scene, hint }
}

/**
 * 读取浏览器“减弱动画”无障碍偏好
 * @returns {boolean} 是否处于 prefers-reduced-motion: reduce
 */
export function detectReducedMotion() {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false
  }
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

/**
 * 计算卫星八角核心弹出阶段缩放比例（带轻微过冲回弹效果）
 * @param {number} elapsed 已流逝毫秒数
 * @param {object} timing 当前场景时间表
 */
export function computeCoreScale(elapsed, timing) {
  const t = Math.max(0, Math.min(1, (elapsed - timing.coreDelay) / timing.coreDur))
  const scale = t < 1 ? (1 - Math.pow(1 - t, 3)) * 1.06 : 1
  return Math.min(1.06, scale)
}

/**
 * 计算左右太阳能翼横向舒展缩放比例
 * @param {number} elapsed 已流逝毫秒数
 * @param {object} timing 当前场景时间表
 */
export function computeWingScale(elapsed, timing) {
  const t = Math.max(0, Math.min(1, (elapsed - timing.wingDelay) / timing.wingDur))
  return 0.01 + (1 - Math.pow(1 - t, 3)) * 0.99
}

/**
 * 计算卫星整体旋切角度及六边形左右斜角/太阳能翼镂空雕刻进度
 * @param {number} elapsed 已流逝毫秒数
 * @param {object} timing 当前场景时间表
 */
export function computeRotationAndCut(elapsed, timing) {
  const rotT = Math.max(0, Math.min(1, (elapsed - timing.rotDelay) / timing.rotDur))
  const rotEase = rotT < 0.5
    ? 4 * rotT * rotT * rotT
    : 1 - Math.pow(-2 * rotT + 2, 3) / 2
  const angle = START_ANGLE + (END_ANGLE - START_ANGLE) * rotEase
  const cutProgress = Math.max(0, Math.min(1, (rotEase - 0.05) / 0.92))
  const cutHeight = cutProgress * 36.3
  return {
    rotT,
    rotEase,
    angle,
    cutHeight,
    isLocked: rotT >= 1
  }
}

/**
 * 计算冷启动接管时的内部动画时间锚点与剩余最短展示时间
 * 当首屏资源加载超过阶段一星球显现时长时，从卫星弹出节点(coreDelay)顺滑接续，
 * 既不因网慢截断旋切核心，也总计严格受限于最大超时兜底。
 * @param {number} bootElapsedMs 从页面 <head> 执行至 Vue 挂载已过去的时间
 * @param {object} timing boot 场景时间表
 */
export function resolveBootHandoffTiming(bootElapsedMs, timing = SPLASH_SCENES.boot.timing) {
  const elapsed = Math.max(0, Number(bootElapsedMs) || 0)
  const animAnchorMs = elapsed <= timing.coreDelay ? elapsed : timing.coreDelay
  const remainingMinMs = Math.max(1050, timing.minDurationMs - elapsed)
  const remainingTimeoutMs = Math.max(800, SPLASH_MAX_TIMEOUT_MS - elapsed)
  return {
    animAnchorMs,
    planetShownImmediately: elapsed >= timing.planetMs,
    planetNegativeDelayMs: Math.min(elapsed, timing.planetMs),
    remainingMinMs,
    remainingTimeoutMs
  }
}

/**
 * 判断全屏加载遮罩是否已满足退场揭示条件
 * 满足其一即可结束保持态：
 * 1) 超时兜底（>= 5000ms）强行放行；
 * 2) 用户触发跳过且当前场景允许跳过；
 * 3) 业务/路由就绪且达到最小展示时长（减弱动画模式下缩短至 350ms）。
 */
export function shouldCompleteSplash({
  elapsedMs,
  minDurationMs,
  appReady,
  maxTimeoutMs = SPLASH_MAX_TIMEOUT_MS,
  skipRequested = false,
  allowSkip = false,
  reducedMotion = false
}) {
  if (elapsedMs >= maxTimeoutMs) {
    return { done: true, reason: 'timeout' }
  }
  if (skipRequested && allowSkip) {
    return { done: true, reason: 'skip' }
  }
  const effectiveMin = reducedMotion ? Math.min(minDurationMs, REDUCED_MOTION_MIN_MS) : minDurationMs
  if (appReady && elapsedMs >= effectiveMin) {
    return { done: true, reason: 'ready' }
  }
  return { done: false, reason: null }
}

function waitMs(ms) {
  return new Promise((resolve) => setTimeout(resolve, Math.max(0, ms)))
}

function nextFrame() {
  if (typeof requestAnimationFrame === 'undefined') {
    return Promise.resolve()
  }
  return new Promise((resolve) => requestAnimationFrame(() => resolve()))
}

/**
 * 卸载 index.html 中预先渲染的防白屏静态垫片
 */
export function removePrebootSplash() {
  if (typeof document === 'undefined') return
  document.documentElement.classList.remove('sr-preboot-active')
  const prebootEl = document.getElementById('sr-preboot-splash')
  if (prebootEl && prebootEl.parentNode) {
    prebootEl.parentNode.removeChild(prebootEl)
  }
  const prebootStyle = document.getElementById('sr-preboot-style')
  if (prebootStyle && prebootStyle.parentNode) {
    prebootStyle.parentNode.removeChild(prebootStyle)
  }
}

// 全局响应式单一实例状态（确保路由切换 / 组件重载不丢失转场调度权）
const splashState = ref({
  visible: false,
  phase: 'idle', // 'idle' | 'covering' | 'playing' | 'exiting'
  mode: 'boot',
  direction: 'expand',
  allowSkip: false,
  reducedMotion: false,
  hint: getSplashSceneConfig('boot').hint,
  runId: 0,
  animAnchorMs: 0,
  planetShownImmediately: false,
  planetNegativeDelayMs: 0,
  exitReason: null
})

let activeController = null

function cancelActiveController() {
  if (activeController) {
    activeController.cancelled = true
    activeController.cleanup()
    activeController = null
  }
}

function runWaitCycle({
  runId,
  minDurationMs,
  maxTimeoutMs,
  allowSkip,
  reducedMotion,
  readyPromise,
  direction,
  onAfterReveal
}) {
  return new Promise((resolve) => {
    const startTs = typeof performance !== 'undefined' ? performance.now() : Date.now()
    let appReady = false
    let skipRequested = false
    let settled = false
    let pollTimer = null
    let timeoutTimer = null
    let exitTimer = null

    const cleanup = () => {
      if (pollTimer) clearTimeout(pollTimer)
      if (timeoutTimer) clearTimeout(timeoutTimer)
      if (exitTimer) clearTimeout(exitTimer)
      pollTimer = null
      timeoutTimer = null
      exitTimer = null
    }

    const controller = {
      cancelled: false,
      cleanup,
      requestSkip: () => {
        if (!allowSkip || settled) return
        skipRequested = true
        evaluate()
      }
    }
    activeController = controller

    const finishExit = () => {
      if (controller.cancelled || splashState.value.runId !== runId) {
        resolve()
        return
      }
      cleanup()
      splashState.value = {
        ...splashState.value,
        visible: false,
        phase: 'idle'
      }
      if (activeController === controller) {
        activeController = null
      }
      if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function' && typeof CustomEvent === 'function') {
        window.dispatchEvent(new CustomEvent('sr-splash-complete'))
      }
      if (typeof onAfterReveal === 'function') {
        try {
          onAfterReveal()
        } catch {
          // 防止回调异常阻断流程
        }
      }
      resolve()
    }

    const beginExit = (reason) => {
      if (settled || controller.cancelled || splashState.value.runId !== runId) return
      settled = true
      cleanup()
      splashState.value = {
        ...splashState.value,
        phase: 'exiting',
        exitReason: reason
      }
      // 退场动效完毕后关闭遮罩（扩散 ~680ms / 收束 ~720ms / 减弱动画 ~260ms）
      const exitDuration = reducedMotion
        ? 260
        : (direction === 'contract' ? SPLASH_EXIT_CONTRACT_MS + 60 : SPLASH_EXIT_EXPAND_MS + 50)
      exitTimer = setTimeout(finishExit, exitDuration)
    }

    const evaluate = () => {
      if (settled || controller.cancelled) return
      if (pollTimer) {
        clearTimeout(pollTimer)
        pollTimer = null
      }
      const now = typeof performance !== 'undefined' ? performance.now() : Date.now()
      const elapsedMs = now - startTs
      const result = shouldCompleteSplash({
        elapsedMs,
        minDurationMs,
        appReady,
        maxTimeoutMs,
        skipRequested,
        allowSkip,
        reducedMotion
      })
      if (result.done) {
        beginExit(result.reason)
        return
      }
      if (appReady) {
        const targetMs = reducedMotion ? Math.min(minDurationMs, REDUCED_MOTION_MIN_MS) : minDurationMs
        const waitLeft = Math.max(0, targetMs - elapsedMs)
        pollTimer = setTimeout(evaluate, waitLeft)
      }
    }

    timeoutTimer = setTimeout(() => {
      if (!settled && !controller.cancelled) {
        beginExit('timeout')
      }
    }, maxTimeoutMs)

    Promise.resolve(readyPromise)
      .catch(() => {})
      .finally(() => {
        appReady = true
        evaluate()
      })

    evaluate()
  })
}

/**
 * 启动首屏冷启动 / 页面刷新加载动效并衔接预热 DOM
 * @param {Promise<any>} waitReadyPromise 仅等待路由与根实例就绪（不阻塞于大体积背景视频）
 */
export function startBootTransition(waitReadyPromise) {
  cancelActiveController()
  const bootMeta = typeof window !== 'undefined' ? (window.__SR_BOOT_META__ || null) : null
  const now = typeof performance !== 'undefined' ? performance.now() : Date.now()
  const bootElapsedMs = bootMeta?.startTs ? Math.max(0, now - bootMeta.startTs) : 0
  const scene = getSplashSceneConfig('boot')
  const reducedMotion = Boolean(bootMeta?.reducedMotion ?? detectReducedMotion())
  const handoff = resolveBootHandoffTiming(bootElapsedMs, scene.timing)
  const nextRunId = splashState.value.runId + 1

  splashState.value = {
    visible: true,
    phase: 'playing',
    mode: scene.mode,
    direction: scene.direction,
    allowSkip: scene.allowSkip,
    reducedMotion,
    hint: scene.hint,
    runId: nextRunId,
    animAnchorMs: handoff.animAnchorMs,
    planetShownImmediately: handoff.planetShownImmediately,
    planetNegativeDelayMs: handoff.planetNegativeDelayMs,
    exitReason: null
  }

  return runWaitCycle({
    runId: nextRunId,
    minDurationMs: handoff.remainingMinMs,
    maxTimeoutMs: handoff.remainingTimeoutMs,
    allowSkip: scene.allowSkip,
    reducedMotion,
    readyPromise: waitReadyPromise,
    direction: scene.direction
  })
}

/**
 * 执行带全屏双向转场的路由切换（供登录成功与主动退出登录场景调用）
 * @param {'login' | 'logout'} mode 转场场景
 * @param {Function} onNavigate 遮罩覆满后执行的异步路由/状态清理回调
 * @param {object} [options] 可选配置（自定义提示语、揭幕后回调）
 */
export async function playRouteTransition(mode, onNavigate, options = {}) {
  const scene = getSplashSceneConfig(mode)
  if (splashState.value.visible && splashState.value.mode === mode && splashState.value.phase !== 'exiting') {
    return
  }
  cancelActiveController()

  const reducedMotion = detectReducedMotion()
  const nextRunId = splashState.value.runId + 1
  const hintText = options.hint || scene.hint

  // 先以 pre-cover 首帧落盘 opacity:0，再过渡至实底 covering，确保 100% 遮蔽后再切路由与开演
  splashState.value = {
    visible: true,
    phase: reducedMotion ? 'playing' : 'pre-cover',
    mode: scene.mode,
    direction: scene.direction,
    allowSkip: scene.allowSkip,
    reducedMotion,
    hint: hintText,
    runId: nextRunId,
    animAnchorMs: 0,
    planetShownImmediately: false,
    planetNegativeDelayMs: 0,
    exitReason: null
  }

  if (!reducedMotion) {
    await nextFrame()
    await nextFrame()
    if (splashState.value.runId !== nextRunId) return
    splashState.value = {
      ...splashState.value,
      phase: 'covering'
    }
    await waitMs(SPLASH_COVER_FADE_MS + 20)
  }

  if (splashState.value.runId !== nextRunId) return

  splashState.value = {
    ...splashState.value,
    phase: 'playing'
  }

  const navPromise = Promise.resolve().then(() => (typeof onNavigate === 'function' ? onNavigate() : undefined))

  await runWaitCycle({
    runId: nextRunId,
    minDurationMs: scene.timing.minDurationMs,
    maxTimeoutMs: SPLASH_MAX_TIMEOUT_MS,
    allowSkip: scene.allowSkip,
    reducedMotion,
    readyPromise: navPromise,
    direction: scene.direction,
    onAfterReveal: options.onAfterReveal
  })
}

/**
 * 请求手动提前跳过当前加载转场（仅当 allowSkip === true 时生效）
 */
export function skipCurrentSplash() {
  if (activeController && typeof activeController.requestSkip === 'function') {
    activeController.requestSkip()
  }
}

/**
 * 组合式函数：暴露只读全屏加载态与控制接口
 */
export function useSplashTransition() {
  return {
    splashState: readonly(splashState),
    startBootTransition,
    playRouteTransition,
    skipCurrentSplash,
    removePrebootSplash
  }
}
