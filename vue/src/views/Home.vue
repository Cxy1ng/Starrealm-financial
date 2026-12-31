<template>
  <div class="home-dashboard">
    <PageSkeleton
        v-if="showSkeleton"
        :variant="data.user.perm >= 10 ? 'admin-dashboard' : 'dashboard'"
    />
    <template v-else>
    <!-- 顶部云母欢迎横幅 Banner（普通用户同步嵌入极简账户概览条） -->
    <el-card class="hero-banner stagger-1" shadow="never">
      <div class="hero-content">
        <div class="hero-left">
          <div class="greeting-chip">
            <span class="live-dot"></span>
            <span>{{ t('home.heroBadge') }}</span>
          </div>
          <h2 class="hero-title">
            {{ greetingWord }}{{ t('home.greetingSep') }}{{ data.user.nickname || data.user.username }}
          </h2>
          <div class="hero-calendar-line">
            {{ todayCalendarText }}
          </div>
          <p class="hero-subtitle">
            {{ t('home.welcomePrefix') }}{{ welcomePoem }}
          </p>
        </div>
        <div class="hero-actions" v-if="data.user.role === 'USER'">
          <el-button type="primary" size="large" @click="router.push({ path: '/main/bill', query: { intent: 'create' } })">
            <el-icon style="margin-right: 6px"><Plus /></el-icon>{{ t('home.recordBillBtn') }}
          </el-button>
          <el-button size="large" class="hero-chart-btn" @click="router.push('/main/charts')">
            <el-icon style="margin-right: 6px"><TrendCharts /></el-icon>{{ t('home.goDashboardBtn') }}
          </el-button>
        </div>
      </div>

      <!-- 精简账户收支概览条（仅普通用户展示，点击直达账单管理） -->
      <div v-if="data.user.role === 'USER'" class="hero-compact-metrics">
        <button type="button" class="compact-metric-item" @click="router.push('/main/bill')">
          <span class="compact-metric-label">
            <span class="metric-dot primary"></span>{{ t('home.balance') }}
          </span>
          <span class="compact-metric-val num-font">{{ formatHomeMoney(balance) }}</span>
        </button>
        <button type="button" class="compact-metric-item" @click="router.push('/main/bill')">
          <span class="compact-metric-label">
            <span class="metric-dot success"></span>{{ t('home.monthIncome') }}
          </span>
          <span class="compact-metric-val is-income num-font">{{ formatHomeMoney(income) }}</span>
        </button>
        <button type="button" class="compact-metric-item" @click="router.push('/main/bill')">
          <span class="compact-metric-label">
            <span class="metric-dot danger"></span>{{ t('home.monthExpense') }}
          </span>
          <span class="compact-metric-val is-pay num-font">{{ formatHomeMoney(pay) }}</span>
        </button>
      </div>
    </el-card>

    <!-- 正在参与的存钱计划小卡片（普通用户核心区：进行中 > 已完成 > 未开始） -->
    <el-card v-if="data.user.role === 'USER'" shadow="never" class="plans-home-card stagger-2">
      <template #header>
        <div class="section-header">
          <div class="plans-head-left">
            <span class="section-title">
              <span class="plans-head-icon-box"><el-icon><Coin /></el-icon></span>
              {{ t('home.myPlansTitle') }}
            </span>
            <div v-if="planBoard.totalActiveCount" class="plans-summary-pills">
              <span v-if="planBoard.statusCounts.inProgress" class="mini-status-pill is-progress">
                {{ t('home.planInProgressCount', { count: planBoard.statusCounts.inProgress }) }}
              </span>
              <span v-if="planBoard.statusCounts.done" class="mini-status-pill is-done">
                {{ t('home.planDoneCount', { count: planBoard.statusCounts.done }) }}
              </span>
              <span v-if="planBoard.statusCounts.notStarted" class="mini-status-pill is-pending">
                {{ t('home.planNotStartedCount', { count: planBoard.statusCounts.notStarted }) }}
              </span>
            </div>
          </div>

          <el-button link type="primary" class="view-all-plans-btn" @click="router.push('/main/plan')">
            <span>{{ t('home.viewAllPlans') }}<template v-if="planBoard.totalActiveCount > planBoard.visiblePlans.length">{{ t('home.planCountParen', { count: planBoard.totalActiveCount }) }}</template></span>
            <el-icon style="margin-left: 3px"><ArrowRight /></el-icon>
          </el-button>
        </div>
      </template>

      <div v-if="planBoard.visiblePlans.length" class="home-plans-wrap">
        <div class="home-plans-grid">
          <div
              v-for="item in planBoard.visiblePlans"
              :key="item.id"
              class="home-plan-card"
              role="button"
              tabindex="0"
              @click="openPlanDetail(item)"
              @keydown.enter.prevent="openPlanDetail(item)"
          >
            <div class="home-plan-top">
              <div class="home-plan-cover-box">
                <el-image
                    :key="item.cover || 'empty-' + item.id"
                    :src="resolvePlanCoverSrc(item.cover)"
                    fit="cover"
                    class="home-plan-cover"
                >
                  <template #error>
                    <img :src="fallbackCoverSrc" :alt="t('home.planCoverAlt')" class="home-plan-cover-fallback" />
                  </template>
                </el-image>
              </div>

              <div class="home-plan-info">
                <div class="home-plan-title-row">
                  <span class="home-plan-name" :title="item.name">{{ item.name }}</span>
                  <el-tag :type="planStatusTagType(item.resolvedStatus)" size="small" effect="light" class="home-plan-tag">
                    {{ translatePlanStatus(item.resolvedStatus, currentLocaleRef) }}
                  </el-tag>
                </div>
                <div class="home-plan-money num-font">
                  <span class="money-saved">{{ formatHomeMoney(item.savedAmount || 0) }}</span>
                  <span class="money-sep">/</span>
                  <span class="money-target">{{ formatHomeMoney(item.money || 0) }}</span>
                </div>
              </div>
            </div>

            <div class="home-plan-progress">
              <BossProgressBar :percent="item.metrics.percent" />
            </div>

            <div class="home-plan-foot">
              <span class="countdown-chip num-font">{{ item.countdownText }}</span>
              <span class="plan-detail-hint">{{ t('home.viewPlanDetail') }}</span>
            </div>
          </div>
        </div>
      </div>

      <el-empty v-else :description="t('home.emptyPlans')" :image-size="64">
        <el-button type="primary" plain @click="router.push('/main/plan')">
          {{ t('home.createPlanBtn') }}
        </el-button>
      </el-empty>
    </el-card>

    <!-- 管理员平台快捷工作台入口 -->
    <div class="stagger-2 admin-quick-grid" v-else-if="data.user.perm >= 10">
      <div class="admin-quick-card" @click="router.push('/main/bill')">
        <div class="quick-icon-box primary"><el-icon><Tickets /></el-icon></div>
        <div class="quick-meta">
          <div class="quick-title">{{ t('home.adminQuick.billAuditTitle') }}</div>
          <div class="quick-desc">{{ t('home.adminQuick.billAuditDesc') }}</div>
        </div>
      </div>
      <div class="admin-quick-card" @click="router.push('/main/plan')">
        <div class="quick-icon-box success"><el-icon><Memo /></el-icon></div>
        <div class="quick-meta">
          <div class="quick-title">{{ t('home.adminQuick.planBlogAuditTitle') }}</div>
          <div class="quick-desc">{{ t('home.adminQuick.planBlogAuditDesc') }}</div>
        </div>
      </div>
      <div class="admin-quick-card" @click="router.push('/main/black-room')">
        <div class="quick-icon-box warning"><el-icon><Lock /></el-icon></div>
        <div class="quick-meta">
          <div class="quick-title">{{ t('home.adminQuick.blackRoomTitle') }}</div>
          <div class="quick-desc">{{ t('home.adminQuick.blackRoomDesc') }}</div>
        </div>
      </div>
      <div class="admin-quick-card" @click="router.push('/main/exile-logs')">
        <div class="quick-icon-box info"><el-icon><Clock /></el-icon></div>
        <div class="quick-meta">
          <div class="quick-title">{{ t('home.adminQuick.exileLogsTitle') }}</div>
          <div class="quick-desc">{{ data.user.perm === 15 ? t('home.adminQuick.exileLogsDescSuper') : t('home.adminQuick.exileLogsDesc') }}</div>
        </div>
      </div>
    </div>

    <!-- 现代自动滚动平台公告 -->
    <div class="stagger-3">
      <ModernNoticeBoard :notices="data.noticeData" :title="t('noticeBoard.defaultTitle')" />
    </div>
    </template>

    <!-- 初始密码修改弹窗（禁止遮罩点击关闭、禁止ESC关闭） -->
    <el-dialog
        v-model="forcePwdVisible"
        :title="t('home.forcePwd.title')"
        width="min(calc(460px * var(--app-font-scale, 1)), 92vw)"
        :close-on-click-modal="false"
        :close-on-press-escape="false"
        :show-close="false"
        align-center
        append-to-body
        destroy-on-close
    >
      <div style="margin-bottom: 14px;">
        <el-alert
            :title="t('home.forcePwd.alertDesc')"
            type="warning"
            :closable="false"
            show-icon
        />
      </div>
      <el-form
          ref="forcePwdFormRef"
          :model="forcePwdForm"
          :rules="forcePwdRules"
          label-position="top"
      >
        <el-form-item :label="t('home.forcePwd.currentPwd')" prop="pwd">
          <el-input
              v-model="forcePwdForm.pwd"
              type="password"
              :placeholder="t('home.forcePwd.currentPwdPlaceholder')"
              show-password
              autocomplete="off"
          />
        </el-form-item>
        <el-form-item :label="t('home.forcePwd.newPwd')" prop="newPwd">
          <el-input
              v-model="forcePwdForm.newPwd"
              type="password"
              :placeholder="t('home.forcePwd.newPwdPlaceholder')"
              show-password
              autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item :label="t('home.forcePwd.confirmPwd')" prop="confirmPwd">
          <el-input
              v-model="forcePwdForm.confirmPwd"
              type="password"
              :placeholder="t('home.forcePwd.confirmPwdPlaceholder')"
              show-password
              autocomplete="new-password"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 10px;">
          <el-button @click="handleForcePwdLogout" style="flex: 1;">
            {{ t('home.forcePwd.skipBtn') }}
          </el-button>
          <el-button type="primary" :loading="submittingForcePwd" @click="handleForcePwdSubmit" style="flex: 2;">
            {{ t('home.forcePwd.submitBtn') }}
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { request } from "@/utils/request.js";
import { reactive, ref, computed, watch, onMounted } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { Plus, Coin, ArrowRight, Tickets, Memo, Lock, Clock, TrendCharts } from "@element-plus/icons-vue";
import { useTransition } from "@vueuse/core";
import PageSkeleton from "@/components/PageSkeleton.vue";
import BossProgressBar from "@/components/BossProgressBar.vue";
import ModernNoticeBoard from "@/components/ModernNoticeBoard.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";
import { getStoredLoginUser, updateStoredLoginUser } from "@/utils/auth.js";
import { useAuthTransition } from "@/composables/useAuthTransition.js";
import { validatePasswordRule } from "@/utils/validator.js";
import { formatCurrencyAmount, formatHomeCalendarLine } from "@/utils/localePrefs.js";
import { currentLocaleRef, localePrefsRef } from "@/i18n/index.js";
import { translatePlanStatus } from "@/i18n/enums.js";
import { getPlanCoverFallbackSrc, resolvePlanCoverSrc } from "@/utils/planMediaAssets.js";
import { cacheBreadcrumbEntities, setBreadcrumbContext } from "@/utils/breadcrumb.js";
import { pickWelcomeFinancePoem, selectActiveHomePlans } from "@/utils/homeDashboard.js";

