<template>
  <div class="sessions-subpage">
    <div class="bento-panel sessions-panel">
      <div class="panel-head sessions-head">
        <div class="panel-title-group">
          <div class="panel-icon-box sessions-icon-box">
            <el-icon :size="18"><Monitor /></el-icon>
          </div>
          <div>
            <div class="sessions-title-row">
              <h3 class="panel-title">{{ t('sessions.title') }}</h3>
              <el-tag type="success" effect="light" round class="sessions-count-tag">
                {{ t('sessions.countTag', { count: activeSessionCount }) }}
              </el-tag>
            </div>
            <span class="panel-sub">{{ t('sessions.sub') }}</span>
          </div>
        </div>
        <div class="sessions-head-actions">
          <el-button plain size="small" :loading="loadingSessions" @click="loadLoginSessions">
            <el-icon v-if="!loadingSessions" style="margin-right: 4px"><Refresh /></el-icon>{{ t('sessions.refreshBtn') }}
          </el-button>
          <el-button
              type="danger"
              plain
              size="small"
              :disabled="otherActiveSessionCount === 0"
              :loading="revokingOthers"
              @click="revokeAllOtherSessions"
          >
            {{ t('sessions.revokeAllBtn') }}
          </el-button>
        </div>
      </div>

      <div class="sr-table-shell">
        <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
        <PageSkeleton v-if="showSkeleton" variant="table" :rows="5" :columns="6" />
        <template v-else-if="isMobileSession">
          <el-empty v-if="!loginSessions.length" :description="t('sessions.emptyText')" :image-size="64" />
          <div v-else class="mobile-session-list">
            <div v-for="row in loginSessions" :key="row.id" class="mobile-session-card">
              <div class="mobile-session-top">
                <div class="session-device-cell">
                  <span class="session-device-name">{{ row.deviceName || t('sessions.unknownDevice') }}</span>
                  <el-tag v-if="row.current" size="small" type="primary" effect="plain">{{ t('sessions.currentTag') }}</el-tag>
                  <el-tag size="small" type="info" effect="plain">
                    {{ row.rememberMe === 1 ? t('sessions.remember7d') : t('sessions.normalSession') }}
                  </el-tag>
                </div>
                <el-tag
                  :type="getSessionStatusMeta(row, currentLocaleRef).tagType"
                  :effect="getSessionStatusMeta(row, currentLocaleRef).effect"
                  size="small"
                >
                  {{ getSessionStatusMeta(row, currentLocaleRef).label }}
                </el-tag>
              </div>
              <div class="mobile-session-meta num-font">
                <span>{{ t('sessions.ipPrefix') }}{{ row.clientIp || '-' }}</span>
                <span>{{ t('sessions.loginPrefix') }}{{ formatSessionTime(row.loginTime, localePrefsRef) }}</span>
                <span>{{ t('sessions.activePrefix') }}{{ formatSessionTime(row.lastActiveTime, localePrefsRef) }}</span>
              </div>
              <div class="mobile-session-foot">
                <span v-if="row.status === 'REVOKED' && row.revokeReason" class="mobile-session-reason">
                  {{ t('sessions.reasonPrefix') }}{{ row.revokeReason }}
                </span>
                <span v-else class="session-muted-note num-font">
                  {{ row.current ? t('sessions.currentUsing') : formatSessionTime(row.revokeTime, localePrefsRef) }}
                </span>
                <el-button
                  v-if="row.status === 'ACTIVE' && !row.current"
                  link
                  type="danger"
                  size="small"
                  :loading="revokingSessionId === row.id"
                  @click="revokeSingleSession(row)"
                >
                  {{ t('sessions.revokeTrustBtn') }}
                </el-button>
              </div>
            </div>
          </div>
        </template>
        <el-table
            v-else
            :data="loginSessions"
            :table-layout="'auto'"
            style="width: 100%"
            border
            :empty-text="t('sessions.emptyText')"
        >
        <el-table-column :label="t('sessions.colDevice')" min-width="200">
          <template #default="{ row }">
            <div class="session-device-cell">
              <span class="session-device-name">{{ row.deviceName || t('sessions.unknownDevice') }}</span>
              <el-tag v-if="row.current" size="small" type="primary" effect="plain">{{ t('sessions.currentTag') }}</el-tag>
              <el-tag size="small" type="info" effect="plain">
                {{ row.rememberMe === 1 ? t('sessions.remember7d') : t('sessions.normalSession') }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('sessions.colIp')" prop="clientIp" min-width="130">
          <template #default="{ row }">
            <span class="num-font">{{ row.clientIp || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('sessions.colLoginTime')" min-width="175">
          <template #default="{ row }">
            <span class="num-font">{{ formatSessionTime(row.loginTime, localePrefsRef) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('sessions.colLastActive')" min-width="175">
          <template #default="{ row }">
            <span class="num-font">{{ formatSessionTime(row.lastActiveTime, localePrefsRef) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('sessions.colStatus')" width="115" align="center">
          <template #default="{ row }">
            <el-tooltip
                v-if="row.status === 'REVOKED' && row.revokeReason"
                :content="row.revokeReason"
                placement="top"
            >
              <el-tag
                  :type="getSessionStatusMeta(row, currentLocaleRef).tagType"
                  :effect="getSessionStatusMeta(row, currentLocaleRef).effect"
                  size="small"
              >
                {{ getSessionStatusMeta(row, currentLocaleRef).label }}
              </el-tag>
            </el-tooltip>
            <el-tag
                v-else
                :type="getSessionStatusMeta(row, currentLocaleRef).tagType"
                :effect="getSessionStatusMeta(row, currentLocaleRef).effect"
                size="small"
            >
              {{ getSessionStatusMeta(row, currentLocaleRef).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('sessions.colAction')" width="130" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
                v-if="row.status === 'ACTIVE' && !row.current"
                link
                type="danger"
                size="small"
                :loading="revokingSessionId === row.id"
                @click="revokeSingleSession(row)"
            >
              {{ t('sessions.revokeTrustBtn') }}
            </el-button>
            <span v-else-if="row.current" class="session-muted-note">{{ t('sessions.currentDeviceNote') }}</span>
            <span v-else class="session-muted-note num-font">{{ formatSessionTime(row.revokeTime, localePrefsRef) }}</span>
          </template>
        </el-table-column>
      </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import { ElMessage, ElMessageBox } from "element-plus";
import { Monitor, Refresh } from "@element-plus/icons-vue";
import request from "@/utils/request.js";
import { formatSessionTime, getSessionStatusMeta } from "@/utils/sessionFormat.js";
import { currentLocaleRef, localePrefsRef } from "@/i18n/index.js";
import PageSkeleton from "@/components/PageSkeleton.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";

const { t } = useI18n();

const loginSessions = ref([]);
const loadingSessions = ref(false);
const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer();
const revokingSessionId = ref(null);
const sessionMobileMedia =
  typeof window !== "undefined" && typeof window.matchMedia === "function"
    ? window.matchMedia("(max-width: 700px)")
    : null;
const isMobileSession = ref(Boolean(sessionMobileMedia?.matches));

const handleSessionMediaChange = (event) => {
  isMobileSession.value = Boolean(event?.matches);
};
const revokingOthers = ref(false);

const activeSessionCount = computed(() =>
  loginSessions.value.filter((item) => item?.status === "ACTIVE").length
);

const otherActiveSessionCount = computed(() =>
  loginSessions.value.filter((item) => item?.status === "ACTIVE" && !item?.current).length
);

const loadLoginSessions = async () => {
  const seq = beginLoad();
  loadingSessions.value = true;
  try {
    const res = await request.get("/auth/sessions");
    if (res.code === 200) {
      loginSessions.value = Array.isArray(res.data?.list) ? res.data.list : [];
    } else {
      loginSessions.value = [];
    }
  } catch {
    loginSessions.value = [];
  } finally {
    loadingSessions.value = false;
    endLoad(seq);
  }
};

const revokeSingleSession = async (row) => {
  if (!row?.id || row.current) return;
  try {
    await ElMessageBox.confirm(
      t("sessions.confirmRevokeMsg", {
        device: row.deviceName || t("sessions.unknownDevice"),
        ip: row.clientIp || "-"
      }),
      t("sessions.confirmRevokeTitle"),
      {
        confirmButtonText: t("sessions.revokeConfirmBtn"),
        cancelButtonText: t("common.cancel"),
        type: "warning"
      }
    );
  } catch {
    return;
  }
  revokingSessionId.value = row.id;
  try {
    const res = await request.delete(`/auth/sessions/${row.id}`);
    if (res.code === 200) {
      ElMessage.success(t("sessions.revokeSuccess"));
      await loadLoginSessions();
    } else {
      ElMessage.error(res.msg || t("sessions.revokeFailed"));
    }
  } finally {
    revokingSessionId.value = null;
  }
};

const revokeAllOtherSessions = async () => {
  if (otherActiveSessionCount.value <= 0) return;
  try {
    await ElMessageBox.confirm(
      t("sessions.confirmRevokeAllMsg", { count: otherActiveSessionCount.value }),
      t("sessions.confirmRevokeAllTitle"),
      {
        confirmButtonText: t("sessions.revokeAllConfirmBtn"),
        cancelButtonText: t("common.cancel"),
        type: "warning"
      }
    );
  } catch {
    return;
  }
  revokingOthers.value = true;
  try {
    const res = await request.delete("/auth/sessions/others");
    if (res.code === 200) {
      const cnt = res.data?.revokedCount ?? 0;
      ElMessage.success(cnt > 0 ? t("sessions.revokeAllSuccess", { count: cnt }) : t("sessions.revokeAllNone"));
      await loadLoginSessions();
    } else {
      ElMessage.error(res.msg || t("sessions.revokeAllFailed"));
    }
  } finally {
    revokingOthers.value = false;
  }
};

onMounted(() => {
  sessionMobileMedia?.addEventListener("change", handleSessionMediaChange);
  loadLoginSessions();
});

onBeforeUnmount(() => {
  sessionMobileMedia?.removeEventListener("change", handleSessionMediaChange);
});
</script>

<style scoped>
.sessions-subpage {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 1220px;
  margin: 0 auto;
  padding-bottom: 36px;
}

.bento-panel {
  padding: 22px 24px;
  border-radius: 18px;
  background: var(--table-row-bg, #f6f9fe);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: var(--mica-shadow-light);
}

html.dark .bento-panel {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: var(--mica-shadow-dark);
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.16);
}

.panel-title-group {
  display: flex;
  align-items: center;
  gap: 12px;
}

.panel-icon-box {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.sessions-icon-box {
  background: rgba(14, 165, 233, 0.12);
  color: #0284c7;
}

.sessions-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 10px;
  margin-bottom: 4px;
}

.panel-title {
  margin: 0;
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 700;
}

.sessions-count-tag {
  flex-shrink: 0;
}

.panel-sub {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.sessions-head {
  flex-wrap: wrap;
}

.sessions-head-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.session-device-cell {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.session-device-name {
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.session-muted-note {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.mobile-session-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.mobile-session-card {
  padding: 12px 13px;
  border-radius: 12px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-alt-bg, #ffffff);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

html.dark .mobile-session-card {
  background: rgba(15, 23, 42, 0.56);
  border-color: var(--table-border-color, #1e2c46);
}

.mobile-session-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.mobile-session-meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.mobile-session-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 6px;
  border-top: 1px dashed rgba(148, 163, 184, 0.2);
}

.mobile-session-reason {
  font-size: 12px;
  color: var(--el-color-warning);
}

@media (max-width: 640px) {
  .bento-panel {
    padding: 14px 12px;
    border-radius: 14px;
  }

  .panel-head {
    margin-bottom: 12px;
    padding-bottom: 12px;
  }
}
</style>
