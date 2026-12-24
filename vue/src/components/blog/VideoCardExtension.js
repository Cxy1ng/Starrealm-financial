import { Node } from '@tiptap/core'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import VideoCardNodeView from './VideoCardNodeView.vue'

/**
 * Tiptap Bilibili / YouTube 视频卡片节点扩展
 */
export default Node.create({
  name: 'videoCard',
  group: 'block',
  atom: true,
  draggable: true,
  selectable: true,

  addOptions() {
    return {
      onEdit: null,
    }
  },

  addAttributes() {
    return {
      platform: {
        default: 'bilibili',
        parseHTML: (el) => el.getAttribute('data-platform') || 'bilibili',
        renderHTML: (attrs) => ({ 'data-platform': attrs.platform || 'bilibili' }),
      },
      videoId: {
        default: '',
        parseHTML: (el) => el.getAttribute('data-video-id') || '',
        renderHTML: (attrs) => ({ 'data-video-id': attrs.videoId || '' }),
      },
      page: {
        default: '1',
        parseHTML: (el) => el.getAttribute('data-page') || '1',
        renderHTML: (attrs) => ({ 'data-page': attrs.page || '1' }),
      },
      title: {
        default: '',
        parseHTML: (el) => el.getAttribute('data-title') || '',
        renderHTML: (attrs) => ({ 'data-title': attrs.title || '' }),
      },
      cover: {
        default: '',
        parseHTML: (el) => el.getAttribute('data-cover') || '',
        renderHTML: (attrs) => ({ 'data-cover': attrs.cover || '' }),
      },
    }
  },

  parseHTML() {
    return [{ tag: 'div[data-type="video-card"]' }]
  },

  renderHTML({ HTMLAttributes }) {
    return ['div', { ...HTMLAttributes, 'data-type': 'video-card' }]
  },

  addNodeView() {
    return VueNodeViewRenderer(VideoCardNodeView)
  },
})
