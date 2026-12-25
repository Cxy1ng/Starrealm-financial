import request from '@/utils/request.js'
export {
  PLAN_MODE_OPTIONS,
  PLAN_JOIN_POLICY_OPTIONS,
  canSwitchPlanMode,
} from '@/utils/planMedia.js'

export function joinSharedPlanByCode(inviteCode) {
  return request.post('/plans/collab/join', { inviteCode })
}

export function fetchPlanMembers(planId) {
  return request.get(`/plans/${planId}/members`)
}

export function refreshPlanInviteCode(planId) {
  return request.post(`/plans/${planId}/invite-code/refresh`)
}

export function handlePlanMemberAction(planId, targetUserId, action) {
  return request.put(`/plans/${planId}/members/${targetUserId}`, { action })
}
