package com.cxy1ng.mapper;

import com.cxy1ng.entity.AuditLog;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 全站操作审计与冷静期快照数据访问接口（「陶片放逐」底座）
 */
public interface AuditLogMapper {

    int insert(AuditLog log);

    AuditLog selectById(@Param("id") Integer id);

    List<AuditLog> selectList(@Param("scopeRole") String scopeRole,
                              @Param("userId") Integer userId,
                              @Param("module") String module,
                              @Param("action") String action,
                              @Param("rollbackStatus") String rollbackStatus,
                              @Param("keyword") String keyword,
                              @Param("onlyUserModules") Boolean onlyUserModules);

    int markRolledBack(@Param("id") Integer id,
                       @Param("rolledBackBy") String rolledBackBy,
                       @Param("rolledBackTime") Date rolledBackTime);

    int markExpiredPurged(@Param("now") Date now);
}
