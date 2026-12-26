<template>
  <div class="auth-media-bg" aria-hidden="true">
    <!-- 轻量首帧静态底图：优先瞬间渲染并在移动端及视频缓冲期间兜底 -->
    <img
      :src="loginBgPosterUrl"
      alt=""
      class="auth-bg-layer auth-bg-poster"
      decoding="async"
      fetchpriority="high"
      @load="scheduleVideoMount"
    />

    <!-- 仅在桌面端且静态首帧图稳定上屏后再挂载视频，就绪后平滑淡入循环播放 -->
    <video
      v-if="shouldRenderVideo"
      ref="bgVideoRef"
      class="auth-bg-layer auth-bg-video"
      :class="{ 'is-ready': isVideoReady }"
      :src="loginBgVideoUrl"
      autoplay
      loop
      muted
      playsinline
      preload="auto"
      disablePictureInPicture
      controlsList="nodownload"
      @canplaythrough="handleVideoReady"
      @playing="handleVideoReady"
    ></video>

    <div class="bg-overlay"></div>
    <ParticleBackground :isDark="isDark" :particleCount="particleCount" />
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import ParticleBackground from "@/components/ParticleBackground.vue";
import {
  AUTH_VIDEO_MIN_WIDTH,
  shouldMountAuthBackgroundVideo,
  useLoopingVideo
} from "@/composables/useLoopingVideo.js";
import loginBgPosterUrl from "@/assets/loginbg-poster.webp";
import loginBgVideoUrl from "@/assets/loginbg1080.mp4";

defineProps({
  isDark: {
    type: Boolean,
    default: false
  },
  particleCount: {
    type: Number,
    default: 55
  }
});

const bgVideoRef = ref(null);
const isDesktopViewport = ref(
  typeof window !== "undefined"
    ? shouldMountAuthBackgroundVideo({ width: window.innerWidth })
    : true
);
const canMountVideo = ref(false);
const isVideoReady = ref(false);

let desktopMedia = null;
let mountTimer = null;

useLoopingVideo(bgVideoRef);

const shouldRenderVideo = computed(() => isDesktopViewport.value && canMountVideo.value);

const scheduleVideoMount = () => {
  if (!isDesktopViewport.value || canMountVideo.value) return;
  clearTimeout(mountTimer);
  const trigger = () => {
    mountTimer = setTimeout(() => {
      if (isDesktopViewport.value) {
        canMountVideo.value = true;
      }
    }, 80);
  };
  if (typeof requestAnimationFrame === "function") {
    requestAnimationFrame(trigger);
  } else {
    trigger();
  }
};

const handleVideoReady = () => {
  isVideoReady.value = true;
};

const handleViewportChange = (event) => {
  const matches = Boolean(event?.matches);
  isDesktopViewport.value = matches;
  if (!matches) {
    isVideoReady.value = false;
    canMountVideo.value = false;
    clearTimeout(mountTimer);
  } else {
    scheduleVideoMount();
  }
};

onMounted(() => {
  if (typeof window !== "undefined" && typeof window.matchMedia === "function") {
    desktopMedia = window.matchMedia(`(min-width: ${AUTH_VIDEO_MIN_WIDTH}px)`);
    isDesktopViewport.value = desktopMedia.matches;
    desktopMedia.addEventListener("change", handleViewportChange);
  }
  // 兜底：若静态占位图命中强缓存未触发 @load，仍按顺序延后挂载桌面端背景视频
  if (isDesktopViewport.value) {
    scheduleVideoMount();
  }
});

onBeforeUnmount(() => {
  clearTimeout(mountTimer);
  desktopMedia?.removeEventListener("change", handleViewportChange);
});
</script>

<style scoped>
.auth-media-bg {
  position: fixed;
  inset: 0;
  z-index: -1;
  pointer-events: none;
  overflow: hidden;
  background: #070c17;
}

.auth-bg-layer {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transform: translateZ(0) scale(1.02);
  filter: blur(3px);
}

.auth-bg-poster {
  z-index: 0;
}

.auth-bg-video {
  z-index: 1;
  opacity: 0;
  will-change: opacity, transform;
  transition: opacity 0.68s cubic-bezier(0.22, 1, 0.36, 1);
}

.auth-bg-video.is-ready {
  opacity: 1;
}

.bg-overlay {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: radial-gradient(circle at 20% 50%, rgba(15, 23, 42, 0.55), rgba(15, 23, 42, 0.78));
  pointer-events: none;
}

@media (max-width: 767px) {
  .auth-bg-layer {
    filter: blur(2px);
    transform: none;
  }
}
</style>
