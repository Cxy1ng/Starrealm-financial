import auroraNeonCover from '@/assets/aurora-presets/aurora-neon-cover.png'
import auroraNeonBanner from '@/assets/aurora-presets/aurora-neon-banner.png'
import azureStreamCover from '@/assets/aurora-presets/azure-stream-cover.png'
import azureStreamBanner from '@/assets/aurora-presets/azure-stream-banner.png'
import coralDawnCover from '@/assets/aurora-presets/coral-dawn-cover.png'
import coralDawnBanner from '@/assets/aurora-presets/coral-dawn-banner.png'
import emeraldAuroraCover from '@/assets/aurora-presets/emerald-aurora-cover.png'
import emeraldAuroraBanner from '@/assets/aurora-presets/emerald-aurora-banner.png'
import pastelNebulaCover from '@/assets/aurora-presets/pastel-nebula-cover.png'
import pastelNebulaBanner from '@/assets/aurora-presets/pastel-nebula-banner.png'
import planCoverFallback from '@/assets/plan-cover-fallback.jpg'
import { BLOG_BRIGHT_GRADIENTS } from '@/utils/blogMedia.js'

const PRESET_PNG_PAIRS = {
  'gradient:neon-aurora': { cover: auroraNeonCover, banner: auroraNeonBanner },
  'gradient:azure-prism': { cover: azureStreamCover, banner: azureStreamBanner },
  'gradient:coral-sunset': { cover: coralDawnCover, banner: coralDawnBanner },
  'gradient:jade-aurora': { cover: emeraldAuroraCover, banner: emeraldAuroraBanner },
  'gradient:violet-bloom': { cover: pastelNebulaCover, banner: pastelNebulaBanner },
}

export const BLOG_VISUAL_PRESETS = BLOG_BRIGHT_GRADIENTS.map((item) => ({
  ...item,
  coverUrl: PRESET_PNG_PAIRS[item.token]?.cover || item.svgDataUrl,
  bannerUrl: PRESET_PNG_PAIRS[item.token]?.banner || item.svgDataUrl,
}))

/**
 * 返回理财博客封面/背景图加载失败及缺省兜底图
 */
export function getBlogCoverFallbackSrc() {
  return planCoverFallback
}

/**
 * 解析 4:3 封面图地址（预设令牌优先返回 Neon 精修 4:3 高清图）
 */
export function resolveBlogCoverSrc(value) {
  const trimmed = String(value || '').trim()
  if (!trimmed) return ''
  return PRESET_PNG_PAIRS[trimmed]?.cover || trimmed
}

/**
 * 解析 21:9 展示页横幅背景图地址（预设令牌优先返回 Neon 精修 21:9 宽幅高清图）
 */
export function resolveBlogBannerSrc(value) {
  const trimmed = String(value || '').trim()
  if (!trimmed) return ''
  return PRESET_PNG_PAIRS[trimmed]?.banner || trimmed
}
