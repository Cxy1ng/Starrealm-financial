<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.username"
            class="search-input"
            :placeholder="t('admin.user.searchPh')"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('admin.user.searchBtn') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">{{ t('admin.user.resetBtn') }}</el-button>
        <el-button type="success" :icon="Plus" @click="handleAdd">{{ t('admin.user.addBtn') }}</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch">{{ t('admin.user.batchDeleteBtn') }}</el-button>
      </div>
    </el-card>
    <el-card style="margin-top: 10px" class="sr-table-shell">
      <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
      <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="7" />
      <template v-else>
      <div v-if="isMobileUsers" class="mobile-user-list">
        <el-empty v-if="!data.tableData.length" :description="t('admin.user.emptyText')" :image-size="68" />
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
                  <img v-if="row.avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('admin.user.avatarFallbackAlt')" class="sr-img-fallback" />
                </el-avatar>
              </div>
              <div class="mobile-user-names">
                <div class="mobile-user-title">{{ row.username }}</div>
                <div class="mobile-user-sub">{{ row.nickname || '-' }} · #{{ row.id }}</div>
              </div>
            </div>
            <el-tag v-if="row.accountBanned === 1 || row.banned === 1" type="danger" effect="dark" size="small">{{ t('admin.user.statusBanned') }}</el-tag>
            <el-tag v-else-if="row.deregisterDeadline" type="warning" effect="dark" size="small">{{ t('admin.user.statusDeregister') }}</el-tag>
            <el-tag v-else type="success" effect="light" size="small">{{ t('admin.user.statusNormal') }}</el-tag>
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
              {{ t('admin.user.aiBannedDuration', { duration: translateBanDuration(row.aiBanDuration || '24小时', currentLocaleRef) }) }}
            </el-tag>
            <el-tag
                v-else
                :type="(row.aiBanCount || 0) > 0 ? 'warning' : 'primary'"
                effect="plain"
                size="small"
                style="cursor: pointer;"
                @click="handleOpenAiAudit(row)"
            >
              {{ t('admin.user.aiNormal') + ((row.aiBanCount || 0) > 0 ? t('admin.user.aiRepeatCount', { count: row.aiBanCount }) : '') }}
            </el-tag>
            <el-tag
                :type="(row.violationCount24h || 0) > 0 ? 'warning' : 'info'"
                effect="light"
                size="small"
                style="cursor: pointer;"
                @click="handleOpenAiAudit(row)"
            >
              {{ t('admin.user.violations24h', { count: row.violationCount24h || 0 }) }}
            </el-tag>
          </div>
          <div class="mobile-user-actions">
            <el-button link type="primary" :icon="Edit" @click="handleUpdate(row)">{{ t('admin.user.editBtn') }}</el-button>
            <el-button link type="warning" :icon="Warning" @click="handleOpenAiAudit(row)">{{ t('admin.user.aiAuditBtn') }}</el-button>
            <el-button
                v-if="row.accountBanned === 1 || row.banned === 1"
                link
                type="success"
                :icon="Unlock"
                @click="handleUnban(row)"
            >
              {{ t('admin.user.unbanBtn') }}
            </el-button>
            <el-button
                v-else
                link
                type="warning"
                :icon="Lock"
                @click="handleOpenBan(row)"
            >
              {{ t('admin.user.banBtn') }}
            </el-button>
            <el-button link type="danger" :icon="Delete" @click="handleDelete(row.id)">{{ t('admin.user.deleteBtn') }}</el-button>
          </div>
        </div>
      </div>

      <el-table v-else :data="data.tableData"
                :table-layout="'auto'"
                :default-sort="{ prop: 'id', order: 'descending'}"
                @selection-change="handleSelectionChange"
                >
        <template #empty>
          <el-empty :description="t('admin.user.emptyText')" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55" align="center"/>
        <el-table-column :label="t('admin.user.colId')" prop="id" sortable width="80" align="center"/>
        <el-table-column :label="t('admin.user.colUsername')" prop="username" show-overflow-tooltip />
        <el-table-column :label="t('admin.user.colNickname')" prop="nickname" show-overflow-tooltip/>
        <el-table-column :label="t('admin.user.colGender')">
          <template #default="scope">{{ translateGender(scope.row.sex, currentLocaleRef) || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('admin.user.colAvatar')">
          <template #default="scope">
            <div class="avatar-shimmer-ring ring-user" style="width: 38px; height: 38px;">
              <el-avatar :src="scope.row.avatar" style="width: 100%; height: 100%; border-radius: 50%">
                <img v-if="scope.row.avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('admin.user.avatarFallbackAlt')" class="sr-img-fallback" />
              </el-avatar>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.user.colPhone')" prop="phone" />
        <el-table-column :label="t('admin.user.colEmail')" prop="email" show-overflow-tooltip/>
        <el-table-column :label="t('admin.user.colStatusCompliance')" min-width="175" align="center">
          <template #default="scope">
            <el-tooltip
                v-if="scope.row.accountBanned === 1 || scope.row.banned === 1"
                :content="t('admin.user.accountBanTip', { reason: scope.row.accountBanReason || scope.row.banReason || t('admin.user.defaultBanReason') }) + (scope.row.accountBanTime ? ' (' + formatTime(scope.row.accountBanTime) + ')' : '')"
                placement="top"
            >
              <el-tag type="danger" effect="dark" size="small">{{ t('admin.user.statusBanned') }}</el-tag>
            </el-tooltip>
            <el-tooltip
                v-else-if="scope.row.deregisterDeadline"
                :content="t('admin.user.deregisterTip', { time: formatTime(scope.row.deregisterDeadline) })"
                placement="top"
            >
              <el-tag type="warning" effect="dark" size="small">{{ t('admin.user.statusDeregister') }}</el-tag>
            </el-tooltip>
            <el-tag v-else type="success" effect="light" size="small">{{ t('admin.user.statusNormal') }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.user.colAiAudit')" min-width="245" align="center">
          <template #default="scope">
            <div style="display: flex; align-items: center; justify-content: center; gap: 6px; flex-wrap: wrap;">
              <el-tooltip
                  v-if="scope.row.aiBanned === 1"
                  :content="t('admin.user.aiBanTip', {
                    level: scope.row.aiBanCount || scope.row.aiBanLevel || 1,
                    duration: translateBanDuration(scope.row.aiBanDuration || '24小时', currentLocaleRef),
                    reason: scope.row.aiBanReason || t('admin.user.defaultAiBanReason'),
                    expire: formatAiExpireTime(scope.row.aiBanExpireTime)
                  })"
                  placement="top"
              >
                <el-tag type="danger" effect="dark" size="small" style="cursor: pointer;" @click="handleOpenAiAudit(scope.row)">
                  {{ t('admin.user.aiBannedDuration', { duration: translateBanDuration(scope.row.aiBanDuration || '24小时', currentLocaleRef) }) }}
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
                {{ t('admin.user.aiNormal') + ((scope.row.aiBanCount || 0) > 0 ? t('admin.user.aiRepeatCount', { count: rowOrCount(scope.row) }) : '') }}
              </el-tag>

              <el-tag
                  :type="(scope.row.violationCount24h || 0) > 0 ? 'warning' : 'info'"
                  effect="light"
                  size="small"
                  style="cursor: pointer;"
                  @click="handleOpenAiAudit(scope.row)"
              >
                {{ t('admin.user.violations24h', { count: scope.row.violationCount24h || 0 }) }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.user.colActions')" width="265" align="center" fixed="right">
          <template #default="scope">
            <div class="table-action-group user-action-wrap">
              <el-button
                  link
                  type="primary"
                  @click="handleUpdate(scope.row)"
                  :icon="Edit">
                {{ t('admin.user.editBtn') }}
              </el-button>
              <el-button
                  link
                  type="warning"
                  @click="handleOpenAiAudit(scope.row)"
                  :icon="Warning"
              >
                {{ t('admin.user.aiAuditBtn') }}
              </el-button>
              <el-button
                  v-if="scope.row.accountBanned === 1 || scope.row.banned === 1"
                  link
                  type="success"
                  @click="handleUnban(scope.row)"
                  :icon="Unlock"
              >
                {{ t('admin.user.unbanBtn') }}
              </el-button>
              <el-button
                  v-else
                  link
                  type="warning"
                  @click="handleOpenBan(scope.row)"
                  :icon="Lock"
              >
                {{ t('admin.user.banBtn') }}
              </el-button>
              <el-button
                  link
                  type="danger"
                  @click="handleDelete(scope.row.id)"
                  :icon="Delete"
              >
                {{ t('admin.user.deleteBtn') }}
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

    <el-dialog v-model="data.formVisible" :title="t('admin.user.dialogTitle')" width="min(calc(560px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form ref="formRef" :rules="formRules" :model="data.form" style="padding: 10px 24px 0 16px;" label-position="right" label-width="auto">
        <el-form-item :label="t('admin.user.colUsername')" prop="username">
          <el-input :disabled="Boolean(data.form.id)" v-model="data.form.username" autocomplete="off" :placeholder="t('admin.user.usernamePh')" clearable/>
        </el-form-item>
        <el-form-item :label="t('admin.user.colNickname')" prop="nickname">
          <el-input v-model="data.form.nickname" autocomplete="off" :placeholder="t('admin.user.nicknamePh')" clearable/>
        </el-form-item>
        <el-form-item :label="t('admin.user.genderLabel')" prop="sex">
          <el-radio-group v-model="data.form.sex">
            <el-radio value="男">
              <el-icon style="padding-right: 5px"><Male /></el-icon>{{ translateGender('男', currentLocaleRef) }}
            </el-radio>
            <el-radio value="女">
              <el-icon style="padding-right: 5px"><Female /></el-icon>{{ translateGender('女', currentLocaleRef) }}
            </el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('admin.user.colPhone')" prop="phone">
          <el-input v-model="data.form.phone" autocomplete="off" :placeholder="t('admin.user.phonePh')" clearable/>
        </el-form-item>
        <el-form-item :label="t('admin.user.colEmail')" prop="email">
          <el-input v-model="data.form.email" autocomplete="off" :placeholder="t('admin.user.emailPh')" clearable/>
        </el-form-item>
        <el-form-item :label="t('admin.user.birthLabel')" prop="birth">
          <el-date-picker
              style="width: 100%"
              v-model="data.form.birth"
              type="date"
              :placeholder="t('admin.user.birthPh')"
              :format="datePickerDisplayFormat"
              value-format="YYYY-MM-DD"
              clearable
          />
        </el-form-item>
        <el-form-item :label="t('admin.user.colAvatar')">
          <el-upload
              class="avatar-uploader"
              :action="uploadActionUrl"
              :show-file-list="false"
              :on-success="handleAvatarSuccess"
          >
            <img v-if="data.form.avatar" :src="data.form.avatar" :alt="t('admin.user.avatarPreviewAlt')" class="avatar" @error="handleImageError" />
            <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
          </el-upload>
        </el-form-item>
        <el-form-item :label="t('admin.user.bioLabel')" prop="descriptiontext">
          <el-input v-model="data.form.descriptiontext" autocomplete="off" :placeholder="t('admin.user.bioPh')" type="textarea" :autosize="{ minRows: 1, maxRows: 6 }" maxlength="200" show-word-limit/>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.formVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" @click="save">
            {{ t('common.save') }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 账号封禁弹窗：仅针对理财博客、存钱计划、个人简介等社区内容违规 -->
    <el-dialog v-model="data.banVisible" :title="t('admin.user.banDialogTitle')" width="min(calc(500px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form :model="data.banForm" label-position="top" style="padding: 4px 10px 0;">
        <el-alert
            :title="t('admin.user.banAlertTitle')"
            type="warning"
            :closable="false"
            show-icon
            style="margin-bottom: 14px;"
        />
        <el-form-item :label="t('admin.user.banTargetLabel')">
          <el-input :model-value="data.banForm.username + (data.banForm.nickname ? ' (' + data.banForm.nickname + ')' : '')" disabled />
        </el-form-item>
        <el-form-item :label="t('admin.user.banPresetLabel')">
          <div style="display: flex; flex-wrap: wrap; gap: 6px;">
            <el-tag
                v-for="preset in banReasonPresets"
                :key="preset"
                size="small"
                effect="plain"
                style="cursor: pointer; white-space: normal; height: auto; padding: 4px 8px; line-height: 1.4;"
                @click="data.banForm.banReason = preset"
            >
              {{ preset }}
            </el-tag>
          </div>
        </el-form-item>
        <el-form-item :label="t('admin.user.banReasonLabel')">
          <el-input
              v-model="data.banForm.banReason"
              type="textarea"
              :rows="3"
              maxlength="120"
              show-word-limit
              :placeholder="t('admin.user.banReasonPh')"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.banVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="danger" :loading="banningAccount" :disabled="banningAccount" @click="confirmBan">{{ t('admin.user.banConfirmBtn') }}</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- AI 安全审计与阶梯封禁统一审核弹窗 -->
    <el-dialog
        v-model="data.aiAuditVisible"
        :title="t('admin.user.aiAuditTitle', { username: data.aiAuditRow.username || '' })"
        width="min(calc(720px * var(--app-font-scale, 1)), 94vw)"
        :close-on-click-modal="false"
        append-to-body
        destroy-on-close
    >
      <div style="padding: 0 6px;">
        <!-- 阶梯规则提示 -->
        <el-alert
            :title="t('admin.user.aiAuditRuleAlert')"
            type="info"
            :closable="false"
            show-icon
            style="margin-bottom: 14px;"
        />

        <!-- 当前封禁状态概览卡片 -->
        <div style="padding: 12px 16px; border-radius: 10px; background: var(--el-fill-color-light); margin-bottom: 16px; display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px;">
          <div>
            <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 6px; flex-wrap: wrap;">
              <span style="font-weight: 700; font-size: 14px;">{{ t('admin.user.aiStatusTitle') }}</span>
              <el-tag v-if="data.aiAuditRow.aiBanned === 1" type="danger" effect="dark" size="small">
                {{ t('admin.user.aiStatusBannedTag', {
                  level: data.aiAuditRow.aiBanLevel || 1,
                  duration: translateBanDuration(data.aiAuditRow.aiBanDuration || '24小时', currentLocaleRef)
                }) }}
              </el-tag>
              <el-tag v-else type="success" effect="dark" size="small">{{ t('admin.user.aiStatusNormalTag') }}</el-tag>
              <el-tag type="warning" effect="plain" size="small">
                {{ t('admin.user.aiTotalBansTag', { count: data.aiAuditRow.aiBanCount || 0 }) }}
              </el-tag>
              <el-tag type="info" effect="plain" size="small">
                {{ t('admin.user.aiViolationsTag', { count: data.aiAuditLogs.length }) }}
              </el-tag>
            </div>
            <div v-if="data.aiAuditRow.aiBanned === 1" style="font-size: 12.5px; color: var(--el-text-color-regular); line-height: 1.6;">
              <div><strong>{{ t('admin.user.aiAuditReasonPrefix') }}</strong>{{ data.aiAuditRow.aiBanReason || t('admin.user.aiAuditReasonDefault') }}</div>
              <div>
                <strong>{{ t('admin.user.aiAuditTimePrefix') }}</strong>{{ formatTime(data.aiAuditRow.aiBanTime) }}
                <span style="margin: 0 8px;">|</span>
                <strong>{{ t('admin.user.aiAuditDurPrefix') }}</strong>{{ translateBanDuration(data.aiAuditRow.aiBanDuration || '24小时', currentLocaleRef) }}
                <span style="margin: 0 8px;">|</span>
                <strong>{{ t('admin.user.aiAuditExpirePrefix') }}</strong>{{ formatAiExpireTime(data.aiAuditRow.aiBanExpireTime) }}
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
              {{ t('admin.user.aiUnbanBtn') }}
            </el-button>
            <el-button
                v-if="data.aiAuditRow.aiBanned === 1 || (data.aiAuditRow.aiBanCount || 0) > 0"
                type="primary"
                plain
                size="small"
                @click="submitAiAudit('UNBAN', true)"
            >
              {{ t('admin.user.aiUnbanResetBtn') }}
            </el-button>
          </div>
        </div>

        <!-- 审核降级 / 手动调整处罚档位 -->
        <el-card shadow="never" style="margin-bottom: 16px;">
          <template #header>
            <div style="display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap;">
              <span style="font-weight: 700; font-size: 13.5px;">{{ t('admin.user.aiLevelCardTitle') }}</span>
              <span style="font-size: 12px; color: var(--el-text-color-secondary);">{{ t('admin.user.aiLevelCardSub') }}</span>
            </div>
          </template>
          <el-form :model="data.aiAuditForm" label-position="top">
            <el-form-item :label="t('admin.user.aiLevelSelectLabel')">
              <el-radio-group v-model="data.aiAuditForm.targetLevel">
                <el-radio-button :value="1">{{ t('admin.user.tier1') }}</el-radio-button>
                <el-radio-button :value="2">{{ t('admin.user.tier2') }}</el-radio-button>
                <el-radio-button :value="3">{{ t('admin.user.tier3') }}</el-radio-button>
                <el-radio-button :value="4">{{ t('admin.user.tier4') }}</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item :label="t('admin.user.aiReasonInputLabel')">
              <el-input
                  v-model="data.aiAuditForm.reason"
                  :placeholder="t('admin.user.aiReasonInputPh')"
                  maxlength="140"
                  show-word-limit
              />
            </el-form-item>
            <div style="display: flex; justify-content: flex-end; gap: 8px; flex-wrap: wrap;">
              <el-button
                  v-if="data.aiAuditRow.aiBanned === 1 && data.aiAuditForm.targetLevel < (data.aiAuditRow.aiBanLevel || 4)"
                  type="warning"
                  @click="submitAiAudit('DOWNGRADE')"
              >
                {{ t('admin.user.aiDowngradeBtn', { level: data.aiAuditForm.targetLevel }) }}
              </el-button>
              <el-button
                  type="danger"
                  plain
                  @click="submitAiAudit('BAN')"
              >
                {{ t('admin.user.aiApplyBanBtn', { level: data.aiAuditForm.targetLevel }) }}
              </el-button>
            </div>
          </el-form>
        </el-card>

        <!-- 24 小时内 AI 违规行为记录表格 -->
        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px;">
          <span style="font-weight: 700; font-size: 13.5px;">{{ t('admin.user.aiLogTableTitle', { count: data.aiAuditLogs.length }) }}</span>
          <el-button
              v-if="data.aiAuditLogs.length > 0"
              link
              type="danger"
              size="small"
              @click="submitAiAudit('CLEAR_VIOLATIONS')"
          >
            {{ t('admin.user.clearViolationsBtn') }}
          </el-button>
        </div>
        <el-table :data="data.aiAuditLogs" size="small" border max-height="230" :empty-text="t('admin.user.logEmptyText')">
          <el-table-column :label="t('admin.user.logColTime')" prop="time" width="165">
            <template #default="scope">{{ formatTime(scope.row.time) }}</template>
          </el-table-column>
          <el-table-column :label="t('admin.user.logColSource')" prop="source" width="135" />
          <el-table-column :label="t('admin.user.logColCategory')" prop="category" width="175" show-overflow-tooltip />
          <el-table-column :label="t('admin.user.logColSnippet')" prop="snippet" show-overflow-tooltip />
          <el-table-column :label="t('admin.user.logColStatus')" width="100" align="center">
            <template #default="scope">
              <el-tag :type="scope.row.settled ? 'info' : 'warning'" size="small">
                {{ scope.row.settled ? t('admin.user.logStatusSettled') : t('admin.user.logStatusCounting') }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.aiAuditVisible = false">{{ t('common.close') }}</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {computed, onBeforeUnmount, onMounted, reactive, ref} from "vue";
import {useI18n} from "vue-i18n";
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
import { currentLocaleRef, localePrefsRef } from "@/i18n/index.js";
import { translateBanDuration, translateGender } from "@/i18n/enums.js";
import { formatLocalizedDate } from "@/utils/localePrefs.js";

const { t } = useI18n();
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

const formatTime = (tVal) => (tVal ? formatLocalizedDate(tVal, { ...localePrefsRef.value, withTime: true }) : '-');
const formatAiExpireTime = (val) => {
  if (!val || val === '永久') return t('admin.user.permanentText');
  return formatLocalizedDate(val, { ...localePrefsRef.value, withTime: true });
};
const rowOrCount = (row) => row.aiBanCount || 0;

const datePickerDisplayFormat = computed(() => {
  const fmt = localePrefsRef.value.dateFormat;
  const loc = currentLocaleRef.value;
  if (fmt === 'us' || (fmt === 'auto' && loc === 'en-US')) return 'MM/DD/YYYY';
  if (fmt === 'de' || (fmt === 'auto' && loc === 'de-DE')) return 'DD.MM.YYYY';
  if (fmt === 'auto' && loc === 'ja-JP') return 'YYYY/MM/DD';
  return 'YYYY-MM-DD';
});

const banReasonPresets = computed(() => [0, 1, 2, 3].map((idx) => t(`admin.user.banPresets.${idx}`)));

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
})

const formRules = computed(() => ({
  username: [
    { required: true, message: t('admin.user.ruleUsernameRequired'), trigger: 'blur' }
  ],
  phone: [
    { required: true, message: t('admin.user.rulePhoneRequired'), trigger: 'blur' },
    { validator: validatePhoneRule, trigger: 'blur' }
  ],
  email: [
    { required: true, message: t('admin.user.ruleEmailRequired'), trigger: 'blur' },
    { validator: validateEmailRule, trigger: 'blur' }
  ]
}))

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
    ElMessage.warning(t('admin.user.aiAuditReasonWarn'))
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
      ElMessage.success(t('admin.user.aiAuditSuccess'))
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
      ElMessage.error(res.msg || t('admin.user.opFailed'))
    }
  })
}

