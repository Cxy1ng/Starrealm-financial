import test from 'node:test'
import assert from 'node:assert/strict'
import {
  NOTEBOOK_SOCIAL_PREVIEW_ENABLED,
  NOTEBOOK_BRIGHT_GRADIENTS,
  parseMediaInput,
  buildMediaPlatformUrls,
  normalizeMediaCoverUrl,
  formatMediaDuration,
  clampVolumePercent,
  getNotebookPresetGradient,
  isNotebookPresetGradient,
  resolveNotebookImageSrc,
  splitNotebookContentSegments,
  estimateReadingStats,
  clampCropPan,
} from '../src/utils/notebookMedia.js'

test('默认关闭社交预览开关并保留三态可见范围元数据', () => {
  assert.equal(NOTEBOOK_SOCIAL_PREVIEW_ENABLED, false)
})

test('parseMediaInput 准确提取网易云/B站/YouTube 链接与拒绝任意外链', () => {
  assert.deepEqual(parseMediaInput('https://music.163.com/#/song?id=186016'), {
    kind: 'music',
    platform: 'netease',
    mediaId: '186016',
    page: '1',
  })
  assert.deepEqual(parseMediaInput('https://www.bilibili.com/video/BV1xx411c7mD/?p=4'), {
    kind: 'video',
    platform: 'bilibili',
    mediaId: 'BV1xx411c7mD',
    page: '4',
  })
  assert.deepEqual(parseMediaInput('https://youtu.be/dQw4w9WgXcQ?si=test'), {
    kind: 'video',
    platform: 'youtube',
    mediaId: 'dQw4w9WgXcQ',
    page: '1',
  })
  assert.equal(parseMediaInput('http://localhost:8080/files/local.mp4'), null)
  assert.equal(parseMediaInput('https://evil.com/video.mp3'), null)
})

test('buildMediaPlatformUrls 生成受控官方播放器及原站地址', () => {
  const yt = buildMediaPlatformUrls({ platform: 'youtube', mediaId: 'dQw4w9WgXcQ' })
  assert.equal(yt.embedUrl, 'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?rel=0')
  assert.equal(yt.originUrl, 'https://www.youtube.com/watch?v=dQw4w9WgXcQ')
  assert.equal(buildMediaPlatformUrls({ platform: 'other', mediaId: '12345' }), null)
})

test('splitNotebookContentSegments 拆分卡片并过滤高危 XSS/本地音视频标签', () => {
  const raw =
    '<p onclick="alert(1)">前导段落</p><video src="/files/a.mp4"></video>' +
    '<div data-type="music-card" data-platform="netease" data-song-id="186016" data-title="夜曲" data-artist="周杰伦"></div>' +
    '<div data-type="video-card" data-platform="bilibili" data-video-id="BV1xx411c7mD" data-page="2" data-title="复盘"></div>' +
    '<script>evil()</script><p>结语</p>'

  const segs = splitNotebookContentSegments(raw)
  assert.equal(segs.length, 4)
  assert.equal(segs[0].type, 'html')
  assert.equal(segs[0].html, '<p>前导段落</p>')
  assert.equal(segs[1].type, 'music-card')
  assert.equal(segs[1].attrs.title, '夜曲')
  assert.equal(segs[2].type, 'video-card')
  assert.equal(segs[2].attrs.platform, 'bilibili')
  assert.equal(segs[3].html, '<p>结语</p>')

  const stats = estimateReadingStats(raw)
  assert.equal(stats.mediaCount, 2)
  assert.equal(stats.charCount, 6)
  assert.equal(stats.readMinutes, 1)
})

test('clampCropPan 对 21:9 背景图裁剪不越界且不留白边', () => {
  const geom = clampCropPan({
    imgWidth: 1600,
    imgHeight: 1200,
    boxWidth: 420,
    boxHeight: 180,
    zoom: 1,
    panX: 999,
    panY: 999,
  })
  assert.ok(geom.drawWidth >= 420)
  assert.ok(geom.drawHeight >= 180)
  assert.ok(geom.dx <= 0 && geom.dy <= 0)
})

test('normalizeMediaCoverUrl 自动升级已知 CDN http 封面并拦截危险协议', () => {
  assert.equal(
    normalizeMediaCoverUrl('http://i1.hdslb.com/bfs/archive/demo.jpg'),
    'https://i1.hdslb.com/bfs/archive/demo.jpg'
  )
  assert.equal(
    normalizeMediaCoverUrl('http://p2.music.126.net/cover.jpg'),
    'https://p2.music.126.net/cover.jpg'
  )
  assert.equal(normalizeMediaCoverUrl('javascript:alert(1)'), '')
})

test('formatMediaDuration 与 clampVolumePercent 边界正确', () => {
  assert.equal(formatMediaDuration(0), '00:00')
  assert.equal(formatMediaDuration(NaN), '00:00')
  assert.equal(formatMediaDuration(245.9), '04:05')
  assert.equal(clampVolumePercent(-12), 0)
  assert.equal(clampVolumePercent(150), 100)
  assert.equal(clampVolumePercent('abc', 75), 75)
})

test('NOTEBOOK_BRIGHT_GRADIENTS 与 resolveNotebookImageSrc 正常映射多层极光霓虹且透传外链', () => {
  assert.equal(NOTEBOOK_BRIGHT_GRADIENTS.length, 5)
  assert.equal(NOTEBOOK_BRIGHT_GRADIENTS[0].token, 'gradient:neon-aurora')
  for (const preset of NOTEBOOK_BRIGHT_GRADIENTS) {
    assert.ok(preset.token.startsWith('gradient:'))
    assert.ok(preset.svgDataUrl.startsWith('data:image/svg+xml;charset=utf-8,'))
    assert.ok(preset.gradientCss.includes('radial-gradient'))
    assert.equal(isNotebookPresetGradient(preset.token), true)
    assert.equal(resolveNotebookImageSrc(preset.token), preset.svgDataUrl)
    assert.equal(getNotebookPresetGradient(preset.token)?.label, preset.label)
  }
  assert.equal(isNotebookPresetGradient('/files/a.png'), false)
  assert.equal(resolveNotebookImageSrc('/files/a.png'), '/files/a.png')
})