const { t } = useI18n();
const router = useRouter();
const fallbackCoverSrc = getPlanCoverFallbackSrc();
const { logoutWithSplash } = useAuthTransition();
const poemSeed = Math.random();
const welcomePoem = computed(() => pickWelcomeFinancePoem(() => poemSeed, currentLocaleRef.value));

const formatHomeMoney = (val) => formatCurrencyAmount(val, localePrefsRef.value);

// 时段问候语与实时本地化日期文案
const greetingWord = computed(() => {
  const h = new Date().getHours();
  if (h < 6) return t("home.greetingNight");
  if (h < 11) return t("home.greetingMorning");
  if (h < 14) return t("home.greetingNoon");
  if (h < 18) return t("home.greetingAfternoon");
  return t("home.greetingEvening");
});

const todayCalendarText = computed(() => formatHomeCalendarLine(new Date(), localePrefsRef.value));

const data = reactive({
  user: getStoredLoginUser(),
  noticeData: [],
  acfun: {},
  planList: [],
});

// ==================== 初始临时密码强制修改逻辑 ====================
const forcePwdVisible = ref(Boolean(data.user?.needChangePwd === 1));
const submittingForcePwd = ref(false);
const forcePwdFormRef = ref();
const forcePwdForm = reactive({
  pwd: "",
  newPwd: "",
  confirmPwd: ""
});

