<template>
  <div class="nb-video-card" :class="{ 'is-selected': selected, 'is-edit-mode': mode === 'edit' }">
    <div class="nb-video-head">
      <div class="nb-video-head-left">
        <span class="nb-video-platform" :class="`is-${platform}`">
          {{ platform === 'bilibili' ? 'Bilibili' : 'YouTube' }}
        </span>
        <span class="nb-video-title">{{ title || t('blog.editor.defaultVideoTitle', { platform: platformLabel }) }}</span>
        <span class="nb-video-id num-font">
          {{ videoId }}<template v-if="platform === 'bilibili' && page && page !== '1'"> · P{{ page }}</template>
        </span>
      </div>

      <div class="nb-video-head-right" contenteditable="false">
        <template v-if="mode === 'view'">
          <el-button
              v-if="playing"
              size="small"
              plain
              round
              @click="playing = false"
          >
            {{ t('blog.mediaCard.collapseVideo') }}
          </el-button>
          <a
              v-if="urls?.originUrl"
              :href="urls.originUrl"
              target="_blank"
              rel="noopener noreferrer"
              class="nb-origin-link"
          >
            {{ t('blog.mediaCard.originVideoLink') }}
          </a>
        </template>
        <template v-else>
          <div class="nb-card-edit-actions">
            <button type="button" class="nb-card-mini-btn is-edit" @click="$emit('edit')">{{ t('blog.mediaCard.editBtn') }}</button>
            <button type="button" class="nb-card-mini-btn is-remove" @click="$emit('remove')">{{ t('blog.mediaCard.removeBtn') }}</button>
          </div>
        </template>
      </div>
    </div>

    <div class="nb-video-stage">
      <iframe
          v-if="mode === 'view' && playing && urls?.embedUrl"
          :src="urls.embedUrl"
          class="nb-video-iframe"
          allowfullscreen="true"
          allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
          sandbox="allow-scripts allow-same-origin allow-presentation allow-popups"
          referrerpolicy="no-referrer-when-downgrade"
          :title="t('blog.mediaCard.videoIframeTitle')"
      ></iframe>

      <div v-else class="nb-video-poster">
        <img
            v-if="safeCover || coverBroken"
            :src="coverBroken ? IMAGE_FALLBACK_SRC : safeCover"
            referrerpolicy="no-referrer"
            :alt="coverBroken ? t('blog.mediaCard.videoCoverFailAlt') : t('blog.mediaCard.videoCoverAlt')"
            class="nb-video-poster-img"
            @error="coverBroken = true"
        />
        <div class="nb-video-poster-overlay">
          <button
              v-if="mode === 'view'"
              type="button"
              class="nb-play-trigger"
              @click="playing = true"
          >
            <span class="play-triangle">▶</span>
            <span>{{ t('blog.mediaCard.clickLoadPlayer') }}</span>
          </button>
          <div v-else class="nb-edit-video-hint">
            <span>{{ t('blog.mediaCard.editVideoHint', { platform: platformLabel }) }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { buildMediaPlatformUrls, normalizeMediaCoverUrl } from '@/utils/blogMedia.js'
import { IMAGE_FALLBACK_SRC } from '@/utils/imageFallback.js'

const { t } = useI18n()

const props = defineProps({
  mode: { type: String, default: 'view' },
  selected: { type: Boolean, default: false },
  platform: { type: String, default: 'bilibili' },
  videoId: { type: String, default: '' },
  page: { type: [String, Number], default: '1' },
  title: { type: String, default: '' },
  cover: { type: String, default: '' },
})

defineEmits(['edit', 'remove'])

const playing = ref(false)
const coverBroken = ref(false)

watch(
  () => props.cover,
  () => {
    coverBroken.value = false
  }
)

const safeCover = computed(() => normalizeMediaCoverUrl(props.cover))

const urls = computed(() =>
  buildMediaPlatformUrls({
    platform: props.platform,
    mediaId: props.videoId,
    page: props.page,
  })
)

const platformLabel = computed(() => (props.platform === 'youtube' ? 'YouTube' : 'Bilibili'))
</script>

<style scoped>
.nb-video-card {
  margin: 18px 0;
  border-radius: 16px;
  overflow: hidden;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-alt-bg, #f6f9fe);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
  user-select: none;
}

html.dark .nb-video-card {
  background: rgba(16, 24, 41, 0.92);
  border-color: var(--table-border-color, #1e2c46);
}

.nb-video-card.is-selected {
  border-color: var(--el-color-primary);
  box-shadow: 0 0 0 2px rgba(var(--theme-rgb, 22, 119, 255), 0.22);
}

.nb-video-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: nowrap;
  gap: 10px;
  padding: 11px 16px;
  border-bottom: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .nb-video-head {
  border-bottom-color: var(--table-border-color, #1e2c46);
}

.nb-video-head-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
  overflow: hidden;
}

.nb-video-platform {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 999px;
  flex-shrink: 0;
}

.nb-video-platform.is-bilibili {
  color: #fb7299;
  background: rgba(251, 114, 153, 0.14);
  border: 1px solid rgba(251, 114, 153, 0.32);
}

.nb-video-platform.is-youtube {
  color: #ef4444;
  background: rgba(239, 68, 68, 0.12);
  border: 1px solid rgba(239, 68, 68, 0.3);
}

.nb-video-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nb-video-id {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.nb-video-head-right {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.nb-card-edit-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.nb-card-mini-btn {
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-bg, #ffffff);
  font-size: 12px;
  font-weight: 600;
  line-height: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.16s ease;
}

html.dark .nb-card-mini-btn {
  background: rgba(15, 23, 42, 0.85);
  border-color: var(--table-border-color, #1e2c46);
}

.nb-card-mini-btn.is-edit {
  color: var(--el-color-primary);
}

.nb-card-mini-btn.is-edit:hover {
  border-color: var(--el-color-primary);
  background: rgba(var(--theme-rgb, 22, 119, 255), 0.12);
}

.nb-card-mini-btn.is-remove {
  color: #ef4444;
}

.nb-card-mini-btn.is-remove:hover {
  border-color: #ef4444;
  background: rgba(239, 68, 68, 0.12);
}

.nb-origin-link {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--el-color-primary);
  text-decoration: none;
}

.nb-origin-link:hover {
  text-decoration: underline;
}

.nb-video-stage {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #0b1120;
}

.nb-video-iframe {
  width: 100%;
  height: 100%;
  border: none;
  display: block;
}

.nb-video-poster {
  position: relative;
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: radial-gradient(circle at 30% 25%, rgba(59, 130, 246, 0.22), #0f172a 70%);
}

.nb-video-poster-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 0.72;
}

.nb-video-poster-overlay {
  position: relative;
  z-index: 2;
  padding: 16px;
  text-align: center;
}

.nb-play-trigger {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 10px 22px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.36);
  background: rgba(15, 23, 42, 0.72);
  backdrop-filter: blur(12px);
  color: #ffffff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: transform 0.2s ease, background 0.2s ease;
}

.nb-play-trigger:hover {
  transform: scale(1.04);
  background: var(--el-color-primary);
  border-color: transparent;
}

.play-triangle {
  font-size: 13px;
}

.nb-edit-video-hint {
  padding: 8px 16px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.72);
  color: rgba(248, 250, 252, 0.92);
  font-size: 13px;
  border: 1px solid rgba(255, 255, 255, 0.2);
}
</style>
