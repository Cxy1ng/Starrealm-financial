package com.cxy1ng.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Plan;
import com.cxy1ng.entity.PlanDetail;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.PlanDetailMapper;
import com.cxy1ng.mapper.PlanMapper;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

@Service
public class PlanDetailService {

    @Resource
    private PlanDetailMapper planDetailMapper;

    @Resource
    private PlanMapper planMapper;

    @Resource
    private AuditLogService auditLogService;

    private Plan assertPlanEditableByOwner(Integer planId) {
        if (planId == null) {
            throw new CustomException(ResultCodeEnum.PARAM_LOST_ERROR);
        }
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权操作存钱明细");
        }
        Plan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new CustomException(ResultCodeEnum.PARAM_ERROR);
        }
        if (!Objects.equals(plan.getUserId(), currentUser.getId())) {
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

    @Transactional(rollbackFor = Exception.class)
    public void add(PlanDetail planDetail) {
        Plan plan = assertPlanEditableByOwner(planDetail.getPlanId());
        BigDecimal sum = this.getFirstSum(planDetail.getPlanId());

        planDetail.setSum(sum.add(planDetail.getMoney()));
        planDetail.setDate(DateUtil.today());
        planDetailMapper.insert(planDetail);

        if (auditLogService != null) {
            Account currentUser = TokenUtils.getCurrentUser();
            auditLogService.record(
                    currentUser,
                    "USER",
                    plan.getUserId(),
                    null,
                    "PLAN_DETAIL",
                    "CREATE",
                    planDetail.getId(),
                    null,
                    "存钱计划「" + StrUtil.blankToDefault(plan.getName(), "#" + plan.getId())
                            + "」存入 ¥" + (planDetail.getMoney() != null ? planDetail.getMoney().toPlainString() : "0"),
                    null,
                    null,
                    null,
                    true
            );
        }
    }

    public BigDecimal getFirstSum(Integer planId) {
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
     * 重算指定存钱计划各条有效明细的累计金额，供删除与陶片放逐回滚复用
     */
    public static void recalculatePlanSums(Integer planId, PlanDetailMapper planDetailMapper) {
        if (planId == null || planDetailMapper == null) return;
        PlanDetail param = new PlanDetail();
        param.setPlanId(planId);
        List<PlanDetail> list = planDetailMapper.selectAll(param);
        if (CollUtil.isEmpty(list)) return;
        // selectAll 默认按 id desc 排序，倒序从最早一笔向最新一笔重算累计 sum
        BigDecimal running = BigDecimal.ZERO;
        for (int i = list.size() - 1; i >= 0; i--) {
            PlanDetail d = list.get(i);
            if (d.getMoney() != null) {
                running = running.add(d.getMoney());
            }
            d.setSum(running);
            planDetailMapper.updateById(d);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id) {
        PlanDetail detail = planDetailMapper.selectById(id);
        if (detail == null) {
            return;
        }
        Plan plan = assertPlanEditableByOwner(detail.getPlanId());
        planDetailMapper.softDeleteById(id, new Date());
        recalculatePlanSums(detail.getPlanId());

        if (auditLogService != null) {
            Account currentUser = TokenUtils.getCurrentUser();
            auditLogService.record(
                    currentUser,
                    "USER",
                    plan.getUserId(),
                    null,
                    "PLAN_DETAIL",
                    "DELETE",
                    id,
                    null,
                    "删除存钱计划「" + StrUtil.blankToDefault(plan.getName(), "#" + plan.getId())
                            + "」明细 #" + id + " (¥" + (detail.getMoney() != null ? detail.getMoney().toPlainString() : "0") + ")",
                    null,
                    null,
                    null,
                    true
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return;
        for (Integer id : ids) {
            deleteById(id);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateById(PlanDetail planDetail) {
        PlanDetail existing = planDetailMapper.selectById(planDetail.getId());
        if (existing == null) {
            return;
        }
        assertPlanEditableByOwner(existing.getPlanId());
        planDetail.setPlanId(existing.getPlanId());
        planDetailMapper.updateById(planDetail);
        recalculatePlanSums(existing.getPlanId());
    }

    private void assertPlanReadable(Integer planId) {
        if (planId == null) return;
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role)) {
                Plan p = planMapper.selectById(planId);
                if (p != null && !Objects.equals(p.getUserId(), currentUser.getId())) {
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

}
