package com.cxy1ng.mapper;

import com.cxy1ng.entity.PlanMember;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 多人共攒存钱计划成员映射接口
 */
public interface PlanMemberMapper {

    int insert(PlanMember member);

    int updateStatusAndRole(@Param("id") Integer id,
                            @Param("role") String role,
                            @Param("status") String status,
                            @Param("joinedAt") Date joinedAt);

    PlanMember selectByPlanAndUser(@Param("planId") Integer planId,
                                   @Param("userId") Integer userId);

    List<PlanMember> selectByPlanIdWithContribution(@Param("planId") Integer planId);

    int countActiveByPlanId(@Param("planId") Integer planId);

    int deleteByPlanId(@Param("planId") Integer planId);

    int deleteByUserId(@Param("userId") Integer userId);
}