const validateForceConfirmPwd = (rule, value, callback) => {
  if (!value) {
    callback(new Error(t("home.forcePwd.confirmMissing")));
  } else if (value !== forcePwdForm.newPwd) {
    callback(new Error(t("home.forcePwd.confirmMismatch")));
  } else {
    callback();
  }
};

const forcePwdRules = computed(() => ({
  pwd: [{ required: true, message: t("home.forcePwd.pwdRequired"), trigger: "blur" }],
  newPwd: [
    { required: true, message: t("home.forcePwd.newPwdRequired"), trigger: "blur" },
    { validator: validatePasswordRule, trigger: "blur" }
  ],
  confirmPwd: [{ validator: validateForceConfirmPwd, trigger: "blur" }]
}));

const handleForcePwdLogout = () => {
  logoutWithSplash();
};

const checkNeedChangePwd = () => {
  if (!data.user?.id) return;
  const api = data.user.perm >= 10 ? ('/admins/' + data.user.id) : ('/users/' + data.user.id);
  request.get(api).then(res => {
    if (res.code === 200 && res.data) {
      const needChange = res.data.needChangePwd === 1 ? 1 : 0;
      forcePwdVisible.value = needChange === 1;
      updateStoredLoginUser({ needChangePwd: needChange });
    }
  });
};
checkNeedChangePwd();

