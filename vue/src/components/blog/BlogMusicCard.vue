<template>
  <div class="nb-music-card" :class="{ 'is-selected': selected, 'is-edit-mode': mode === 'edit', 'is-active-player': playerExpanded }">
    <div class="nb-music-main">
      <div
          class="nb-music-disc"
          :class="{ 'is-playing': isPlaying && !useOutchainFallback, 'is-clickable': mode === 'view' && !useOutchainFallback }"
          @click="mode === 'view' && !useOutchainFallback && handleCoverClick()"
      >
        <img
            v-if="safeCover && !coverBroken"
            :src="safeCover"
            referrerpolicy="no-referrer"
            :alt="t('blog.mediaCard.coverAlt')"
            class="nb-music-cover"
            @error="coverBroken = true"
        />
        <div v-else class="nb-music-vinyl">
          <span class="vinyl-hole"></span>
        </div>

        <button
            v-if="mode === 'view' && !useOutchainFallback"
            type="button"
            class="nb-cover-play-btn"
            :title="isPlaying ? t('blog.mediaCard.pauseTitle') : t('blog.mediaCard.playTitle')"
            @click.stop="handleCoverClick"
        >
          <svg v-if="isPlaying" viewBox="0 0 24 24" class="cover-play-svg" aria-hidden="true">
            <rect x="6" y="5" width="4" height="14" rx="1" />
            <rect x="14" y="5" width="4" height="14" rx="1" />
          </svg>
          <svg v-else viewBox="0 0 24 24" class="cover-play-svg is-play" aria-hidden="true">
            <polygon points="8,5 19,12 8,19" />
          </svg>
        </button>
        <span v-else class="vinyl-badge">♪</span>
      </div>

      <div class="nb-music-meta">
        <div class="nb-music-title-row">
          <span class="nb-music-title">{{ cardData.title || t('blog.mediaCard.defaultSongTitle', { id: cardData.songId }) }}</span>
          <span class="nb-platform-pill is-netease">{{ t('blog.mediaCard.neteaseName') }}</span>
          <span v-if="streamInfo.bitrateLabel && !useOutchainFallback && streamInfo.audioUrl" class="nb-quality-badge">
            {{ streamInfo.bitrateLabel }}
          </span>
        </div>
        <div class="nb-music-sub">
          <span v-if="cardData.artist" class="nb-music-artist">{{ cardData.artist }}</span>
          <span v-if="cardData.artist" class="meta-dot">·</span>
          <span class="num-font nb-music-id">ID: {{ cardData.songId }}</span>
        </div>
      </div>

      <div class="nb-music-actions" contenteditable="false">
        <template v-if="mode === 'view'">
          <el-button
              size="small"
              type="primary"
              plain
              round
              :loading="loadingAudio"
              @click="togglePlayer"
          >
            {{ playerExpanded ? t('blog.mediaCard.collapsePlayer') : t('blog.mediaCard.previewCard') }}
          </el-button>
          <a
              v-if="urls?.originUrl"
              :href="urls.originUrl"
              target="_blank"
              rel="noopener noreferrer"
              class="nb-origin-link"
          >
            {{ t('blog.mediaCard.originSongLink') }}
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

    <div v-if="mode === 'view' && playerExpanded" class="nb-music-player-wrap">
      <template v-if="!useOutchainFallback && streamInfo.audioUrl">
        <audio
            ref="audioRef"
            :src="streamInfo.audioUrl"
            preload="metadata"
            referrerpolicy="no-referrer"
            class="nb-hidden-audio"
            @loadedmetadata="handleLoadedMetadata"
            @canplay="handleCanPlay"
            @timeupdate="handleTimeUpdate"
            @play="isPlaying = true"
            @pause="isPlaying = false"
            @ended="handleEnded"
            @error="handleAudioError"
        />

        <div class="nb-official-player">
          <button
              type="button"
              class="nb-player-main-btn"
              :title="isPlaying ? t('blog.mediaCard.pauseTitle') : t('blog.mediaCard.playTitle')"
              @click="togglePlayPause"
          >
            <svg v-if="isPlaying" viewBox="0 0 24 24" class="player-btn-svg" aria-hidden="true">
              <rect x="6" y="5" width="4" height="14" rx="1" />
              <rect x="14" y="5" width="4" height="14" rx="1" />
            </svg>
            <svg v-else viewBox="0 0 24 24" class="player-btn-svg is-play" aria-hidden="true">
              <polygon points="8,5 19,12 8,19" />
            </svg>
          </button>

          <div class="nb-progress-box">
            <span class="nb-time-text num-font">{{ formatMediaDuration(displayTime) }}</span>
            <input
                type="range"
                min="0"
                :max="duration > 0 ? duration : 100"
                step="0.1"
                :value="displayTime"
                :disabled="duration <= 0"
                :aria-label="t('blog.mediaCard.progressAria')"
                class="nb-range-slider is-progress"
                :style="{ '--pct': `${progressPercent}%` }"
                @input="handleSeekInput"
                @change="handleSeekCommit"
            />
            <span class="nb-time-text num-font">{{ formatMediaDuration(duration) }}</span>
          </div>

          <div class="nb-volume-box">
            <button
                type="button"
                class="nb-mute-btn"
                :title="effectiveVolume === 0 ? t('blog.mediaCard.unmuteTitle') : t('blog.mediaCard.muteTitle')"
                @click="toggleMute"
            >
              <svg viewBox="0 0 24 24" class="volume-svg" aria-hidden="true">
                <polygon points="4,9 8.5,9 13.5,5 13.5,19 8.5,15 4,15" fill="currentColor" stroke="none" />
                <template v-if="effectiveVolume === 0">
                  <line x1="16.5" y1="9.5" x2="21" y2="14.5" />
                  <line x1="21" y1="9.5" x2="16.5" y2="14.5" />
                </template>
                <template v-else-if="effectiveVolume <= 50">
                  <path d="M16.5 9.2a4.2 4.2 0 0 1 0 5.6" />
                </template>
                <template v-else>
                  <path d="M16.2 9.2a4.2 4.2 0 0 1 0 5.6" />
                  <path d="M18.8 6.8a7.6 7.6 0 0 1 0 10.4" />
                </template>
              </svg>
            </button>
            <input
                type="range"
                min="0"
                max="100"
                step="1"
                :value="effectiveVolume"
                :aria-label="t('blog.mediaCard.volumeAria')"
                class="nb-range-slider is-volume"
                :style="{ '--pct': `${effectiveVolume}%` }"
                @input="handleVolumeInput"
            />
            <span class="nb-volume-pct num-font">{{ effectiveVolume }}%</span>
          </div>
        </div>

        <div class="nb-audio-meta-row">
          <div class="nb-audio-meta-left">
            <span v-if="streamInfo.freeTrial" class="nb-player-footnote">{{ t('blog.mediaCard.freeTrialHint') }}</span>
          </div>
          <button
              v-if="urls?.embedUrl"
              type="button"
              class="nb-switch-player-btn"
              @click="switchToOutchain"
          >
            {{ t('blog.mediaCard.switchOutchainBtn') }}
          </button>
        </div>
      </template>

      <template v-else-if="urls?.embedUrl">
        <iframe
            :src="urls.embedUrl"
            frameborder="no"
            border="0"
            marginwidth="0"
            marginheight="0"
            width="100%"
            height="86"
            :title="t('blog.mediaCard.outchainIframeTitle')"
            referrerpolicy="no-referrer-when-downgrade"
        ></iframe>
        <div class="nb-audio-meta-row">
          <div class="nb-player-footnote">
            <span v-if="fallbackNoticeKey">{{ t(fallbackNoticeKey) }}</span>
            <span v-else>{{ t('blog.mediaCard.outchainDefaultHint') }}</span>
          </div>
          <button
              v-if="streamInfo.audioUrl"
              type="button"
              class="nb-switch-player-btn"
              @click="switchToCustomPlayer"
          >
            {{ t('blog.mediaCard.backCustomPlayerBtn') }}
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import request from '@/utils/request.js'
import {
  buildMediaPlatformUrls,
  clampVolumePercent,
  formatMediaDuration,
  normalizeMediaCoverUrl,
} from '@/utils/blogMedia.js'

