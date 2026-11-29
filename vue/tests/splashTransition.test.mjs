import test from 'node:test'
import assert from 'node:assert/strict'
import {
  SPLASH_SCENES,
  SPLASH_MAX_TIMEOUT_MS,
  REDUCED_MOTION_MIN_MS,
  computeCoreScale,
  computeWingScale,
  computeRotationAndCut,
  getSplashSceneConfig,
  resolveBootHandoffTiming,
  shouldCompleteSplash,
  startBootTransition,
  playRouteTransition,
  skipCurrentSplash,
  removePrebootSplash,
  useSplashTransition
} from '../src/composables/useSplashTransition.js'
import { THEME_PRESETS, resolveThemePreset } from '../src/utils/theme.js'

async function flushMicrotasks(rounds = 8) {
  for (let i = 0; i < rounds; i++) {
    await Promise.resolve()
  }
}

test('主题预设均完整包含方案五所需背景与辅助高光通道', () => {
  const keys = THEME_PRESETS.map((item) => item.key)
  assert.deepEqual(keys, ['blue', 'teal', 'violet', 'amber'])
  for (const preset of THEME_PRESETS) {
    assert.match(preset.rgb, /^\d+,\s*\d+,\s*\d+$/)
    assert.match(preset.secondaryRgb, /^\d+,\s*\d+,\s*\d+$/)
    assert.ok(preset.darkPageBg.startsWith('#'))
    assert.ok(preset.lightPageBg.startsWith('#'))
  }
  assert.equal(resolveThemePreset('non-existent').key, 'blue')
  assert.equal(resolveThemePreset('violet').key, 'violet')
})

test('三种转场场景方向、跳过权限与轻重双节奏配置正确', () => {
  const boot = getSplashSceneConfig('boot')
  const login = getSplashSceneConfig('login')
  const logout = getSplashSceneConfig('logout')

  assert.equal(boot.direction, 'expand')
  assert.equal(boot.allowSkip, true)
  assert.equal(boot.timing.minDurationMs, 2100)

  assert.equal(login.direction, 'expand')
  assert.equal(login.allowSkip, false)
  assert.equal(login.timing.minDurationMs, 1250)

  assert.equal(logout.direction, 'contract')
  assert.equal(logout.allowSkip, false)
  assert.equal(logout.timing.minDurationMs, 1250)

  assert.equal(getSplashSceneConfig('unknown').mode, 'boot')
})

test('方案五卫星旋切与 SVG 遮罩雕刻进度随时间准确收敛到锁止态', () => {
  const tm = SPLASH_SCENES.boot.timing

  assert.equal(computeCoreScale(0, tm), 0)
  assert.ok(computeWingScale(0, tm) < 0.05)

  const initialRot = computeRotationAndCut(0, tm)
  assert.equal(initialRot.angle, -22)
  assert.equal(initialRot.cutHeight, 0)
  assert.equal(initialRot.isLocked, false)

  const midRot = computeRotationAndCut(tm.rotDelay + tm.rotDur * 0.5, tm)
  assert.ok(midRot.angle > -22 && midRot.angle < 29)
  assert.ok(midRot.cutHeight > 0 && midRot.cutHeight < 36.3)
  assert.equal(midRot.isLocked, false)

  const endRot = computeRotationAndCut(tm.rotDelay + tm.rotDur, tm)
  assert.equal(endRot.angle, 29)
  assert.ok(Math.abs(endRot.cutHeight - 36.3) < 1e-6)
  assert.equal(endRot.isLocked, true)
})

