<template>
  <el-container class="antd-pro-layout">
    <!-- 全局动态流体极光与鼠标交互粒子背景（跟随主题色与明暗模式实时切换） -->
    <ParticleBackground :isDark="isDark" />

    <!-- 移动端左滑导航遮罩 -->
    <div
        v-if="isMobileViewport && showMobileNavDrawer"
        class="mobile-sider-backdrop"
        @click="showMobileNavDrawer = false"
    ></div>

    <!-- Ant Design Pro + Mica 云母毛玻璃侧边栏 Sider（<900px 自动转为左滑抽屉） -->
    <el-aside
        :width="isMobileViewport ? '272px' : (effectiveCollapsed ? '68px' : '236px')"
        class="antd-sider"
        :class="{
          'is-collapsed': effectiveCollapsed,
          'is-mobile-drawer': isMobileViewport,
          'is-mobile-open': isMobileViewport && showMobileNavDrawer
        }"
    >
      <div
          class="sider-logo"
          role="button"
          tabindex="0"
          :title="isMobileViewport ? t('nav.closeDrawer') : (effectiveCollapsed ? t('nav.expandSider') : t('nav.collapseSider'))"
          @click="toggleSiderCollapse"
          @keydown.enter.prevent="toggleSiderCollapse"
      >
        <div class="logo-badge">
          <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 200" class="logo-img xingjie-logo-svg" aria-label="Star Realm Logo">
            <path fill="currentColor" d="M 83 6 L 94 6 L 94 25.5 L 100 22 L 106 25.5 L 106 6 L 117 6 L 117 30 L 166 58 L 166 86 L 138 86 L 138 72 L 100 50 L 68.4 68.3 L 88 79.1 L 83.6 87.1 L 89.2 90.2 L 86 96 L 80.4 92.9 L 75.9 100.9 L 34 77.7 L 34 67.8 L 76.2 91.2 L 79.9 84.5 L 34 59.1 L 34 58 L 83 30 Z" />
            <path fill="currentColor" d="M 117 194 L 106 194 L 106 174.5 L 100 178 L 94 174.5 L 94 194 L 83 194 L 83 170 L 34 142 L 34 114 L 62 114 L 62 128 L 100 150 L 131.6 131.7 L 112 120.9 L 116.4 112.9 L 110.8 109.8 L 114 104 L 119.6 107.1 L 124.1 99.1 L 166 122.3 L 166 132.2 L 123.8 108.8 L 120.1 115.5 L 166 140.9 L 166 142 L 117 170 Z" />
            <g transform="translate(100, 100) rotate(29)">
              <path fill="currentColor" fill-rule="evenodd" d="M -7.4 -15.4 L 7.4 -15.4 L 15.4 -7.4 L 15.4 7.4 L 7.4 15.4 L -7.4 15.4 L -15.4 7.4 L -15.4 -7.4 Z M 0 -8.7 A 8.7 8.7 0 1 1 0 8.7 A 8.7 8.7 0 1 1 0 -8.7 Z" />
            </g>
          </svg>
        </div>
        <div class="logo-text-group" :class="{ 'is-collapsed': effectiveCollapsed }">
          <span class="logo-text">{{ t('common.brandName') }}</span>
          <span class="logo-sub">{{ t('common.brandSub') }}</span>
        </div>
      </div>

      <el-scrollbar class="sider-menu-scroll">
        <el-menu
            router
            :collapse="effectiveCollapsed"
            :collapse-transition="false"
            :default-active="activeMenuPath"
            :default-openeds="['1', '5']"
            class="antd-menu"
            @select="handleSiderMenuSelect"
        >
          <el-menu-item index="/main/home">
            <el-icon><House /></el-icon>
            <template #title>{{ t('nav.dashboardOverview') }}</template>
          </el-menu-item>

          <el-menu-item index="/main/site-analytics" v-if="data.user.perm >= 10">
            <el-icon><TrendCharts /></el-icon>
            <template #title>{{ t('nav.siteAnalytics') }}</template>
          </el-menu-item>

          <el-sub-menu index="1">
            <template #title>
              <el-icon><DataAnalysis /></el-icon>
              <span>{{ data.user.perm >= 10 ? t('nav.dataAudit') : t('nav.financeAnalysis') }}</span>
            </template>
            <el-menu-item index="/main/bill">
              {{ data.user.perm >= 10 ? t('nav.billAudit') : t('nav.billManage') }}
            </el-menu-item>
            <el-menu-item index="/main/charts" v-if="data.user.role === 'USER'">
              {{ t('nav.userCharts') }}
            </el-menu-item>
            <el-menu-item index="/main/AIAnalysis" v-if="false">
              {{ t('nav.aiAnalysis') }}
            </el-menu-item>
            <el-menu-item index="/main/plan">
              {{ data.user.perm >= 10 ? t('nav.planAudit') : t('nav.savingPlan') }}
            </el-menu-item>
            <el-menu-item index="/main/blog">
              {{ data.user.perm >= 10 ? t('nav.blogAudit') : t('nav.financeBlog') }}
            </el-menu-item>
          </el-sub-menu>

          <el-menu-item index="/main/black-room">
            <el-icon><Lock /></el-icon>
            <template #title>{{ t('nav.blackRoom') }}</template>
          </el-menu-item>

          <el-menu-item index="/main/exile-logs">
            <el-icon><Tickets /></el-icon>
            <template #title>{{ t('nav.exileLogs') }}</template>
          </el-menu-item>

          <el-sub-menu index="3" v-if="data.user.perm >= 10">
            <template #title>
              <el-icon><User /></el-icon>
              <span>{{ t('nav.userAndPerm') }}</span>
            </template>
            <el-menu-item index="/main/user">{{ t('nav.userManage') }}</el-menu-item>
            <el-menu-item index="/main/admin" v-if="data.user.perm === 15">{{ t('nav.adminManage') }}</el-menu-item>
          </el-sub-menu>

          <el-sub-menu index="4" v-if="data.user.perm >= 10">
            <template #title>
              <el-icon><MessageBox /></el-icon>
              <span>{{ t('nav.platformConfig') }}</span>
            </template>
            <el-menu-item index="/main/siteConfig">{{ t('nav.sitePublicConfig') }}</el-menu-item>
            <el-menu-item index="/main/notice">{{ t('nav.systemNotice') }}</el-menu-item>
            <el-menu-item index="/main/detail">{{ t('nav.accountAssets') }}</el-menu-item>
            <el-menu-item index="/main/category">{{ t('nav.categoryDict') }}</el-menu-item>
          </el-sub-menu>

          <el-sub-menu index="5">
            <template #title>
              <el-icon><Setting /></el-icon>
              <span>{{ t('nav.personalAndSecurity') }}</span>
            </template>
            <el-menu-item index="/main/stats">{{ t('nav.personalCenter') }}</el-menu-item>
            <el-menu-item index="/main/sessions">{{ t('nav.loginDevices') }}</el-menu-item>
          </el-sub-menu>
        </el-menu>
      </el-scrollbar>

      <!-- 侧边栏底部实时数字时钟（时:分:秒 + 日期小字） -->
      <div class="sider-clock-card" :class="{ 'is-collapsed': effectiveCollapsed }">
        <div class="clock-time num-font">{{ effectiveCollapsed ? (clockTimeShort || '00:00') : (clockTimeFull || '00:00:00') }}</div>
        <div class="clock-date num-font" :class="{ 'is-collapsed': effectiveCollapsed }">{{ clockDateSub }}</div>
      </div>

      <!-- 左下角用户资料卡与悬浮上方菜单 -->
      <div class="sider-user-footer" :class="{ 'is-collapsed': effectiveCollapsed }">
        <el-popover
            v-model:visible="userMenuVisible"
            placement="top-start"
            :width="228"
            :offset="10"
            trigger="click"
            popper-class="sider-user-popover"
        >
          <template #reference>
            <button
                type="button"
                class="sider-user-card"
                :class="{ 'is-collapsed': effectiveCollapsed, 'is-open': userMenuVisible }"
                :title="effectiveCollapsed ? `${data.user.nickname || data.user.username} · ${userRoleLabel}` : ''"
            >
              <div class="avatar-shimmer-ring" :class="avatarRingClass">
                <el-avatar
                    :size="30"
                    :src="data.user.avatar || avatarFallback"
                    class="user-avatar-inner"
                >
                  <img v-if="data.user.avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('auth.avatarLoadFail')" class="sr-img-fallback" />
                </el-avatar>
              </div>
              <div class="sider-user-meta" :class="{ 'is-collapsed': effectiveCollapsed }">
                <span class="user-name" :class="userNameClass">{{ data.user.nickname || data.user.username }}</span>
                <span class="user-role-badge" :class="userRoleBadgeClass">{{ userRoleLabel }}</span>
              </div>
              <el-icon class="sider-user-chevron" :class="{ 'is-collapsed': effectiveCollapsed, 'is-open': userMenuVisible }">
                <ArrowUp />
              </el-icon>
            </button>
          </template>

          <div class="sider-user-menu-panel">
            <div class="user-menu-header">
              <div class="avatar-shimmer-ring is-menu-lg" :class="avatarRingClass">
                <el-avatar
                    :size="38"
                    :src="data.user.avatar || avatarFallback"
                    class="user-avatar-inner"
                >
                  <img v-if="data.user.avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('auth.avatarLoadFail')" class="sr-img-fallback" />
                </el-avatar>
              </div>
              <div class="user-menu-identity">
                <div class="user-menu-nickname" :class="userNameClass">{{ data.user.nickname || data.user.username }}</div>
                <div v-if="data.user.username" class="user-menu-username">@{{ data.user.username }}</div>
                <span class="user-menu-role-tag" :class="userRoleBadgeClass">{{ userRoleLabel }}</span>
              </div>
            </div>
            <div class="user-menu-divider"></div>
            <div class="user-menu-actions">
              <button type="button" class="user-menu-item" @click="goPersonalCenter">
                <el-icon><Setting /></el-icon>
                <span>{{ t('nav.personalAndSecurity') }}</span>
              </button>
              <button type="button" class="user-menu-item is-danger" @click="handleLogoutFromMenu">
                <el-icon><SwitchButton /></el-icon>
                <span>{{ t('nav.logout') }}</span>
              </button>
            </div>
          </div>
        </el-popover>
      </div>
    </el-aside>

    <!-- 右侧主容器 -->
    <el-container class="antd-main-container">
      <!-- 云母半透明顶栏 Header -->
      <el-header class="antd-header">
        <div class="header-left">
          <button
              v-if="isMobileViewport"
              type="button"
              class="header-icon-btn mobile-menu-btn"
              :title="t('nav.openMenuAria')"
              :aria-label="t('nav.openMenuAria')"
              @click="openMobileNavDrawer"
          >
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <line x1="4" y1="7" x2="20" y2="7" />
              <line x1="4" y1="12" x2="20" y2="12" />
              <line x1="4" y1="17" x2="20" y2="17" />
            </svg>
          </button>
          <el-breadcrumb separator="/" class="antd-breadcrumb">
            <el-breadcrumb-item
                v-for="(item, idx) in breadcrumbItems"
                :key="`${idx}-${item.label}`"
                :to="idx < breadcrumbItems.length - 1 ? item.to : undefined"
            >
              <span
                  class="breadcrumb-node-text"
                  :class="{
                    'is-current': idx === breadcrumbItems.length - 1,
                    'is-link': idx < breadcrumbItems.length - 1 && Boolean(item.to)
                  }"
                  :title="item.label"
              >
                {{ item.label }}
              </span>
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <!-- 汇率 & AI 助手侧边抽屉入口（大屏展示文字，中小屏仅保留图标） -->
          <el-button
              class="exchange-pill-btn"
              :title="t('nav.exchangeAssistant')"
              @click="toggleRightAside"
          >
            <el-icon :size="16"><Coin /></el-icon>
            <span class="exchange-btn-label">{{ t('nav.exchangeAssistant') }}</span>
          </el-button>

          <!-- 个人消息通知铃铛弹出窗 -->
          <el-popover
              v-model:visible="notifPopoverVisible"
              placement="bottom-end"
              :width="isMobileViewport ? 304 : 350"
              trigger="click"
              popper-class="notif-popover"
              @show="fetchNotificationSummary"
          >
            <template #reference>
              <button type="button" class="header-icon-btn notif-bell-btn" :title="t('nav.notificationsTitle')">
                <el-icon :size="18"><Bell /></el-icon>
                <span v-if="unreadNotifCount > 0" class="notif-badge num-font">
                  {{ unreadNotifCount > 99 ? '99+' : unreadNotifCount }}
                </span>
              </button>
            </template>

            <div class="notif-panel">
              <div class="notif-panel-head">
                <span class="notif-panel-title">{{ t('nav.unreadNotifsTitle') }}<span v-if="unreadNotifCount > 0" class="notif-unread-label"> ({{ t('nav.unreadLabel', { count: unreadNotifCount }) }})</span></span>
                <button
                    v-if="unreadNotifCount > 0"
                    type="button"
                    class="notif-mark-all-btn"
                    @click="handleMarkAllNotifsRead"
                >
                  {{ t('nav.markAllRead') }}
                </button>
              </div>

              <div v-if="recentNotifs.length" class="notif-panel-list">
                <div
                    v-for="item in recentNotifs"
                    :key="item.id"
                    class="notif-panel-item"
                    :class="{ 'is-unread': item.isRead !== 1 }"
                    @click="handleClickNotifItem(item)"
                >
                  <div class="notif-item-row">
                    <span v-if="item.isRead !== 1" class="notif-item-dot"></span>
                    <span class="notif-item-title">{{ item.title }}</span>
                  </div>
                  <div v-if="item.reason" class="notif-item-reason">{{ t('nav.reasonPrefix') }}{{ item.reason }}</div>
                  <div v-else-if="item.content" class="notif-item-content">{{ item.content }}</div>
                  <div class="notif-item-time num-font">{{ formatNotifTime(item.createTime) }}</div>
                </div>
              </div>
              <div v-else class="notif-panel-empty">{{ t('nav.noNewNotifs') }}</div>

              <div class="notif-panel-foot">
                <button type="button" class="notif-view-all-btn" @click="goAllNotifications">
                  {{ t('nav.viewAllNotifs') }}
                </button>
              </div>
            </div>
          </el-popover>

          <!-- 语言切换国旗弹窗（紧邻主题调色盘） -->
          <LanguageSwitcher variant="header" :show-region-shortcut="true" />

          <!-- 主题调色盘弹出选择器（极客蓝 / 青翠绿 / 紫罗兰 / 蛋黄琥珀） -->
          <el-popover
              placement="bottom-end"
              :width="248"
              trigger="click"
              popper-class="palette-popover"
          >
            <template #reference>
              <button type="button" class="header-icon-btn palette-trigger" :title="t('nav.themeBtnTitle')">
                <!-- Ant Design BgColors 风格矢量调色盘图标 -->
                <svg viewBox="0 0 1024 1024" width="18" height="18" fill="currentColor">
                  <path d="M512 64C264.6 64 64 250.6 64 480.8c0 126.3 61.1 241.6 164.6 318.2 35.8 26.5 85.4 7.8 97.4-34.8 8.3-29.4 35.2-49.8 65.8-49.8h54.4c151 0 273.6-114.2 273.6-255 0-38.4 31.1-69.5 69.5-69.5h81.1c52.8 0 89.6-52.2 71.9-101.9C885.8 140.4 712.9 64 512 64zm-224 384a48 48 0 1 1 0-96 48 48 0 0 1 0 96zm128-128a48 48 0 1 1 0-96 48 48 0 0 1 0 96zm192 0a48 48 0 1 1 0-96 48 48 0 0 1 0 96zm128 128a48 48 0 1 1 0-96 48 48 0 0 1 0 96z" />
                </svg>
                <span class="active-color-dot"></span>
              </button>
            </template>

            <div class="palette-panel">
              <div class="palette-head">
                <span class="palette-title">{{ t('nav.themePanelTitle') }}</span>
                <span class="palette-sub">{{ t('nav.themePanelSub') }}</span>
              </div>
              <div class="palette-list">
                <div
                    v-for="item in presets"
                    :key="item.key"
                    class="palette-option"
                    :class="{ active: activeThemeKey === item.key }"
                    @click="selectAccentTheme(item.key, $event)"
                >
                  <span class="swatch-circle" :style="{ background: `linear-gradient(135deg, ${item.primary}, ${item.secondary})` }"></span>
                  <div class="swatch-meta">
                    <span class="swatch-name">{{ t(`theme.presets.${item.key}.name`) }}</span>
                    <span class="swatch-desc">{{ t(`theme.presets.${item.key}.desc`) }}</span>
                  </div>
                  <el-icon v-if="activeThemeKey === item.key" class="swatch-check"><Check /></el-icon>
                </div>
              </div>
            </div>
          </el-popover>

          <!-- 明暗主题切换按钮 -->
          <button
              type="button"
              class="header-icon-btn spotlight-theme-btn"
              :title="isDark ? t('nav.switchLight') : t('nav.switchDark')"
              @click="handleSpotlightThemeToggle($event)"
          >
            <Transition name="icon-spin" mode="out-in">
              <el-icon v-if="isDark" key="moon" :size="17" class="moon-icon"><Moon /></el-icon>
              <el-icon v-else key="sun" :size="18" class="sun-icon"><Sunny /></el-icon>
            </Transition>
          </button>
        </div>
      </el-header>

      <!-- 内容区：带丝滑路由过渡动画、慢分包骨架屏缓冲与抽屉式汇率面板 -->
      <el-container class="antd-content-body">
        <el-main ref="pageViewRef" class="antd-page-view" :class="{ 'is-scroll-locked': isPageScrollLocked }">
          <PageSkeleton
              v-if="routeSkeletonState.visible"
              :variant="routeSkeletonState.variant"
          />
          <RouterView v-else v-slot="{ Component, route: viewRoute }">
            <Transition name="page-slide-blur" mode="out-in">
              <div :key="viewRoute.fullPath" class="page-transition-shell">
                <component :is="Component" @updateUser="updateUser" :isDark="isDark" />
              </div>
            </Transition>
          </RouterView>
        </el-main>

        <el-drawer
            v-model="showExchangeDrawer"
            :title="t('nav.exchangeAssistant')"
            direction="rtl"
            :size="isMobileViewport ? '100%' : '430px'"
            class="assistant-drawer"
        >
          <Exchange />
        </el-drawer>
      </el-container>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed, reactive, watch, onMounted, onBeforeUnmount, nextTick } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute, useRouter } from "vue-router";
