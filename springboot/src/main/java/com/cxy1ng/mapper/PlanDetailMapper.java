package com.cxy1ng.mapper;

import com.cxy1ng.entity.PlanDetail;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

public interface PlanDetailMapper {

    int insert(PlanDetail planDetail);

    int deleteById(Integer id);

    int updateById(PlanDetail planDetail);

    PlanDetail selectById(Integer id);

    List<PlanDetail> selectAll(PlanDetail planDetail);

    PlanDetail selectByIdIncludeDeleted(@Param("id") Integer id);

    int softDeleteById(@Param("id") Integer id, @Param("deletedAt") Date deletedAt);

    int softDeleteByPlanId(@Param("planId") Integer planId, @Param("deletedAt") Date deletedAt);

    int restoreDeletedById(@Param("id") Integer id);

    int restoreDeletedByPlanId(@Param("planId") Integer planId);

    List<PlanDetail> selectExpiredDeleted(@Param("cutoff") Date cutoff);

    int physicalDeleteById(@Param("id") Integer id);

    int physicalDeleteByPlanId(@Param("planId") Integer planId);
}
