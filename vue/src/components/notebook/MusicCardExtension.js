import { Node } from '@tiptap/core'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import MusicCardNodeView from './MusicCardNodeView.vue'

/**
 * Tiptap 网易云音乐卡片节点扩展
 */
export default Node.create({
  name: 'musicCard',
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
        default: 'netease',
        parseHTML: (el) => el.getAttribute('data-platform') || 'netease',
        renderHTML: (attrs) => ({ 'data-platform': attrs.platform || 'netease' }),
      },
      songId: {
        default: '',
        parseHTML: (el) => el.getAttribute('data-song-id') || '',
        renderHTML: (attrs) => ({ 'data-song-id': attrs.songId || '' }),
      },
      title: {
        default: '',
        parseHTML: (el) => el.getAttribute('data-title') || '',
        renderHTML: (attrs) => ({ 'data-title': attrs.title || '' }),
      },
      artist: {
        default: '',
        parseHTML: (el) => el.getAttribute('data-artist') || '',
        renderHTML: (attrs) => ({ 'data-artist': attrs.artist || '' }),
      },
      cover: {
        default: '',
        parseHTML: (el) => el.getAttribute('data-cover') || '',
        renderHTML: (attrs) => ({ 'data-cover': attrs.cover || '' }),
      },
    }
  },

  parseHTML() {
    return [{ tag: 'div[data-type="music-card"]' }]
  },

  renderHTML({ HTMLAttributes }) {
    return ['div', { ...HTMLAttributes, 'data-type': 'music-card' }]
  },

  addNodeView() {
    return VueNodeViewRenderer(MusicCardNodeView)
  },
})
