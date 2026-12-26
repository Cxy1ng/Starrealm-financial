package com.cxy1ng.mapper;

import com.cxy1ng.entity.LoginSession;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 登录设备与会话信任管理数据访问接口
 */
public interface LoginSessionMapper {

    int insert(LoginSession session);

    LoginSession selectByJti(@Param("jti") String jti);

    LoginSession selectById(@Param("id") Integer id);

    List<LoginSession> selectRecentByAccount(@Param("accountType") String accountType,
                                             @Param("accountId") Integer accountId,
                                             @Param("since") Date since);

    int updateLastActiveTime(@Param("jti") String jti,
                             @Param("lastActiveTime") Date lastActiveTime);

    int updateStatusByJti(@Param("jti") String jti,
                          @Param("status") String status,
                          @Param("revokeTime") Date revokeTime,
                          @Param("revokeReason") String revokeReason);

    int revokeByIdAndAccount(@Param("id") Integer id,
                             @Param("accountType") String accountType,
                             @Param("accountId") Integer accountId,
                             @Param("revokeTime") Date revokeTime,
                             @Param("revokeReason") String revokeReason);

    int revokeOtherSessions(@Param("accountType") String accountType,
                            @Param("accountId") Integer accountId,
                            @Param("currentJti") String currentJti,
                            @Param("revokeTime") Date revokeTime,
                            @Param("revokeReason") String revokeReason);

    /**
     * 同账号在相同设备与来源 IP 重新登录时，自动撤销该设备的既有活跃会话
     */
    int revokeSameDeviceActiveSessions(@Param("accountType") String accountType,
                                       @Param("accountId") Integer accountId,
                                       @Param("deviceName") String deviceName,
                                       @Param("clientIp") String clientIp,
                                       @Param("currentJti") String currentJti,
                                       @Param("revokeTime") Date revokeTime,
                                       @Param("revokeReason") String revokeReason);

    int revokeAllByAccount(@Param("accountType") String accountType,
                           @Param("accountId") Integer accountId,
                           @Param("revokeTime") Date revokeTime,
                           @Param("revokeReason") String revokeReason);

    int markExpiredSessions(@Param("now") Date now);

    int deleteHistoryOlderThan(@Param("cutoff") Date cutoff);
}