import {
  ArrowUp,
  Bell,
  Check,
  Coin,
  DataAnalysis,
  House,
  Lock,
  MessageBox,
  Moon,
  Setting,
  Sunny,
  SwitchButton,
  Tickets,
  TrendCharts,
  User
} from "@element-plus/icons-vue";
import { useDark } from "@vueuse/core";
import dayjs from "dayjs";
import Exchange from "@/views/Exchange.vue";
import ParticleBackground from "@/components/ParticleBackground.vue";
import PageSkeleton from "@/components/PageSkeleton.vue";
import LanguageSwitcher from "@/components/LanguageSwitcher.vue";
import avatarFallback from "@/assets/avatar.jpg";
import { IMAGE_FALLBACK_SRC } from "@/utils/imageFallback.js";
import { routeSkeletonState } from "@/utils/skeletonBuffer.js";
import request from "@/utils/request.js";
import { useThemePalette } from "@/utils/theme.js";
import { getStoredLoginUser } from "@/utils/auth.js";
import { currentLocaleRef, hydrateLocalePrefsAfterLogin, localePrefsRef } from "@/i18n/index.js";
import { formatLocalizedDate } from "@/utils/localePrefs.js";
import { translateWeekday } from "@/i18n/enums.js";
import {
  breadcrumbState,
  buildBreadcrumbs,
  buildDocumentTitle,
  resolveBreadcrumbKey,
  resolveCachedEntityTitle
} from "@/utils/breadcrumb.js";
import { useAuthTransition } from "@/composables/useAuthTransition.js";

