<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.username"
            class="search-input"
            placeholder="输入用户名以查询"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">重置</el-button>
        <el-button type="success" :icon="Plus" @click="handleAdd">添加用户</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch">批量删除</el-button>
      </div>
    </el-card>
    <el-card style="margin-top: 10px" class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="7" />
      <template v-else>
      <div v-if="isMobileUsers" class="mobile-user-list">
        <el-empty v-if="!data.tableData.length" description="暂无用户账号数据" :image-size="68" />
        <div
            v-for="row in data.tableData"
            :key="row.id"
            class="mobile-user-card"
        >
          <div class="mobile-user-top">
            <div class="mobile-user-identity">
              <el-checkbox
                  :model-value="data.ids.includes(row.id)"
                  @change="(checked) => toggleMobileUserRow(row.id, checked)"
              />
              <div class="avatar-shimmer-ring ring-user" style="width: 36px; height: 36px; flex-shrink: 0;">
                <el-avatar :src="row.avatar" style="width: 100%; height: 100%; border-radius: 50%">
                  <img v-if="row.avatar" :src="IMAGE_FALLBACK_SRC" alt="头像加载失败" class="sr-img-fallback" />
                </el-avatar>
              </div>
              <div class="mobile-user-names">
                <div class="mobile-user-title">{{ row.username }}</div>
                <div class="mobile-user-sub">{{ row.nickname || '-' }} · #{{ row.id }}</div>
              </div>
            </div>
            <el-tag v-if="row.accountBanned === 1 || row.banned === 1" type="danger" effect="dark" size="small">账号已封禁</el-tag>
            <el-tag v-else-if="row.deregisterDeadline" type="warning" effect="dark" size="small">注销冷静期</el-tag>
            <el-tag v-else type="success" effect="light" size="small">正常登录</el-tag>
          </div>
          <div class="mobile-user-meta">
            <span>{{ row.phone || '-' }}</span>
            <span>{{ row.email || '-' }}</span>
          </div>
          <div class="mobile-user-ai-row">
            <el-tag
                v-if="row.aiBanned === 1"
                type="danger"
                effect="dark"
                size="small"
                style="cursor: pointer;"
                @click="handleOpenAiAudit(row)"
            >
              AI封禁 · {{ row.aiBanDuration || '24小时' }}
            </el-tag>
            <el-tag
                v-else
                :type="(row.aiBanCount || 0) > 0 ? 'warning' : 'primary'"
                effect="plain"
                size="small"
                style="cursor: pointer;"
                @click="handleOpenAiAudit(row)"
            >
              AI正常{{ (row.aiBanCount || 0) > 0 ? ` (累犯${row.aiBanCount}次)` : '' }}
            </el-tag>
            <el-tag
                :type="(row.violationCount24h || 0) > 0 ? 'warning' : 'info'"
                effect="light"
                size="small"
                style="cursor: pointer;"
                @click="handleOpenAiAudit(row)"
            >
              24h违规: {{ row.violationCount24h || 0 }}
            </el-tag>
          </div>
          <div class="mobile-user-actions">
            <el-button link type="primary" :icon="Edit" @click="handleUpdate(row)">编辑</el-button>
            <el-button link type="warning" :icon="Warning" @click="handleOpenAiAudit(row)">AI审核</el-button>
            <el-button
                v-if="row.accountBanned === 1 || row.banned === 1"
                link
                type="success"
                :icon="Unlock"
                @click="handleUnban(row)"
            >
              解封
            </el-button>
            <el-button
                v-else
                link
                type="warning"
                :icon="Lock"
                @click="handleOpenBan(row)"
            >
              封禁
            </el-button>
            <el-button link type="danger" :icon="Delete" @click="handleDelete(row.id)">删除</el-button>
          </div>
        </div>
      </div>

      <el-table v-else :data="data.tableData"
                :table-layout="'auto'"
                :default-sort="{ prop: 'id', order: 'descending'}"
                @selection-change="handleSelectionChange"
                >
        <template #empty>
          <el-empty description="暂无用户账号数据" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55" align="center"/>
        <el-table-column label="ID" prop="id" sortable width="80" align="center"/>
        <el-table-column label="用户名" prop="username" show-overflow-tooltip />
        <el-table-column label="昵称" prop="nickname" show-overflow-tooltip/>
        <el-table-column label="性别" prop="sex" />
        <el-table-column label="头像">
          <template #default="scope">
            <div class="avatar-shimmer-ring ring-user" style="width: 38px; height: 38px;">
              <el-avatar :src="scope.row.avatar" style="width: 100%; height: 100%; border-radius: 50%">
                <img v-if="scope.row.avatar" :src="IMAGE_FALLBACK_SRC" alt="头像加载失败" class="sr-img-fallback" />
              </el-avatar>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="手机号" prop="phone" />
        <el-table-column label="邮箱" prop="email" show-overflow-tooltip/>
        <el-table-column label="账号状态 (内容合规)" width="155" align="center">
          <template #default="scope">
            <el-tooltip
                v-if="scope.row.accountBanned === 1 || scope.row.banned === 1"
                :content="'账号封禁原因：' + (scope.row.accountBanReason || scope.row.banReason || '理财博客/计划/简介内容违规') + (scope.row.accountBanTime ? ' (' + scope.row.accountBanTime + ')' : '')"
                placement="top"
            >
              <el-tag type="danger" effect="dark" size="small">账号已封禁</el-tag>
            </el-tooltip>
            <el-tooltip
                v-else-if="scope.row.deregisterDeadline"
                :content="`自主注销冷静期中，将于 ${scope.row.deregisterDeadline} 后物理注销`"
                placement="top"
            >
              <el-tag type="warning" effect="dark" size="small">注销冷静期</el-tag>
            </el-tooltip>
            <el-tag v-else type="success" effect="light" size="small">正常登录</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="AI 对话与 24h 违规审计" width="230" align="center">
          <template #default="scope">
            <div style="display: flex; align-items: center; justify-content: center; gap: 6px; flex-wrap: wrap;">
              <el-tooltip
                  v-if="scope.row.aiBanned === 1"
                  :content="`第 ${scope.row.aiBanCount || scope.row.aiBanLevel || 1} 次封禁 (${scope.row.aiBanDuration || '24小时'}) | 原因：${scope.row.aiBanReason || '24h违规超限'} | 到期：${scope.row.aiBanExpireTime || '永久'}`"
                  placement="top"
              >
                <el-tag type="danger" effect="dark" size="small" style="cursor: pointer;" @click="handleOpenAiAudit(scope.row)">
                  AI封禁 · {{ scope.row.aiBanDuration || '24小时' }}
                </el-tag>
              </el-tooltip>
              <el-tag
                  v-else
                  :type="(scope.row.aiBanCount || 0) > 0 ? 'warning' : 'primary'"
                  effect="plain"
                  size="small"
                  style="cursor: pointer;"
                  @click="handleOpenAiAudit(scope.row)"
              >
                AI正常{{ (scope.row.aiBanCount || 0) > 0 ? ` (累犯${scope.row.aiBanCount}次)` : '' }}
              </el-tag>

              <el-tag
                  :type="(scope.row.violationCount24h || 0) > 0 ? 'warning' : 'info'"
                  effect="light"
                  size="small"
                  style="cursor: pointer;"
                  @click="handleOpenAiAudit(scope.row)"
              >
                24h违规: {{ scope.row.violationCount24h || 0 }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="248" align="center" fixed="right">
          <template #default="scope">
            <div class="table-action-group user-action-wrap">
              <el-button
                  link
                  type="primary"
                  @click="handleUpdate(scope.row)"
                  :icon="Edit">
                编辑
              </el-button>
              <el-button
                  link
                  type="warning"
                  @click="handleOpenAiAudit(scope.row)"
                  :icon="Warning"
              >
                AI审核
              </el-button>
              <el-button
                  v-if="scope.row.accountBanned === 1 || scope.row.banned === 1"
                  link
                  type="success"
                  @click="handleUnban(scope.row)"
                  :icon="Unlock"
              >
                解封
              </el-button>
              <el-button
                  v-else
                  link
                  type="warning"
                  @click="handleOpenBan(scope.row)"
                  :icon="Lock"
              >
                封禁
              </el-button>
              <el-button
                  link
                  type="danger"
                  @click="handleDelete(scope.row.id)"
                  :icon="Delete"
              >
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div style="margin-top: 15px">
        <el-pagination
            @current-change="load"
            @size-change="load"
            v-model:current-page="data.pageNum"
            v-model:page-size="data.pageSize"
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="data.total"
        />
      </div>
      </template>
    </el-card>

    <el-dialog v-model="data.formVisible" title="用户信息" width="min(calc(560px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form ref="formRef" :rules="data.rules" :model="data.form" style="padding: 10px 24px 0 16px;" label-position="right" label-width="auto">
        <el-form-item label="用户名" prop="username">
          <el-input :disabled="data.form.id" v-model="data.form.username" autocomplete="off" placeholder="请输入用户名" clearable/>
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="data.form.nickname" autocomplete="off" placeholder="请输入昵称" clearable/>
        </el-form-item>
        <el-form-item label="性别" prop="sex">
          <el-radio-group v-model="data.form.sex">
            <el-radio value="男">
              <el-icon style="padding-right: 5px"><Male /></el-icon>男
            </el-radio>
            <el-radio value="女">
              <el-icon style="padding-right: 5px"><Female /></el-icon>女
            </el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="data.form.phone" autocomplete="off" placeholder="请输入手机号" clearable/>
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="data.form.email" autocomplete="off" placeholder="请输入邮箱" clearable/>
        </el-form-item>
        <el-form-item label="生日" prop="birth">
          <el-date-picker
              style="width: 100%"
              v-model="data.form.birth"
              type="date"
              placeholder="请选择日期"
              format="YYYY/MM/DD"
              value-format="YYYY-MM-DD"
              clearable
          />
        </el-form-item>
        <el-form-item label="头像">
          <el-upload
              class="avatar-uploader"
              :action="uploadActionUrl"
              :show-file-list="false"
              :on-success="handleAvatarSuccess"
          >
            <img v-if="data.form.avatar" :src="data.form.avatar" alt="用户头像预览" class="avatar" @error="handleImageError" />
            <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
          </el-upload>
        </el-form-item>
        <el-form-item label="个人简介" prop="descriptiontext">
          <el-input v-model="data.form.descriptiontext" autocomplete="off" placeholder="介绍一下自己吧" type="textarea" :autosize="{ minRows: 1, maxRows: 6 }" maxlength="200" show-word-limit/>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.formVisible = false">取消</el-button>
          <el-button type="primary" @click="save">
            保存
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 账号封禁弹窗：仅针对理财博客、存钱计划、个人简介等社区内容违规 -->
    <el-dialog v-model="data.banVisible" title="封禁违规账号（理财博客 / 存钱计划 / 个人简介违规）" width="min(calc(500px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form :model="data.banForm" label-position="top" style="padding: 4px 10px 0;">
        <el-alert
            title="注意：全账号封禁仅适用于「理财博客」、「存钱计划」或「个人简介」出现违规违禁内容。封禁后该用户将被强制下线且无法登录。若仅需限制 AI 对话功能，请使用【AI审核】。"
            type="warning"
            :closable="false"
            show-icon
            style="margin-bottom: 14px;"
        />
        <el-form-item label="目标账号">
          <el-input :model-value="data.banForm.username + (data.banForm.nickname ? ' (' + data.banForm.nickname + ')' : '')" disabled />
        </el-form-item>
        <el-form-item label="快捷违规原因（博客 / 计划 / 简介违规）">
          <div style="display: flex; flex-wrap: wrap; gap: 6px;">
            <el-tag
                v-for="preset in banReasonPresets"
                :key="preset"
                size="small"
                effect="plain"
                style="cursor: pointer;"
                @click="data.banForm.banReason = preset"
            >
              {{ preset }}
            </el-tag>
          </div>
        </el-form-item>
        <el-form-item label="封禁原因说明（将展示给被封禁用户）">
          <el-input
              v-model="data.banForm.banReason"
              type="textarea"
              :rows="3"
              maxlength="120"
              show-word-limit
              placeholder="请输入账号封禁原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.banVisible = false">取消</el-button>
          <el-button type="danger" :loading="banningAccount" :disabled="banningAccount" @click="confirmBan">确认封禁账号</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- AI 安全审计与阶梯封禁统一审核弹窗 -->
    <el-dialog
        v-model="data.aiAuditVisible"
        :title="`AI 安全审计与阶梯封禁管理 — ${data.aiAuditRow.username || ''}`"
        width="min(calc(720px * var(--app-font-scale, 1)), 94vw)"
        :close-on-click-modal="false"
        append-to-body
        destroy-on-close
    >
      <div style="padding: 0 6px;">
        <!-- 阶梯规则提示 -->
        <el-alert
            title="阶梯式 AI 封禁规则：24 小时内累计违规超过 10 次将自动封禁 AI 对话功能。第 1 次封禁 24 小时 · 第 2 次封禁 3 天 · 第 3 次封禁 1 个月 · 第 4 次永久封禁。管理员可在此统一审核、解除或降级处罚。"
            type="info"
            :closable="false"
            show-icon
            style="margin-bottom: 14px;"
        />

        <!-- 当前封禁状态概览卡片 -->
        <div style="padding: 12px 16px; border-radius: 10px; background: var(--el-fill-color-light); margin-bottom: 16px; display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px;">
          <div>
            <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 6px;">
              <span style="font-weight: 700; font-size: 14px;">当前 AI 权限状态：</span>
              <el-tag v-if="data.aiAuditRow.aiBanned === 1" type="danger" effect="dark" size="small">
                已封禁（第 {{ data.aiAuditRow.aiBanLevel || 1 }} 档 · {{ data.aiAuditRow.aiBanDuration || '24小时' }}）
              </el-tag>
              <el-tag v-else type="success" effect="dark" size="small">正常可用</el-tag>
              <el-tag type="warning" effect="plain" size="small">
                累计触发封禁：{{ data.aiAuditRow.aiBanCount || 0 }} 次
              </el-tag>
              <el-tag type="info" effect="plain" size="small">
                24h 内违规：{{ data.aiAuditLogs.length }} 次
              </el-tag>
            </div>
            <div v-if="data.aiAuditRow.aiBanned === 1" style="font-size: 12.5px; color: var(--el-text-color-regular); line-height: 1.6;">
              <div><strong>封禁原因：</strong>{{ data.aiAuditRow.aiBanReason || '24 小时内累计违规超过 10 次自动处分' }}</div>
              <div>
                <strong>封禁时间：</strong>{{ data.aiAuditRow.aiBanTime || '-' }}
                <span style="margin: 0 8px;">|</span>
                <strong>封禁时长：</strong>{{ data.aiAuditRow.aiBanDuration || '24小时' }}
                <span style="margin: 0 8px;">|</span>
                <strong>预计解封：</strong>{{ data.aiAuditRow.aiBanExpireTime || '永久' }}
              </div>
            </div>
          </div>

          <div style="display: flex; gap: 8px; flex-wrap: wrap;">
            <el-button
                v-if="data.aiAuditRow.aiBanned === 1"
                type="success"
                size="small"
                @click="submitAiAudit('UNBAN', false)"
            >
              解除当前封禁
            </el-button>
            <el-button
                v-if="data.aiAuditRow.aiBanned === 1 || (data.aiAuditRow.aiBanCount || 0) > 0"
                type="primary"
                plain
                size="small"
                @click="submitAiAudit('UNBAN', true)"
            >
              解封并重置累犯阶梯为 0
            </el-button>
          </div>
        </div>

        <!-- 审核降级 / 手动调整处罚档位 -->
        <el-card shadow="never" style="margin-bottom: 16px;">
          <template #header>
            <div style="display: flex; align-items: center; justify-content: space-between;">
              <span style="font-weight: 700; font-size: 13.5px;">管理员审核降级 / 调整 AI 封禁档位</span>
              <span style="font-size: 12px; color: var(--el-text-color-secondary);">支持将永久/长时封禁降级为低档位，或手动执行阶梯封禁</span>
            </div>
          </template>
          <el-form :model="data.aiAuditForm" label-position="top">
            <el-form-item label="选择目标处罚档位">
              <el-radio-group v-model="data.aiAuditForm.targetLevel">
                <el-radio-button :value="1">第 1 档：24 小时</el-radio-button>
                <el-radio-button :value="2">第 2 档：3 天</el-radio-button>
                <el-radio-button :value="3">第 3 档：1 个月</el-radio-button>
                <el-radio-button :value="4">第 4 档：永久封禁</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="审核处理原因说明（必填，将同步发送通知并写入审计台账）">
              <el-input
                  v-model="data.aiAuditForm.reason"
                  placeholder="请输入封禁、降级或解封原因（必填）"
                  maxlength="140"
                  show-word-limit
              />
            </el-form-item>
            <div style="display: flex; justify-content: flex-end; gap: 8px;">
              <el-button
                  v-if="data.aiAuditRow.aiBanned === 1 && data.aiAuditForm.targetLevel < (data.aiAuditRow.aiBanLevel || 4)"
                  type="warning"
                  @click="submitAiAudit('DOWNGRADE')"
              >
                确认降级为第 {{ data.aiAuditForm.targetLevel }} 档
              </el-button>
              <el-button
                  type="danger"
                  plain
                  @click="submitAiAudit('BAN')"
              >
                应用第 {{ data.aiAuditForm.targetLevel }} 档 AI 封禁
              </el-button>
            </div>
          </el-form>
        </el-card>

        <!-- 24 小时内 AI 违规行为记录表格 -->
        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px;">
          <span style="font-weight: 700; font-size: 13.5px;">最近 24 小时内 AI 违规拦截记录（共 {{ data.aiAuditLogs.length }} 条）</span>
          <el-button
              v-if="data.aiAuditLogs.length > 0"
              link
              type="danger"
              size="small"
              @click="submitAiAudit('CLEAR_VIOLATIONS')"
          >
            清空 24h 违规记录
          </el-button>
        </div>
        <el-table :data="data.aiAuditLogs" size="small" border max-height="230" empty-text="最近 24 小时内无任何 AI 违规行为记录">
          <el-table-column label="时间" prop="time" width="155" />
          <el-table-column label="拦截防线" prop="source" width="135" />
          <el-table-column label="违规类型" prop="category" width="175" show-overflow-tooltip />
          <el-table-column label="拦截摘要" prop="snippet" show-overflow-tooltip />
          <el-table-column label="状态" width="85" align="center">
            <template #default="scope">
              <el-tag :type="scope.row.settled ? 'info' : 'warning'" size="small">
                {{ scope.row.settled ? '已处分' : '计次中' }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.aiAuditVisible = false">关闭</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {onBeforeUnmount, onMounted, reactive, ref} from "vue";
import {Delete, Edit, Female, Lock, Male, Plus, Search, Unlock, Warning, Refresh} from "@element-plus/icons-vue";
import {request} from "@/utils/request.js";
import { buildApiUrl } from "@/utils/apiBase.js";

const uploadActionUrl = buildApiUrl('/files/upload');
import {ElMessage, ElMessageBox} from 'element-plus'
import { validatePhoneRule, validateEmailRule } from "@/utils/validator.js";
import { getStoredLoginUser } from "@/utils/auth.js";
import { IMAGE_FALLBACK_SRC, handleImageError } from "@/utils/imageFallback.js";
import PageSkeleton from "@/components/PageSkeleton.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";

const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer();
const banningAccount = ref(false);
const userMobileMedia =
  typeof window !== "undefined" && typeof window.matchMedia === "function"
    ? window.matchMedia("(max-width: 768px)")
    : null;
const isMobileUsers = ref(Boolean(userMobileMedia?.matches));

const handleUserMobileChange = (event) => {
  isMobileUsers.value = Boolean(event?.matches);
};

const toggleMobileUserRow = (id, checked) => {
  if (!id) return;
  if (checked && !data.ids.includes(id)) {
    data.ids = [...data.ids, id];
  } else if (!checked) {
    data.ids = data.ids.filter((item) => item !== id);
  }
};

onMounted(() => {
  userMobileMedia?.addEventListener("change", handleUserMobileChange);
});

onBeforeUnmount(() => {
  userMobileMedia?.removeEventListener("change", handleUserMobileChange);
});

// 账号封禁原因预设：严格对应理财博客、存钱计划、个人简介等社区内容违规
const banReasonPresets = [
  '理财博客包含违禁、低俗或违法违规内容，违反《星界用户服务协议》',
  '存钱计划标题或详情存在违规导流、欺诈或不良信息',
  '个人简介或昵称包含违禁敏感词汇、冒充官方或恶意营销信息',
  '多次在理财博客/存钱计划/个人简介中发布违规内容，屡教不改'
]

const data = reactive({
  user: getStoredLoginUser(),
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  formVisible: false,
  banVisible: false,
  banForm: {
    id: null,
    username: '',
    nickname: '',
    banReason: ''
  },
  aiAuditVisible: false,
  aiAuditRow: {},
  aiAuditLogs: [],
  aiAuditForm: {
    targetLevel: 1,
    reason: ''
  },
  ids:[],
  rules: {
    username: [
      { required: true, message: '请输入有效的用户名', trigger: 'blur' }
    ],
    phone: [
      { required: true, message: '请输入有效的手机号', trigger: 'blur' },
      { validator: validatePhoneRule, trigger: 'blur' }
    ],
    email: [
      { required: true, message: '请输入有效的邮箱地址', trigger: 'blur' },
      { validator: validateEmailRule, trigger: 'blur' }
    ]
  }
})

const formRef = ref()

const load = () => {
  const seq = beginLoad()
  request.get('/users', {
    params: {
      pageNum: data.pageNum,
      pageSize: data.pageSize,
      username: data.username,
    }
  }).then(res => {
    data.tableData = res.data.list
    data.total = res.data.total
    data.ids = []
  }).finally(() => {
    endLoad(seq)
  })
}
load()

const handleSearch = () => {
  data.pageNum = 1
  load()
}

const reset = () => {
  data.username = null
  data.pageNum = 1
  load()
}

const handleAdd = () => {
  data.form = {}
  data.formVisible = true
}

const handleUpdate = (row) => {
  data.form = JSON.parse(JSON.stringify(row))
  data.formVisible = true
}

const handleOpenAiAudit = (row) => {
  data.aiAuditRow = JSON.parse(JSON.stringify(row))
  let logs = []
  try {
    logs = JSON.parse(row.violationLogs || '[]')
  } catch {
    logs = []
  }
  data.aiAuditLogs = Array.isArray(logs) ? logs.slice().reverse() : []
  const currentLvl = row.aiBanLevel || 1
  data.aiAuditForm = {
    targetLevel: row.aiBanned === 1 && currentLvl > 1 ? currentLvl - 1 : currentLvl,
    reason: row.aiBanReason || ''
  }
  data.aiAuditVisible = true
}

const submitAiAudit = (action, resetCount = false) => {
  const userId = data.aiAuditRow.id
  if (!userId) return
  if (action !== 'CLEAR_VIOLATIONS' && !String(data.aiAuditForm.reason || '').trim()) {
    ElMessage.warning('请填写 AI 安全审核处理理由')
    return
  }
  request.put('/users/ai-ban', {
    userId,
    action,
    resetCount,
    targetLevel: data.aiAuditForm.targetLevel,
    reason: String(data.aiAuditForm.reason || '').trim()
  }).then(res => {
    if (res.code === 200) {
      ElMessage.success('AI 安全审核操作已生效')
      request.get('/users', {
        params: {
          pageNum: data.pageNum,
          pageSize: data.pageSize,
          username: data.username,
        }
      }).then(pageRes => {
        data.tableData = pageRes.data.list
        data.total = pageRes.data.total
        const updated = data.tableData.find(u => u.id === userId)
        if (updated) {
          handleOpenAiAudit(updated)
        } else {
          data.aiAuditVisible = false
        }
      })
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  })
}

const handleOpenBan = (row) => {
  data.banForm = {
    id: row.id,
    username: row.username,
    nickname: row.nickname,
    banReason: banReasonPresets[0]
  }
  data.banVisible = true
}

const confirmBan = () => {
  if (banningAccount.value) return
  banningAccount.value = true
  request.put('/users/ban', {
    id: data.banForm.id,
    banned: 1,
    banReason: data.banForm.banReason
  }).then(res => {
    if (res.code === 200) {
      ElMessage.success(`已封禁账号 ${data.banForm.username}`)
      data.banVisible = false
      load()
    } else {
      ElMessage.error(res.msg)
    }
  }).finally(() => {
    banningAccount.value = false
  })
}

const handleUnban = async (row) => {
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: '解封用户账号确认',
    message: `确认解除用户「${row.username}」的封禁状态吗？请填写解封理由（将通知该用户）：`,
    confirmText: '确认解封',
    type: 'info',
  })
  if (!reason) return
  request.put('/users/ban', {
    id: row.id,
    banned: 0,
    banReason: reason
  }).then(res => {
    if (res.code === 200) {
      ElMessage.success(`已解除账号 ${row.username} 的封禁`)
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const handleDelete = async (id) => {
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: '删除用户确认',
    message: '删除用户将移入 30 天冷静期，请填写删除理由：',
    confirmText: '确认删除',
  })
  if (!reason) return
  request.delete('/users/' + id, { params: { reason } }).then(res => {
    if (res.code === 200) {
      ElMessage.success('操作成功')
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const handleSelectionChange = (rows) => {
  data.ids = rows.map(row => row.id)
}

const save = () => {
  formRef.value.validate((valid) => {
    if (valid) {
      data.form.id ? update() : add()
    }
  })
}

const add = () => {
  const username = data.form.username
  request.post('/users', data.form).then(res => {
    if (res.code === 200) {
      data.formVisible = false
      load()
      const defaultPassword = res.data || '123456'
      ElMessageBox.alert(
          `<div style="font-size: 14px; line-height: 1.8;">
            <p>普通用户账户 <b>${username}</b> 已成功创建！</p>
            <p>系统已为其分配初始默认密码：</p>
            <div style="display: flex; align-items: center; justify-content: center; gap: 10px; margin: 12px 0;">
              <span style="padding: 8px 16px; background: rgba(22, 119, 255, 0.08); border: 1px dashed #1677ff; border-radius: 8px; font-family: monospace; font-size: 16px; font-weight: bold; color: #1677ff; letter-spacing: 1px; user-select: all;">
                ${defaultPassword}
              </span>
              <button
                type="button"
                onclick="window.__copyTempPassword(this, '${defaultPassword}')"
                title="点击复制初始密码"
                style="display: inline-flex; align-items: center; gap: 5px; padding: 7px 14px; background: #1677ff; color: #ffffff; border: none; border-radius: 6px; font-size: 13px; font-weight: 500; cursor: pointer; transition: all 0.2s ease; box-shadow: 0 2px 8px rgba(22, 119, 255, 0.28);"
              >
                <svg viewBox="0 0 1024 1024" width="13" height="13" fill="currentColor" style="vertical-align: -1px;"><path d="M768 832a64 64 0 0 1-64 64H256a64 64 0 0 1-64-64V384a64 64 0 0 1 64-64h448a64 64 0 0 1 64 64v448z m64-576V192a64 64 0 0 0-64-64H320a64 64 0 0 0-64 64v64h448a64 64 0 0 1 64 64v320h64a64 64 0 0 0 64-64V256z"></path></svg>
                <span>点击复制</span>
              </button>
            </div>
            <p style="color: #f59e0b; font-size: 12.5px;">请复制并告知该用户。用户首次登录时将提示修改密码。</p>
          </div>`,
          '用户创建成功',
          {
            dangerouslyUseHTMLString: true,
            confirmButtonText: '我已复制并知晓',
            type: 'success'
          }
      )
    } else {
      ElMessage.error(res.msg || '添加失败')
    }
  })
}

const update = () => {
  request.put('/users/' + data.form.id, data.form).then(res => {
    if (res.code === 200) {
      ElMessage.success('操作成功')
      data.formVisible = false
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const delBatch = async () => {
  if (data.ids.length === 0) {
    ElMessage.warning('请选择数据')
    return
  }
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: '批量删除用户确认',
    message: `确认删除选中的 ${data.ids.length} 位用户吗？将保留 30 天冷静期，请填写删除理由：`,
    confirmText: '确认删除',
  })
  if (!reason) return
  request.delete('/users/batch', { data: { ids: data.ids, reason } }).then(res => {
    if (res.code === 200) {
      ElMessage.success('操作成功')
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const handleAvatarSuccess = (res) => {
  data.form.avatar = res.data
}
</script>

<style scoped>
.avatar-uploader {
  width: 100%;
  margin-bottom: 20px;
}
.avatar-uploader .avatar {
  width: 80px;
  height: 80px;
  display: block;
}
.user-action-wrap {
  flex-wrap: wrap;
  justify-content: center;
  gap: 4px 6px;
}
.mobile-user-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.mobile-user-card {
  padding: 12px 13px;
  border-radius: 10px;
  border: 1px solid var(--el-border-color-light);
  background: var(--el-fill-color-blank);
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.mobile-user-top,
.mobile-user-identity,
.mobile-user-ai-row,
.mobile-user-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.mobile-user-top {
  justify-content: space-between;
}
.mobile-user-names {
  min-width: 0;
}
.mobile-user-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}
.mobile-user-sub,
.mobile-user-meta {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.mobile-user-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
}
.mobile-user-actions {
  justify-content: flex-end;
  padding-top: 6px;
  border-top: 1px dashed var(--el-border-color-lighter);
}
</style>

<style>
.avatar-uploader .el-upload {
  border: 1px dashed var(--el-border-color);
  border-radius: 50%;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: var(--el-transition-duration-fast);
}

.avatar-uploader .el-upload:hover {
  border-color: var(--el-color-primary);
}

.el-icon.avatar-uploader-icon {
  font-size: 28px;
  color: #8c939d;
  width: 80px;
  height: 80px;
  text-align: center;
}
</style>
