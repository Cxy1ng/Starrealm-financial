/**
 * 记账日记富文本媒体卡片解析、安全片段拆分与社交预埋配置
 */

/**
 * 社交功能预览总开关（赞/踩/收藏/浏览统计/举报弹窗/评论区占位）
 * 按需求先建库实现后端与前端完整交互，待社交模块开放后改为 true 即可一键展示
 */
export const NOTEBOOK_SOCIAL_PREVIEW_ENABLED = false

export const NOTEBOOK_VISIBILITY_OPTIONS = [
  {
    value: 'PRIVATE',
    label: '仅自己可见',
    shortLabel: '私密',
    tagType: 'info',
    desc: '只有你自己和平台管理员可以查看',
  },
  {
    value: 'FRIENDS',
    label: '好友可见',
    shortLabel: '好友',
    tagType: 'warning',
    desc: '预留给关注/好友关系开放后的社交范围',
  },
  {
    value: 'PUBLIC',
    label: '所有人公开',
    shortLabel: '公开',
    tagType: 'success',
    desc: '未来社交广场开放后可被所有用户浏览',
  },
]

export const NOTEBOOK_REPORT_REASON_OPTIONS = [
  '垃圾广告或恶意引流',
  '虚假理财或投资误导',
  '涉黄赌毒等违法违规内容',
  '抄袭搬运或侵犯权益',
  '人身攻击或恶意引战',
  '其他原因',
]

export function getVisibilityMeta(visibility) {
  const key = String(visibility || 'PRIVATE').toUpperCase()
  return (
    NOTEBOOK_VISIBILITY_OPTIONS.find((item) => item.value === key) ||
    NOTEBOOK_VISIBILITY_OPTIONS[0]
  )
}

/**
 * 统一解析网易云音乐、Bilibili 与 YouTube 链接或纯 ID
 * @returns {null | {kind: 'music'|'video', platform: 'netease'|'bilibili'|'youtube', mediaId: string, page: string}}
 */
