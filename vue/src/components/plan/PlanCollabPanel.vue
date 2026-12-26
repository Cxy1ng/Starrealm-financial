<template>
  <section class="collab-panel-card">
    <div class="collab-panel-head">
      <div class="collab-head-left">
        <span class="collab-title">多人共攒协作池</span>
        <el-tag size="small" type="primary" effect="plain">
          {{ members.filter((m) => m.status === 'ACTIVE').length }} / {{ plan.maxMembers || 10 }} 人
        </el-tag>
      </div>
      <div v-if="isOwner && plan.inviteCode" class="collab-invite-box">
        <span class="invite-label">邀请码</span>
        <code class="invite-code num-font">{{ plan.inviteCode }}</code>
        <el-button size="small" link type="primary" @click="copyInviteCode">复制</el-button>
        <el-button size="small" link @click="onRefreshCode">重置</el-button>
      </div>
    </div>

    <div class="collab-members-list">
      <div v-for="m in members" :key="m.id" class="collab-member-row">
        <el-avatar :size="32" :src="m.avatar">
          <img v-if="m.avatar" :src="IMAGE_FALLBACK_SRC" alt="头像加载失败" class="sr-img-fallback" />
          <template v-else>{{ (m.name || m.username || '?').slice(0, 1) }}</template>
        </el-avatar>
        <div class="collab-member-info">
          <div class="member-name-row">
            <span class="member-name">{{ m.name || m.username }}</span>
            <el-tag size="small" :type="m.role === 'OWNER' ? 'warning' : 'info'" effect="plain">
              {{ m.role === 'OWNER' ? '发起人' : '成员' }}
            </el-tag>
            <el-tag v-if="m.status === 'PENDING'" size="small" type="danger" effect="plain">待审批</el-tag>
          </div>
          <div class="member-stat num-font">
            累计贡献 {{ formatSignedMoney(m.contributedAmount || 0) }} · {{ m.contributionCount || 0 }} 笔
          </div>
        </div>
        <div class="member-ops">
          <template v-if="isOwner && m.role !== 'OWNER'">
            <el-button v-if="m.status === 'PENDING'" size="small" type="primary" link @click="onMemberAction(m.userId, 'APPROVE')">
              通过
            </el-button>
            <el-button v-if="m.status === 'PENDING'" size="small" type="danger" link @click="onMemberAction(m.userId, 'REJECT')">
              拒绝
            </el-button>
            <el-button v-if="m.status === 'ACTIVE'" size="small" type="danger" link @click="onMemberAction(m.userId, 'REMOVE')">
              移出
            </el-button>
          </template>
          <el-button
            v-else-if="!isOwner && Number(m.userId) === Number(currentUserId) && m.status === 'ACTIVE'"
            size="small"
            type="warning"
            link
            @click="onMemberAction(m.userId, 'LEAVE')"
          >
            退出共攒
          </el-button>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { IMAGE_FALLBACK_SRC } from '@/utils/imageFallback.js'
import { fetchPlanMembers, handlePlanMemberAction, refreshPlanInviteCode } from '@/utils/planCollab.js'
import { formatSignedMoney } from '@/utils/planMedia.js'

const props = defineProps({
  plan: { type: Object, required: true },
  currentUserId: { type: Number, default: null },
})

const emit = defineEmits(['updated'])
const members = ref([])
const isOwner = computed(() => Number(props.plan?.userId) === Number(props.currentUserId))

const loadMembers = async () => {
  if (!props.plan?.id) return
  const res = await fetchPlanMembers(props.plan.id)
  if (res.code === 200) {
    members.value = Array.isArray(res.data) ? res.data : []
  }
}

const copyInviteCode = async () => {
  if (!props.plan?.inviteCode) return
  try {
    await navigator.clipboard.writeText(props.plan.inviteCode)
    ElMessage.success('邀请码已复制')
  } catch {
    ElMessage.info(`邀请码：${props.plan.inviteCode}`)
  }
}

const onRefreshCode = async () => {
  const res = await refreshPlanInviteCode(props.plan.id)
  if (res.code === 200) {
    ElMessage.success('已更新共攒邀请码')
    emit('updated', { inviteCode: res.data })
  } else {
    ElMessage.error(res.msg || '重置失败')
  }
}

const onMemberAction = async (targetUserId, action) => {
  const res = await handlePlanMemberAction(props.plan.id, targetUserId, action)
  if (res.code === 200) {
    ElMessage.success('成员状态已更新')
    await loadMembers()
    emit('updated')
  } else {
    ElMessage.error(res.msg || '操作失败')
  }
}

watch(() => props.plan?.id, loadMembers)
onMounted(loadMembers)
</script>

<style scoped>
.collab-panel-card {
  border-radius: 14px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--card-bg, rgba(255, 255, 255, 0.85));
  padding: 16px 18px;
}

.collab-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 12px;
}

.collab-head-left,
.collab-invite-box {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.collab-title {
  font-weight: 600;
  font-size: calc(14.5px * var(--app-font-scale, 1));
}

.invite-label {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.invite-code {
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--table-head-bg, #eef4ff);
  font-weight: 600;
}

.collab-members-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 10px;
}

.collab-member-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--table-row-bg, #f8fbff);
  border: 1px solid var(--table-border-color, #e2e8f0);
}

.collab-member-info {
  flex: 1;
  min-width: 0;
}

.member-name-row {
  display: flex;
  align-items: center;
  gap: 6px;
}

.member-name {
  font-weight: 600;
  font-size: calc(13px * var(--app-font-scale, 1));
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.member-stat {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}
</style>