const { t } = useI18n();

const NARROW_SIDER_BREAKPOINT = 1100;
const MOBILE_DRAWER_BREAKPOINT = 900;
const narrowMedia =
  typeof window !== "undefined" && typeof window.matchMedia === "function"
    ? window.matchMedia(`(max-width: ${NARROW_SIDER_BREAKPOINT - 1}px)`)
    : null;
const mobileMedia =
  typeof window !== "undefined" && typeof window.matchMedia === "function"
    ? window.matchMedia(`(max-width: ${MOBILE_DRAWER_BREAKPOINT - 1}px)`)
    : null;
// 记录宽屏下用户的手动折叠选择，跨过窄屏断点回宽屏时自动恢复
let manualCollapsedInWide = false;

const route = useRoute();
const router = useRouter();
const isDark = useDark();
const isCollapsed = ref(Boolean(narrowMedia?.matches));
const isMobileViewport = ref(Boolean(mobileMedia?.matches));
const showMobileNavDrawer = ref(false);
const showExchangeDrawer = ref(false);
const userMenuVisible = ref(false);
const notifPopoverVisible = ref(false);
const unreadNotifCount = ref(0);
const recentNotifs = ref([]);
const pageViewRef = ref(null);
let notifTimer = null;

const effectiveCollapsed = computed(() => (isMobileViewport.value ? false : isCollapsed.value));
const isPageScrollLocked = computed(() => Boolean(route.meta?.lockPageScroll));

const activeMenuPath = computed(() => {
  if (route.path.startsWith("/main/blog")) return "/main/blog";
  if (route.path.startsWith("/main/planDetail")) return "/main/plan";
  return route.path;
});

/**
 * 路由切换后归零主内容容器滚动偏移并自动收起移动抽屉，避免遮挡目标页面。
 */
watch(
  () => route.fullPath,
  () => {
    showMobileNavDrawer.value = false;
    userMenuVisible.value = false;
    nextTick(() => {
      const el = pageViewRef.value?.$el || pageViewRef.value;
      if (el) {
        el.scrollTop = 0;
      }
    });
  }
);