const { t } = useI18n()
const VOLUME_STORAGE_KEY = 'star_realm_music_volume'

const props = defineProps({
  mode: { type: String, default: 'view' },
  selected: { type: Boolean, default: false },
  songId: { type: [String, Number], default: '' },
  title: { type: String, default: '' },
  artist: { type: String, default: '' },
  cover: { type: String, default: '' },
})

defineEmits(['edit', 'remove'])

const readStoredVolume = () => {
  try {
    return clampVolumePercent(localStorage.getItem(VOLUME_STORAGE_KEY), 80)
  } catch {
    return 80
  }
}

const audioRef = ref(null)
const playerExpanded = ref(false)
const loadingAudio = ref(false)
const coverBroken = ref(false)
const useOutchainFallback = ref(false)
const fallbackNoticeKey = ref('')
const isPlaying = ref(false)
const currentTime = ref(0)
const duration = ref(0)
const isSeeking = ref(false)
const seekingTime = ref(0)
const autoplayPending = ref(false)

const volumePercent = ref(readStoredVolume())
const lastNonZeroVolume = ref(volumePercent.value > 0 ? volumePercent.value : 80)
const isMuted = ref(volumePercent.value === 0)

const streamInfo = reactive({
  songId: '',
  audioUrl: '',
  bitrateLabel: '',
  freeTrial: false,
})