const handleForcePwdSubmit = () => {
  forcePwdFormRef.value?.validate((valid) => {
    if (!valid) return;
    submittingForcePwd.value = true;
    const payload = {
      id: data.user.id,
      perm: data.user.perm,
      role: data.user.role,
      username: data.user.username,
      pwd: forcePwdForm.pwd,
      newPwd: forcePwdForm.newPwd
    };
    request.put('/password', payload).then(res => {
      submittingForcePwd.value = false;
      if (res.code === 200) {
        forcePwdVisible.value = false;
        logoutWithSplash({
          hint: t("home.forcePwd.resettingHint"),
          onAfterReveal: () => {
            ElMessage.success(t("home.forcePwd.success"));
          }
        });
      } else {
        ElMessage.error(res.msg || t("home.forcePwd.resetFailedFallback"));
      }
    }).catch(() => {
      submittingForcePwd.value = false;
    });
  });
};

const { showSkeleton, wrapLoad } = useSkeletonBuffer();

const loadNotice = () =>
  request.get('/notices/all').then(res => {
    if (res.code === 200) {
      data.noticeData = (res.data || []).slice(0, 12);
    } else if (res.code !== 401) {
      ElMessage.error(res.msg);
    }
  });

const loadAcfun = () => {
  if (data.user.role !== 'USER') return Promise.resolve();
  return request.get('/acfun/all', {
    params: { userId: data.user.id }
  }).then(res => {
    if (res.code === 200) {
      data.acfun = res.data?.length ? res.data[0] : {};
    } else if (res.code !== 401) {
      ElMessage.error(res.msg);
    }
  });
};

const loadPlans = () => {
  if (data.user.role !== 'USER') return Promise.resolve();
  return request.get('/plans/all').then(res => {
    if (res.code === 200) {
      data.planList = Array.isArray(res.data) ? res.data : [];
      cacheBreadcrumbEntities('plan', data.planList, 'name');
    } else if (res.code !== 401) {
      ElMessage.error(res.msg);
    }
  });
};

const planBoard = computed(() => selectActiveHomePlans(data.planList, { limit: 6, locale: currentLocaleRef.value }));

const planStatusTagType = (status) => {
  if (status === '已完成') return 'success';
  if (status === '未开始') return 'info';
  return 'primary';
};

const openPlanDetail = (item) => {
  if (!item?.id) return;
  if (item.name) {
    setBreadcrumbContext({ key: `planDetail:${item.id}`, title: item.name });
  }
  router.push(`/main/planDetail?planId=${item.id}`);
};