const handleOpenBan = (row) => {
  data.banForm = {
    id: row.id,
    username: row.username,
    nickname: row.nickname,
    banReason: banReasonPresets.value[0]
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
      ElMessage.success(t('admin.user.banSuccessToast', { username: data.banForm.username }))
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
    title: t('admin.user.unbanTitle'),
    message: t('admin.user.unbanMsg', { username: row.username }),
    confirmText: t('admin.user.unbanConfirm'),
    type: 'info',
  })
  if (!reason) return
  request.put('/users/ban', {
    id: row.id,
    banned: 0,
    banReason: reason
  }).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.user.unbanSuccessToast', { username: row.username }))
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const handleDelete = async (id) => {
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: t('admin.user.delTitle'),
    message: t('admin.user.delMsg'),
    confirmText: t('admin.user.delConfirm'),
  })
  if (!reason) return
  request.delete('/users/' + id, { params: { reason } }).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.user.opSuccess'))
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
            <p>${t('admin.user.createdAlertLine1', { username })}</p>
            <p>${t('admin.user.createdAlertLine2')}</p>
            <div style="display: flex; align-items: center; justify-content: center; gap: 10px; margin: 12px 0;">
              <span style="padding: 8px 16px; background: rgba(22, 119, 255, 0.08); border: 1px dashed #1677ff; border-radius: 8px; font-family: monospace; font-size: 16px; font-weight: bold; color: #1677ff; letter-spacing: 1px; user-select: all;">
                ${defaultPassword}
              </span>
              <button
                type="button"
                onclick="window.__copyTempPassword(this, '${defaultPassword}')"
                title="${t('admin.user.copyPwdTitle')}"
                style="display: inline-flex; align-items: center; gap: 5px; padding: 7px 14px; background: #1677ff; color: #ffffff; border: none; border-radius: 6px; font-size: 13px; font-weight: 500; cursor: pointer; transition: all 0.2s ease; box-shadow: 0 2px 8px rgba(22, 119, 255, 0.28);"
              >
                <svg viewBox="0 0 1024 1024" width="13" height="13" fill="currentColor" style="vertical-align: -1px;"><path d="M768 832a64 64 0 0 1-64 64H256a64 64 0 0 1-64-64V384a64 64 0 0 1 64-64h448a64 64 0 0 1 64 64v448z m64-576V192a64 64 0 0 0-64-64H320a64 64 0 0 0-64 64v64h448a64 64 0 0 1 64 64v320h64a64 64 0 0 0 64-64V256z"></path></svg>
                <span>${t('admin.user.copyPwdBtn')}</span>
              </button>
            </div>
            <p style="color: #f59e0b; font-size: 12.5px;">${t('admin.user.createdAlertWarn')}</p>
          </div>`,
          t('admin.user.createdAlertTitle'),
          {
            dangerouslyUseHTMLString: true,
            confirmButtonText: t('admin.user.createdAlertConfirm'),
            type: 'success'
          }
      )
    } else {
      ElMessage.error(res.msg || t('admin.user.addFailed'))
    }
  })
}

const update = () => {
  request.put('/users/' + data.form.id, data.form).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.user.opSuccess'))
      data.formVisible = false
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const delBatch = async () => {
  if (data.ids.length === 0) {
    ElMessage.warning(t('admin.user.selectFirstWarn'))
    return
  }
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: t('admin.user.batchDelTitle'),
    message: t('admin.user.batchDelMsg', { count: data.ids.length }),
    confirmText: t('admin.user.delConfirm'),
  })
  if (!reason) return
  request.delete('/users/batch', { data: { ids: data.ids, reason } }).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.user.opSuccess'))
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
