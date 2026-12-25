package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.PlanStatusEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.entity.Plan;
import com.cxy1ng.entity.PlanMember;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.PlanDetailMapper;
import com.cxy1ng.mapper.PlanMapper;
import com.cxy1ng.mapper.PlanMemberMapper;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.*;

@Service
public class PlanService {

    public static final int MAX_REPUBLISH_COUNT = 2;
    public static final String MODE_SOLO = "SOLO";
    public static final String MODE_SHARED = "SHARED";
    public static final String POLICY_APPROVAL = "APPROVAL";
    public static final String POLICY_DIRECT = "DIRECT";
    private static final String INVITE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom INVITE_RANDOM = new SecureRandom();

    @Resource
    private PlanMapper planMapper;

    @Resource
    PlanDetailService planDetailService;

    @Resource
    private PlanDetailMapper planDetailMapper;

    @Resource
    private PlanMemberMapper planMemberMapper;

    @Resource
    private AdminMapper adminMapper;

    @Resource
    private AuditLogService auditLogService;

    @Resource
    private NotificationService notificationService;

    @Resource
    private ContentModerationService contentModerationService;

    @Transactional(rollbackFor = Exception.class)
    public void add(Plan plan) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权代建用户存钱计划");
        }
        prepareAndValidatePlanWrite(plan, null, true);
        plan.setUserId(currentUser.getId());
        plan.setDate(DateUtil.today());
        planMapper.insert(plan);
        if (MODE_SHARED.equals(plan.getPlanMode())) {
            ensureOwnerMemberRow(plan);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    plan.getUserId(),
                    null,
                    "PLAN",
                    "CREATE",
                    plan.getId(),
                    null,
                    "新建存钱计划 #" + plan.getId() + " (" + StrUtil.blankToDefault(plan.getName(), "-") + ")",
                    null,
                    null,
                    AuditLogService.snapshotPlan(plan),
                    true
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id) {
        deleteById(id, null);
    }

    /**
     * 软删除存钱计划并级联软删除其下明细（管理员删除必填理由并通知用户）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        Plan existing = planMapper.selectById(id);
        if (existing == null) {
            return;
        }
        if (isUser && !Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!isUser && StrUtil.isBlank(reason)) {
            throw new CustomException(400, "管理员删除存钱计划必须填写操作理由");
        }
        Date now = new Date();
        String operatorName = StrUtil.blankToDefault(currentUser.getUsername(), "system");
        String trimmedReason = StrUtil.trimToNull(reason);
        planMapper.softDeleteById(id, operatorName, trimmedReason, now);
        planDetailMapper.softDeleteByPlanId(id, now);

        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "PLAN",
                    "DELETE",
                    id,
                    null,
                    "删除存钱计划 #" + id + " (" + StrUtil.blankToDefault(existing.getName(), "-") + ")",
                    trimmedReason,
                    AuditLogService.snapshotPlan(existing),
                    null,
                    true
            );
        }
        if (!isUser && notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "PLAN",
                    "DELETE",
                    id,
                    "您的存钱计划已被管理员删除",
                    "存钱计划「" + StrUtil.blankToDefault(existing.getName(), "#" + id) + "」已被移除。",
                    trimmedReason
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> ids) {
        deleteBatch(ids, null);
    }

    /**
     * 批量软删除存钱计划并级联软删除明细
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> ids, String reason) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        if (!isUser && StrUtil.isBlank(reason)) {
            throw new CustomException(400, "管理员批量删除存钱计划必须填写操作理由");
        }
        List<Plan> targets = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null) continue;
            Plan existing = planMapper.selectById(id);
            if (existing == null) continue;
            if (isUser && !Objects.equals(existing.getUserId(), currentUser.getId())) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
            }
            targets.add(existing);
        }
        if (targets.isEmpty()) {
            return;
        }

        Date now = new Date();
        String operatorName = StrUtil.blankToDefault(currentUser.getUsername(), "system");
        String trimmedReason = StrUtil.trimToNull(reason);
        Map<Integer, List<Plan>> groupedByUser = new LinkedHashMap<>();
        for (Plan p : targets) {
            planMapper.softDeleteById(p.getId(), operatorName, trimmedReason, now);
            planDetailMapper.softDeleteByPlanId(p.getId(), now);
            groupedByUser.computeIfAbsent(p.getUserId(), k -> new ArrayList<>()).add(p);
        }
        for (Map.Entry<Integer, List<Plan>> entry : groupedByUser.entrySet()) {
            Integer targetUserId = entry.getKey();
            List<Integer> planIds = entry.getValue().stream().map(Plan::getId).toList();
            if (auditLogService != null) {
                auditLogService.record(
                        currentUser,
                        "USER",
                        targetUserId,
                        null,
                        "PLAN",
                        "BATCH_DELETE",
                        planIds.size() == 1 ? planIds.get(0) : null,
                        planIds,
                        "批量删除存钱计划 " + planIds.size() + " 项",
                        trimmedReason,
                        null,
                        null,
                        true
                );
            }
            if (!isUser && notificationService != null && targetUserId != null) {
                notificationService.notifyUser(
                        targetUserId,
                        currentUser,
                        "PLAN",
                        "BATCH_DELETE",
                        planIds.isEmpty() ? null : planIds.get(0),
                        "您的 " + planIds.size() + " 项存钱计划已被管理员批量删除",
                        "共涉及存钱计划 " + planIds.size() + " 项（编号：" + planIds + "）。",
                        trimmedReason
                );
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateById(Plan plan) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权编辑用户存钱计划，可执行隐藏至小黑屋或删除操作");
        }
        Plan existing = planMapper.selectById(plan.getId());
        if (existing == null) {
            throw new CustomException(404, "存钱计划不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        prepareAndValidatePlanWrite(plan, existing, false);
        plan.setUserId(existing.getUserId());
        String beforeSnap = AuditLogService.snapshotPlan(existing);
        planMapper.updateById(plan);
        if (MODE_SHARED.equals(plan.getPlanMode())) {
            plan.setId(existing.getId());
            ensureOwnerMemberRow(plan);
        }
        if (auditLogService != null) {
            Plan updated = planMapper.selectById(plan.getId());
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "PLAN",
                    "UPDATE",
                    plan.getId(),
                    null,
                    "编辑存钱计划 #" + plan.getId() + " (" + StrUtil.blankToDefault(existing.getName(), "-") + ")",
                    null,
                    beforeSnap,
                    AuditLogService.snapshotPlan(updated),
                    true
            );
        }
    }

    /**
     * 管理员将存钱计划隐藏至「小黑屋」（最多允许用户二次整改重发 2 次；满 2 次后禁止再隐藏）
     */
    @Transactional(rollbackFor = Exception.class)
    public void hideById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "隐藏存钱计划必须填写操作理由");
        }
        Plan existing = planMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "存钱计划不存在或已被删除");
        }
        if (Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该存钱计划已在小黑屋中");
        }
        int rep = existing.getRepublishCount() != null ? existing.getRepublishCount() : 0;
        if (rep >= MAX_REPUBLISH_COUNT) {
            throw new CustomException(400, "该计划已达到最多 2 次整改上限，不可再次隐藏，请直接执行删除");
        }
        String trimmedReason = reason.trim();
        String beforeSnap = AuditLogService.snapshotPlan(existing);
        planMapper.hideById(id, trimmedReason, currentUser.getUsername(), new Date());
        Plan after = planMapper.selectById(id);
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "PLAN",
                    "HIDE",
                    id,
                    null,
                    "隐藏存钱计划至小黑屋 #" + id + " (" + StrUtil.blankToDefault(existing.getName(), "-") + ")",
                    trimmedReason,
                    beforeSnap,
                    AuditLogService.snapshotPlan(after),
                    true
            );
        }
        if (notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "PLAN",
                    "HIDE",
                    id,
                    "您的存钱计划已被移入小黑屋",
                    "存钱计划「" + StrUtil.blankToDefault(existing.getName(), "#" + id)
                            + "」已被隐藏。您可前往小黑屋修改后重新发布（剩余可整改次数：" + (MAX_REPUBLISH_COUNT - rep) + " 次）。",
                    trimmedReason
            );
        }
    }

    /**
     * 管理员审核恢复小黑屋中的存钱计划（不消耗用户整改重发次数）
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Plan existing = planMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "存钱计划不存在或已被删除");
        }
        if (!Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该存钱计划当前未处于隐藏状态");
        }
        String finalReason = StrUtil.blankToDefault(StrUtil.trimToNull(reason), "管理员人工审核恢复显示");
        String beforeSnap = AuditLogService.snapshotPlan(existing);
        planMapper.restoreHiddenById(id, false);
        Plan after = planMapper.selectById(id);
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "PLAN",
                    "RESTORE",
                    id,
                    null,
                    "从小黑屋恢复存钱计划 #" + id + " (" + StrUtil.blankToDefault(existing.getName(), "-") + ")",
                    finalReason,
                    beforeSnap,
                    AuditLogService.snapshotPlan(after),
                    true
            );
        }
        if (notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "PLAN",
                    "RESTORE",
                    id,
                    "您的存钱计划已从「小黑屋」恢复",
                    "存钱计划「" + StrUtil.blankToDefault(existing.getName(), "#" + id) + "」已恢复正常展示。",
                    finalReason
            );
        }
    }

    /**
     * 普通用户在小黑屋修改后重新发布存钱计划（累计最多 2 次，发布后通知原处理管理员）
     */
    @Transactional(rollbackFor = Exception.class)
    public void republish(Plan plan) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role) || plan == null || plan.getId() == null) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Plan existing = planMapper.selectById(plan.getId());
        if (existing == null) {
            throw new CustomException(404, "存钱计划不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该计划未处于小黑屋隐藏状态");
        }
        int rep = existing.getRepublishCount() != null ? existing.getRepublishCount() : 0;
        if (rep >= MAX_REPUBLISH_COUNT) {
            throw new CustomException(400, "已达到最多 2 次修改重发上限，无法继续重发");
        }
        prepareAndValidatePlanWrite(plan, existing, false);
        String hiddenBy = existing.getHiddenBy();
        String beforeSnap = AuditLogService.snapshotPlan(existing);
        plan.setUserId(existing.getUserId());
        planMapper.updateById(plan);
        if (MODE_SHARED.equals(plan.getPlanMode())) {
            ensureOwnerMemberRow(plan);
        }
        planMapper.restoreHiddenById(existing.getId(), true);
        Plan after = planMapper.selectById(existing.getId());

        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "PLAN",
                    "REPUBLISH",
                    existing.getId(),
                    null,
                    "小黑屋整改重发存钱计划 #" + existing.getId() + "（第 " + (rep + 1) + "/" + MAX_REPUBLISH_COUNT + " 次）",
                    null,
                    beforeSnap,
                    AuditLogService.snapshotPlan(after),
                    true
            );
        }
        if (notificationService != null && StrUtil.isNotBlank(hiddenBy) && adminMapper != null) {
            Admin hiddenAdmin = adminMapper.selectByUsername(hiddenBy);
            if (hiddenAdmin != null && hiddenAdmin.getId() != null) {
                notificationService.notifyAdmin(
                        hiddenAdmin.getId(),
                        currentUser,
                        "PLAN",
                        "REPUBLISH",
                        existing.getId(),
                        "用户已整改并重新发布存钱计划",
                        "用户 " + currentUser.getUsername() + " 已修改存钱计划「"
                                + StrUtil.blankToDefault(after != null ? after.getName() : existing.getName(), "#" + existing.getId())
                                + "」并重新发布（第 " + (rep + 1) + "/" + MAX_REPUBLISH_COUNT + " 次）。",
                        "用户完成整改重发"
                );
            }
        }
    }

    public Plan selectById(Integer id) {
        Account currentUser = TokenUtils.getCurrentUser();
        Plan plan = planMapper.selectById(id);
        if (plan != null && currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role) && !isParticipantAllowed(plan, currentUser.getId())) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
            }
        }
        this.setPlan(plan);
        return plan;
    }

    public List<Plan> selectAll(Plan plan) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role)) {
                if (plan == null) plan = new Plan();
                plan.setUserId(null);
                plan.setParticipantUserId(currentUser.getId());
            }
        }
        if (plan != null && plan.getIsHidden() == null) {
            plan.setIsHidden(0);
        }
        List<Plan> list = planMapper.selectAll(plan);
        if (list != null) {
            for (Plan item : list) {
                this.setPlan(item);
            }
        }
        return list;
    }

    public PageInfo<Plan> selectPage(Plan plan, Integer pageNum, Integer pageSize) {
        if (plan == null) plan = new Plan();
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role)) {
                plan.setUserId(null);
                plan.setParticipantUserId(currentUser.getId());
            }
        }
        if (plan.getIsHidden() == null) {
            plan.setIsHidden(0);
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Plan> list = planMapper.selectAll(plan);
        PageInfo<Plan> pageInfo = PageInfo.of(list);
        for (Plan p : pageInfo.getList()) {
            this.setPlan(p);
        }
        return pageInfo;
    }

    /**
     * 通过邀请码申请或直接加入多人共攒存钱计划
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> joinByInviteCode(String rawInviteCode) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || !PermEnum.USER.equals(PermEnum.getRoleByPerm(currentUser.getPerm()))) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅普通用户可加入共攒计划");
        }
        String code = StrUtil.trimToEmpty(rawInviteCode).toUpperCase(Locale.ROOT);
        if (code.isEmpty()) {
            throw new CustomException(400, "请输入有效的共攒邀请码");
        }
        Plan plan = planMapper.selectByInviteCode(code);
        if (plan == null || !MODE_SHARED.equalsIgnoreCase(plan.getPlanMode())) {
            throw new CustomException(404, "未找到对应的共攒计划，请核对邀请码");
        }
        if (Integer.valueOf(1).equals(plan.getIsHidden())) {
            throw new CustomException(400, "该计划正在整改中，暂不接受新成员加入");
        }
        if (isPlanExpired(plan)) {
            throw new CustomException(ResultCodeEnum.PLAN_EXPIRED_ERROR);
        }
        if (Objects.equals(plan.getUserId(), currentUser.getId())) {
            throw new CustomException(400, "您是该共攒计划的发起人，无需重复加入");
        }

        PlanMember existingMember = planMemberMapper != null
                ? planMemberMapper.selectByPlanAndUser(plan.getId(), currentUser.getId())
                : null;
        if (existingMember != null) {
            if (PlanMember.STATUS_ACTIVE.equals(existingMember.getStatus())) {
                throw new CustomException(400, "您已加入该共攒计划");
            }
            if (PlanMember.STATUS_PENDING.equals(existingMember.getStatus())) {
                throw new CustomException(400, "您的加入申请正在等待发起人审批");
            }
        }

        int activeCount = planMemberMapper != null ? planMemberMapper.countActiveByPlanId(plan.getId()) : 1;
        int cap = normalizeMaxMembers(plan.getMaxMembers());
        if (activeCount >= cap) {
            throw new CustomException(400, "该共攒计划人数已达上限（" + cap + " 人）");
        }

        boolean directJoin = POLICY_DIRECT.equalsIgnoreCase(plan.getJoinPolicy());
        String targetStatus = directJoin ? PlanMember.STATUS_ACTIVE : PlanMember.STATUS_PENDING;
        Date now = new Date();

        if (planMemberMapper != null) {
            if (existingMember == null) {
                PlanMember member = new PlanMember();
                member.setPlanId(plan.getId());
                member.setUserId(currentUser.getId());
                member.setRole(PlanMember.ROLE_COLLABORATOR);
                member.setStatus(targetStatus);
                member.setJoinedAt(directJoin ? now : null);
                planMemberMapper.insert(member);
            } else {
                planMemberMapper.updateStatusAndRole(
                        existingMember.getId(),
                        PlanMember.ROLE_COLLABORATOR,
                        targetStatus,
                        directJoin ? now : null
                );
            }
        }

        if (notificationService != null && plan.getUserId() != null) {
            String title = directJoin ? "有新成员加入您的共攒计划" : "收到新的共攒计划加入申请";
            String content = directJoin
                    ? "用户 " + currentUser.getUsername() + " 已通过邀请码加入共攒计划「" + plan.getName() + "」。"
                    : "用户 " + currentUser.getUsername() + " 申请加入共攒计划「" + plan.getName() + "」，请前往成员管理审批。";
            notificationService.notifyUser(plan.getUserId(), currentUser, "PLAN", "COLLAB_JOIN", plan.getId(), title, content, null);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("planId", plan.getId());
        result.put("planName", plan.getName());
        result.put("status", targetStatus);
        result.put("direct", directJoin);
        return result;
    }

    /**
     * 查询共攒计划成员列表与各自贡献统计
     */
    public List<PlanMember> getPlanMembers(Integer planId) {
        Account currentUser = TokenUtils.getCurrentUser();
        Plan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new CustomException(404, "存钱计划不存在或已被删除");
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role) && !isParticipantAllowed(plan, currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (planMemberMapper == null) {
            return List.of();
        }
        if (MODE_SHARED.equalsIgnoreCase(plan.getPlanMode())) {
            ensureOwnerMemberRow(plan);
        }
        return planMemberMapper.selectByPlanIdWithContribution(planId);
    }

    /**
     * 共攒成员审批、移出与主动退出
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleMemberAction(Integer planId, Integer targetUserId, String action) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || !PermEnum.USER.equals(PermEnum.getRoleByPerm(currentUser.getPerm()))) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Plan plan = planMapper.selectById(planId);
        if (plan == null || !MODE_SHARED.equalsIgnoreCase(plan.getPlanMode())) {
            throw new CustomException(400, "该计划未开启多人共攒模式");
        }
        if (planMemberMapper == null) {
            return;
        }
        String normalizedAction = StrUtil.trimToEmpty(action).toUpperCase(Locale.ROOT);
        PlanMember member = planMemberMapper.selectByPlanAndUser(planId, targetUserId);
        if (member == null) {
            throw new CustomException(404, "未找到对应的成员记录");
        }
        boolean isOwner = Objects.equals(plan.getUserId(), currentUser.getId());

        if ("LEAVE".equals(normalizedAction)) {
            if (!Objects.equals(currentUser.getId(), targetUserId) || isOwner) {
                throw new CustomException(400, "仅非发起人的协作成员可执行退出");
            }
            planMemberMapper.updateStatusAndRole(member.getId(), PlanMember.ROLE_COLLABORATOR, PlanMember.STATUS_LEFT, member.getJoinedAt());
            if (notificationService != null) {
                notificationService.notifyUser(plan.getUserId(), currentUser, "PLAN", "COLLAB_LEAVE", planId,
                        "共攒成员已退出计划", "用户 " + currentUser.getUsername() + " 已退出共攒计划「" + plan.getName() + "」。", null);
            }
            return;
        }

        if (!isOwner) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅共攒发起人可管理成员");
        }
        if (Objects.equals(plan.getUserId(), targetUserId)) {
            throw new CustomException(400, "不可对计划发起人执行审批或移出操作");
        }

        switch (normalizedAction) {
            case "APPROVE" -> {
                if (!PlanMember.STATUS_PENDING.equals(member.getStatus())) {
                    throw new CustomException(400, "该成员当前不处于待审批状态");
                }
                int activeCount = planMemberMapper.countActiveByPlanId(planId);
                int cap = normalizeMaxMembers(plan.getMaxMembers());
                if (activeCount >= cap) {
                    throw new CustomException(400, "活跃人数已达上限（" + cap + " 人），无法通过");
                }
                planMemberMapper.updateStatusAndRole(member.getId(), PlanMember.ROLE_COLLABORATOR, PlanMember.STATUS_ACTIVE, new Date());
                if (notificationService != null) {
                    notificationService.notifyUser(targetUserId, currentUser, "PLAN", "COLLAB_APPROVE", planId,
                            "您加入共攒计划的申请已通过", "发起人已同意您加入共攒计划「" + plan.getName() + "」。", null);
                }
            }
            case "REJECT" -> {
                planMemberMapper.updateStatusAndRole(member.getId(), PlanMember.ROLE_COLLABORATOR, PlanMember.STATUS_REJECTED, null);
                if (notificationService != null) {
                    notificationService.notifyUser(targetUserId, currentUser, "PLAN", "COLLAB_REJECT", planId,
                            "共攒计划加入申请未通过", "您加入「" + plan.getName() + "」的申请未获发起人同意。", null);
                }
            }
            case "REMOVE" -> {
                planMemberMapper.updateStatusAndRole(member.getId(), PlanMember.ROLE_COLLABORATOR, PlanMember.STATUS_REMOVED, member.getJoinedAt());
                if (notificationService != null) {
                    notificationService.notifyUser(targetUserId, currentUser, "PLAN", "COLLAB_REMOVE", planId,
                            "您已被移出共攒计划", "发起人已将您移出共攒计划「" + plan.getName() + "」。", null);
                }
            }
            default -> throw new CustomException(400, "不支持的成员操作类型");
        }
    }

    /**
     * 刷新多人共攒邀请码（仅发起人可操作）
     */
    @Transactional(rollbackFor = Exception.class)
    public String refreshInviteCode(Integer planId) {
        Account currentUser = TokenUtils.getCurrentUser();
        Plan existing = planMapper.selectById(planId);
        if (existing == null) {
            throw new CustomException(404, "存钱计划不存在");
        }
        if (currentUser == null || !PermEnum.USER.equals(PermEnum.getRoleByPerm(currentUser.getPerm()))
                || !Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!MODE_SHARED.equalsIgnoreCase(existing.getPlanMode())) {
            throw new CustomException(400, "仅多人共攒计划支持重置邀请码");
        }
        String newCode = generateUniqueInviteCode();
        Plan patch = new Plan();
        patch.setId(planId);
        patch.setInviteCode(newCode);
        planMapper.updateById(patch);
        return newCode;
    }

    /**
     * 校验用户是否有权查看/参与指定存钱计划（发起人或已加入共攒活跃成员）
     */
    public boolean isParticipantAllowed(Plan plan, Integer userId) {
        if (plan == null || userId == null) {
            return false;
        }
        if (Objects.equals(plan.getUserId(), userId)) {
            return true;
        }
        if (!MODE_SHARED.equalsIgnoreCase(plan.getPlanMode()) || planMemberMapper == null) {
            return false;
        }
        PlanMember member = planMemberMapper.selectByPlanAndUser(plan.getId(), userId);
        return member != null && PlanMember.STATUS_ACTIVE.equals(member.getStatus());
    }

    private void prepareAndValidatePlanWrite(Plan plan, Plan existing, boolean isCreate) {
        if (plan == null) {
            throw new CustomException(400, "存钱计划数据不能为空");
        }
        if (StrUtil.isBlank(plan.getName())) {
            throw new CustomException(400, "请输入存钱计划名称");
        }
        plan.setName(plan.getName().trim());
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("存钱计划名称", plan.getName());
        }

        String cover = plan.getCover() != null ? plan.getCover().trim() : (existing != null ? StrUtil.trimToNull(existing.getCover()) : null);
        if (StrUtil.isBlank(cover)) {
            throw new CustomException(400, "请先上传或选择计划封面图");
        }
        if (!isValidCoverUrl(cover)) {
            throw new CustomException(400, "计划封面图地址格式不合法");
        }
        plan.setCover(cover);

        if (plan.getMoney() == null || plan.getMoney().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CustomException(400, "目标存钱金额必须大于 0");
        }
        if (StrUtil.isBlank(plan.getStart()) || StrUtil.isBlank(plan.getEnd())) {
            throw new CustomException(400, "请选择完整的计划开始与结束日期");
        }
        Date start;
        Date end;
        try {
            start = DateUtil.beginOfDay(DateUtil.parseDate(plan.getStart().trim()));
            end = DateUtil.beginOfDay(DateUtil.parseDate(plan.getEnd().trim()));
        } catch (Exception e) {
            throw new CustomException(400, "计划日期格式需为 YYYY-MM-DD");
        }
        plan.setStart(DateUtil.formatDate(start));
        plan.setEnd(DateUtil.formatDate(end));
        if (isCreate) {
            Date todayBegin = DateUtil.beginOfDay(new Date());
            if (start.before(todayBegin)) {
                throw new CustomException(ResultCodeEnum.DATE_START_ERROR);
            }
        }
        if (!start.before(end)) {
            throw new CustomException(ResultCodeEnum.DATE_ERROR);
        }

        String currentMode = existing != null ? normalizePlanMode(existing.getPlanMode()) : MODE_SOLO;
        String targetMode = plan.getPlanMode() != null ? normalizePlanMode(plan.getPlanMode()) : currentMode;
        // 规则：一旦切换或创建为「多人共攒」，不允许切回「个人独攒」
        if (MODE_SHARED.equals(currentMode) && MODE_SOLO.equals(targetMode)) {
            throw new CustomException(400, "多人共攒计划开启后不可切换回个人独攒");
        }
        plan.setPlanMode(targetMode);
        if (MODE_SHARED.equals(targetMode)) {
            String code = existing != null ? StrUtil.trimToNull(existing.getInviteCode()) : null;
            plan.setInviteCode(code != null ? code : generateUniqueInviteCode());
            Integer requestedMax = plan.getMaxMembers() != null ? plan.getMaxMembers() : (existing != null ? existing.getMaxMembers() : null);
            plan.setMaxMembers(normalizeMaxMembers(requestedMax));
            String policy = plan.getJoinPolicy() != null ? plan.getJoinPolicy() : (existing != null ? existing.getJoinPolicy() : null);
            plan.setJoinPolicy(POLICY_DIRECT.equalsIgnoreCase(StrUtil.trimToEmpty(policy)) ? POLICY_DIRECT : POLICY_APPROVAL);
        } else {
            plan.setInviteCode(null);
            plan.setMaxMembers(1);
            plan.setJoinPolicy(POLICY_APPROVAL);
        }
    }

    private String normalizePlanMode(String rawMode) {
        return MODE_SHARED.equalsIgnoreCase(StrUtil.trimToEmpty(rawMode)) ? MODE_SHARED : MODE_SOLO;
    }

    private int normalizeMaxMembers(Integer maxMembers) {
        if (maxMembers == null) {
            return 10;
        }
        return Math.max(2, Math.min(50, maxMembers));
    }

    private boolean isValidCoverUrl(String url) {
        if (BlogService.VALID_PRESET_GRADIENTS.contains(url)) {
            return true;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("/files/");
    }

    private String generateUniqueInviteCode() {
        for (int attempt = 0; attempt < 8; attempt++) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                sb.append(INVITE_ALPHABET.charAt(INVITE_RANDOM.nextInt(INVITE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (planMapper == null || planMapper.selectByInviteCode(candidate) == null) {
                return candidate;
            }
        }
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private void ensureOwnerMemberRow(Plan plan) {
        if (planMemberMapper == null || plan == null || plan.getId() == null || plan.getUserId() == null) {
            return;
        }
        PlanMember existing = planMemberMapper.selectByPlanAndUser(plan.getId(), plan.getUserId());
        Date now = new Date();
        if (existing == null) {
            PlanMember owner = new PlanMember();
            owner.setPlanId(plan.getId());
            owner.setUserId(plan.getUserId());
            owner.setRole(PlanMember.ROLE_OWNER);
            owner.setStatus(PlanMember.STATUS_ACTIVE);
            owner.setJoinedAt(now);
            planMemberMapper.insert(owner);
        } else if (!PlanMember.ROLE_OWNER.equals(existing.getRole()) || !PlanMember.STATUS_ACTIVE.equals(existing.getStatus())) {
            planMemberMapper.updateStatusAndRole(
                    existing.getId(),
                    PlanMember.ROLE_OWNER,
                    PlanMember.STATUS_ACTIVE,
                    existing.getJoinedAt() != null ? existing.getJoinedAt() : now
            );
        }
    }

    /**
     * 分页查询「小黑屋」中处于隐藏状态的存钱计划（按当前登录角色自动隔离范围）
     */
    public PageInfo<Plan> selectBlackRoomPage(Plan plan, Integer pageNum, Integer pageSize) {
        if (plan == null) plan = new Plan();
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            plan.setUserId(currentUser.getId());
        }
        plan.setIsHidden(1);
        PageHelper.startPage(pageNum, pageSize);
        List<Plan> list = planMapper.selectAll(plan);
        PageInfo<Plan> pageInfo = PageInfo.of(list);
        for (Plan p : pageInfo.getList()) {
            this.setPlan(p);
        }
        return pageInfo;
    }

    public boolean isPlanExpired(Plan p) {
        if (p == null || p.getEnd() == null || p.getEnd().isBlank()) {
            return false;
        }
        Date todayBegin = DateUtil.beginOfDay(new Date());
        Date endDate = DateUtil.beginOfDay(DateUtil.parseDate(p.getEnd()));
        return endDate.before(todayBegin);
    }

    public void setPlan(Plan p) {
        if (p == null) {
            return;
        }
        BigDecimal sum = planDetailService != null ? planDetailService.getFirstSum(p.getId()) : BigDecimal.ZERO;
        p.setSavedAmount(sum);
        p.setDetailCount(planDetailMapper != null && p.getId() != null ? planDetailMapper.countActiveByPlanId(p.getId()) : 0);
        if (p.getMoney() != null && p.getMoney().compareTo(BigDecimal.ZERO) > 0) {
            int percent = sum.multiply(BigDecimal.valueOf(100))
                    .divide(p.getMoney(), 0, RoundingMode.HALF_UP)
                    .intValue();
            p.setPercent(Math.max(0, percent));
        } else {
            p.setPercent(0);
        }
        if (StrUtil.isBlank(p.getPlanMode())) {
            p.setPlanMode(MODE_SOLO);
        }
        if (MODE_SHARED.equalsIgnoreCase(p.getPlanMode()) && planMemberMapper != null && p.getId() != null) {
            p.setMemberCount(Math.max(1, planMemberMapper.countActiveByPlanId(p.getId())));
        } else {
            p.setMemberCount(1);
        }
        Account currentUser = null;
        try {
            currentUser = TokenUtils.getCurrentUser();
        } catch (Exception ignored) {}
        if (currentUser != null && currentUser.getId() != null) {
            p.setCurrentUserRole(Objects.equals(p.getUserId(), currentUser.getId()) ? PlanMember.ROLE_OWNER : PlanMember.ROLE_COLLABORATOR);
        }

        Date todayBegin = DateUtil.beginOfDay(new Date());
        Date startDate = DateUtil.beginOfDay(DateUtil.parseDate(p.getStart()));
        Date endDate = DateUtil.beginOfDay(DateUtil.parseDate(p.getEnd()));

        // 已经结束过期的计划状态始终为「已结束」，停止存钱；未过期且金额达标时为「已完成」（仍允许继续多存）
        if (endDate.before(todayBegin)) {
            p.setStatus(PlanStatusEnum.END.getValue());
        } else if (sum.compareTo(p.getMoney()) >= 0) {
            p.setStatus(PlanStatusEnum.DONE.getValue());
        } else if (startDate.after(todayBegin)) {
            p.setStatus(PlanStatusEnum.NO_READY.getValue());
        } else {
            p.setStatus(PlanStatusEnum.IN_PROGRESS.getValue());
        }
    }
}
