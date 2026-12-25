package com.cxy1ng.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.AcfunTypeEnum;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Bill;
import com.cxy1ng.entity.Plan;
import com.cxy1ng.entity.PlanDetail;
import com.cxy1ng.entity.PlanMember;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.BillMapper;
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
import java.util.*;

@Service
public class PlanDetailService {

    private static final int MAX_BATCH_DEPOSIT_SIZE = 200;

    @Resource
    private PlanDetailMapper planDetailMapper;

    @Resource
    private PlanMapper planMapper;

    @Resource
    private PlanMemberMapper planMemberMapper;

    @Resource
    private BillMapper billMapper;

    @Resource
    private AuditLogService auditLogService;

    private Plan assertPlanWritableByParticipant(Integer planId) {
        if (planId == null) {
            throw new CustomException(ResultCodeEnum.PARAM_LOST_ERROR);
        }
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权操作存钱明细");
        }
        Plan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new CustomException(ResultCodeEnum.PARAM_ERROR);
        }
        if (!isParticipantAllowed(plan, currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (Integer.valueOf(1).equals(plan.getIsHidden())) {
            throw new CustomException(400, "该存钱计划处于小黑屋隐藏状态，暂不可变动存钱明细");
        }
        if (plan.getEnd() != null && !plan.getEnd().isBlank()) {
            Date todayBegin = DateUtil.beginOfDay(new Date());
            Date endDate = DateUtil.beginOfDay(DateUtil.parseDate(plan.getEnd()));
            if (endDate.before(todayBegin)) {
                throw new CustomException(ResultCodeEnum.PLAN_EXPIRED_ERROR);
            }
        }
        return plan;
    }

    private boolean isParticipantAllowed(Plan plan, Integer userId) {
        if (plan == null || userId == null) {
            return false;
        }
        if (Objects.equals(plan.getUserId(), userId)) {
            return true;
        }
        if (!PlanService.MODE_SHARED.equalsIgnoreCase(plan.getPlanMode()) || planMemberMapper == null) {
            return false;
        }
        PlanMember member = planMemberMapper.selectByPlanAndUser(plan.getId(), userId);
        return member != null && PlanMember.STATUS_ACTIVE.equals(member.getStatus());
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> add(PlanDetail planDetail) {
        if (planDetail == null || planDetail.getBillId() == null) {
            throw new CustomException(400, "请从本人真实账单中选择入账记录，不支持手动填写金额");
        }
        return addBatchFromBills(planDetail.getPlanId(), List.of(planDetail.getBillId()));
    }

    /**
     * 批量选取本人未关联计划的真实账单入账：
     * - 收入账单按 +amount 计入，支出账单按 -amount 扣减；
     * - 按原账单交易日期 YYYY-MM-DD 落库，供照片墙时间线与活跃点阵图分组；
     * - 同一笔账单同时只能关联一条未删除存钱明细。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addBatchFromBills(Integer planId, List<Integer> rawBillIds) {
        Plan plan = assertPlanWritableByParticipant(planId);
        Account currentUser = TokenUtils.getCurrentUser();

        List<Integer> uniqueBillIds = normalizeUniqueIds(rawBillIds);
        if (uniqueBillIds.isEmpty()) {
            throw new CustomException(400, "请至少选择一笔账单");
        }
        if (uniqueBillIds.size() > MAX_BATCH_DEPOSIT_SIZE) {
            throw new CustomException(400, "单次最多同时选择 " + MAX_BATCH_DEPOSIT_SIZE + " 笔账单");
        }

        List<Bill> lockedBills = billMapper.selectByIdsForUpdate(uniqueBillIds);
        if (lockedBills == null || lockedBills.size() != uniqueBillIds.size()) {
            throw new CustomException(400, "所选账单中存在已删除或无效记录，请刷新列表后重试");
        }
        for (Bill bill : lockedBills) {
            if (!Objects.equals(bill.getUserId(), currentUser.getId())) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅支持选择本人名下的真实账单");
            }
            if (bill.getAmount() == null || bill.getAmount().abs().compareTo(BigDecimal.ZERO) <= 0) {
                throw new CustomException(400, "账单 #" + bill.getId() + " 金额无效，无法入账");
            }
        }

        List<Integer> alreadyBoundIds = planDetailMapper.selectBoundBillIds(uniqueBillIds);
        if (CollUtil.isNotEmpty(alreadyBoundIds)) {
            throw new CustomException(400, "账单 #" + alreadyBoundIds.get(0) + " 已关联至有效存钱计划，不可重复存入");
        }

        lockedBills.sort(
                Comparator.comparing(Bill::getTime, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Bill::getId, Comparator.nullsLast(Comparator.naturalOrder()))
        );

        List<Integer> insertedIds = new ArrayList<>(lockedBills.size());
        BigDecimal netDelta = BigDecimal.ZERO;

        for (Bill bill : lockedBills) {
            BigDecimal absAmt = bill.getAmount().abs();
            boolean isExpense = AcfunTypeEnum.PAY.getValue().equals(StrUtil.trimToEmpty(bill.getType()));
            BigDecimal signedMoney = isExpense ? absAmt.negate() : absAmt;
            String txDate = bill.getTime() != null ? DateUtil.formatDate(bill.getTime()) : DateUtil.today();

            PlanDetail detail = new PlanDetail();
            detail.setPlanId(planId);
            detail.setBillId(bill.getId());
            detail.setContributorUserId(currentUser.getId());
            detail.setMoney(signedMoney);
            detail.setSum(BigDecimal.ZERO);
            detail.setDate(txDate);
            detail.setBillType(isExpense ? AcfunTypeEnum.PAY.getValue() : AcfunTypeEnum.INCOME.getValue());
            detail.setBillCategory(bill.getCategory());
            detail.setBillPayee(bill.getPayee());
            detail.setBillDetail(bill.getDetail());
            detail.setBillTime(bill.getTime());
            detail.setBillPayment(bill.getPayment());

            planDetailMapper.insert(detail);
            if (detail.getId() != null) {
                insertedIds.add(detail.getId());
            }
            netDelta = netDelta.add(signedMoney);
        }

        recalculatePlanSums(planId, planDetailMapper);
        BigDecimal latestTotal = getFirstSum(planId);

        if (auditLogService != null && !insertedIds.isEmpty()) {
            String action = insertedIds.size() > 1 ? "BATCH_CREATE" : "CREATE";
            String deltaLabel = netDelta.compareTo(BigDecimal.ZERO) >= 0
                    ? "+¥" + netDelta.toPlainString()
                    : "-¥" + netDelta.abs().toPlainString();
            String summary = insertedIds.size() > 1
                    ? "存钱计划「" + StrUtil.blankToDefault(plan.getName(), "#" + planId)
                    + "」从账单批量入账 " + insertedIds.size() + " 笔（净变动 " + deltaLabel + "）"
                    : "存钱计划「" + StrUtil.blankToDefault(plan.getName(), "#" + planId)
                    + "」关联账单 #" + lockedBills.get(0).getId() + " 入账（" + deltaLabel + "）";
            auditLogService.record(
                    currentUser,
                    "USER",
                    plan.getUserId(),
                    null,
                    "PLAN_DETAIL",
                    action,
                    insertedIds.size() == 1 ? insertedIds.get(0) : null,
                    insertedIds,
                    summary,
                    null,
                    null,
                    null,
                    true
            );
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("insertedCount", insertedIds.size());
        result.put("detailIds", insertedIds);
        result.put("netDelta", netDelta);
        result.put("savedAmount", latestTotal);
        return result;
    }

    public BigDecimal getFirstSum(Integer planId) {
        if (planId == null || planDetailMapper == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = planDetailMapper.selectTotalSumByPlanId(planId);
        if (total != null) {
            return total;
        }
        PlanDetail param = new PlanDetail();
        param.setPlanId(planId);
        List<PlanDetail> planDetailList = planDetailMapper.selectAll(param);
        BigDecimal sum = BigDecimal.ZERO;
        if (CollUtil.isNotEmpty(planDetailList)) {
            for (PlanDetail detail : planDetailList) {
                if (detail.getMoney() != null) {
                    sum = sum.add(detail.getMoney());
                }
            }
        }
        return sum;
    }

    private void recalculatePlanSums(Integer planId) {
        recalculatePlanSums(planId, planDetailMapper);
    }

    /**
     * 按明细日期升序重算指定存钱计划各条有效明细的累计金额，供增删与陶片放逐回滚复用
     */
    public static void recalculatePlanSums(Integer planId, PlanDetailMapper planDetailMapper) {
        if (planId == null || planDetailMapper == null) return;
        List<PlanDetail> ascList = planDetailMapper.selectActiveAscByPlanId(planId);
        if (CollUtil.isEmpty(ascList)) {
            PlanDetail param = new PlanDetail();
            param.setPlanId(planId);
            List<PlanDetail> fallbackDesc = planDetailMapper.selectAll(param);
            if (CollUtil.isEmpty(fallbackDesc)) {
                return;
            }
            BigDecimal running = BigDecimal.ZERO;
            for (int i = fallbackDesc.size() - 1; i >= 0; i--) {
                PlanDetail d = fallbackDesc.get(i);
                if (d.getMoney() != null) {
                    running = running.add(d.getMoney());
                }
                d.setSum(running);
                planDetailMapper.updateById(d);
            }
            return;
        }
        BigDecimal running = BigDecimal.ZERO;
        for (PlanDetail d : ascList) {
            if (d.getMoney() != null) {
                running = running.add(d.getMoney());
            }
            d.setSum(running);
            planDetailMapper.updateSumById(d.getId(), running);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id) {
        if (id == null) return;
        deleteBatch(List.of(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> rawIds) {
        List<Integer> ids = normalizeUniqueIds(rawIds);
        if (ids.isEmpty()) return;

        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权删除存钱明细");
        }

        Map<Integer, List<PlanDetail>> byPlan = new LinkedHashMap<>();
        Map<Integer, Plan> planCache = new LinkedHashMap<>();

        for (Integer id : ids) {
            PlanDetail detail = planDetailMapper.selectById(id);
            if (detail == null) {
                continue;
            }
            Integer planId = detail.getPlanId();
            Plan plan = planCache.computeIfAbsent(planId, this::assertPlanWritableByParticipant);
            boolean isPlanOwner = Objects.equals(plan.getUserId(), currentUser.getId());
            boolean isContributor = Objects.equals(detail.getContributorUserId(), currentUser.getId());
            if (!isPlanOwner && !isContributor) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "共攒计划下仅发起人或存入本人可移除对应明细");
            }
            byPlan.computeIfAbsent(planId, k -> new ArrayList<>()).add(detail);
        }

        if (byPlan.isEmpty()) {
            return;
        }

        Date now = new Date();
        for (Map.Entry<Integer, List<PlanDetail>> entry : byPlan.entrySet()) {
            Integer planId = entry.getKey();
            Plan plan = planCache.get(planId);
            List<PlanDetail> targetDetails = entry.getValue();
            List<Integer> targetIds = targetDetails.stream().map(PlanDetail::getId).toList();
            if (targetIds.size() == 1) {
                planDetailMapper.softDeleteById(targetIds.get(0), now);
            } else {
                planDetailMapper.softDeleteByIds(targetIds, now);
            }
            recalculatePlanSums(planId);

            if (auditLogService != null) {
                String action = targetIds.size() == 1 ? "DELETE" : "BATCH_DELETE";
                String summary = targetIds.size() == 1
                        ? "移除存钱计划「" + StrUtil.blankToDefault(plan.getName(), "#" + planId)
                        + "」明细 #" + targetIds.get(0) + " (" + formatSignedMoney(targetDetails.get(0).getMoney()) + ")"
                        : "批量移除存钱计划「" + StrUtil.blankToDefault(plan.getName(), "#" + planId)
                        + "」明细 " + targetIds.size() + " 笔";
                auditLogService.record(
                        currentUser,
                        "USER",
                        plan.getUserId(),
                        null,
                        "PLAN_DETAIL",
                        action,
                        targetIds.size() == 1 ? targetIds.get(0) : null,
                        targetIds,
                        summary,
                        null,
                        null,
                        null,
                        true
                );
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateById(PlanDetail planDetail) {
        throw new CustomException(400, "关联真实账单的存钱明细不支持直接篡改金额，请移除后重新选择账单");
    }

    private void assertPlanReadable(Integer planId) {
        if (planId == null) return;
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role)) {
                Plan p = planMapper.selectById(planId);
                if (p == null || !isParticipantAllowed(p, currentUser.getId())) {
                    throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
                }
            }
        }
    }

    public PlanDetail selectById(Integer id) {
        PlanDetail d = planDetailMapper.selectById(id);
        if (d != null) {
            assertPlanReadable(d.getPlanId());
        }
        return d;
    }

    public List<PlanDetail> selectAll(PlanDetail planDetail) {
        if (planDetail != null) {
            assertPlanReadable(planDetail.getPlanId());
        }
        return planDetailMapper.selectAll(planDetail);
    }

    public PageInfo<PlanDetail> selectPage(PlanDetail planDetail, Integer pageNum, Integer pageSize) {
        if (planDetail != null) {
            assertPlanReadable(planDetail.getPlanId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<PlanDetail> list = planDetailMapper.selectAll(planDetail);
        return PageInfo.of(list);
    }

    private List<Integer> normalizeUniqueIds(List<Integer> rawIds) {
        if (rawIds == null || rawIds.isEmpty()) {
            return List.of();
        }
        Set<Integer> seen = new LinkedHashSet<>();
        for (Integer id : rawIds) {
            if (id != null && id > 0) {
                seen.add(id);
            }
        }
        return new ArrayList<>(seen);
    }

    private String formatSignedMoney(BigDecimal val) {
        if (val == null) return "¥0";
        return val.compareTo(BigDecimal.ZERO) >= 0
                ? "+¥" + val.toPlainString()
                : "-¥" + val.abs().toPlainString();
    }
}
