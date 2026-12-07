import test from 'node:test'
import assert from 'node:assert/strict'
import { buildDiagonalPageTurnKeyframes } from '../src/utils/themeTransition.js'

const parsePolygonPoints = (clipPath) => {
  const match = /^polygon\((.+)\)$/.exec(clipPath)
  assert.ok(match, `clipPath 应为 polygon(...): ${clipPath}`)
  return match[1].split(',').map((pair) => pair.trim().split(/\s+/))
}

test('buildDiagonalPageTurnKeyframes：竖向卡片从右上角 100% 0% 推进至完整覆屏并保持 5 顶点', () => {
  const frames = buildDiagonalPageTurnKeyframes(400, 560)
  assert.equal(frames.length, 4)
  assert.equal(frames[0].offset, 0)
  assert.equal(frames[frames.length - 1].offset, 1)

  for (let i = 1; i < frames.length; i++) {
    assert.ok(frames[i].offset > frames[i - 1].offset, 'offset 必须严格递增')
  }

  for (const frame of frames) {
    const pts = parsePolygonPoints(frame.clipPath)
    assert.equal(pts.length, 5)
    assert.deepEqual(pts[0], ['100%', '0%'])
  }

  // 起点退化为右上角一点
  const firstPts = parsePolygonPoints(frames[0].clipPath)
  assert.deepEqual(firstPts[2], ['100%', '0%'])
  assert.deepEqual(firstPts[3], ['100%', '0%'])

  // 中间拐点分别精准命中左边界 (s = 400) 与底边界 (s = 560)
  const hitLeftPts = parsePolygonPoints(frames[1].clipPath)
  assert.deepEqual(hitLeftPts[3], ['0%', '0%'])
  assert.equal(hitLeftPts[1][0], '100%')

  const hitBottomPts = parsePolygonPoints(frames[2].clipPath)
  assert.deepEqual(hitBottomPts[1], ['100%', '100%'])
  assert.deepEqual(hitBottomPts[2], ['100%', '100%'])

  // 终点完整覆盖 0%~100% 矩形区域
  const endPts = parsePolygonPoints(frames[3].clipPath)
  assert.deepEqual(endPts, [
    ['100%', '0%'],
    ['100%', '100%'],
    ['0%', '100%'],
    ['0%', '100%'],
    ['0%', '0%']
  ])
})

test('buildDiagonalPageTurnKeyframes：支持正方形及宽大于高容器不崩溃', () => {
  const squareFrames = buildDiagonalPageTurnKeyframes(400, 400)
  assert.equal(squareFrames.length, 3)
  assert.equal(squareFrames[0].offset, 0)
  assert.equal(squareFrames[1].offset, 0.5)
  assert.equal(squareFrames[2].offset, 1)

  const wideFrames = buildDiagonalPageTurnKeyframes(600, 400)
  assert.equal(wideFrames.length, 4)
  assert.deepEqual(parsePolygonPoints(wideFrames[3].clipPath)[2], ['0%', '100%'])

  const fallbackFrames = buildDiagonalPageTurnKeyframes(0, undefined)
  assert.equal(fallbackFrames.length, 4)
})
