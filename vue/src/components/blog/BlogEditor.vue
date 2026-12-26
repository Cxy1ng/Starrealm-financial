<template>
  <div class="nb-tiptap-shell" :class="{ 'is-focused': isFocused }">
    <!-- 吸顶式现代化编辑工具栏 -->
    <div v-if="editor" class="nb-editor-toolbar">
      <div class="toolbar-row">
        <button
            type="button"
            class="tb-btn"
            :disabled="!editor.can().undo()"
            title="撤销"
            @click="editor.chain().focus().undo().run()"
        >
          ↶
        </button>
        <button
            type="button"
            class="tb-btn"
            :disabled="!editor.can().redo()"
            title="重做"
            @click="editor.chain().focus().redo().run()"
        >
          ↷
        </button>

        <span class="tb-sep"></span>

        <el-dropdown class="nb-heading-dropdown" trigger="click" @command="handleHeadingSelect">
          <button type="button" class="tb-select-trigger" title="段落或标题层级">
            <span>{{ activeHeadingLabel }}</span>
            <el-icon :size="12"><ArrowDown /></el-icon>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item
                  v-for="item in headingOptions"
                  :key="item.value"
                  :command="item.value"
              >
                <span :style="activeHeadingLevel === item.value ? 'color: var(--el-color-primary); font-weight: 700;' : ''">
                  {{ item.label }}
                </span>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <span class="tb-sep"></span>

        <button
            type="button"
            class="tb-btn tb-strong"
            :class="{ active: editor.isActive('bold') }"
            title="加粗"
            @click="editor.chain().focus().toggleBold().run()"
        >
          B
        </button>
        <button
            type="button"
            class="tb-btn tb-italic"
            :class="{ active: editor.isActive('italic') }"
            title="斜体"
            @click="editor.chain().focus().toggleItalic().run()"
        >
          I
        </button>
        <button
            type="button"
            class="tb-btn tb-under"
            :class="{ active: editor.isActive('underline') }"
            title="下划线"
            @click="editor.chain().focus().toggleUnderline().run()"
        >
          U
        </button>
        <button
            type="button"
            class="tb-btn tb-strike"
            :class="{ active: editor.isActive('strike') }"
            title="删除线"
            @click="editor.chain().focus().toggleStrike().run()"
        >
          S
        </button>
        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive('highlight') }"
            title="荧光标记"
            @click="editor.chain().focus().toggleHighlight({ color: '#fde047' }).run()"
        >
          高亮
        </button>

        <el-popover placement="bottom" :width="196" trigger="click">
          <template #reference>
            <button type="button" class="tb-btn" title="文字颜色">
              <span class="color-indicator" :style="{ background: currentColor }"></span>
              <span>字色</span>
            </button>
          </template>
          <div class="color-palette-grid">
            <button
                v-for="c in colorSwatches"
                :key="c.value || 'reset'"
                type="button"
                class="color-swatch-btn"
                :class="{ active: currentColor === c.value }"
                :title="c.label"
                @click="applyTextColor(c.value)"
            >
              <span
                  class="swatch-dot"
                  :style="{ background: c.preview, border: c.value ? 'none' : '1px dashed #94a3b8' }"
              ></span>
              <span>{{ c.label }}</span>
            </button>
          </div>
        </el-popover>

        <span class="tb-sep"></span>

        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive({ textAlign: 'left' }) }"
            title="左对齐"
            @click="editor.chain().focus().setTextAlign('left').run()"
        >
          左
        </button>
        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive({ textAlign: 'center' }) }"
            title="居中对齐"
            @click="editor.chain().focus().setTextAlign('center').run()"
        >
          中
        </button>
        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive({ textAlign: 'right' }) }"
            title="右对齐"
            @click="editor.chain().focus().setTextAlign('right').run()"
        >
          右
        </button>
      </div>

      <div class="toolbar-row">
        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive('bulletList') }"
            title="无序列表"
            @click="editor.chain().focus().toggleBulletList().run()"
        >
          • 列表
        </button>
        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive('orderedList') }"
            title="有序列表"
            @click="editor.chain().focus().toggleOrderedList().run()"
        >
          1. 列表
        </button>
        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive('blockquote') }"
            title="引用块"
            @click="editor.chain().focus().toggleBlockquote().run()"
        >
          “ 引用
        </button>
        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive('codeBlock') }"
            title="代码块"
            @click="editor.chain().focus().toggleCodeBlock().run()"
        >
          &lt;/&gt;
        </button>
        <button
            type="button"
            class="tb-btn"
            title="分割线"
            @click="editor.chain().focus().setHorizontalRule().run()"
        >
          —
        </button>

        <span class="tb-sep"></span>

        <button
            type="button"
            class="tb-btn"
            :class="{ active: editor.isActive('link') }"
            title="插入或移除超链接"
            @click="openLinkDialog"
        >
          <svg class="tb-svg-icon" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M10.5 13.5a3.5 3.5 0 0 0 5 0l3-3a3.5 3.5 0 0 0-5-5l-1.5 1.5" />
            <path d="M13.5 10.5a3.5 3.5 0 0 0-5 0l-3 3a3.5 3.5 0 0 0 5 5l1.5-1.5" />
          </svg>
          <span>链接</span>
        </button>
        <button
            type="button"
            class="tb-btn"
            :disabled="uploadingImage"
            title="上传本地图片（JPG/PNG/GIF/WEBP）"
            @click="triggerImageUpload"
        >
          <svg class="tb-svg-icon" viewBox="0 0 24 24" aria-hidden="true">
            <rect x="4" y="4" width="16" height="16" rx="2.5" />
            <circle cx="9" cy="9" r="1.3" />
            <path d="m20 15-4.2-4.2a1.5 1.5 0 0 0-2.1 0L7.5 17" />
          </svg>
          <span>{{ uploadingImage ? '上传中...' : '图片' }}</span>
        </button>
        <button
            type="button"
            class="tb-btn tb-music-btn"
            title="插入网易云音乐卡片"
            @click="openMediaModal('music')"
        >
          <svg class="tb-svg-icon" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M9 17.5V6l9-1.5V16" />
            <circle cx="6.5" cy="17.5" r="2.2" />
            <circle cx="15.5" cy="16" r="2.2" />
          </svg>
          <span>音乐</span>
        </button>
        <button
            type="button"
            class="tb-btn tb-video-btn"
            title="插入 Bilibili / YouTube 视频卡片"
            @click="openMediaModal('video')"
        >
          <svg class="tb-svg-icon" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="12" cy="12" r="8" />
            <polygon points="10,8.5 16,12 10,15.5" fill="currentColor" stroke="none" />
          </svg>
          <span>视频</span>
        </button>
      </div>
    </div>

    <input
        ref="imageInputRef"
        type="file"
        accept="image/jpeg,image/png,image/gif,image/webp"
        style="display: none"
        @change="handleImageFileChange"
    />

    <!-- 编辑画布 -->
    <div class="nb-editor-canvas" @click="focusEditor">
      <EditorContent :editor="editor" class="nb-prosemirror-host" />
    </div>

    <!-- 底部状态条 -->
    <div class="nb-editor-statusbar">
      <span class="status-left">
        支持 Markdown 快捷输入（`# ` 标题、`> ` 引用、`---` 分割线），仅支持上传图片及网易云 / B站 / YouTube 卡片
      </span>
      <span class="status-right num-font">
        正文 {{ characterCount }} 字 · 媒体卡片 {{ cardCount }} 张
      </span>
    </div>

    <!-- 插入超链接弹窗 -->
    <el-dialog
        v-model="linkDialogVisible"
        title="插入网页链接"
        width="min(calc(440px * var(--app-font-scale, 1)), 92vw)"
        append-to-body
        destroy-on-close
    >
      <el-form label-position="top">
        <el-form-item label="目标网址 (http:// 或 https://)">
          <el-input v-model="linkInput" placeholder="https://example.com" @keydown.enter.prevent="confirmLink" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button v-if="editor?.isActive('link')" type="danger" link @click="removeLink">移除链接</el-button>
        <el-button @click="linkDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmLink">确定</el-button>
      </template>
    </el-dialog>

    <!-- 插入 / 编辑网易云音乐 / B站 / YouTube 卡片弹窗 -->
    <el-dialog
        v-model="mediaDialog.visible"
        :title="mediaDialogTitle"
        width="min(calc(520px * var(--app-font-scale, 1)), 92vw)"
        append-to-body
        destroy-on-close
    >
      <el-form label-position="top" class="media-modal-form">
        <el-form-item :label="mediaDialog.kind === 'music' ? '网易云单曲链接或歌曲 ID' : 'B站 / YouTube 链接或 BV 号'">
          <div class="media-resolve-row">
            <el-input
                v-model="mediaDialog.rawUrl"
                :placeholder="mediaDialog.kind === 'music'
                  ? '如：https://music.163.com/#/song?id=186016 或 186016'
                  : '如：https://www.bilibili.com/video/BV1xx411c7mD 或 https://youtu.be/...'"
                clearable
                @keydown.enter.prevent="handleResolveMedia"
            />
            <el-button :loading="mediaDialog.resolving" @click="handleResolveMedia">自动识别</el-button>
          </div>
          <div v-if="detectedPreview" class="media-detect-badge">
            已识别：{{ detectedPreview.platformLabel }} · {{ detectedPreview.mediaId }}
            <template v-if="detectedPreview.platform === 'bilibili' && detectedPreview.page !== '1'">
              （第 {{ detectedPreview.page }} P）
            </template>
          </div>
        </el-form-item>

        <el-form-item :label="mediaDialog.kind === 'music' ? '歌曲名称' : '视频标题'">
          <el-input
              v-model="mediaDialog.title"
              :placeholder="mediaDialog.kind === 'music' ? '填写歌名（自动识别失败时可手动输入）' : '填写视频标题'"
              maxlength="120"
          />
        </el-form-item>

        <el-form-item v-if="mediaDialog.kind === 'music'" label="歌手 / 创作者（可选）">
          <el-input v-model="mediaDialog.artist" placeholder="如：周杰伦" maxlength="80" />
        </el-form-item>

        <el-form-item label="卡片封面图片 URL（可选）">
          <div class="media-cover-row">
            <el-input v-model="mediaDialog.cover" placeholder="输入链接后可自动识别，也可留空使用默认样式" maxlength="500" />
            <img
                v-if="normalizedDialogCover"
                :src="mediaDialog.coverBroken ? IMAGE_FALLBACK_SRC : normalizedDialogCover"
                referrerpolicy="no-referrer"
                :alt="mediaDialog.coverBroken ? '封面图加载失败' : '封面预览'"
                :title="mediaDialog.coverBroken ? '封面图加载失败' : '封面预览'"
                class="media-cover-preview"
                :class="{ 'is-video': mediaDialog.kind === 'video' }"
                @error="mediaDialog.coverBroken = true"
            />
          </div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="mediaDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="mediaDialog.resolving" :disabled="!detectedPreview" @click="confirmInsertMediaCard">
          {{ mediaDialog.updateFn ? '保存修改' : '插入卡片到正文' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { ArrowDown } from '@element-plus/icons-vue'
import { useEditor, EditorContent } from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import Image from '@tiptap/extension-image'
import TextAlign from '@tiptap/extension-text-align'
import { TextStyle } from '@tiptap/extension-text-style'
import Color from '@tiptap/extension-color'
import Highlight from '@tiptap/extension-highlight'
import Placeholder from '@tiptap/extension-placeholder'
import CharacterCount from '@tiptap/extension-character-count'
import { ElMessage } from 'element-plus'
import request from '@/utils/request.js'
import { buildMediaPlatformUrls, normalizeMediaCoverUrl, parseMediaInput } from '@/utils/blogMedia.js'
import { IMAGE_FALLBACK_SRC, applyImageFallback } from '@/utils/imageFallback.js'
import MusicCardExtension from './MusicCardExtension.js'
import VideoCardExtension from './VideoCardExtension.js'

// 隔离加载失败的图片展示：仅更新 NodeView DOM，不改写 ProseMirror 节点属性与正文 HTML
const SafeBlogImage = Image.extend({
  addNodeView() {
    return ({ node }) => {
      const dom = document.createElement('img')
      let currentSrc = node.attrs.src || ''
      const applyNodeAttrs = (targetNode, resetSrc = true) => {
        if (resetSrc) {
          delete dom.dataset.srFallbackApplied
          dom.classList.remove('sr-img-fallback')
          dom.src = targetNode.attrs.src || ''
        }
        if (targetNode.attrs.alt) dom.alt = targetNode.attrs.alt
        else dom.removeAttribute('alt')
        if (targetNode.attrs.title) dom.title = targetNode.attrs.title
        else dom.removeAttribute('title')
      }
      applyNodeAttrs(node, true)
      dom.addEventListener('error', () => {
        applyImageFallback(dom)
      })
      return {
        dom,
        update(updatedNode) {
          if (updatedNode.type.name !== 'image') return false
          const nextSrc = updatedNode.attrs.src || ''
          const srcChanged = nextSrc !== currentSrc
          currentSrc = nextSrc
          applyNodeAttrs(updatedNode, srcChanged)
          return true
        },
      }
    }
  },
})

const props = defineProps({
  modelValue: { type: String, default: '' },
})

const emit = defineEmits(['update:modelValue', 'dirty'])

const isFocused = ref(false)
const uploadingImage = ref(false)
const imageInputRef = ref(null)
const linkDialogVisible = ref(false)
const linkInput = ref('')

const mediaDialog = reactive({
  visible: false,
  kind: 'music',
  rawUrl: '',
  title: '',
  artist: '',
  cover: '',
  coverBroken: false,
  resolving: false,
  updateFn: null,
})

let autoResolveTimer = null
let lastAutoResolvedKey = ''

const normalizedDialogCover = computed(() => normalizeMediaCoverUrl(mediaDialog.cover))

watch(
  () => mediaDialog.cover,
  () => {
    mediaDialog.coverBroken = false
  }
)

const mediaDialogTitle = computed(() => {
  const isEdit = Boolean(mediaDialog.updateFn)
  if (mediaDialog.kind === 'music') {
    return isEdit ? '编辑网易云音乐卡片' : '插入网易云音乐卡片'
  }
  return isEdit ? '编辑 Bilibili / YouTube 视频卡片' : '插入 Bilibili / YouTube 视频卡片'
})

const colorSwatches = [
  { label: '默认', value: '', preview: 'transparent' },
  { label: '星界蓝', value: '#2563eb', preview: '#2563eb' },
  { label: '翡翠绿', value: '#059669', preview: '#059669' },
  { label: '琥珀橙', value: '#d97706', preview: '#d97706' },
  { label: '珊瑚红', value: '#dc2626', preview: '#dc2626' },
  { label: '青墨灰', value: '#64748b', preview: '#64748b' },
]

const editor = useEditor({
  content: props.modelValue || '',
  extensions: [
    StarterKit.configure({
      heading: { levels: [1, 2, 3] },
      link: {
        openOnClick: false,
        HTMLAttributes: { target: '_blank', rel: 'noopener noreferrer nofollow' },
      },
    }),
    SafeBlogImage.configure({
      inline: false,
      allowBase64: false,
    }),
    TextAlign.configure({
      types: ['heading', 'paragraph'],
    }),
    TextStyle,
    Color,
    Highlight.configure({ multicolor: true }),
    Placeholder.configure({
      placeholder: '开始记录您的理财复盘或随笔… 支持插入图片、网易云音乐、B站与 YouTube 视频卡片',
    }),
    CharacterCount,
    MusicCardExtension.configure({
      onEdit: (attrs, updateAttributes) => openEditMediaModal('music', attrs, updateAttributes),
    }),
    VideoCardExtension.configure({
      onEdit: (attrs, updateAttributes) => openEditMediaModal('video', attrs, updateAttributes),
    }),
  ],
  onFocus() {
    isFocused.value = true
  },
  onBlur() {
    isFocused.value = false
  },
  onUpdate({ editor: ed }) {
    emit('update:modelValue', ed.getHTML())
    emit('dirty')
  },
})

watch(
  () => props.modelValue,
  (nextHtml) => {
    const ed = editor.value
    if (!ed) return
    const currentHtml = ed.getHTML()
    if ((nextHtml || '') !== currentHtml) {
      ed.commands.setContent(nextHtml || '', { emitUpdate: false })
    }
  }
)

onBeforeUnmount(() => {
  if (autoResolveTimer) {
    clearTimeout(autoResolveTimer)
    autoResolveTimer = null
  }
  editor.value?.destroy()
})

const headingOptions = [
  { value: '0', label: '正文段落' },
  { value: '1', label: '一级标题 H1' },
  { value: '2', label: '二级标题 H2' },
  { value: '3', label: '三级标题 H3' },
]

const activeHeadingLevel = computed(() => {
  const ed = editor.value
  if (!ed) return '0'
  if (ed.isActive('heading', { level: 1 })) return '1'
  if (ed.isActive('heading', { level: 2 })) return '2'
  if (ed.isActive('heading', { level: 3 })) return '3'
  return '0'
})

const activeHeadingLabel = computed(() => {
  const hit = headingOptions.find((item) => item.value === activeHeadingLevel.value)
  return hit ? hit.label : '正文段落'
})

const currentColor = computed(() => editor.value?.getAttributes('textStyle')?.color || '')

const characterCount = computed(() => {
  const storage = editor.value?.storage?.characterCount
  return storage ? storage.characters() : 0
})

const cardCount = computed(() => {
  const html = editor.value?.getHTML() || ''
  const matches = html.match(/data-type="(?:music-card|video-card)"/g)
  return matches ? matches.length : 0
})

const detectedPreview = computed(() => {
  const parsed = parseMediaInput(mediaDialog.rawUrl)
  if (!parsed) return null
  if (mediaDialog.kind === 'music' && parsed.kind !== 'music') return null
  if (mediaDialog.kind === 'video' && parsed.kind !== 'video') return null
  const urls = buildMediaPlatformUrls(parsed)
  return urls ? { ...parsed, ...urls } : null
})

const focusEditor = (e) => {
  if (e.target.classList.contains('nb-editor-canvas')) {
    editor.value?.chain().focus().run()
  }
}

const handleHeadingSelect = (val) => {
  const lvl = Number(val)
  if (!lvl) {
    editor.value?.chain().focus().setParagraph().run()
  } else {
    editor.value?.chain().focus().toggleHeading({ level: lvl }).run()
  }
}

const applyTextColor = (colorVal) => {
  if (!colorVal) {
    editor.value?.chain().focus().unsetColor().run()
  } else {
    editor.value?.chain().focus().setColor(colorVal).run()
  }
}

const openLinkDialog = () => {
  linkInput.value = editor.value?.getAttributes('link')?.href || ''
  linkDialogVisible.value = true
}

const confirmLink = () => {
  const url = linkInput.value.trim()
  if (!url) {
    removeLink()
    return
  }
  if (!/^https?:\/\//i.test(url)) {
    ElMessage.warning('请输入以 http:// 或 https:// 开头的安全网址')
    return
  }
  editor.value?.chain().focus().extendMarkRange('link').setLink({ href: url }).run()
  linkDialogVisible.value = false
}

const removeLink = () => {
  editor.value?.chain().focus().unsetLink().run()
  linkDialogVisible.value = false
}

const triggerImageUpload = () => {
  if (imageInputRef.value) {
    imageInputRef.value.value = ''
    imageInputRef.value.click()
  }
}

const handleImageFileChange = async (e) => {
  const file = e.target?.files?.[0]
  if (!file) return
  const allowed = ['image/jpeg', 'image/png', 'image/gif', 'image/webp']
  if (!allowed.includes(file.type)) {
    ElMessage.error('正文仅支持上传 JPG、PNG、GIF、WEBP 图片，音视频请插入卡片')
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error('单张图片大小不能超过 10MB')
    return
  }
  uploadingImage.value = true
  try {
    const fd = new FormData()
    fd.append('file', file)
    const res = await request.post('/files/editor/upload', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    const imgUrl = res?.data?.[0]?.url
    if (res?.errno === 0 && imgUrl) {
      editor.value?.chain().focus().setImage({ src: imgUrl }).run()
      ElMessage.success('图片已插入正文')
    } else {
      ElMessage.error(res?.message || '图片上传失败')
    }
  } catch {
    ElMessage.error('图片上传请求异常')
  } finally {
    uploadingImage.value = false
  }
}

const openMediaModal = (kind) => {
  mediaDialog.kind = kind
  mediaDialog.rawUrl = ''
  mediaDialog.title = ''
  mediaDialog.artist = ''
  mediaDialog.cover = ''
  mediaDialog.coverBroken = false
  mediaDialog.resolving = false
  mediaDialog.updateFn = null
  lastAutoResolvedKey = ''
  mediaDialog.visible = true
}

const openEditMediaModal = (kind, attrs, updateAttributes) => {
  const urls = buildMediaPlatformUrls({
    platform: attrs?.platform || (kind === 'music' ? 'netease' : 'bilibili'),
    mediaId: kind === 'music' ? attrs?.songId : attrs?.videoId,
    page: attrs?.page || '1',
  })
  mediaDialog.kind = kind
  mediaDialog.rawUrl = urls?.originUrl || (kind === 'music' ? attrs?.songId : attrs?.videoId) || ''
  mediaDialog.title = attrs?.title || ''
  mediaDialog.artist = attrs?.artist || ''
  mediaDialog.cover = normalizeMediaCoverUrl(attrs?.cover || '')
  mediaDialog.coverBroken = false
  mediaDialog.resolving = false
  mediaDialog.updateFn = updateAttributes
  lastAutoResolvedKey = `${kind}:${mediaDialog.rawUrl.trim()}`
  mediaDialog.visible = true
}

const handleResolveMedia = async (silent = false) => {
  const parsed = detectedPreview.value
  if (!parsed) {
    if (!silent) {
      ElMessage.warning(
        mediaDialog.kind === 'music'
          ? '请输入正确的网易云单曲链接或歌曲 ID'
          : '请输入正确的 B站或 YouTube 视频链接 / BV 号'
      )
    }
    return
  }
  const key = `${mediaDialog.kind}:${parsed.platform}:${parsed.mediaId}`
  lastAutoResolvedKey = key
  mediaDialog.resolving = true
  try {
    const res = await request.get('/blogs/media/resolve', {
      params: { url: mediaDialog.rawUrl.trim() },
    })
    if (res?.code === 200 && res.data) {
      if (res.data.title) mediaDialog.title = res.data.title
      if (res.data.artist) mediaDialog.artist = res.data.artist
      if (res.data.cover) mediaDialog.cover = normalizeMediaCoverUrl(res.data.cover)
      if (!silent) {
        ElMessage[res.data.resolved ? 'success' : 'info'](
          res.data.resolved ? '已识别媒体信息，可按需微调后插入' : '已识别平台标识，请手动填写展示标题后插入'
        )
      }
    }
  } catch {
    if (!silent) {
      ElMessage.info('已识别平台标识，请手动填写标题后插入')
    }
  } finally {
    mediaDialog.resolving = false
  }
}

watch(
  () => mediaDialog.rawUrl,
  (val) => {
    if (autoResolveTimer) {
      clearTimeout(autoResolveTimer)
      autoResolveTimer = null
    }
    if (!mediaDialog.visible || mediaDialog.updateFn) return
    const parsed = parseMediaInput(val)
    if (!parsed) return
    if (mediaDialog.kind === 'music' && parsed.kind !== 'music') return
    if (mediaDialog.kind === 'video' && parsed.kind !== 'video') return
    const key = `${mediaDialog.kind}:${parsed.platform}:${parsed.mediaId}`
    if (key === lastAutoResolvedKey) return
    autoResolveTimer = setTimeout(() => {
      if (mediaDialog.visible && !mediaDialog.resolving && !mediaDialog.title.trim() && !mediaDialog.cover.trim()) {
        handleResolveMedia(true)
      }
    }, 360)
  }
)

const confirmInsertMediaCard = async () => {
  const preview = detectedPreview.value
  if (!preview) return
  if (!mediaDialog.title.trim() && !mediaDialog.cover.trim() && !mediaDialog.resolving) {
    await handleResolveMedia(true)
  }
  const coverUrl = normalizeMediaCoverUrl(mediaDialog.cover)
  if (mediaDialog.kind === 'music') {
    const attrs = {
      platform: 'netease',
      songId: preview.mediaId,
      title: mediaDialog.title.trim() || `网易云音乐 #${preview.mediaId}`,
      artist: mediaDialog.artist.trim(),
      cover: coverUrl,
    }
    if (mediaDialog.updateFn) {
      mediaDialog.updateFn(attrs)
    } else {
      editor.value
        ?.chain()
        .focus()
        .insertContent([{ type: 'musicCard', attrs }, { type: 'paragraph' }])
        .run()
    }
  } else {
    const attrs = {
      platform: preview.platform,
      videoId: preview.mediaId,
      page: preview.page || '1',
      title: mediaDialog.title.trim() || `${preview.platformLabel} 视频`,
      cover: coverUrl,
    }
    if (mediaDialog.updateFn) {
      mediaDialog.updateFn(attrs)
    } else {
      editor.value
        ?.chain()
        .focus()
        .insertContent([{ type: 'videoCard', attrs }, { type: 'paragraph' }])
        .run()
    }
  }
  mediaDialog.updateFn = null
  mediaDialog.visible = false
}
</script>

<style scoped>
.nb-tiptap-shell {
  border: 1px solid var(--table-border-color, #d3e1f4);
  border-radius: 16px;
  background: var(--table-row-bg, #ffffff);
  display: flex;
  flex-direction: column;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

html.dark .nb-tiptap-shell {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.nb-tiptap-shell.is-focused {
  border-color: var(--el-color-primary);
  box-shadow: 0 0 0 3px rgba(var(--theme-rgb, 22, 119, 255), 0.12);
}

.nb-editor-toolbar {
  position: sticky;
  top: 0;
  z-index: 12;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 4px;
  padding: 8px 14px;
  border-bottom: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-alt-bg, #f8fafc);
  border-radius: 16px 16px 0 0;
}

html.dark .nb-editor-toolbar {
  background: rgba(16, 24, 41, 0.96);
  border-bottom-color: var(--table-border-color, #1e2c46);
}

.toolbar-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 2px;
}

.tb-sep {
  width: 1px;
  height: 15px;
  background: var(--table-border-color, #cbd5e1);
  opacity: 0.72;
  margin: 0 5px;
  flex-shrink: 0;
}

html.dark .tb-sep {
  background: #2b3b58;
}

.nb-heading-dropdown {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
}

.tb-select-trigger {
  height: 28px;
  min-width: 96px;
  padding: 0 9px;
  box-sizing: border-box;
  border-radius: 7px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  color: var(--el-text-color-primary);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1;
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  white-space: nowrap;
  cursor: pointer;
  transition: all 0.16s ease;
}

html.dark .tb-select-trigger {
  background: rgba(15, 23, 42, 0.65);
  border-color: var(--table-border-color, #1e2c46);
}

.tb-select-trigger:hover {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
}

.tb-btn {
  height: 28px;
  min-width: 28px;
  padding: 0 8px;
  box-sizing: border-box;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-primary);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  vertical-align: middle;
  white-space: nowrap;
  cursor: pointer;
  transition: all 0.16s ease;
}

.tb-btn:hover:not(:disabled) {
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.1);
  color: var(--el-color-primary);
}

.tb-btn.active {
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.16);
  border-color: rgba(var(--theme-rgb, 22, 119, 255), 0.35);
  color: var(--el-color-primary);
}

.tb-btn:disabled {
  opacity: 0.45;
  color: var(--el-text-color-secondary);
  cursor: not-allowed;
}

.tb-strong { font-weight: 800; }
.tb-italic { font-style: italic; }
.tb-under { text-decoration: underline; }
.tb-strike { text-decoration: line-through; }

.tb-svg-icon {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.9;
  stroke-linecap: round;
  stroke-linejoin: round;
  flex-shrink: 0;
  display: block;
}

.tb-select-trigger :deep(.el-icon) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.tb-music-btn .tb-svg-icon {
  color: #e11d48;
}
.tb-music-btn:hover:not(:disabled) {
  background: rgba(225, 29, 72, 0.1);
  color: #e11d48;
}

.tb-video-btn .tb-svg-icon {
  color: #2563eb;
}
html.dark .tb-video-btn .tb-svg-icon {
  color: #60a5fa;
}
.tb-video-btn:hover:not(:disabled) {
  background: rgba(59, 130, 246, 0.12);
  color: #2563eb;
}
html.dark .tb-video-btn:hover:not(:disabled) {
  color: #60a5fa;
}

.color-indicator {
  width: 11px;
  height: 11px;
  border-radius: 50%;
  border: 1px solid rgba(148, 163, 184, 0.6);
}

.color-palette-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
}

.color-swatch-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 8px;
  border: 1px solid var(--table-border-color, #e2e8f0);
  background: transparent;
  color: var(--el-text-color-primary);
  font-size: 12px;
  cursor: pointer;
}

.color-swatch-btn.active,
.color-swatch-btn:hover {
  border-color: var(--el-color-primary);
}

.swatch-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  flex-shrink: 0;
}

.nb-editor-canvas {
  min-height: 440px;
  padding: 22px 26px;
  cursor: text;
}

.nb-prosemirror-host :deep(.ProseMirror) {
  outline: none;
  min-height: 400px;
  font-size: calc(15px * var(--app-font-scale, 1));
  line-height: 1.85;
  color: var(--el-text-color-primary);
  word-break: break-word;
}

.nb-prosemirror-host :deep(.ProseMirror p.is-editor-empty:first-child::before) {
  content: attr(data-placeholder);
  float: left;
  color: var(--el-text-color-placeholder);
  pointer-events: none;
  height: 0;
}

.nb-prosemirror-host :deep(h1) {
  font-size: 1.65em;
  font-weight: 800;
  margin: 18px 0 10px;
}

.nb-prosemirror-host :deep(h2) {
  font-size: 1.36em;
  font-weight: 700;
  margin: 16px 0 8px;
  padding-left: 10px;
  border-left: 3.5px solid var(--el-color-primary);
}

.nb-prosemirror-host :deep(h3) {
  font-size: 1.16em;
  font-weight: 700;
  margin: 14px 0 6px;
}

.nb-prosemirror-host :deep(blockquote) {
  margin: 14px 0;
  padding: 10px 16px;
  border-left: 4px solid var(--el-color-primary);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.06);
  border-radius: 0 10px 10px 0;
  color: var(--el-text-color-regular);
}

.nb-prosemirror-host :deep(pre) {
  margin: 14px 0;
  padding: 14px 16px;
  border-radius: 12px;
  background: #0f172a;
  color: #e2e8f0;
  overflow-x: auto;
  font-family: var(--font-mono, monospace);
  font-size: 13px;
}

.nb-prosemirror-host :deep(img) {
  max-width: 100%;
  border-radius: 12px;
  margin: 12px 0;
  display: block;
}

.nb-prosemirror-host :deep(img.sr-img-fallback) {
  max-width: min(100%, 420px);
  aspect-ratio: 4 / 3;
  object-fit: cover;
}

.nb-editor-statusbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 16px;
  padding: 10px 16px;
  border-top: 1px solid var(--table-border-color, #d3e1f4);
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

html.dark .nb-editor-statusbar {
  border-top-color: var(--table-border-color, #1e2c46);
}

.media-resolve-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

.media-cover-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.media-cover-preview {
  width: 40px;
  height: 40px;
  border-radius: 8px;
  object-fit: cover;
  flex-shrink: 0;
  border: 1px solid var(--table-border-color, #d3e1f4);
}

.media-cover-preview.is-video {
  width: 64px;
  height: 36px;
}

.media-detect-badge {
  margin-top: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #10b981;
}
</style>
