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
              <h3 class="panel-title">登录设备与有效会话</h3>
              <el-tag type="success" effect="light" round class="sessions-count-tag">
                有效会话 {{ activeSessionCount }} 个
              </el-tag>
            </div>
            <span class="panel-sub">展示当前有效会话及近 30 天内已退出、过期或被撤销的登录记录</span>
          </div>
        </div>
        <div class="sessions-head-actions">
          <el-button plain size="small" :loading="loadingSessions" @click="loadLoginSessions">
            <el-icon v-if="!loadingSessions" style="margin-right: 4px"><Refresh /></el-icon>刷新
          </el-button>
          <el-button
              type="danger"
              plain
              size="small"
              :disabled="otherActiveSessionCount === 0"
              :loading="revokingOthers"
              @click="revokeAllOtherSessions"
          >
            下线其他全部设备
          </el-button>
        </div>
      </div>

      <div class="sr-table-shell">
        <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
        <PageSkeleton v-if="showSkeleton" variant="table" :rows="5" :columns="6" />
        <template v-else-if="isMobileSession">
          <el-empty v-if="!loginSessions.length" description="近 30 天内暂无登录设备记录" :image-size="64" />
          <div v-else class="mobile-session-list">
            <div v-for="row in loginSessions" :key="row.id" class="mobile-session-card">
              <div class="mobile-session-top">
                <div class="session-device-cell">
                  <span class="session-device-name">{{ row.deviceName || '未知设备' }}</span>
                  <el-tag v-if="row.current" size="small" type="primary" effect="plain">本机</el-tag>
                  <el-tag size="small" type="info" effect="plain">
                    {{ row.rememberMe === 1 ? '7天免登录' : '普通会话' }}
                  </el-tag>
                </div>
                <el-tag
                  :type="getSessionStatusMeta(row).tagType"
                  :effect="getSessionStatusMeta(row).effect"
                  size="small"
                >
                  {{ getSessionStatusMeta(row).label }}
                </el-tag>
              </div>
              <div class="mobile-session-meta num-font">
                <span>IP：{{ row.clientIp || '-' }}</span>
                <span>登录：{{ formatSessionTime(row.loginTime) }}</span>
                <span>活跃：{{ formatSessionTime(row.lastActiveTime) }}</span>
              </div>
              <div class="mobile-session-foot">
                <span v-if="row.status === 'REVOKED' && row.revokeReason" class="mobile-session-reason">
                  原因：{{ row.revokeReason }}
                </span>
                <span v-else class="session-muted-note num-font">
                  {{ row.current ? '当前正在使用' : formatSessionTime(row.revokeTime) }}
                </span>
                <el-button
                  v-if="row.status === 'ACTIVE' && !row.current"
                  link
                  type="danger"
                  size="small"
                  :loading="revokingSessionId === row.id"
                  @click="revokeSingleSession(row)"
                >
                  撤销信任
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
            empty-text="近 30 天内暂无登录设备记录"
        >
        <el-table-column label="设备与浏览器" min-width="200">
          <template #default="{ row }">
            <div class="session-device-cell">
              <span class="session-device-name">{{ row.deviceName || '未知设备' }}</span>
              <el-tag v-if="row.current" size="small" type="primary" effect="plain">本机</el-tag>
              <el-tag size="small" type="info" effect="plain">
                {{ row.rememberMe === 1 ? '7天免登录' : '普通会话' }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="登录 IP" prop="clientIp" min-width="130">
          <template #default="{ row }">
            <span class="num-font">{{ row.clientIp || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="登录时间" min-width="165">
          <template #default="{ row }">
            <span class="num-font">{{ formatSessionTime(row.loginTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="最近活跃" min-width="165">
          <template #default="{ row }">
            <span class="num-font">{{ formatSessionTime(row.lastActiveTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="115" align="center">
          <template #default="{ row }">
            <el-tooltip
                v-if="row.status === 'REVOKED' && row.revokeReason"
                :content="row.revokeReason"
                placement="top"
            >
              <el-tag
                  :type="getSessionStatusMeta(row).tagType"
                  :effect="getSessionStatusMeta(row).effect"
                  size="small"
              >
                {{ getSessionStatusMeta(row).label }}
              </el-tag>
            </el-tooltip>
            <el-tag
                v-else
                :type="getSessionStatusMeta(row).tagType"
                :effect="getSessionStatusMeta(row).effect"
                size="small"
            >
              {{ getSessionStatusMeta(row).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
                v-if="row.status === 'ACTIVE' && !row.current"
                link
                type="danger"
                size="small"
                :loading="revokingSessionId === row.id"
                @click="revokeSingleSession(row)"
            >
              撤销信任
            </el-button>
            <span v-else-if="row.current" class="session-muted-note">当前设备</span>
            <span v-else class="session-muted-note num-font">{{ formatSessionTime(row.revokeTime) }}</span>
          </template>
        </el-table-column>
      </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { Monitor, Refresh } from "@element-plus/icons-vue";
import request from "@/utils/request.js";
import { formatSessionTime, getSessionStatusMeta } from "@/utils/sessionFormat.js";
import PageSkeleton from "@/components/PageSkeleton.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";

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
      `确定撤销设备「${row.deviceName || "未知设备"} (${row.clientIp || "-"})」的登录信任吗？撤销后该设备上的现有登录状态将立即失效。`,
      "撤销设备信任",
      { confirmButtonText: "确认撤销", cancelButtonText: "取消", type: "warning" }
    );
  } catch {
    return;
  }
  revokingSessionId.value = row.id;
  try {
    const res = await request.delete(`/auth/sessions/${row.id}`);
    if (res.code === 200) {
      ElMessage.success("已撤销该设备登录信任");
      await loadLoginSessions();
    } else {
      ElMessage.error(res.msg || "撤销失败");
    }
  } finally {
    revokingSessionId.value = null;
  }
};

const revokeAllOtherSessions = async () => {
  if (otherActiveSessionCount.value <= 0) return;
  try {
    await ElMessageBox.confirm(
      `确定下线除本机外的其他 ${otherActiveSessionCount.value} 个有效会话吗？所有其他设备将需要重新登录。`,
      "下线其他全部设备",
      { confirmButtonText: "确认下线", cancelButtonText: "取消", type: "warning" }
    );
  } catch {
    return;
  }
  revokingOthers.value = true;
  try {
    const res = await request.delete("/auth/sessions/others");
    if (res.code === 200) {
      const cnt = res.data?.revokedCount ?? 0;
      ElMessage.success(cnt > 0 ? `已下线其他 ${cnt} 个会话` : "暂无其他有效会话");
      await loadLoginSessions();
    } else {
      ElMessage.error(res.msg || "操作失败");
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