function useAnimatedValue(sourceGetter, duration = 1200) {
  const raw = ref(0);
  const animated = useTransition(raw, { duration });
  watch(sourceGetter, (newVal) => {
    const num = Number(newVal);
    if (!Number.isNaN(num)) {
      raw.value = num;
    }
  }, { immediate: true });
  return animated;
}

const balance = useAnimatedValue(() => data.acfun.balance);
const income = useAnimatedValue(() => data.acfun.income);
const pay = useAnimatedValue(() => data.acfun.pay);

onMounted(async () => {
  await wrapLoad(() => Promise.all([loadNotice(), loadAcfun(), loadPlans()]));
});
</script>

<style scoped>
.home-dashboard {
  padding-bottom: 36px;
}

.hero-banner {
  margin-bottom: 16px;
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.14) 0%, rgba(6, 182, 212, 0.06) 50%, rgba(139, 92, 246, 0.06) 100%) !important;
}

.hero-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 20px;
  padding: 6px 4px;
}

.greeting-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 10px;
}

.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #10b981;
  box-shadow: 0 0 8px #10b981;
}

.hero-title {
  margin: 0 0 6px 0;
  font-size: 24px;
  font-weight: 700;
}

.hero-calendar-line {
  margin: 0 0 8px 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--el-color-primary);
  letter-spacing: 0.02em;
}

.hero-left {
  flex: 1 1 320px;
  min-width: 0;
}

.hero-subtitle {
  margin: 0;
  color: var(--el-text-color-secondary);
  font-size: 13.5px;
  line-height: 1.55;
}

.hero-actions {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 10px;
  min-width: calc(144px * var(--app-font-scale, 1));
  max-width: 100%;
}

.hero-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.hero-chart-btn {
  border-color: rgba(var(--theme-rgb), 0.32);
  background: rgba(255, 255, 255, 0.65);
  color: var(--el-color-primary);
  font-weight: 600;
}

html.dark .hero-chart-btn {
  background: rgba(15, 23, 42, 0.55);
  border-color: rgba(var(--theme-rgb), 0.38);
  color: var(--el-color-primary);
}

.hero-chart-btn:hover,
.hero-chart-btn:focus-visible {
  border-color: var(--el-color-primary);
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
}

/* 精简三栏数字条 */
.hero-compact-metrics {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid rgba(var(--theme-rgb), 0.14);
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px 14px;
}

.compact-metric-item {
  appearance: none;
  border: 1px solid rgba(var(--theme-rgb), 0.14);
  background: rgba(255, 255, 255, 0.55);
  border-radius: 11px;
  padding: 9px 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  cursor: pointer;
  transition: transform 0.18s ease, border-color 0.18s ease, background-color 0.18s ease;
}

