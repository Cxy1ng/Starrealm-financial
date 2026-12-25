package com.cxy1ng.mapper;

import com.cxy1ng.entity.PlanDetail;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

public interface PlanDetailMapper {

    int insert(PlanDetail planDetail);

    int deleteById(Integer id);

    int updateById(PlanDetail planDetail);

    int updateSumById(@Param("id") Integer id, @Param("sum") BigDecimal sum);

    PlanDetail selectById(Integer id);

    List<PlanDetail> selectAll(PlanDetail planDetail);

    List<PlanDetail> selectActiveAscByPlanId(@Param("planId") Integer planId);

    BigDecimal selectTotalSumByPlanId(@Param("planId") Integer planId);

    int countActiveByPlanId(@Param("planId") Integer planId);

    int countActiveByBillId(@Param("billId") Integer billId);

    List<Integer> selectBoundBillIds(@Param("billIds") List<Integer> billIds);

    List<Integer> selectDistinctDeletedBillIdsByPlanId(@Param("planId") Integer planId);

    PlanDetail selectByIdIncludeDeleted(@Param("id") Integer id);

    int softDeleteById(@Param("id") Integer id, @Param("deletedAt") Date deletedAt);

    int softDeleteByIds(@Param("ids") List<Integer> ids, @Param("deletedAt") Date deletedAt);

    int softDeleteByPlanId(@Param("planId") Integer planId, @Param("deletedAt") Date deletedAt);

    int restoreDeletedById(@Param("id") Integer id);

    int restoreDeletedByPlanId(@Param("planId") Integer planId);

    List<PlanDetail> selectExpiredDeleted(@Param("cutoff") Date cutoff);

    int physicalDeleteById(@Param("id") Integer id);

    int physicalDeleteByPlanId(@Param("planId") Integer planId);
}
