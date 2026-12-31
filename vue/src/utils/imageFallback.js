import imagePlaceholder from '@/assets/image-placeholder.png'
import { getLocalePrefs, normalizeLocaleCode } from './localePrefs.js'

const ALT_TEXT_MAP = {
  'zh-CN': '图片加载失败',
  'en-US': 'Image failed to load',
  'ja-JP': '画像の読み込みに失敗しました',
  'de-DE': 'Bild konnte nicht geladen werden'
}

/**
 * 客户端非封面图片加载失败时的默认碎裂占位图
 */
export const IMAGE_FALLBACK_SRC = imagePlaceholder

/**
 * 为加载失败的 img DOM 节点安全切换兜底图，避免二次触发错误导致死循环
 * @param {HTMLImageElement | null | undefined} imgEl 目标图片节点
 * @param {string} fallbackSrc 兜底图片路径
 */
export function applyImageFallback(imgEl, fallbackSrc = IMAGE_FALLBACK_SRC) {
  if (!imgEl || !fallbackSrc || imgEl.dataset?.srFallbackApplied === '1') {
    return
  }
  if (imgEl.dataset) {
    imgEl.dataset.srFallbackApplied = '1'
  }
  imgEl.src = fallbackSrc
  imgEl.classList?.add('sr-img-fallback')
  if (!imgEl.alt) {
    const lang = normalizeLocaleCode(getLocalePrefs().locale)
    imgEl.alt = ALT_TEXT_MAP[lang] || ALT_TEXT_MAP['zh-CN']
  }
}

/**
 * 模板图片 @error 通用兜底处理函数
 * @param {Event} event 图片 error 事件对象
 * @param {string} fallbackSrc 兜底图片路径
 */
export function handleImageError(event, fallbackSrc = IMAGE_FALLBACK_SRC) {
  applyImageFallback(event?.target, fallbackSrc)
}
