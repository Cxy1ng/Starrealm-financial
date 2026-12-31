<template>
  <div class="nb-rich-viewer">
    <div v-if="segments.length === 0" class="nb-empty-content">{{ t('blog.viewerEmpty') }}</div>
    <template v-for="(seg, idx) in segments" :key="idx">
      <div
          v-if="seg.type === 'html'"
          class="nb-html-fragment"
          v-html="seg.html"
          @click="handleFragmentClick"
          @error.capture="handleFragmentImgError"
      ></div>
      <BlogMusicCard
          v-else-if="seg.type === 'music-card'"
          mode="view"
          :song-id="seg.attrs.songId"
          :title="seg.attrs.title"
          :artist="seg.attrs.artist"
          :cover="seg.attrs.cover"
      />
      <BlogVideoCard
          v-else-if="seg.type === 'video-card'"
          mode="view"
          :platform="seg.attrs.platform"
          :video-id="seg.attrs.videoId"
          :page="seg.attrs.page"
          :title="seg.attrs.title"
          :cover="seg.attrs.cover"
      />
    </template>

    <el-image-viewer
        v-if="viewerVisible"
        :url-list="viewerUrls"
        :initial-index="viewerIndex"
        @close="viewerVisible = false"
    />
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { splitBlogContentSegments } from '@/utils/blogMedia.js'
import { applyImageFallback } from '@/utils/imageFallback.js'
import BlogMusicCard from './BlogMusicCard.vue'
import BlogVideoCard from './BlogVideoCard.vue'

const { t } = useI18n()

const props = defineProps({
  content: { type: String, default: '' },
})

const segments = computed(() => splitBlogContentSegments(props.content))

const viewerVisible = ref(false)
const viewerUrls = ref([])
const viewerIndex = ref(0)

const handleFragmentImgError = (e) => {
  if (e?.target?.tagName === 'IMG') {
    applyImageFallback(e.target)
  }
}

const handleFragmentClick = (e) => {
  const img = e.target?.closest?.('img')
  if (!img || !img.src) return
  const allImgs = Array.from(e.currentTarget?.closest?.('.nb-rich-viewer')?.querySelectorAll('img') || [])
    .map((node) => node.src)
    .filter(Boolean)
  viewerUrls.value = allImgs.length ? allImgs : [img.src]
  const idx = viewerUrls.value.indexOf(img.src)
  viewerIndex.value = idx >= 0 ? idx : 0
  viewerVisible.value = true
}
</script>

<style scoped>
.nb-rich-viewer {
  font-size: calc(15.5px * var(--app-font-scale, 1));
  line-height: 1.88;
  color: var(--el-text-color-primary);
  word-break: break-word;
}

.nb-empty-content {
  padding: 40px 0;
  text-align: center;
  color: var(--el-text-color-secondary);
}

.nb-html-fragment :deep(h1) {
  font-size: 1.68em;
  font-weight: 800;
  margin: 22px 0 12px;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--table-border-color, #e2e8f0);
}

.nb-html-fragment :deep(h2) {
  font-size: 1.38em;
  font-weight: 700;
  margin: 20px 0 10px;
  padding-left: 11px;
  border-left: 4px solid var(--el-color-primary);
}

.nb-html-fragment :deep(h3) {
  font-size: 1.16em;
  font-weight: 700;
  margin: 16px 0 8px;
}

.nb-html-fragment :deep(p) {
  margin: 10px 0;
}

.nb-html-fragment :deep(ul),
.nb-html-fragment :deep(ol) {
  padding-left: 24px;
  margin: 10px 0;
}

.nb-html-fragment :deep(li) {
  margin: 5px 0;
}

.nb-html-fragment :deep(blockquote) {
  margin: 16px 0;
  padding: 12px 18px;
  border-left: 4px solid var(--el-color-primary);
  border-radius: 0 12px 12px 0;
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.06);
  color: var(--el-text-color-regular);
}

.nb-html-fragment :deep(pre) {
  margin: 16px 0;
  padding: 14px 18px;
  border-radius: 12px;
  background: #0f172a;
  color: #e2e8f0;
  overflow-x: auto;
  font-family: var(--font-mono, monospace);
  font-size: 13.5px;
  line-height: 1.65;
}

.nb-html-fragment :deep(img) {
  max-width: 100%;
  border-radius: 12px;
  margin: 14px auto;
  display: block;
  cursor: zoom-in;
  box-shadow: 0 8px 24px -6px rgba(15, 23, 42, 0.16);
}

.nb-html-fragment :deep(img.sr-img-fallback) {
  max-width: min(100%, 420px);
  aspect-ratio: 4 / 3;
  object-fit: cover;
}

.nb-html-fragment :deep(a) {
  color: var(--el-color-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.nb-html-fragment :deep(hr) {
  border: none;
  border-top: 1px dashed var(--table-border-color, #cbd5e1);
  margin: 22px 0;
}
</style>