test('冷启动预加载衔接计算兼顾丝滑续播与超时收口', () => {
  const fast = resolveBootHandoffTiming(80)
  assert.equal(fast.animAnchorMs, 80)
  assert.equal(fast.planetShownImmediately, false)
  assert.equal(fast.remainingMinMs, 2020)

  const slow = resolveBootHandoffTiming(700)
  assert.equal(slow.animAnchorMs, SPLASH_SCENES.boot.timing.coreDelay)
  assert.equal(slow.planetShownImmediately, true)
  assert.equal(slow.remainingMinMs, 1400)
  assert.equal(slow.remainingTimeoutMs, 4300)

  const extreme = resolveBootHandoffTiming(4600)
  assert.equal(extreme.remainingTimeoutMs, 800)
  assert.equal(extreme.remainingMinMs, 1050)
})

test('退场完成判定严格遵守就绪节奏、仅冷启动可跳过、5秒超时及减弱动效偏好', () => {
  assert.deepEqual(
    shouldCompleteSplash({ elapsedMs: 1200, minDurationMs: 2100, appReady: false }),
    { done: false, reason: null }
  )

  assert.deepEqual(
    shouldCompleteSplash({ elapsedMs: 1500, minDurationMs: 2100, appReady: true }),
    { done: false, reason: null }
  )

  assert.deepEqual(
    shouldCompleteSplash({ elapsedMs: 2100, minDurationMs: 2100, appReady: true }),
    { done: true, reason: 'ready' }
  )

  // 登录/登出等紧凑转场不支持手动跳过
  assert.deepEqual(
    shouldCompleteSplash({
      elapsedMs: 400,
      minDurationMs: 1250,
      appReady: true,
      skipRequested: true,
      allowSkip: false
    }),
    { done: false, reason: null }
  )

  // 冷启动允许跳过
  assert.deepEqual(
    shouldCompleteSplash({
      elapsedMs: 400,
      minDurationMs: 2100,
      appReady: false,
      skipRequested: true,
      allowSkip: true
    }),
    { done: true, reason: 'skip' }
  )

  // 弱网兜底超时
  assert.deepEqual(
    shouldCompleteSplash({
      elapsedMs: SPLASH_MAX_TIMEOUT_MS,
      minDurationMs: 2100,
      appReady: false
    }),
    { done: true, reason: 'timeout' }
  )

  // 系统开启减弱动效时缩短等待
  assert.deepEqual(
    shouldCompleteSplash({
      elapsedMs: REDUCED_MOTION_MIN_MS,
      minDurationMs: 2100,
      appReady: true,
      reducedMotion: true
    }),
    { done: true, reason: 'ready' }
  )
})