const { presets, activeThemeKey, applyThemePalette } = useThemePalette();
const { logoutWithSplash } = useAuthTransition();

const data = reactive({
  user: getStoredLoginUser()
});

if (!data.user || !data.user.id) {
  router.replace("/login");
}

const breadcrumbItems = computed(() => {
  const currentKey = resolveBreadcrumbKey(route);
  const matched = breadcrumbState.key === currentKey;
  const dynamicTitle = matched && breadcrumbState.title
    ? breadcrumbState.title
    : resolveCachedEntityTitle(route);
  return buildBreadcrumbs({
    name: String(route.name || ""),
    path: route.path,
    params: route.params,
    query: route.query,
    metaTitle: route.meta?.title || "",
    isAdmin: Number(data.user?.perm || 0) >= 10,
    dynamicTitle,
    previewReturnPath: matched ? breadcrumbState.previewReturnPath : "",
    locale: currentLocaleRef.value
  });
});

watch(
  [breadcrumbItems, currentLocaleRef],
  ([items]) => {
    if (typeof document !== "undefined") {
      document.title = buildDocumentTitle(items, route.meta?.title || t("routes.appName"), currentLocaleRef.value);
    }
  },
  { immediate: true }
);

const userRoleLabel = computed(() => {
  const perm = data.user?.perm || 0;
  if (perm === 15) return t("nav.superAdminRole");
  if (perm >= 10) return t("nav.adminRole");
  return t("nav.userRole");
});

const avatarRingClass = computed(() => {
  const perm = data.user?.perm || 0;
  if (perm === 15) return "ring-super-admin";
  if (perm >= 10) return "ring-admin";
  return "ring-user";
});

const userNameClass = computed(() => {
  const perm = data.user?.perm || 0;
  if (perm === 15) return "name-super-admin";
  if (perm >= 10) return "name-admin";
  return "";
});

const userRoleBadgeClass = computed(() => {
  const perm = data.user?.perm || 0;
  if (perm === 15) return "is-super-admin";
  if (perm >= 10) return "is-admin";
  return "is-user";
});

// 从触发按钮中心向全屏扩散的圆形主题过渡动画（采用百分比坐标避免高分屏 DPR 下像素偏移）
const runSpotlightTransition = (event, stateMutator) => {
  const vw = Math.max(1, document.documentElement.clientWidth || window.innerWidth);
  const vh = Math.max(1, document.documentElement.clientHeight || window.innerHeight);
  const rect = event?.currentTarget?.getBoundingClientRect?.();
  const hasPointer = event && Number.isFinite(event.clientX) && Number.isFinite(event.clientY) && (event.clientX > 0 || event.clientY > 0);
  const x = hasPointer ? event.clientX : (rect ? rect.left + rect.width / 2 : vw - 44);
  const y = hasPointer ? event.clientY : (rect ? rect.top + rect.height / 2 : 32);
  const endRadius = Math.ceil(Math.hypot(Math.max(x, vw - x), Math.max(y, vh - y))) + 4;
  const refLength = Math.hypot(vw, vh) / Math.SQRT2 || 1;
  const xPct = Number(((x / vw) * 100).toFixed(4));
  const yPct = Number(((y / vh) * 100).toFixed(4));
  const endRadiusPct = Number(((endRadius / refLength) * 100).toFixed(3));

  if (!document.startViewTransition) {
    stateMutator();
    return;
  }

  document.documentElement.classList.add("sr-theme-switching");
  const transition = document.startViewTransition(async () => {
    stateMutator();
    await nextTick();
  });
  transition.ready
    .then(() => {
      document.documentElement.animate(
        {
          clipPath: [
            `circle(0% at ${xPct}% ${yPct}%)`,
            `circle(${endRadiusPct}% at ${xPct}% ${yPct}%)`
          ]
        },
        {
          duration: 500,
          easing: "cubic-bezier(0.22, 1, 0.36, 1)",
          pseudoElement: "::view-transition-new(root)"
        }
      );
    })
    .catch(() => {});
  transition.finished.finally(() => {
    document.documentElement.classList.remove("sr-theme-switching");
  });
};

const handleSpotlightThemeToggle = (event) => {
  runSpotlightTransition(event, () => {
    isDark.value = !isDark.value;
    applyThemePalette(activeThemeKey.value, isDark.value);
  });
};

const selectAccentTheme = (themeKey, event) => {
  if (themeKey === activeThemeKey.value) return;
  runSpotlightTransition(event, () => {
    applyThemePalette(themeKey, isDark.value);
  });
};

const toggleSiderCollapse = () => {
  if (isMobileViewport.value) {
    showMobileNavDrawer.value = false;
    return;
  }
  isCollapsed.value = !isCollapsed.value;
  if (!narrowMedia?.matches) {
    manualCollapsedInWide = isCollapsed.value;
  }
};

const handleNarrowScreenChange = (event) => {
  isCollapsed.value = event.matches ? true : manualCollapsedInWide;
};

const handleMobileScreenChange = (event) => {
  isMobileViewport.value = event.matches;
  if (!event.matches) {
    showMobileNavDrawer.value = false;
  }
};

const openMobileNavDrawer = () => {
  showMobileNavDrawer.value = true;
};

const handleSiderMenuSelect = () => {
  if (isMobileViewport.value) {
    showMobileNavDrawer.value = false;
  }
};

const toggleRightAside = () => {
  showExchangeDrawer.value = !showExchangeDrawer.value;
};

const logout = () => {
  logoutWithSplash();
};

const goPersonalCenter = () => {
  userMenuVisible.value = false;
  showMobileNavDrawer.value = false;
  router.push("/main/stats");
};

const handleLogoutFromMenu = () => {
  userMenuVisible.value = false;
  showMobileNavDrawer.value = false;
  logout();
};

const updateUser = () => {
  data.user = getStoredLoginUser();
  fetchNotificationSummary();
};

const fetchNotificationSummary = () => {
  if (!data.user || !data.user.token || data.user.needChangePwd === 1) return;
  request.get("/notifications/summary").then((res) => {
    if (res && res.code === 200 && res.data) {
      unreadNotifCount.value = res.data.unreadCount || 0;
      recentNotifs.value = Array.isArray(res.data.recent) ? res.data.recent : [];
    }
  }).catch(() => {});
};

const formatNotifTime = (val) => (val ? dayjs(val).format("MM-DD HH:mm") : "");

const handleMarkAllNotifsRead = async () => {
  const res = await request.put("/notifications/read-all");
  if (res && res.code === 200) {
    unreadNotifCount.value = 0;
    recentNotifs.value = recentNotifs.value.map((n) => ({ ...n, isRead: 1 }));
    window.dispatchEvent(new CustomEvent("sr-notifications-refresh"));
  }
};

const handleClickNotifItem = async (item) => {
  if (item && item.id && item.isRead !== 1) {
    await request.put(`/notifications/${item.id}/read`).catch(() => {});
    item.isRead = 1;
    unreadNotifCount.value = Math.max(0, unreadNotifCount.value - 1);
  }
  notifPopoverVisible.value = false;
  if (item?.action === "HIDE" || item?.action === "REPUBLISH") {
    router.push("/main/black-room");
  } else if (item?.action === "DELETE" || item?.action === "BATCH_DELETE" || item?.action === "ROLLBACK") {
    router.push("/main/exile-logs");
  } else if (item?.module === "BILL") {
    router.push("/main/bill");
  } else {
    router.push("/main/notifications");
  }
};