html.dark .compact-metric-item {
  background: rgba(15, 23, 42, 0.45);
  border-color: var(--table-border-color, #1e2c46);
}

.compact-metric-item:hover {
  transform: translateY(-1px);
  border-color: rgba(var(--theme-rgb), 0.42);
}

.compact-metric-label {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.metric-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.metric-dot.primary { background: var(--el-color-primary); }
.metric-dot.success { background: #10b981; }
.metric-dot.danger { background: #ef4444; }

.compact-metric-val {
  font-size: calc(17px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  white-space: nowrap;
}
.compact-metric-val.is-income { color: #10b981; }
.compact-metric-val.is-pay { color: #ef4444; }

@media (max-width: 760px) {
  .hero-compact-metrics {
    grid-template-columns: minmax(0, 1fr);
  }
}

/* 正在参与的存钱计划小卡片板块 */
.plans-home-card {
  margin-bottom: 16px;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
}

.plans-head-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.section-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 700;
}

.plans-head-icon-box {
  width: calc(30px * var(--app-font-scale, 1));
  height: calc(30px * var(--app-font-scale, 1));
  border-radius: 8px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.plans-summary-pills {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.mini-status-pill {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
}
.mini-status-pill.is-progress {
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
}
.mini-status-pill.is-done {
  background: rgba(16, 185, 129, 0.12);
  color: #10b981;
}
.mini-status-pill.is-pending {
  background: rgba(148, 163, 184, 0.14);
  color: var(--el-text-color-secondary);
}

.view-all-plans-btn {
  font-weight: 600;
  padding: 4px 6px;
}

.home-plans-wrap {
  container-type: inline-size;
  container-name: homePlans;
}

.home-plans-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 14px;
}

@container homePlans (min-width: 680px) {
  .home-plans-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@container homePlans (min-width: 1120px) {
  .home-plans-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

.home-plan-card {
  display: flex;
  flex-direction: column;
  gap: 11px;
  padding: 14px 16px;
  border-radius: 13px;
  background: var(--table-row-alt-bg, #f4f8fe);
  border: 1px solid var(--table-border-color, #d3e1f4);
  cursor: pointer;
  transition: transform 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}

html.dark .home-plan-card {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.home-plan-card:hover {
  transform: translateY(-2px);
  border-color: rgba(var(--theme-rgb), 0.48);
  box-shadow: 0 8px 20px -6px rgba(var(--theme-rgb), 0.18);
}

.home-plan-card:focus-visible {
  outline: 2px solid var(--el-color-primary);
  outline-offset: 1px;
}

.home-plan-top {
  display: flex;
  align-items: center;
  gap: 12px;
}

.home-plan-cover-box {
  width: 68px;
  aspect-ratio: 4 / 3;
  border-radius: 9px;
  overflow: hidden;
  flex-shrink: 0;
  background: #0b1120;
  border: 1px solid var(--table-border-color, #d3e1f4);
}

.home-plan-cover,
.home-plan-cover-fallback {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.home-plan-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.home-plan-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.home-plan-name {
  font-size: calc(14.5px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.home-plan-tag {
  flex-shrink: 0;
}

.home-plan-money {
  font-size: calc(12.5px * var(--app-font-scale, 1));
  display: flex;
  align-items: baseline;
  gap: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.money-saved {
  font-weight: 700;
  color: var(--el-color-primary);
}

.money-sep,
.money-target {
  color: var(--el-text-color-secondary);
}

.home-plan-progress {
  width: 100%;
}

.home-plan-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: calc(12px * var(--app-font-scale, 1));
}

.countdown-chip {
  color: var(--el-text-color-secondary);
  font-weight: 500;
}

.plan-detail-hint {
  color: var(--el-color-primary);
  font-weight: 600;
  opacity: 0.85;
}

/* 管理员平台快捷工作台入口 */
.admin-quick-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px 16px;
  margin-bottom: 16px;
}

@media (min-width: 1680px) {
  .admin-quick-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .admin-quick-grid {
    grid-template-columns: 1fr;
  }
}

.admin-quick-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 15px 16px;
  height: 100%;
  box-sizing: border-box;
  border-radius: 12px;
  border: 1px solid var(--el-border-color-light);
  background: var(--el-bg-color-overlay);
  cursor: pointer;
  transition: transform 0.18s ease, border-color 0.18s ease, box-shadow 0.18s ease;
}

.admin-quick-card:hover {
  transform: translateY(-2px);
  border-color: rgba(var(--theme-rgb), 0.45);
  box-shadow: 0 8px 20px -6px rgba(var(--theme-rgb), 0.18);
}

.quick-icon-box {
  width: calc(40px * var(--app-font-scale, 1));
  height: calc(40px * var(--app-font-scale, 1));
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: calc(18px * var(--app-font-scale, 1));
}

.quick-icon-box.primary { background: rgba(var(--theme-rgb), 0.12); color: var(--el-color-primary); }
.quick-icon-box.success { background: rgba(16, 185, 129, 0.12); color: #10b981; }
.quick-icon-box.warning { background: rgba(245, 158, 11, 0.12); color: #f59e0b; }
.quick-icon-box.info { background: rgba(99, 102, 241, 0.12); color: #6366f1; }

.quick-meta {
  min-width: 0;
}

.quick-title {
  font-size: calc(14.5px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  white-space: nowrap;
}

.quick-desc {
  margin-top: 3px;
  font-size: calc(12px * var(--app-font-scale, 1));
  line-height: 1.45;
  color: var(--el-text-color-secondary);
}

@media (max-width: 540px) {
  .hero-actions {
    width: 100%;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }

  .hero-actions :deep(.el-button) {
    width: 100%;
    margin-left: 0 !important;
  }
}
</style>
