import test from 'node:test'
import assert from 'node:assert/strict'
import {
  evaluateVideoStallAction,
  shouldMountAuthBackgroundVideo,
  STALL_PLAY_RETRY_MS,
  STALL_RELOAD_THRESHOLD_MS,
  MAX_VIDEO_RETRY_COUNT,
  AUTH_VIDEO_MIN_WIDTH
} from '../src/composables/useLoopingVideo.js'

test('shouldMountAuthBackgroundVideo：仅桌面端视口加载背景视频，移动端直接降级为静态海报图', () => {
  assert.equal(shouldMountAuthBackgroundVideo({ width: 390 }), false)
  assert.equal(shouldMountAuthBackgroundVideo({ width: AUTH_VIDEO_MIN_WIDTH - 1 }), false)
  assert.equal(shouldMountAuthBackgroundVideo({ width: AUTH_VIDEO_MIN_WIDTH }), true)
  assert.equal(shouldMountAuthBackgroundVideo({ width: 1440 }), true)
})

test('evaluateVideoStallAction：意外暂停且数据充足时直接拉起播放', () => {
  assert.equal(
    evaluateVideoStallAction({
      paused: true,
      readyState: 3,
      networkState: 1,
      stalledMs: 0,
      recoveryAttempts: 0
    }),
    'play'
  )

  assert.equal(
    evaluateVideoStallAction({
      paused: true,
      readyState: 2,
      networkState: 2,
      stalledMs: 500,
      recoveryAttempts: 1
    }),
    'play'
  )
})

test('evaluateVideoStallAction：正在积极网络缓冲 (networkState=2) 时不误打断加载，超时才重连', () => {
  // 2.6 秒仍在积极拉流 (networkState=2, readyState=1) -> 应继续等待，返回 none
  assert.equal(
    evaluateVideoStallAction({
      paused: false,
      readyState: 1,
      networkState: 2,
      stalledMs: STALL_PLAY_RETRY_MS + 200,
      recoveryAttempts: 0
    }),
    'none'
  )

  // 超过 5 秒真正饿死 -> 触发 reload
  assert.equal(
    evaluateVideoStallAction({
      paused: false,
      readyState: 1,
      networkState: 2,
      stalledMs: STALL_RELOAD_THRESHOLD_MS,
      recoveryAttempts: 0
    }),
    'reload'
  )
})

test('evaluateVideoStallAction：网络已停止拉流 (networkState=1) 且卡住到达阈值时快速重连或续播', () => {
  assert.equal(
    evaluateVideoStallAction({
      paused: false,
      readyState: 1,
      networkState: 1,
      stalledMs: STALL_PLAY_RETRY_MS,
      recoveryAttempts: 0
    }),
    'reload'
  )

  // 若 readyState >= 3 但卡住未前进，先尝试直接 play 唤醒解码器
  assert.equal(
    evaluateVideoStallAction({
      paused: false,
      readyState: 4,
      networkState: 1,
      stalledMs: STALL_PLAY_RETRY_MS,
      recoveryAttempts: 0
    }),
    'play'
  )
})

test('evaluateVideoStallAction：达到最大重试上限后停止重连，避免死循环风暴', () => {
  assert.equal(
    evaluateVideoStallAction({
      paused: true,
      readyState: 4,
      networkState: 1,
      stalledMs: 9000,
      recoveryAttempts: MAX_VIDEO_RETRY_COUNT
    }),
    'none'
  )
})