const goAllNotifications = () => {
  notifPopoverVisible.value = false;
  router.push("/main/notifications");
};

// 侧边导航底部实时数字时钟（setup 阶段立即初始化，保证首帧即渲染时间与日期）
const pad2 = (n) => String(n).padStart(2, "0");
const weekShort = ["周日", "周一", "周二", "周三", "周四", "周五", "周六"];

const formatClockNow = () => {
  const d = new Date();
  const hh = pad2(d.getHours());
  const mm = pad2(d.getMinutes());
  const ss = pad2(d.getSeconds());
  const datePart = formatLocalizedDate(d, localePrefsRef.value);
  const weekPart = translateWeekday(weekShort[d.getDay()], currentLocaleRef.value);
  return {
    full: `${hh}:${mm}:${ss}`,
    short: `${hh}:${mm}`,
    date: `${datePart} · ${weekPart}`
  };
};

const initialClock = formatClockNow();
const clockTimeFull = ref(initialClock.full);
const clockTimeShort = ref(initialClock.short);
const clockDateSub = ref(initialClock.date);
let clockTimer = null;

const updateClock = () => {
  const next = formatClockNow();
  clockTimeFull.value = next.full;
  clockTimeShort.value = next.short;
  clockDateSub.value = next.date;
};

watch(localePrefsRef, () => {
  updateClock();
}, { deep: true });

applyThemePalette(activeThemeKey.value, isDark.value);

onMounted(() => {
  applyThemePalette(activeThemeKey.value, isDark.value);
  updateClock();
  if (data.user?.token) {
    hydrateLocalePrefsAfterLogin(request);
  }
  clockTimer = setInterval(updateClock, 1000);
  fetchNotificationSummary();
  notifTimer = setInterval(fetchNotificationSummary, 30000);
  window.addEventListener("sr-notifications-refresh", fetchNotificationSummary);
  narrowMedia?.addEventListener("change", handleNarrowScreenChange);
  mobileMedia?.addEventListener("change", handleMobileScreenChange);
});

onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer);
  if (notifTimer) clearInterval(notifTimer);
  window.removeEventListener("sr-notifications-refresh", fetchNotificationSummary);
  narrowMedia?.removeEventListener("change", handleNarrowScreenChange);
  mobileMedia?.removeEventListener("change", handleMobileScreenChange);
});
</script>

<style scoped>
.antd-pro-layout {
  position: relative;
  height: 100dvh;
  width: 100%;
  overflow: hidden;
  background: var(--antd-layout-bg);
  transition: background 0.45s cubic-bezier(0.22, 1, 0.36, 1);
}

