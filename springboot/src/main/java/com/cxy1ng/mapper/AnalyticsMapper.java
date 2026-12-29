package com.cxy1ng.mapper;

import com.cxy1ng.entity.Bill;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 双端数据分析与个人活跃聚合查询 Mapper
 */
public interface AnalyticsMapper {

    /** 查询指定普通用户在起止时间窗内的有效账单核心字段（不含备注/敏感冗余） */
    List<Bill> selectUserBillsInRange(@Param("userId") Integer userId,
                                      @Param("startTime") String startTime,
                                      @Param("endTime") String endTime);

    /** 查询指定普通用户最早一笔有效账单日期 (yyyy-MM-dd) */
    String selectUserEarliestBillDate(@Param("userId") Integer userId);

    /** 查询指定普通用户有效账单总笔数 */
    int countUserActiveBills(@Param("userId") Integer userId);

    /** 查询指定普通用户历史最常使用的支付方式清单 */
    List<Map<String, Object>> selectUserPaymentCounts(@Param("userId") Integer userId);

    /** 查询指定普通用户有效存钱计划及已绑定累计金额 */
    List<Map<String, Object>> selectUserPlanProgressSummary(@Param("userId") Integer userId);

    /** 查询指定普通用户在起止日期窗内的存钱明细入账总额与笔数 */
    Map<String, Object> selectUserPlanDetailStatsInRange(@Param("userId") Integer userId,
                                                         @Param("startDate") String startDate,
                                                         @Param("endDate") String endDate);

    /** 查询指定普通用户自起始日起按日的存钱明细笔数 */
    List<Map<String, Object>> selectUserDailyPlanDetailCounts(@Param("userId") Integer userId,
                                                              @Param("startDate") String startDate,
                                                              @Param("endDate") String endDate);

    /** 查询指定普通用户的理财博客统计（总数、公开数、私有数、累计浏览量） */
    Map<String, Object> selectUserBlogSummary(@Param("userId") Integer userId);

    /** 查询指定普通用户自起始日起按日的理财博客发布笔数 */
    List<Map<String, Object>> selectUserDailyBlogCounts(@Param("userId") Integer userId,
                                                        @Param("startDate") String startDate,
                                                        @Param("endDate") String endDate);

    /** 查询指定普通用户当前有效会话设备数 */
    int countUserActiveSessions(@Param("userId") Integer userId);

    /** 查询指定普通用户自助撤回（「陶片放逐」）成功次数 */
    int countUserSelfRollbacks(@Param("userId") Integer userId);

    /** 管理侧：统计注册用户与近7日活跃账户数（仅返回计数） */
    Map<String, Object> selectAdminAccountOverview(@Param("sevenDaysAgo") String sevenDaysAgo);

    /** 管理侧：统计全站登录会话概况（在线会话、7天免登数、累计同端自动替旧数） */
    Map<String, Object> selectAdminSessionOverview();

    /** 管理侧：统计周期内每日活跃登录账户数 */
    List<Map<String, Object>> selectAdminDailyActiveAccounts(@Param("startTime") String startTime,
                                                             @Param("endTime") String endTime);

    /** 管理侧：统计周期内每日全站新增账单笔数 */
    List<Map<String, Object>> selectAdminDailyBillCounts(@Param("startTime") String startTime,
                                                       @Param("endTime") String endTime);

    /** 管理侧：统计周期内每日新增存钱明细与理财博客笔数 */
    List<Map<String, Object>> selectAdminDailyPlanAndBlogCounts(@Param("startDate") String startDate,
                                                              @Param("endDate") String endDate);

    /** 管理侧：统计全站有效账单支付方式笔数（仅聚合计数与渠道名称，不穿透流水金额与明细） */
    List<Map<String, Object>> selectAdminBillPaymentCounts(@Param("startTime") String startTime,
                                                           @Param("endTime") String endTime);

    /** 管理侧：按模块与星期统计操作审计日志密度 */
    List<Map<String, Object>> selectAdminAuditModuleWeekdayMatrix(@Param("startTime") String startTime,
                                                                  @Param("endTime") String endTime);

    /** 管理侧：统计全站内容审计与冷静期治理解锁计数 */
    Map<String, Object> selectAdminGovernanceStats(@Param("startTime") String startTime,
                                                 @Param("endTime") String endTime);

    /** 管理侧：查询全站最早一条核心活跃/记账/审计记录日期 (yyyy-MM-dd) */
    String selectAdminEarliestActivityDate();
}