const effectiveVolume = computed(() => (isMuted.value ? 0 : volumePercent.value))
const displayTime = computed(() => (isSeeking.value ? seekingTime.value : currentTime.value))
const progressPercent = computed(() => {
  if (!duration.value || duration.value <= 0) return 0
  return Math.max(0, Math.min(100, (displayTime.value / duration.value) * 100))
})

const syncAudioElementVolume = () => {
  const el = audioRef.value
  if (!el) return
  el.volume = Math.max(0, Math.min(1, volumePercent.value / 100))
  el.muted = isMuted.value
}

watch(
  () => props.cover,
  () => {
    coverBroken.value = false
  }
)

watch(
  () => props.songId,
  () => {
    audioRef.value?.pause()
    isPlaying.value = false
    currentTime.value = 0
    duration.value = 0
    streamInfo.songId = ''
    streamInfo.audioUrl = ''
    streamInfo.bitrateLabel = ''
    streamInfo.freeTrial = false
    useOutchainFallback.value = false
    fallbackNoticeKey.value = ''
  }
)

onBeforeUnmount(() => {
  const el = audioRef.value
  if (el) {
    el.pause()
    el.removeAttribute('src')
  }
})

const cardData = computed(() => ({
  songId: String(props.songId || ''),
  title: props.title || '',
  artist: props.artist || '',
  cover: props.cover || '',
}))

const safeCover = computed(() => normalizeMediaCoverUrl(cardData.value.cover))

const urls = computed(() =>
  buildMediaPlatformUrls({
    platform: 'netease',
    mediaId: cardData.value.songId,
  })
)

