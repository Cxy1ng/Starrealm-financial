<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.username"
            class="search-input"
            :placeholder="t('admin.admin.searchPh')"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('admin.admin.searchBtn') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">{{ t('admin.admin.resetBtn') }}</el-button>
        <el-button type="success" :icon="Plus" @click="handleAdd" v-if="currentUser.perm === 15">{{ t('admin.admin.addBtn') }}</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch" v-if="currentUser.perm === 15">{{ t('admin.admin.batchDeleteBtn') }}</el-button>
      </div>
    </el-card>
    <el-card style="margin-top: 10px">
      <div class="sr-table-shell">
        <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
        <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="8" />
        <template v-else>
      <el-table :data="data.tableData"
                :table-layout="'auto'"
                :default-sort="{ prop: 'id', order: 'descending'}"
                @selection-change="handleSelectionChange"
                >
        <template #empty>
          <el-empty :description="t('admin.admin.emptyText')" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55"/>
        <el-table-column :label="t('admin.admin.colId')" prop="id" sortable />
        <el-table-column :label="t('admin.admin.colUsername')" prop="username" show-overflow-tooltip>
          <template #default="scope">
            <span :class="scope.row.perm === 15 ? 'name-super-admin' : 'name-admin'">{{ scope.row.username }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.admin.colNickname')" prop="nickname" show-overflow-tooltip/>
        <el-table-column :label="t('admin.admin.colAvatar')">
          <template #default="scope">
            <div class="avatar-shimmer-ring" style="width: 38px; height: 38px;" :class="scope.row.perm === 15 ? 'ring-super-admin' : 'ring-admin'">
              <el-avatar :src="scope.row.avatar" style="width: 100%; height: 100%; border-radius: 50%">
                <img v-if="scope.row.avatar" :src="IMAGE_FALLBACK_SRC" :alt="t('admin.user.avatarFallbackAlt')" class="sr-img-fallback" />
              </el-avatar>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.admin.colPhone')" prop="phone" />
        <el-table-column :label="t('admin.admin.colEmail')" prop="email" show-overflow-tooltip/>
        <el-table-column :label="t('admin.admin.colRole')" width="145" align="center">
          <template #default="scope">
            <span :class="scope.row.perm === 15 ? 'badge-role-gold' : 'badge-role-green'">
              {{ translateRoleBadge(scope.row.perm, currentLocaleRef) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.admin.colStatus')" width="120" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.banned === 1 ? 'danger' : 'success'" size="small" effect="light">
              {{ scope.row.banned === 1 ? t('admin.admin.statusBanned') : t('admin.admin.statusNormal') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.admin.colActions')" width="235" align="center" fixed="right">
          <template #default="scope">
            <div class="table-action-group">
              <!-- 超级管理员不可被普通管理员编辑；普通管理员不可修改超级管理员 -->
              <el-button
                  v-if="canOperate(scope.row)"
                  link
                  type="primary"
                  @click="handleUpdate(scope.row)"
                  :icon="Edit">
                {{ t('admin.admin.editBtn') }}
              </el-button>
              <!-- 仅超级管理员可对普通管理员封禁/解封，且不能封禁自己 -->
              <template v-if="currentUser.perm === 15 && scope.row.perm < 15 && scope.row.id !== currentUser.id">
                <el-button
                    v-if="scope.row.banned === 1"
                    link
                    type="success"
                    @click="handleToggleBan(scope.row, 0)"
                    :icon="Unlock">
                  {{ t('admin.admin.unbanBtn') }}
                </el-button>
                <el-button
                    v-else
                    link
                    type="warning"
                    @click="handleToggleBan(scope.row, 1)"
                    :icon="Lock">
                  {{ t('admin.admin.banBtn') }}
                </el-button>
              </template>
              <!-- 仅超级管理员可删除普通管理员，且不能删除超级管理员自身 -->
              <el-button
                  v-if="currentUser.perm === 15 && scope.row.perm < 15 && scope.row.id !== currentUser.id"
                  link
                  type="danger"
                  @click="handleDelete(scope.row.id)"
                  :icon="Delete"
              >
                {{ t('admin.admin.deleteBtn') }}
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
      </div>
    </el-card>
    <el-dialog v-model="data.formVisible" :title="t('admin.admin.dialogTitle')" width="min(calc(540px * var(--app-font-scale, 1)), 92vw)" align-center append-to-body destroy-on-close>
      <el-form ref="formRef" :rules="formRules" :model="data.form" style="padding: 10px 24px 0 16px;" label-position="right" label-width="auto">
        <el-form-item :label="t('admin.admin.colUsername')" prop="username">
          <el-input :disabled="Boolean(data.form.id)" v-model="data.form.username" autocomplete="off" :placeholder="t('admin.admin.usernamePh')" clearable/>
        </el-form-item>
        <el-form-item :label="t('admin.admin.colPhone')" prop="phone">
          <el-input v-model="data.form.phone" autocomplete="off" :placeholder="t('admin.admin.phonePh')" clearable/>
        </el-form-item>
        <el-form-item :label="t('admin.admin.colEmail')" prop="email">
          <el-input v-model="data.form.email" autocomplete="off" :placeholder="t('admin.admin.emailPh')" clearable/>
        </el-form-item>
        <el-form-item :label="t('admin.admin.roleLabel')" v-if="currentUser.perm === 15">
          <el-select v-model="data.form.perm" style="width: 100%;">
            <el-option :value="10" :label="t('admin.admin.roleAdminOpt')" />
            <el-option :value="15" :label="t('admin.admin.roleSuperOpt')" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('admin.admin.colAvatar')">
          <el-upload
              class="avatar-uploader"
              :action="uploadActionUrl"
              :show-file-list="false"
              :on-success="handleAvatarSuccess"
          >
            <img v-if="data.form.avatar" :src="data.form.avatar" :alt="t('admin.admin.avatarPreviewAlt')" class="avatar" @error="handleImageError" />
            <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
          </el-upload>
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
  </div>
</template>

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
</style>

<script setup>
import {computed, reactive, ref} from "vue";
import {useI18n} from "vue-i18n";
import {Delete, Edit, Lock, Plus, Search, Unlock, Refresh} from "@element-plus/icons-vue";
import PageSkeleton from "@/components/PageSkeleton.vue";
import {useSkeletonBuffer} from "@/composables/useSkeletonBuffer.js";
import {request} from "@/utils/request.js";
import { buildApiUrl } from "@/utils/apiBase.js";

const uploadActionUrl = buildApiUrl('/files/upload');
import {ElMessage, ElMessageBox} from 'element-plus'

import { validatePhoneRule, validateEmailRule } from "@/utils/validator.js";
import { getStoredLoginUser } from "@/utils/auth.js";
import { IMAGE_FALLBACK_SRC, handleImageError } from "@/utils/imageFallback.js";
import { currentLocaleRef } from "@/i18n/index.js";
import { translateRoleBadge } from "@/i18n/enums.js";

const { t } = useI18n();
const currentUser = getStoredLoginUser()

const canOperate = (row) => {
  // 超级管理员(15)可以编辑自己和所有普通管理员
  if (currentUser.perm === 15) return true
  // 普通管理员只能编辑自己，绝不能操作超级管理员或其他管理员
  return row.id === currentUser.id
}

const data = reactive({
  username: null,
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  formVisible: false,
  ids:[],
})

const formRules = computed(() => ({
  username: [
    { required: true, message: t('admin.admin.ruleUsernameRequired'), trigger: 'blur' }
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

const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()

const load = () => {
  const loadSeq = beginLoad()
  request.get('/admins', {
    params: {
      pageNum: data.pageNum,
      pageSize: data.pageSize,
      username: data.username,
    }
  }).then(res => {
    data.tableData = res.data.list
    data.total = res.data.total
  }).finally(() => {
    endLoad(loadSeq)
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

const handleDelete = async (id) => {
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: t('admin.admin.delTitle'),
    message: t('admin.admin.delMsg'),
    confirmText: t('admin.admin.delConfirm'),
  })
  if (!reason) return
  request.delete('/admins/' + id, { params: { reason } }).then(res => {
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
  request.post('/admins', data.form).then(res => {
    if (res.code === 200) {
      data.formVisible = false
      load()
      const tempPassword = res.data
      if (tempPassword) {
        ElMessageBox.alert(
            `<div style="font-size: 14px; line-height: 1.8;">
              <p>${t('admin.admin.createdAlertLine1', { username: data.form.username })}</p>
              <p>${t('admin.admin.createdAlertLine2')}</p>
              <div style="display: flex; align-items: center; justify-content: center; gap: 10px; margin: 12px 0;">
                <span style="padding: 8px 16px; background: rgba(22, 119, 255, 0.08); border: 1px dashed #1677ff; border-radius: 8px; font-family: monospace; font-size: 16px; font-weight: bold; color: #1677ff; letter-spacing: 1px; user-select: all;">
                  ${tempPassword}
                </span>
                <button
                  type="button"
                  onclick="window.__copyTempPassword(this, '${tempPassword}')"
                  title="${t('admin.admin.copyTempTitle')}"
                  style="display: inline-flex; align-items: center; gap: 5px; padding: 7px 14px; background: #1677ff; color: #ffffff; border: none; border-radius: 6px; font-size: 13px; font-weight: 500; cursor: pointer; transition: all 0.2s ease; box-shadow: 0 2px 8px rgba(22, 119, 255, 0.28);"
                >
                  <svg viewBox="0 0 1024 1024" width="13" height="13" fill="currentColor" style="vertical-align: -1px;"><path d="M768 832a64 64 0 0 1-64 64H256a64 64 0 0 1-64-64V384a64 64 0 0 1 64-64h448a64 64 0 0 1 64 64v448z m64-576V192a64 64 0 0 0-64-64H320a64 64 0 0 0-64 64v64h448a64 64 0 0 1 64 64v320h64a64 64 0 0 0 64-64V256z"></path></svg>
                  <span>${t('admin.user.copyPwdBtn')}</span>
                </button>
              </div>
              <p style="color: #f59e0b; font-size: 12.5px;">${t('admin.admin.createdAlertWarn')}</p>
            </div>`,
            t('admin.admin.createdAlertTitle'),
            {
              dangerouslyUseHTMLString: true,
              confirmButtonText: t('admin.user.createdAlertConfirm'),
              type: 'success'
            }
        )
      } else {
        ElMessage.success(t('admin.user.opSuccess'))
      }
    } else {
      ElMessage.error(res.msg || t('admin.user.addFailed'))
    }
  })
}

const update = () => {
  request.put('/admins/' + data.form.id, data.form).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.user.opSuccess'))
      data.formVisible = false
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const handleToggleBan = async (row, banned) => {
  const actionText = banned === 1 ? t('admin.admin.banWord') : t('admin.admin.unbanWord')
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: t('admin.admin.banToggleTitle', { action: actionText }),
    message: t('admin.admin.banToggleMsg', { action: actionText, username: row.username }),
    confirmText: t('admin.admin.banToggleConfirm', { action: actionText }),
    type: banned === 1 ? 'warning' : 'info',
  })
  if (!reason) return
  request.put('/admins/ban', {
    id: row.id,
    banned: banned,
    banReason: reason
  }).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.admin.banToggleSuccess', { action: actionText, username: row.username }))
      load()
    } else {
      ElMessage.error(res.msg || t('admin.user.opFailed'))
    }
  })
}

const delBatch = async () => {
  if (data.ids.length === 0) {
    ElMessage.warning(t('admin.admin.selectBatchWarn'))
    return
  }
  const { promptGovernanceReason } = await import('@/utils/governance.js')
  const reason = await promptGovernanceReason({
    title: t('admin.admin.batchDelTitle'),
    message: t('admin.admin.batchDelMsg', { count: data.ids.length }),
    confirmText: t('admin.admin.delConfirm'),
  })
  if (!reason) return
  request.delete('/admins/batch', { data: { ids: data.ids, reason } }).then(res => {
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
