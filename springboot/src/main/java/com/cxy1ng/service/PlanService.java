package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.PlanStatusEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.entity.Plan;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.PlanDetailMapper;
import com.cxy1ng.mapper.PlanMapper;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class PlanService {

    public static final int MAX_REPUBLISH_COUNT = 2;

    @Resource
    private PlanMapper planMapper;

    @Resource
    PlanDetailService planDetailService;

    @Resource
    private PlanDetailMapper planDetailMapper;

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
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("存钱计划名称", plan.getName());
        }
        plan.setUserId(currentUser.getId());
        Date start = DateUtil.parseDate(plan.getStart());
        Date todayBegin = DateUtil.beginOfDay(new Date());
        if (start.before(todayBegin)) {
            throw new CustomException(ResultCodeEnum.DATE_START_ERROR);
        }
        if (!start.before(DateUtil.parseDate(plan.getEnd()))) {
            throw new CustomException(ResultCodeEnum.DATE_ERROR);
        }
        plan.setDate(DateUtil.today());
        planMapper.insert(plan);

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
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("存钱计划名称", plan.getName());
        }
        plan.setUserId(existing.getUserId());
        String beforeSnap = AuditLogService.snapshotPlan(existing);
        planMapper.updateById(plan);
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
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("存钱计划名称", plan.getName());
        }
        if (StrUtil.isNotBlank(plan.getStart()) && StrUtil.isNotBlank(plan.getEnd())) {
            Date start = DateUtil.parseDate(plan.getStart());
            if (!start.before(DateUtil.parseDate(plan.getEnd()))) {
                throw new CustomException(ResultCodeEnum.DATE_ERROR);
            }
        }
        String hiddenBy = existing.getHiddenBy();
        String beforeSnap = AuditLogService.snapshotPlan(existing);
        plan.setUserId(existing.getUserId());
        planMapper.updateById(plan);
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
            if (PermEnum.USER.equals(role) && !Objects.equals(plan.getUserId(), currentUser.getId())) {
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
                plan.setUserId(currentUser.getId());
            }
        }
        if (plan != null && plan.getIsHidden() == null) {
            plan.setIsHidden(0);
        }
        return planMapper.selectAll(plan);
    }

    public PageInfo<Plan> selectPage(Plan plan, Integer pageNum, Integer pageSize) {
        if (plan == null) plan = new Plan();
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
        BigDecimal sum = planDetailService.getFirstSum(p.getId());
        if (p.getMoney() != null && p.getMoney().compareTo(BigDecimal.ZERO) > 0) {
            int percent = sum.multiply(BigDecimal.valueOf(100))
                    .divide(p.getMoney(), 0, RoundingMode.HALF_UP)
                    .intValue();
            p.setPercent(Math.max(0, percent));
        } else {
            p.setPercent(0);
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