const ensureStreamAndPlay = async () => {
  const sid = cardData.value.songId
  if (!sid) {
    playerExpanded.value = true
    useOutchainFallback.value = true
    return
  }
  if (streamInfo.songId === sid && (streamInfo.audioUrl || useOutchainFallback.value)) {
    playerExpanded.value = true
    if (streamInfo.audioUrl && !useOutchainFallback.value) {
      await nextTick()
      syncAudioElementVolume()
      audioRef.value?.play().catch(() => {})
    }
    return
  }

  loadingAudio.value = true
  autoplayPending.value = true
  try {
    const res = await request.get('/blogs/media/netease/audio', {
      params: { songId: sid },
    })
    const data = res?.data
    if (res?.code === 200 && data?.playable && data?.audioUrl) {
      streamInfo.songId = sid
      streamInfo.audioUrl = data.audioUrl
      streamInfo.bitrateLabel = data.bitrateLabel || ''
      streamInfo.freeTrial = Boolean(data.freeTrial)
      useOutchainFallback.value = false
      fallbackNoticeKey.value = ''
    } else {
      streamInfo.songId = sid
      streamInfo.audioUrl = ''
      useOutchainFallback.value = true
      fallbackNoticeKey.value = 'blog.mediaCard.noticeVipFallback'
    }
  } catch {
    useOutchainFallback.value = true
    fallbackNoticeKey.value = 'blog.mediaCard.noticeTimeoutFallback'
  } finally {
    loadingAudio.value = false
    playerExpanded.value = true
  }
}

const togglePlayer = async () => {
  if (playerExpanded.value) {
    audioRef.value?.pause()
    autoplayPending.value = false
    isPlaying.value = false
    playerExpanded.value = false
    return
  }
  await ensureStreamAndPlay()
}

const handleCoverClick = async () => {
  if (!playerExpanded.value) {
    await ensureStreamAndPlay()
    return
  }
  togglePlayPause()
}

const togglePlayPause = () => {
  const el = audioRef.value
  if (!el) return
  if (el.paused) {
    syncAudioElementVolume()
    el.play().catch(() => {})
  } else {
    autoplayPending.value = false
    el.pause()
  }
}

const handleLoadedMetadata = () => {
  const el = audioRef.value
  if (!el) return
  duration.value = Number.isFinite(el.duration) ? el.duration : 0
  syncAudioElementVolume()
}

const handleCanPlay = () => {
  syncAudioElementVolume()
  if (autoplayPending.value) {
    autoplayPending.value = false
    audioRef.value?.play().catch(() => {})
  }
}

const handleTimeUpdate = () => {
  const el = audioRef.value
  if (!el || isSeeking.value) return
  currentTime.value = el.currentTime || 0
  if (!duration.value && Number.isFinite(el.duration)) {
    duration.value = el.duration
  }
}

const handleEnded = () => {
  isPlaying.value = false
  autoplayPending.value = false
}

const handleSeekInput = (e) => {
  isSeeking.value = true
  seekingTime.value = Number(e.target.value) || 0
}

const handleSeekCommit = (e) => {
  const targetTime = Number(e.target.value) || 0
  isSeeking.value = false
  currentTime.value = targetTime
  if (audioRef.value) {
    audioRef.value.currentTime = targetTime
  }
}

const handleVolumeInput = (e) => {
  const next = clampVolumePercent(e.target.value, 80)
  volumePercent.value = next
  if (next > 0) {
    lastNonZeroVolume.value = next
    isMuted.value = false
  } else {
    isMuted.value = true
  }
  try {
    localStorage.setItem(VOLUME_STORAGE_KEY, String(next))
  } catch {
    // 忽略受限环境存储异常
  }
  syncAudioElementVolume()
}

const toggleMute = () => {
  if (isMuted.value || volumePercent.value === 0) {
    isMuted.value = false
    if (volumePercent.value === 0) {
      volumePercent.value = lastNonZeroVolume.value || 80
    }
  } else {
    lastNonZeroVolume.value = volumePercent.value || 80
    isMuted.value = true
  }
  syncAudioElementVolume()
}

const switchToOutchain = () => {
  audioRef.value?.pause()
  isPlaying.value = false
  autoplayPending.value = false
  useOutchainFallback.value = true
}

const switchToCustomPlayer = async () => {
  useOutchainFallback.value = false
  await nextTick()
  syncAudioElementVolume()
}

const handleAudioError = () => {
  isPlaying.value = false
  autoplayPending.value = false
  useOutchainFallback.value = true
  fallbackNoticeKey.value = 'blog.mediaCard.noticeErrorFallback'
}
</script>