export function parseMediaInput(rawInput) {
  if (!rawInput || typeof rawInput !== 'string') return null
  const text = rawInput.trim()
  if (!text) return null

  const neteaseMatch = text.match(/(?:music\.163\.com|163cn\.tv)[^\s]*?(?:[?&]id=|\/song\/)(\d{3,16})/i)
  if (neteaseMatch) {
    return { kind: 'music', platform: 'netease', mediaId: neteaseMatch[1], page: '1' }
  }

  const bvMatch = text.match(/\b(BV[0-9A-Za-z]{10})\b/)
  if (bvMatch) {
    const pageMatch = text.match(/[?&]p=(\d{1,4})/)
    const page = pageMatch && Number(pageMatch[1]) > 0 ? String(Number(pageMatch[1])) : '1'
    return { kind: 'video', platform: 'bilibili', mediaId: bvMatch[1], page }
  }

  const avMatch = text.match(/bilibili\.com\/video\/(av\d{1,12})/i)
  if (avMatch) {
    const pageMatch = text.match(/[?&]p=(\d{1,4})/)
    const page = pageMatch && Number(pageMatch[1]) > 0 ? String(Number(pageMatch[1])) : '1'
    return { kind: 'video', platform: 'bilibili', mediaId: avMatch[1].toLowerCase(), page }
  }

  const ytMatch = text.match(
    /(?:youtube\.com\/watch\?(?:[^#\s]*&)?v=|youtu\.be\/|youtube\.com\/shorts\/|youtube\.com\/embed\/|youtube-nocookie\.com\/embed\/)([A-Za-z0-9_-]{6,20})/i
  )
  if (ytMatch) {
    return { kind: 'video', platform: 'youtube', mediaId: ytMatch[1], page: '1' }
  }

  if (/^\d{4,16}$/.test(text)) {
    return { kind: 'music', platform: 'netease', mediaId: text, page: '1' }
  }

  if (/^[A-Za-z0-9_-]{11}$/.test(text)) {
    return { kind: 'video', platform: 'youtube', mediaId: text, page: '1' }
  }

  return null
}

/**
 * 规整外部封面图地址（剔除危险协议并将已知图床 http 升为 https）
 */
export function normalizeMediaCoverUrl(rawUrl) {
  const trimmed = String(rawUrl || '').trim()
  if (!trimmed) return ''
  const lower = trimmed.toLowerCase()
  if (lower.startsWith('javascript:') || lower.startsWith('vbscript:') || lower.startsWith('data:text/html')) {
    return ''
  }
  if (/^http:\/\/(?:[a-z0-9-]+\.)?(?:hdslb\.com|music\.126\.net|ytimg\.com|ggpht\.com)\//i.test(trimmed)) {
    return `https://${trimmed.slice(7)}`
  }
  return trimmed
}

/**
 * 格式化音频时长（秒 -> mm:ss）
 */
export function formatMediaDuration(seconds) {
  const sec = Number(seconds)
  if (!Number.isFinite(sec) || sec <= 0) return '00:00'
  const total = Math.floor(sec)
  const mins = Math.floor(total / 60)
  const secs = total % 60
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
}

/**
 * 规整音量百分比（0~100 整数）
 */
export function clampVolumePercent(val, fallback = 80) {
  const num = Number(val)
  if (!Number.isFinite(num)) return fallback
  return Math.max(0, Math.min(100, Math.round(num)))
}

/**
 * 构造严格受控的白名单播放器链接与原站跳转地址
 */
export function buildMediaPlatformUrls({ platform, mediaId, page = '1' }) {
  const safePage = /^\d{1,4}$/.test(String(page)) && Number(page) > 0 ? String(Number(page)) : '1'
  if (platform === 'netease' && /^\d{3,16}$/.test(String(mediaId || ''))) {
    return {
      embedUrl: `https://music.163.com/outchain/player?type=2&id=${mediaId}&auto=0&height=66`,
      originUrl: `https://music.163.com/#/song?id=${mediaId}`,
      platformLabel: '网易云音乐',
    }
  }
  if (platform === 'bilibili' && /^(?:BV[A-Za-z0-9]{10}|av\d{1,12})$/.test(String(mediaId || ''))) {
    const idParam = String(mediaId).startsWith('av')
      ? `aid=${String(mediaId).slice(2)}`
      : `bvid=${mediaId}`
    return {
      embedUrl: `https://player.bilibili.com/player.html?${idParam}&page=${safePage}&high_quality=1&danmaku=0&autoplay=0`,
      originUrl: `https://www.bilibili.com/video/${mediaId}${safePage !== '1' ? `?p=${safePage}` : ''}`,
      platformLabel: 'Bilibili',
    }
  }
  if (platform === 'youtube' && /^[A-Za-z0-9_-]{6,20}$/.test(String(mediaId || ''))) {
    return {
      embedUrl: `https://www.youtube-nocookie.com/embed/${mediaId}?rel=0`,
      originUrl: `https://www.youtube.com/watch?v=${mediaId}`,
      platformLabel: 'YouTube',
    }
  }
  return null
}

function decodeAttr(str) {
  return String(str || '')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&')
}

function parseTagAttrs(rawAttrText) {
  const attrs = {}
  const reg = /([a-z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))/gi
  let m
  while ((m = reg.exec(rawAttrText)) !== null) {
    const key = m[1].toLowerCase()
    const val = m[2] ?? m[3] ?? m[4] ?? ''
    attrs[key] = decodeAttr(val)
  }
  return attrs
}

function stripUnsafeInlineHtml(html) {
  return String(html || '')
    .replace(/<(script|style|iframe|video|audio|object|embed|svg)[^>]*>[\s\S]*?<\/\1\s*>/gi, '')
    .replace(/<\/?(script|style|iframe|video|audio|source|object|embed|svg)[^>]*>/gi, '')
    .replace(/\s+on[a-z0-9_-]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi, '')
    .replace(/(href|src)\s*=\s*(['"])\s*(?:javascript:|vbscript:)[^'"]*\2/gi, '$1="#"')
}

/**
 * 将正文 HTML 拆分为安全 HTML 段与受控音乐/视频 Vue 卡片段
 */
export function splitNotebookContentSegments(rawHtml) {
  if (!rawHtml || typeof rawHtml !== 'string') return []
  const cardRegex = /<div\b([^>]*\bdata-type\s*=\s*(['"])(music-card|video-card)\2[^>]*)>[\s\S]*?<\/div>/gi
  const segments = []
  let lastIndex = 0
  let match

  while ((match = cardRegex.exec(rawHtml)) !== null) {
    if (match.index > lastIndex) {
      const htmlChunk = stripUnsafeInlineHtml(rawHtml.slice(lastIndex, match.index)).trim()
      if (htmlChunk) {
        segments.push({ type: 'html', html: htmlChunk })
      }
    }

    const attrs = parseTagAttrs(match[1])
    const cardType = match[3].toLowerCase()
    if (cardType === 'music-card') {
      const urls = buildMediaPlatformUrls({
        platform: attrs['data-platform'],
        mediaId: attrs['data-song-id'],
      })
      if (urls) {
        segments.push({
          type: 'music-card',
          attrs: {
            platform: attrs['data-platform'],
            songId: attrs['data-song-id'],
            title: attrs['data-title'] || `网易云音乐 #${attrs['data-song-id']}`,
            artist: attrs['data-artist'] || '',
            cover: attrs['data-cover'] || '',
          },
        })
      }
    } else if (cardType === 'video-card') {
      const urls = buildMediaPlatformUrls({
        platform: attrs['data-platform'],
        mediaId: attrs['data-video-id'],
        page: attrs['data-page'] || '1',
      })
      if (urls) {
        segments.push({
          type: 'video-card',
          attrs: {
            platform: attrs['data-platform'],
            videoId: attrs['data-video-id'],
            page: attrs['data-page'] || '1',
            title: attrs['data-title'] || `${urls.platformLabel} 视频`,
            cover: attrs['data-cover'] || '',
          },
        })
      }
    }

    lastIndex = match.index + match[0].length
  }

  if (lastIndex < rawHtml.length) {
    const tail = stripUnsafeInlineHtml(rawHtml.slice(lastIndex)).trim()
    if (tail) {
      segments.push({ type: 'html', html: tail })
    }
  }
  return segments
}

/**
 * 统计纯文字字数、内嵌媒体卡片数与预计阅读分钟数
 */
export function estimateReadingStats(rawHtml) {
  const segments = splitNotebookContentSegments(rawHtml)
  let plain = ''
  let mediaCount = 0
  for (const seg of segments) {
    if (seg.type === 'html') {
      plain += ' ' + seg.html.replace(/<[^>]+>/g, ' ').replace(/&nbsp;/gi, ' ')
    } else {
      mediaCount += 1
    }
  }
  const compactChars = plain.replace(/\s+/g, '').length
  const minutes = Math.max(1, Math.ceil(compactChars / 320))
  return { charCount: compactChars, mediaCount, readMinutes: minutes }
}

/**
 * 计算 Canvas 等比裁剪几何参数（确保缩放与平移不露白边）
 */
export function clampCropPan({ imgWidth, imgHeight, boxWidth, boxHeight, zoom, panX, panY }) {
  const baseScale = Math.max(boxWidth / Math.max(1, imgWidth), boxHeight / Math.max(1, imgHeight))
  const scale = baseScale * Math.max(1, zoom || 1)
  const drawWidth = imgWidth * scale
  const drawHeight = imgHeight * scale
  const maxPanX = Math.max(0, (drawWidth - boxWidth) / 2)
  const maxPanY = Math.max(0, (drawHeight - boxHeight) / 2)
  const clampedX = Math.max(-maxPanX, Math.min(maxPanX, panX || 0))
  const clampedY = Math.max(-maxPanY, Math.min(maxPanY, panY || 0))
  return {
    baseScale,
    drawWidth,
    drawHeight,
    panX: clampedX,
    panY: clampedY,
    dx: (boxWidth - drawWidth) / 2 + clampedX,
    dy: (boxHeight - drawHeight) / 2 + clampedY,
  }
}