test('状态机异步生命周期：冷启动跳过、登录扩散、登出收束与弱网 5s 超时兜底', async (t) => {
  const { splashState } = useSplashTransition()
  let fakeNow = 1000
  const origPerf = globalThis.performance
  const origWindow = globalThis.window
  globalThis.performance = { now: () => fakeNow }
  const dispatchedEvents = []
  globalThis.window = {
    matchMedia: () => ({ matches: false }),
    dispatchEvent: (evt) => dispatchedEvents.push(evt.type),
    __SR_BOOT_META__: { startTs: 900, reducedMotion: false }
  }
  t.mock.timers.enable({ apis: ['setTimeout'] })

  try {
    // 1. 测试冷启动 + 手动跳过
    const bootDone = startBootTransition(Promise.resolve())
    assert.equal(splashState.value.visible, true)
    assert.equal(splashState.value.mode, 'boot')
    assert.equal(splashState.value.direction, 'expand')
    assert.equal(splashState.value.phase, 'playing')

    fakeNow += 300
    skipCurrentSplash()
    assert.equal(splashState.value.phase, 'exiting')
    assert.equal(splashState.value.exitReason, 'skip')

    t.mock.timers.tick(800)
    await bootDone
    assert.equal(splashState.value.visible, false)
    assert.equal(splashState.value.phase, 'idle')

    // 2. 测试登录转场（中心向外扩散，不可跳过）
    let loginRevealed = false
    const loginPromise = playRouteTransition(
      'login',
      async () => {},
      {
        onAfterReveal: () => {
          loginRevealed = true
        }
      }
    )
    assert.equal(splashState.value.mode, 'login')
    assert.equal(splashState.value.direction, 'expand')
    await flushMicrotasks()
    fakeNow += 170
    t.mock.timers.tick(170)
    await flushMicrotasks()
    assert.equal(splashState.value.phase, 'playing')

    fakeNow += 1260
    t.mock.timers.tick(1260)
    assert.equal(splashState.value.phase, 'exiting')
    t.mock.timers.tick(800)
    await loginPromise
    assert.equal(splashState.value.phase, 'idle')
    assert.equal(loginRevealed, true)

    // 3. 测试安全退出（向心收束，且不可跳过）
    let navigated = false
    let afterRevealCalled = false
    const logoutPromise = playRouteTransition(
      'logout',
      async () => {
        navigated = true
      },
      {
        hint: '测试退场提示',
        onAfterReveal: () => {
          afterRevealCalled = true
        }
      }
    )

    assert.equal(splashState.value.visible, true)
    assert.equal(splashState.value.mode, 'logout')
    assert.equal(splashState.value.direction, 'contract')
    assert.equal(splashState.value.phase, 'pre-cover')
    assert.equal(splashState.value.hint, '测试退场提示')

    await flushMicrotasks()
    assert.equal(splashState.value.phase, 'covering')
    fakeNow += 170
    t.mock.timers.tick(170)
    await flushMicrotasks()
    assert.equal(navigated, true)
    assert.equal(splashState.value.phase, 'playing')

    // 尝试跳过 logout（应被禁止）
    skipCurrentSplash()
    assert.equal(splashState.value.phase, 'playing')

    fakeNow += 1260
    t.mock.timers.tick(1260)
    assert.equal(splashState.value.phase, 'exiting')
    assert.equal(splashState.value.exitReason, 'ready')

    t.mock.timers.tick(800)
    await logoutPromise
    assert.equal(splashState.value.visible, false)
    assert.equal(splashState.value.phase, 'idle')
    assert.equal(afterRevealCalled, true)

    // 4. 测试弱网永久挂起时 5s 超时兜底强行揭幕
    const stalledReady = new Promise(() => {})
    fakeNow = 10000
    globalThis.window.__SR_BOOT_META__ = { startTs: 10000, reducedMotion: false }
    const timeoutDone = startBootTransition(stalledReady)
    await flushMicrotasks()
    assert.equal(splashState.value.phase, 'playing')

    fakeNow += 5000
    t.mock.timers.tick(5000)
    assert.equal(splashState.value.phase, 'exiting')
    assert.equal(splashState.value.exitReason, 'timeout')

    t.mock.timers.tick(800)
    await timeoutDone
    assert.equal(splashState.value.visible, false)
    assert.equal(splashState.value.phase, 'idle')
    assert.ok(dispatchedEvents.includes('sr-splash-complete'))
  } finally {
    t.mock.timers.reset()
    globalThis.performance = origPerf
    globalThis.window = origWindow
  }
})

test('removePrebootSplash 清理预热 DOM 与样式并移出 html 阻塞背景类', () => {
  const removedIds = []
  const removedClasses = []
  const origDoc = globalThis.document
  const makeNode = (id) => ({
    id,
    parentNode: {
      removeChild: (node) => removedIds.push(node.id)
    }
  })
  const fakeNodes = {
    'sr-preboot-splash': makeNode('sr-preboot-splash'),
    'sr-preboot-style': makeNode('sr-preboot-style')
  }

  globalThis.document = {
    documentElement: {
      classList: {
        remove: (cls) => removedClasses.push(cls)
      }
    },
    getElementById: (id) => fakeNodes[id] || null
  }

  try {
    removePrebootSplash()
    assert.deepEqual(removedClasses, ['sr-preboot-active'])
    assert.deepEqual(removedIds, ['sr-preboot-splash', 'sr-preboot-style'])
  } finally {
    globalThis.document = origDoc
  }
})