<style scoped>
.nb-music-card {
  container-type: inline-size;
  container-name: nbMusicCard;
  margin: 16px 0;
  border-radius: 16px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-alt-bg, #f6f9fe);
  padding: 14px 16px;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
  user-select: none;
}

html.dark .nb-music-card {
  background: rgba(16, 24, 41, 0.9);
  border-color: var(--table-border-color, #1e2c46);
}

.nb-music-card.is-selected {
  border-color: var(--el-color-primary);
  box-shadow: 0 0 0 2px rgba(var(--theme-rgb, 22, 119, 255), 0.2);
}

.nb-music-main {
  display: flex;
  align-items: center;
  gap: 14px;
}

.nb-music-disc {
  position: relative;
  width: 56px;
  height: 56px;
  border-radius: 12px;
  overflow: hidden;
  flex-shrink: 0;
  background: linear-gradient(135deg, #1f2937, #0f172a);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 14px rgba(15, 23, 42, 0.16);
  transition: box-shadow 0.2s ease, transform 0.2s ease;
}

.nb-music-disc.is-clickable {
  cursor: pointer;
}

.nb-music-disc.is-playing {
  box-shadow: 0 0 0 2px rgba(225, 29, 72, 0.55), 0 8px 18px rgba(225, 29, 72, 0.22);
}

.nb-cover-play-btn {
  position: absolute;
  inset: 0;
  margin: auto;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.48);
  background: rgba(15, 23, 42, 0.56);
  backdrop-filter: blur(4px);
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  opacity: 0.88;
  transition: transform 0.18s ease, background 0.18s ease, opacity 0.18s ease;
}

.nb-music-disc:hover .nb-cover-play-btn {
  opacity: 1;
  transform: scale(1.06);
  background: rgba(225, 29, 72, 0.92);
  border-color: transparent;
}

.nb-music-card.is-active-player .nb-cover-play-btn {
  opacity: 0;
}

.nb-music-card.is-active-player .nb-music-disc:hover .nb-cover-play-btn {
  opacity: 1;
}

.cover-play-svg {
  width: 13px;
  height: 13px;
  fill: currentColor;
}

.cover-play-svg.is-play {
  margin-left: 1px;
}

.nb-music-cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.nb-music-vinyl {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: radial-gradient(circle at center, #e11d48 0 24%, #111827 25% 100%);
  display: flex;
  align-items: center;
  justify-content: center;
}

.nb-music-disc.is-playing .nb-music-vinyl {
  animation: nb-spin 8s linear infinite;
}

.vinyl-hole {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #ffffff;
}

.vinyl-badge {
  position: absolute;
  right: 4px;
  bottom: 3px;
  font-size: 11px;
  font-weight: 700;
  color: #ffffff;
  background: rgba(225, 29, 72, 0.9);
  width: 18px;
  height: 18px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.nb-music-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.nb-music-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.nb-music-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 100%;
}

.nb-platform-pill.is-netease {
  font-size: 11px;
  font-weight: 600;
  padding: 1px 8px;
  border-radius: 999px;
  color: #e11d48;
  background: rgba(225, 29, 72, 0.1);
  border: 1px solid rgba(225, 29, 72, 0.25);
  white-space: nowrap;
}

.nb-music-sub {
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 6px;
  min-width: 0;
}

.nb-music-artist {
  min-width: 0;
  word-break: break-word;
}

.nb-music-id {
  white-space: nowrap;
  flex-shrink: 0;
}

.meta-dot {
  opacity: 0.5;
}

.nb-music-actions {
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
  white-space: nowrap;
}

.nb-origin-link:hover {
  text-decoration: underline;
}

.nb-music-player-wrap {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--table-border-color, #d3e1f4);
}

html.dark .nb-music-player-wrap {
  border-top-color: var(--table-border-color, #1e2c46);
}

.nb-hidden-audio {
  display: none;
}

.nb-official-player {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 9px 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--table-border-color, #d3e1f4);
}

html.dark .nb-official-player {
  background: rgba(15, 23, 42, 0.72);
  border-color: var(--table-border-color, #1e2c46);
}

.nb-player-main-btn {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  border: none;
  background: linear-gradient(135deg, #f43f5e, #e11d48);
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  cursor: pointer;
  box-shadow: 0 4px 12px rgba(225, 29, 72, 0.3);
  transition: transform 0.16s ease, box-shadow 0.16s ease;
}

.nb-player-main-btn:hover {
  transform: scale(1.06);
  box-shadow: 0 6px 14px rgba(225, 29, 72, 0.42);
}

.player-btn-svg {
  width: 14px;
  height: 14px;
  fill: currentColor;
}

.player-btn-svg.is-play {
  margin-left: 1px;
}

.nb-progress-box {
  flex: 1;
  min-width: 160px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.nb-time-text {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  flex-shrink: 0;
}

.nb-volume-box {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.nb-mute-btn {
  width: 26px;
  height: 26px;
  border-radius: 6px;
  border: none;
  background: transparent;
  color: var(--el-text-color-regular);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  cursor: pointer;
  transition: color 0.15s ease, background 0.15s ease;
}

.nb-mute-btn:hover {
  color: #e11d48;
  background: rgba(225, 29, 72, 0.1);
}

.volume-svg {
  width: 16px;
  height: 16px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.9;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.nb-range-slider {
  -webkit-appearance: none;
  appearance: none;
  height: 4px;
  border-radius: 999px;
  outline: none;
  cursor: pointer;
  background: linear-gradient(
    to right,
    #e11d48 0%,
    #e11d48 var(--pct, 0%),
    rgba(148, 163, 184, 0.3) var(--pct, 0%),
    rgba(148, 163, 184, 0.3) 100%
  );
  transition: height 0.14s ease;
}

.nb-range-slider.is-progress {
  flex: 1;
  min-width: 80px;
}

.nb-range-slider.is-volume {
  width: 74px;
}

.nb-range-slider:hover {
  height: 5px;
}

.nb-range-slider::-webkit-slider-thumb {
  -webkit-appearance: none;
  appearance: none;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #ffffff;
  border: 2px solid #e11d48;
  box-shadow: 0 1px 4px rgba(15, 23, 42, 0.3);
  cursor: pointer;
  transition: transform 0.14s ease;
}

.nb-range-slider::-webkit-slider-thumb:hover {
  transform: scale(1.18);
}

.nb-range-slider::-moz-range-thumb {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #ffffff;
  border: 2px solid #e11d48;
  box-shadow: 0 1px 4px rgba(15, 23, 42, 0.3);
  cursor: pointer;
}

.nb-volume-pct {
  min-width: 34px;
  text-align: right;
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.nb-audio-meta-row {
  margin-top: 6px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.nb-audio-meta-left {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.nb-quality-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 1px 8px;
  border-radius: 999px;
  color: #10b981;
  background: rgba(16, 185, 129, 0.12);
  border: 1px solid rgba(16, 185, 129, 0.3);
}

.nb-switch-player-btn {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--el-color-primary);
  cursor: pointer;
}

.nb-switch-player-btn:hover {
  text-decoration: underline;
}

.nb-player-footnote {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

@keyframes nb-spin {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

@container nbMusicCard (max-width: 460px) {
  .nb-music-card {
    padding: 12px 13px;
  }

  .nb-music-main {
    flex-wrap: wrap;
    align-items: center;
    gap: 10px 12px;
  }

  .nb-music-meta {
    flex: 1 1 calc(100% - 76px);
  }

  .nb-music-title {
    white-space: normal;
    line-height: 1.35;
  }

  .nb-music-actions {
    width: 100%;
    justify-content: flex-end;
    padding-top: 9px;
    border-top: 1px dashed rgba(148, 163, 184, 0.2);
  }

  .nb-official-player {
    flex-wrap: wrap;
    gap: 8px 10px;
    padding: 9px 10px;
  }

  .nb-progress-box {
    flex: 1 1 170px;
    min-width: 0;
  }
}
</style>
