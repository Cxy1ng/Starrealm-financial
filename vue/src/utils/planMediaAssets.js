import planCoverFallback from '@/assets/plan-cover-fallback.jpg'
import { getBlogPresetGradient } from '@/utils/blogMedia.js'
import { BLOG_VISUAL_PRESETS, resolveBlogCoverSrc } from '@/utils/blogMediaAssets.js'

export const PLAN_COVER_PRESETS = BLOG_VISUAL_PRESETS

/**
 * 返回 Neon 设计的星界 Logo 封面加载失败/缺省兜底占位图
 */
export function getPlanCoverFallbackSrc() {
  return planCoverFallback
}

/**
 * 解析存钱计划封面地址（支持极光预设令牌、相对上传路径、外链 URL，缺失则回退至占位图）
 */
export function resolvePlanCoverSrc(value) {
  const trimmed = String(value || '').trim()
  if (!trimmed) {
    return planCoverFallback
  }
  const preset = getBlogPresetGradient(trimmed)
  if (preset) {
    return resolveBlogCoverSrc(trimmed)
  }
  return trimmed
}
