import { nextTick } from 'vue'

const clampPercent = (ratio) => Number((Math.max(0, Math.min(1, ratio)) * 100).toFixed(4))

/**
 * 构建沿 45° 对角线从容器右上角 (100%, 0%) 扫向左下角 (0%, 100%) 的翻页剪裁关键帧。
 * 每一帧固定输出 5 个百分比顶点，确保 Chromium 稳定插值且不受高分屏 DPR 缩放偏移影响。
 *
 * @param {number} width 容器宽度（CSS px）
 * @param {number} height 容器高度（CSS px）
 * @returns {Array<{ clipPath: string, offset: number }>} WAAPI 关键帧数组
 */
export function buildDiagonalPageTurnKeyframes(width, height) {
  const safeW = Number.isFinite(width) && width > 0 ? width : 400
  const safeH = Number.isFinite(height) && height > 0 ? height : 560
  const totalSpan = safeW + safeH
  const firstEdge = Math.min(safeW, safeH)
  const secondEdge = Math.max(safeW, safeH)

  // 将截距 s = (W - x) + y 按关键拐点切片，使对角线全程保持等角 45° 推进
  const rawSamples = [0, firstEdge, secondEdge, totalSpan]
  const offsets = []
  for (const s of rawSamples) {
    const offset = Number((s / totalSpan).toFixed(6))
    if (offsets.length === 0 || offset - offsets[offsets.length - 1].offset > 1e-6) {
      offsets.push({ s, offset })
    }
  }
  offsets[offsets.length - 1] = { s: totalSpan, offset: 1 }

  return offsets.map(({ s, offset }) => {
    const p2x = 100
    const p2y = clampPercent(Math.min(s, safeH) / safeH)
    const p3x = s <= safeH ? 100 : clampPercent((safeW - (s - safeH)) / safeW)
    const p3y = s <= safeH ? p2y : 100
    const p4x = s <= safeW ? clampPercent((safeW - s) / safeW) : 0
    const p4y = s <= safeW ? 0 : clampPercent((s - safeW) / safeH)
    const p5x = p4x
    const p5y = 0

    return {
      offset,
      clipPath: `polygon(100% 0%, ${p2x}% ${p2y}%, ${p3x}% ${p3y}%, ${p4x}% ${p4y}%, ${p5x}% ${p5y}%)`
    }
  })
}

/**
 * 在登录/注册页卡片上执行从右上角向左下角的翻页式主题切换。
 * 切换前后短暂屏蔽内部 CSS transition，避免表单输入框与按钮色阶滞后一拍。
 *
 * @param {HTMLElement | null} cardEl 登录/注册卡片容器元素
 * @param {() => void} stateMutator 同步更新主题状态的回调
 */
export function runAuthPageTurnTransition(cardEl, stateMutator) {
  if (typeof document === 'undefined' || !document.startViewTransition) {
    stateMutator()
    return
  }

  const root = document.documentElement
  const rect = cardEl?.getBoundingClientRect?.()
  const keyframes = buildDiagonalPageTurnKeyframes(rect?.width, rect?.height)

  root.classList.add('sr-theme-switching', 'sr-auth-page-turn')
  const transition = document.startViewTransition(async () => {
    stateMutator()
    await nextTick()
  })

  transition.ready
    .then(() => {
      // 卡片外围背景粒子与角落入口在视图层同步平滑过渡
      root.animate(
        { opacity: [0, 1] },
        {
          duration: 420,
          easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
          pseudoElement: '::view-transition-new(root)'
        }
      )

      // 底页（旧主题卡片）略微压暗退后，增强纸页翻折纵深感
      root.animate(
        { filter: ['brightness(1)', 'brightness(0.86)'] },
        {
          duration: 540,
          easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
          pseudoElement: '::view-transition-old(auth-card)'
        }
      )

      // 新页沿着 45° 对角线从右上角折页处展开至左下角，并在折痕边界投射纸张阴影
      root.animate(
        keyframes.map((frame) => ({
          ...frame,
          filter: 'drop-shadow(-2px 2px 1px rgba(255, 255, 255, 0.38)) drop-shadow(-10px 10px 22px rgba(15, 23, 42, 0.44))'
        })),
        {
          duration: 540,
          easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
          pseudoElement: '::view-transition-new(auth-card)'
        }
      )
    })
    .catch(() => {})

  transition.finished.finally(() => {
    root.classList.remove('sr-theme-switching', 'sr-auth-page-turn')
  })
}