html.dark .antd-pro-layout {
  --antd-layout-bg: radial-gradient(120% 100% at 15% 0%, rgba(var(--theme-rgb), 0.16) 0%, transparent 55%),
                    radial-gradient(100% 90% at 90% 100%, rgba(var(--theme-rgb), 0.12) 0%, transparent 50%),
                    var(--theme-bg-dark, #080e1c);
  --antd-sider-bg: var(--table-row-bg, #0c1322);
  --antd-header-bg: var(--table-row-bg, #0c1322);
  --antd-border-color: var(--table-border-color, #1e2c46);
  --antd-menu-active-bg: var(--table-hover-bg, #18243c);
}

html:not(.dark) .antd-pro-layout {
  --antd-layout-bg: radial-gradient(120% 100% at 15% 0%, rgba(var(--theme-rgb), 0.14) 0%, transparent 55%),
                    radial-gradient(100% 90% at 90% 100%, rgba(var(--theme-rgb), 0.10) 0%, transparent 50%),
                    var(--theme-bg-light, #eaf2ff);
  --antd-sider-bg: var(--table-row-bg, #f6f9fe);
  --antd-header-bg: var(--table-row-bg, #f6f9fe);
  --antd-border-color: var(--table-border-color, #d3e1f4);
  --antd-menu-active-bg: var(--table-hover-bg, #dbe8fa);
}

/* Sider 云母材质样式 */
.antd-sider {
  position: relative;
  z-index: 20;
  background: var(--antd-sider-bg);
  backdrop-filter: blur(22px) saturate(180%);
  -webkit-backdrop-filter: blur(22px) saturate(180%);
  border-right: 1px solid var(--antd-border-color);
  display: flex;
  flex-direction: column;
  transition: width 0.28s cubic-bezier(0.22, 1, 0.36, 1);
  box-shadow: 4px 0 24px -4px rgba(15, 23, 42, 0.04);
  user-select: none;
}

.sider-logo {
  height: calc(64px * var(--app-font-scale, 1));
  padding: 0 16px;
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
  border-bottom: 1px solid var(--antd-border-color);
  overflow: hidden;
  white-space: nowrap;
  transition: padding 0.32s cubic-bezier(0.22, 1, 0.36, 1), gap 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.antd-sider.is-collapsed .sider-logo {
  padding: 0;
  gap: 0;
  justify-content: center;
}

.logo-badge {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.16), rgba(var(--theme-rgb), 0.06));
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: transform 0.3s ease;
}

.sider-logo:hover .logo-badge {
  transform: rotate(-6deg) scale(1.06);
}

.logo-img {
  width: 26px;
  height: 26px;
  object-fit: contain;
}

.xingjie-logo-svg {
  color: #111827;
  transition: color 0.28s ease;
}

html.dark .xingjie-logo-svg {
  color: #f8fafc;
}

.logo-text-group {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  min-width: 0;
  max-width: 150px;
  opacity: 1;
  transform: translateX(0);
  overflow: hidden;
  white-space: nowrap;
  transition: opacity 0.2s ease, max-width 0.32s cubic-bezier(0.22, 1, 0.36, 1), transform 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}

.logo-text-group.is-collapsed {
  max-width: 0;
  opacity: 0;
  transform: translateX(-8px);
  pointer-events: none;
}

.logo-text {
  font-size: 17px;
  font-weight: 700;
  background: linear-gradient(135deg, var(--theme-primary), var(--theme-secondary));
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  letter-spacing: 0.4px;
}

.logo-sub {
  font-size: 10px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  letter-spacing: 0.6px;
  text-transform: uppercase;
}

.sider-menu-scroll {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.antd-menu {
  border-right: none !important;
  padding: 10px;
  background-color: transparent !important;
  transition: padding 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.antd-sider.is-collapsed .antd-menu {
  padding: 10px 8px;
  width: 100% !important;
}

/* 胶囊式流光菜单项 */
:deep(.el-menu-item),
:deep(.el-sub-menu__title) {
  height: 42px !important;
  line-height: 42px !important;
  margin: 4px 0 !important;
  border-radius: 10px !important;
  font-size: 14px;
  font-weight: 500;
  overflow: hidden;
  white-space: nowrap;
  transition: background-color 0.22s ease, color 0.22s ease, padding 0.3s cubic-bezier(0.22, 1, 0.36, 1), transform 0.22s cubic-bezier(0.22, 1, 0.36, 1);
}

:deep(.el-sub-menu .el-menu-item) {
  height: 38px !important;
  line-height: 38px !important;
  padding-left: 44px !important;
}

:deep(.el-menu-item:hover),
:deep(.el-sub-menu__title:hover) {
  background-color: rgba(var(--theme-rgb), 0.08) !important;
  transform: translateX(3px);
}

.antd-sider.is-collapsed :deep(.el-menu--collapse) {
  width: 100% !important;
}

.antd-sider.is-collapsed :deep(.el-menu-item),
.antd-sider.is-collapsed :deep(.el-sub-menu__title),
.antd-sider.is-collapsed :deep(.el-menu-tooltip__trigger) {
  width: 100% !important;
  padding: 0 !important;
  display: flex !important;
  align-items: center !important;
  justify-content: center !important;
}

.antd-sider.is-collapsed :deep(.el-menu-item .el-icon),
.antd-sider.is-collapsed :deep(.el-sub-menu__title .el-icon) {
  margin-right: 0 !important;
  margin-left: 0 !important;
}

.antd-sider.is-collapsed :deep(.el-sub-menu__icon-arrow) {
  display: none !important;
}

.antd-sider.is-collapsed :deep(.el-menu-item:hover),
.antd-sider.is-collapsed :deep(.el-sub-menu__title:hover) {
  transform: none;
}

:deep(.el-menu-item.is-active) {
  background: var(--antd-menu-active-bg) !important;
  color: var(--el-color-primary) !important;
  font-weight: 600;
  box-shadow: inset 3px 0 0 var(--el-color-primary);
}

.antd-sider.is-collapsed :deep(.el-menu-item.is-active),
.antd-sider.is-collapsed :deep(.el-sub-menu.is-active > .el-sub-menu__title) {
  box-shadow: none;
}

.sider-clock-card {
  flex-shrink: 0;
  margin: 6px 12px 10px 12px;
  padding: 10px 12px;
  min-height: 54px;
  border-radius: 10px;
  background-color: var(--table-head-bg, #e4eefb);
  border: 1px solid var(--table-border-color, #d3e1f4);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  overflow: hidden;
  transition: margin 0.32s cubic-bezier(0.22, 1, 0.36, 1), padding 0.32s cubic-bezier(0.22, 1, 0.36, 1), min-height 0.32s cubic-bezier(0.22, 1, 0.36, 1), height 0.32s cubic-bezier(0.22, 1, 0.36, 1), border-radius 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.sider-clock-card.is-collapsed {
  margin: 6px 8px 8px 8px;
  padding: 4px 6px;
  height: 34px;
  min-height: 34px;
  border-radius: 9px;
}

.clock-time {
  display: block;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.06em;
  line-height: 1.3;
  color: var(--theme-primary, #1677ff) !important;
  -webkit-text-fill-color: var(--theme-primary, #1677ff) !important;
  transition: font-size 0.25s ease;
}

html.dark .clock-time {
  color: #f8fafc !important;
  -webkit-text-fill-color: #f8fafc !important;
}

.sider-clock-card.is-collapsed .clock-time {
  font-size: 12px;
  letter-spacing: 0;
}

.clock-date {
  display: block;
  margin-top: 3px;
  max-height: 24px;
  opacity: 1;
  font-size: 11.5px;
  font-weight: 500;
  color: var(--el-text-color-regular, #475569) !important;
  -webkit-text-fill-color: var(--el-text-color-regular, #475569) !important;
  letter-spacing: 0.02em;
  white-space: nowrap;
  overflow: hidden;
  transition: opacity 0.2s ease, max-height 0.28s ease, margin-top 0.28s ease;
}

.clock-date.is-collapsed {
  max-height: 0;
  opacity: 0;
  margin-top: 0;
}

html.dark .clock-date {
  color: #94a3b8 !important;
  -webkit-text-fill-color: #94a3b8 !important;
}

/* 左下角用户资料卡 */
.sider-user-footer {
  flex-shrink: 0;
  padding: 8px 10px 10px;
  border-top: 1px solid var(--antd-border-color);
  transition: padding 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.sider-user-footer.is-collapsed {
  height: calc(68px * var(--app-font-scale, 1));
  padding: calc(8px * var(--app-font-scale, 1));
  display: flex;
  align-items: center;
  justify-content: center;
}

.sider-user-card {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 9px;
  border-radius: 12px;
  border: 1px solid transparent;
  background: transparent;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
  transition: background-color 0.2s ease, border-color 0.2s ease, width 0.3s cubic-bezier(0.22, 1, 0.36, 1), height 0.3s cubic-bezier(0.22, 1, 0.36, 1), padding 0.3s cubic-bezier(0.22, 1, 0.36, 1), gap 0.3s cubic-bezier(0.22, 1, 0.36, 1);
}

.sider-user-card:hover,
.sider-user-card.is-open {
  background-color: rgba(var(--theme-rgb), 0.08);
  border-color: rgba(var(--theme-rgb), 0.2);
}

.sider-user-card.is-collapsed {
  width: calc(52px * var(--app-font-scale, 1));
  height: calc(52px * var(--app-font-scale, 1));
  padding: 0;
  margin: 0 auto;
  gap: 0;
  justify-content: center;
}

.sider-user-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.25;
  max-width: 140px;
  opacity: 1;
  overflow: hidden;
  transition: opacity 0.2s ease, max-width 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.sider-user-meta.is-collapsed {
  flex: 0 0 0;
  max-width: 0;
  opacity: 0;
}

.sider-user-meta .user-name {
  display: block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sider-user-chevron {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  transition: transform 0.22s ease, opacity 0.2s ease, width 0.28s ease;
}

.sider-user-chevron.is-open {
  transform: rotate(180deg);
}

.sider-user-chevron.is-collapsed {
  width: 0;
  opacity: 0;
  overflow: hidden;
}

/* 顶部云母导航栏 Header */
.antd-main-container {
  position: relative;
  z-index: 10;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.antd-header {
  height: calc(64px * var(--app-font-scale, 1)) !important;
  line-height: calc(64px * var(--app-font-scale, 1)) !important;
  background: var(--antd-header-bg);
  backdrop-filter: blur(20px) saturate(180%);
  -webkit-backdrop-filter: blur(20px) saturate(180%);
  border-bottom: 1px solid var(--antd-border-color);
  padding: 0 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  z-index: 15;
}

.header-left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 2px;
  overflow: visible;
}

.antd-breadcrumb {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: nowrap;
  overflow: hidden;
  white-space: nowrap;
}

.antd-breadcrumb :deep(.el-breadcrumb__item) {
  display: inline-flex;
  align-items: center;
  min-width: 0;
}

.antd-breadcrumb :deep(.el-breadcrumb__inner) {
  display: inline-flex;
  align-items: center;
  min-width: 0;
  max-width: 200px;
}

.breadcrumb-node-text {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  line-height: 1.4;
}

.breadcrumb-node-text.is-link {
  color: var(--el-text-color-secondary);
  font-weight: 500;
  transition: color 0.18s ease;
}

.antd-breadcrumb :deep(.el-breadcrumb__inner.is-link:hover) .breadcrumb-node-text.is-link {
  color: var(--el-color-primary);
}

.breadcrumb-node-text.is-current {
  color: var(--el-text-color-primary);
  font-weight: 600;
}

@media (max-width: 720px) {
  .antd-breadcrumb :deep(.el-breadcrumb__item:not(:nth-last-child(-n+2))) {
    display: none;
  }

  .antd-breadcrumb :deep(.el-breadcrumb__item:nth-last-child(2)) {
    flex: 0 1 auto;
    max-width: 104px;
  }

  .antd-breadcrumb :deep(.el-breadcrumb__item:last-child) {
    flex: 1 1 0;
    min-width: 0;
  }

  .antd-breadcrumb :deep(.el-breadcrumb__inner) {
    max-width: 100%;
  }
}

.header-right {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 10px;
}

.exchange-pill-btn {
  border-radius: 999px !important;
  padding: 6px 14px !important;
  font-size: 13px;
  font-weight: 600;
  background: rgba(var(--theme-rgb), 0.1) !important;
  border: 1px solid rgba(var(--theme-rgb), 0.24) !important;
  color: var(--el-color-primary) !important;
}

.exchange-pill-btn:hover {
  background: var(--el-color-primary) !important;
  color: #ffffff !important;
}

/* 顶栏圆形图标按钮（调色盘 & 聚光灯明暗切换） */
.header-icon-btn {
  position: relative;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid rgba(var(--theme-rgb), 0.2);
  background: rgba(var(--theme-rgb), 0.07);
  color: var(--el-text-color-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

.header-icon-btn:hover {
  transform: translateY(-1.5px) scale(1.04);
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  box-shadow: 0 6px 16px -3px rgba(var(--theme-rgb), 0.28);
}

.active-color-dot {
  position: absolute;
  right: 4px;
  bottom: 4px;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--theme-primary);
  border: 1.5px solid var(--el-bg-color-overlay);
}

.sun-icon {
  color: #0f172a;
}

.moon-icon {
  color: #60a5fa;
}

.icon-spin-enter-active,
.icon-spin-leave-active {
  transition: all 0.22s cubic-bezier(0.22, 1, 0.36, 1);
}
.icon-spin-enter-from {
  opacity: 0;
  transform: rotate(-75deg) scale(0.5);
}
.icon-spin-leave-to {
  opacity: 0;
  transform: rotate(75deg) scale(0.5);
}

/* 调色盘面板样式 */
.palette-panel {
  padding: 4px 2px;
}

.palette-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 8px;
  margin-bottom: 8px;
  border-bottom: 1px solid var(--el-border-color-light);
}

.palette-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.palette-sub {
  font-size: 11px;
  color: var(--el-color-primary);
  background: rgba(var(--theme-rgb), 0.1);
  padding: 1px 6px;
  border-radius: 999px;
  font-weight: 600;
}

.palette-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.palette-option {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 10px;
  border-radius: 10px;
  cursor: pointer;
  border: 1px solid transparent;
  transition: all 0.2s ease;
}

.palette-option:hover {
  background: rgba(var(--theme-rgb), 0.06);
}

.palette-option.active {
  background: rgba(var(--theme-rgb), 0.1);
  border-color: rgba(var(--theme-rgb), 0.28);
}

.swatch-circle {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  flex-shrink: 0;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.18);
}

.swatch-meta {
  flex: 1;
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.swatch-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.swatch-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.swatch-check {
  color: var(--el-color-primary);
  font-weight: bold;
}

.user-profile-trigger {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 10px;
  border-radius: 999px;
  cursor: pointer;
  border: 1px solid transparent;
  transition: all 0.22s ease;
}

.user-profile-trigger:hover {
  background-color: rgba(var(--theme-rgb), 0.06);
  border-color: rgba(var(--theme-rgb), 0.18);
}

.user-avatar-ring {
  border: 2px solid rgba(var(--theme-rgb), 0.4);
}

.user-profile-trigger .avatar-shimmer-ring {
  width: calc(34px * var(--app-font-scale, 1)) !important;
  height: calc(34px * var(--app-font-scale, 1)) !important;
  min-width: calc(34px * var(--app-font-scale, 1)) !important;
  min-height: calc(34px * var(--app-font-scale, 1)) !important;
  max-width: calc(34px * var(--app-font-scale, 1)) !important;
  max-height: calc(34px * var(--app-font-scale, 1)) !important;
  padding: 2px !important;
  flex-shrink: 0 !important;
}

.user-profile-trigger .avatar-shimmer-ring .el-avatar {
  width: 100% !important;
  height: 100% !important;
  display: block !important;
  border-radius: 50% !important;
}

.user-profile-trigger .avatar-shimmer-ring .el-avatar img {
  width: 100% !important;
  height: 100% !important;
  object-fit: cover !important;
  display: block !important;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.user-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.user-role-badge {
  font-size: 11px;
  font-weight: normal;
  line-height: 1.2;
  margin-top: 2px;
  background: transparent !important;
  border: none !important;
  padding: 0 !important;
  box-shadow: none !important;
  border-radius: 0 !important;
}

.user-role-badge.is-super-admin {
  color: #d97706 !important;
  font-weight: normal !important;
}

html.dark .user-role-badge.is-super-admin {
  color: #fbbf24 !important;
}

.user-role-badge.is-admin {
  color: #059669 !important;
  font-weight: normal !important;
}

html.dark .user-role-badge.is-admin {
  color: #34d399 !important;
}

.user-role-badge.is-user {
  color: #2563eb !important;
  font-weight: normal !important;
}

html.dark .user-role-badge.is-user {
  color: #60a5fa !important;
}

/* 内容区域与子路由切换过渡动画 */
.antd-content-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  display: flex;
}

.antd-page-view {
  flex: 1;
  min-height: 0;
  height: 100%;
  padding: 20px 24px 48px 24px;
  overflow-y: auto;
  box-sizing: border-box;
}

.antd-page-view.is-scroll-locked {
  overflow: hidden;
  padding: 16px 24px;
  display: flex;
  flex-direction: column;
}

.page-transition-shell {
  min-height: 100%;
}

.antd-page-view.is-scroll-locked .page-transition-shell {
  flex: 1;
  min-height: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
}

:deep(.assistant-drawer .el-drawer__header) {
  margin-bottom: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--antd-border-color);
  font-weight: 700;
}

:deep(.assistant-drawer .el-drawer__body) {
  padding: 14px 16px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.page-slide-blur-enter-active {
  transition: opacity 0.34s cubic-bezier(0.22, 1, 0.36, 1),
              transform 0.34s cubic-bezier(0.22, 1, 0.36, 1),
              filter 0.34s cubic-bezier(0.22, 1, 0.36, 1);
}

.page-slide-blur-leave-active {
  transition: opacity 0.2s cubic-bezier(0.4, 0, 1, 1),
              transform 0.2s cubic-bezier(0.4, 0, 1, 1),
              filter 0.2s ease;
}

.page-slide-blur-enter-from {
  opacity: 0;
  transform: translateY(14px) scale(0.992);
  filter: blur(6px);
}

.page-slide-blur-leave-to {
  opacity: 0;
  transform: translateY(-8px) scale(0.996);
  filter: blur(4px);
}

.mobile-sider-backdrop {
  position: fixed;
  inset: 0;
  z-index: 2040;
  background: rgba(2, 6, 23, 0.56);
  backdrop-filter: blur(3px);
  -webkit-backdrop-filter: blur(3px);
}

.mobile-menu-btn {
  flex-shrink: 0;
}

@media (max-width: 899px) {
  .antd-sider.is-mobile-drawer {
    position: fixed !important;
    top: 0;
    left: 0;
    bottom: 0;
    z-index: 2050;
    padding-top: env(safe-area-inset-top, 0px);
    padding-bottom: env(safe-area-inset-bottom, 0px);
    transform: translateX(-105%);
    pointer-events: none;
    transition: transform 0.28s cubic-bezier(0.22, 1, 0.36, 1) !important;
  }

  .antd-sider.is-mobile-drawer.is-mobile-open {
    transform: translateX(0);
    pointer-events: auto;
    box-shadow: 12px 0 36px rgba(2, 6, 23, 0.36);
  }

  .antd-header {
    height: calc(56px * var(--app-font-scale, 1)) !important;
    line-height: calc(56px * var(--app-font-scale, 1)) !important;
    padding: 0 max(10px, env(safe-area-inset-right, 0px)) 0 max(10px, env(safe-area-inset-left, 0px));
  }

  .header-left {
    gap: 8px;
  }

  .header-right {
    gap: 5px;
  }

  .antd-page-view {
    padding: 14px max(12px, env(safe-area-inset-right, 0px)) calc(32px + env(safe-area-inset-bottom, 0px)) max(12px, env(safe-area-inset-left, 0px));
  }

  .antd-page-view.is-scroll-locked {
    padding: 12px max(12px, env(safe-area-inset-right, 0px)) calc(16px + env(safe-area-inset-bottom, 0px)) max(12px, env(safe-area-inset-left, 0px));
    overflow-y: auto;
  }

  .antd-page-view.is-scroll-locked .page-transition-shell {
    height: auto;
    min-height: 100%;
  }
}
</style>

<style>
/* 左下角悬浮用户资料菜单（强制实底跟随当前主题色与明暗模式，不透背景） */
.el-popover.el-popper.sider-user-popover,
.el-popper.is-light.sider-user-popover {
  padding: 10px !important;
  border-radius: 14px !important;
  --el-popover-bg-color: var(--table-row-bg, #f6f9fe) !important;
  --el-bg-color-overlay: var(--table-row-bg, #f6f9fe) !important;
  --el-fill-color-blank: var(--table-row-bg, #f6f9fe) !important;
  background: var(--table-row-bg, #f6f9fe) !important;
  background-color: var(--table-row-bg, #f6f9fe) !important;
  background-image: linear-gradient(180deg, rgba(var(--theme-rgb), 0.08) 0%, transparent 56%) !important;
  border: 1px solid var(--table-border-color, #d3e1f4) !important;
  box-shadow: 0 18px 40px -8px rgba(var(--theme-rgb), 0.2), 0 4px 12px rgba(15, 23, 42, 0.08) !important;
  z-index: 3000 !important;
}

.el-popper.sider-user-popover .el-popper__arrow::before {
  background: var(--table-row-bg, #f6f9fe) !important;
  background-color: var(--table-row-bg, #f6f9fe) !important;
  border-color: var(--table-border-color, #d3e1f4) !important;
}

html.dark .el-popover.el-popper.sider-user-popover,
html.dark .el-popper.is-light.sider-user-popover {
  --el-popover-bg-color: var(--table-row-alt-bg, #101829) !important;
  --el-bg-color-overlay: var(--table-row-alt-bg, #101829) !important;
  --el-fill-color-blank: var(--table-row-alt-bg, #101829) !important;
  background: var(--table-row-alt-bg, #101829) !important;
  background-color: var(--table-row-alt-bg, #101829) !important;
  background-image: linear-gradient(180deg, rgba(var(--theme-rgb), 0.14) 0%, transparent 58%) !important;
  border-color: var(--table-border-color, #1e2c46) !important;
  box-shadow: 0 20px 44px rgba(2, 6, 23, 0.78), 0 0 18px rgba(var(--theme-rgb), 0.14) !important;
}

html.dark .el-popper.sider-user-popover .el-popper__arrow::before {
  background: var(--table-row-alt-bg, #101829) !important;
  background-color: var(--table-row-alt-bg, #101829) !important;
  border-color: var(--table-border-color, #1e2c46) !important;
}

.sider-user-menu-panel .user-menu-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 6px 6px 10px;
}

.sider-user-menu-panel .avatar-shimmer-ring.is-menu-lg {
  width: calc(42px * var(--app-font-scale, 1)) !important;
  height: calc(42px * var(--app-font-scale, 1)) !important;
  min-width: calc(42px * var(--app-font-scale, 1)) !important;
  min-height: calc(42px * var(--app-font-scale, 1)) !important;
}

.sider-user-menu-panel .user-menu-identity {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.sider-user-menu-panel .user-menu-nickname {
  font-size: calc(14px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sider-user-menu-panel .user-menu-username {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sider-user-menu-panel .user-menu-role-tag {
  display: inline-block;
  align-self: flex-start;
  margin-top: 2px;
  font-size: calc(11px * var(--app-font-scale, 1));
  font-weight: 600;
}

.sider-user-menu-panel .user-menu-role-tag.is-super-admin { color: #d97706; }
html.dark .sider-user-menu-panel .user-menu-role-tag.is-super-admin { color: #fbbf24; }
.sider-user-menu-panel .user-menu-role-tag.is-admin { color: #059669; }
html.dark .sider-user-menu-panel .user-menu-role-tag.is-admin { color: #34d399; }
.sider-user-menu-panel .user-menu-role-tag.is-user { color: #2563eb; }
html.dark .sider-user-menu-panel .user-menu-role-tag.is-user { color: #60a5fa; }

.sider-user-menu-panel .user-menu-divider {
  height: 1px;
  margin: 4px 0 6px;
  background: var(--table-border-color, rgba(148, 163, 184, 0.22));
}

.sider-user-menu-panel .user-menu-actions {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.sider-user-menu-panel .user-menu-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 500;
  font-family: inherit;
  cursor: pointer;
  text-align: left;
  transition: background-color 0.16s ease, color 0.16s ease;
}

.sider-user-menu-panel .user-menu-item:hover {
  background: rgba(var(--theme-rgb), 0.1);
  color: var(--el-color-primary);
}

.sider-user-menu-panel .user-menu-item.is-danger:hover {
  background: rgba(239, 68, 68, 0.12);
  color: #ef4444;
}

.notif-bell-btn {
  position: relative;
}

.notif-badge {
  position: absolute;
  top: -3px;
  right: -3px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 999px;
  background: #ef4444;
  color: #ffffff;
  font-size: 10px;
  font-weight: 700;
  line-height: 17px;
  text-align: center;
  border: 1.5px solid var(--el-bg-color-overlay);
}

.notif-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.notif-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 6px;
  border-bottom: 1px solid var(--el-border-color-light);
}

.notif-panel-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.notif-unread-label {
  font-weight: 500;
  font-size: 11.5px;
  color: var(--el-color-danger);
}

.notif-mark-all-btn {
  border: none;
  background: transparent;
  color: var(--el-color-primary);
  font-size: 12px;
  cursor: pointer;
  padding: 2px 4px;
}

.notif-panel-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 310px;
  overflow-y: auto;
}

.notif-panel-item {
  padding: 8px 10px;
  border-radius: 8px;
  cursor: pointer;
  background: var(--el-fill-color-light);
  transition: background-color 0.16s ease;
}

.notif-panel-item.is-unread {
  background: rgba(var(--theme-rgb), 0.08);
  border-left: 3px solid var(--el-color-primary);
}

.notif-panel-item:hover {
  background: rgba(var(--theme-rgb), 0.14);
}

.notif-item-row {
  display: flex;
  align-items: center;
  gap: 6px;
}

.notif-item-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #ef4444;
  flex-shrink: 0;
}

.notif-item-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notif-item-reason,
.notif-item-content {
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--el-text-color-regular);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notif-item-time {
  margin-top: 3px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.notif-panel-empty {
  padding: 20px 8px;
  text-align: center;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.notif-panel-foot {
  padding-top: 6px;
  border-top: 1px solid var(--el-border-color-light);
  text-align: center;
}

.notif-view-all-btn {
  width: 100%;
  padding: 6px 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--el-color-primary);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}

.notif-view-all-btn:hover {
  background: rgba(var(--theme-rgb), 0.08);
}
</style>
