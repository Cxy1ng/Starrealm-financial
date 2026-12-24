package com.cxy1ng.common.config;

import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * 数据库表结构启动幂等增量迁移器
 * <p>
 * 自动检查并补齐 notification、audit_log 新表以及 bill/plan/plan_detail/notebook/user/admin 的扩展字段，
 * 兼容本地既有 MySQL 数据，避免人工执行 SQL 漏建导致报错。
 */
@Component
public class DatabaseSchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSchemaInitializer.class);

    @Resource
    private DataSource dataSource;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection conn = dataSource.getConnection()) {
            ensureGovernanceTables(conn);
            ensureGovernanceColumns(conn);
        } catch (Exception e) {
            log.warn("自动数据库增量迁移检查跳过或出现异常: {}", e.getMessage());
        }
    }

    private void ensureGovernanceTables(Connection conn) throws Exception {
        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `notification` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '通知ID',
                  `recipient_type` varchar(20) NOT NULL DEFAULT 'USER' COMMENT '接收人角色类型(USER/ADMIN)',
                  `recipient_id` int NOT NULL COMMENT '接收人ID',
                  `sender_name` varchar(100) DEFAULT NULL COMMENT '触发者账号名',
                  `sender_role` varchar(32) DEFAULT NULL COMMENT '触发者角色(USER/ADMIN/SUPER_ADMIN/SYSTEM)',
                  `module` varchar(32) NOT NULL COMMENT '业务模块(BILL/PLAN/NOTEBOOK/ACCOUNT/AUDIT/SYSTEM)',
                  `action` varchar(64) NOT NULL COMMENT '触发动作',
                  `target_id` int DEFAULT NULL COMMENT '关联业务对象ID',
                  `title` varchar(255) NOT NULL COMMENT '通知标题',
                  `content` text COMMENT '通知详情',
                  `reason` varchar(500) DEFAULT NULL COMMENT '操作原因',
                  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '是否已读(0-未读 1-已读)',
                  `read_time` datetime DEFAULT NULL COMMENT '阅读时间',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                  PRIMARY KEY (`id`),
                  KEY `idx_notif_recipient_read` (`recipient_type`, `recipient_id`, `is_read`, `id`),
                  KEY `idx_notif_module` (`module`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='个人消息通知中心表'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `audit_log` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '审计日志ID',
                  `operator_type` varchar(20) NOT NULL COMMENT '操作者角色(USER/ADMIN/SUPER_ADMIN/SYSTEM)',
                  `operator_id` int DEFAULT NULL COMMENT '操作者ID',
                  `operator_name` varchar(100) DEFAULT NULL COMMENT '操作者用户名',
                  `target_user_type` varchar(20) DEFAULT 'USER' COMMENT '受影响账户类型(USER/ADMIN)',
                  `target_user_id` int DEFAULT NULL COMMENT '受影响用户/管理员ID',
                  `target_user_name` varchar(100) DEFAULT NULL COMMENT '受影响用户名',
                  `module` varchar(32) NOT NULL COMMENT '模块(BILL/PLAN/PLAN_DETAIL/NOTEBOOK/USER/ADMIN/SYSTEM)',
                  `action` varchar(64) NOT NULL COMMENT '动作',
                  `target_id` int DEFAULT NULL COMMENT '主对象ID',
                  `target_ids` text COMMENT '批量对象ID JSON数组',
                  `summary` varchar(500) NOT NULL COMMENT '操作摘要',
                  `reason` varchar(500) DEFAULT NULL COMMENT '操作原因',
                  `before_snapshot` longtext COMMENT '操作前JSON快照',
                  `after_snapshot` longtext COMMENT '操作后JSON快照',
                  `client_ip` varchar(64) DEFAULT NULL COMMENT '客户端IP',
                  `reversible` tinyint NOT NULL DEFAULT 0 COMMENT '是否支持冷静期回滚(0-否 1-是)',
                  `rollback_status` varchar(32) NOT NULL DEFAULT 'NONE' COMMENT '回滚状态(NONE/ROLLED_BACK/EXPIRED_PURGED)',
                  `user_rollback_deadline` datetime DEFAULT NULL COMMENT '普通用户5分钟短期撤回截止',
                  `admin_rollback_deadline` datetime DEFAULT NULL COMMENT '超级管理员30天冷静期撤回截止',
                  `rolled_back_by` varchar(100) DEFAULT NULL COMMENT '回滚操作人',
                  `rolled_back_time` datetime DEFAULT NULL COMMENT '回滚时间',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
                  PRIMARY KEY (`id`),
                  KEY `idx_audit_target_user` (`target_user_type`, `target_user_id`, `id`),
                  KEY `idx_audit_operator` (`operator_type`, `operator_id`, `id`),
                  KEY `idx_audit_deadline` (`rollback_status`, `admin_rollback_deadline`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='全站操作审计与陶片放逐冷静期日志表'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `login_session` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '登录会话ID',
                  `jti` varchar(64) NOT NULL COMMENT 'JWT唯一标识(jti)',
                  `account_type` varchar(20) NOT NULL DEFAULT 'USER' COMMENT '账号角色类型(USER/ADMIN)',
                  `account_id` int NOT NULL COMMENT '账号ID',
                  `client_ip` varchar(64) DEFAULT NULL COMMENT '登录客户端IP',
                  `user_agent` varchar(500) DEFAULT NULL COMMENT '原始User-Agent',
                  `device_name` varchar(120) DEFAULT NULL COMMENT '解析设备与浏览器摘要',
                  `remember_me` tinyint NOT NULL DEFAULT 0 COMMENT '是否勾选7天免登录(0-否 1-是)',
                  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '会话状态(ACTIVE/LOGGED_OUT/REVOKED/EXPIRED)',
                  `login_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '登录时间',
                  `last_active_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最近活跃时间',
                  `expire_time` datetime NOT NULL COMMENT '令牌到期时间',
                  `revoke_time` datetime DEFAULT NULL COMMENT '退出或撤销时间',
                  `revoke_reason` varchar(255) DEFAULT NULL COMMENT '失效原因',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_login_session_jti` (`jti`),
                  KEY `idx_login_session_account` (`account_type`, `account_id`, `login_time`),
                  KEY `idx_login_session_expire` (`expire_time`, `status`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录设备与会话信任管理表'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `notebook_reaction` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '赞踩记录ID',
                  `notebook_id` int NOT NULL COMMENT '日记ID',
                  `user_id` int NOT NULL COMMENT '操作用户ID',
                  `reaction_type` varchar(16) NOT NULL COMMENT '表态类型(LIKE/DISLIKE)',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_nb_reaction` (`notebook_id`, `user_id`),
                  KEY `idx_nb_reaction_type` (`notebook_id`, `reaction_type`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='记账日记赞踩记录表'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `notebook_favorite` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '收藏记录ID',
                  `notebook_id` int NOT NULL COMMENT '日记ID',
                  `user_id` int NOT NULL COMMENT '收藏用户ID',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_nb_favorite` (`notebook_id`, `user_id`),
                  KEY `idx_nb_fav_user` (`user_id`, `create_time`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='记账日记收藏表'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `notebook_report` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '举报记录ID',
                  `notebook_id` int NOT NULL COMMENT '被举报日记ID',
                  `reporter_id` int NOT NULL COMMENT '举报用户ID',
                  `reason_tags` varchar(500) NOT NULL COMMENT '举报标签列表',
                  `reason_detail` varchar(500) DEFAULT NULL COMMENT '补充举报说明',
                  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '处理状态(PENDING/RESOLVED)',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '举报时间',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_nb_report_user` (`notebook_id`, `reporter_id`),
                  KEY `idx_nb_report_status` (`notebook_id`, `status`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='记账日记举报工单表'
                """);
    }

    private void ensureGovernanceColumns(Connection conn) throws Exception {
        ensureColumn(conn, "bill", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "bill", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "bill", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删除原因'");

        ensureColumn(conn, "plan", "is_hidden", "TINYINT NOT NULL DEFAULT 0 COMMENT '是否被管理员隐藏至小黑屋(0-正常 1-隐藏)'");
        ensureColumn(conn, "plan", "hide_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '隐藏驳回原因'");
        ensureColumn(conn, "plan", "hidden_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '隐藏操作管理员'");
        ensureColumn(conn, "plan", "hidden_time", "DATETIME NULL DEFAULT NULL COMMENT '隐藏时间'");
        ensureColumn(conn, "plan", "republish_count", "INT NOT NULL DEFAULT 0 COMMENT '重新发布次数(上限2次)'");
        ensureColumn(conn, "plan", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "plan", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "plan", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删除原因'");

        ensureColumn(conn, "plan_detail", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间'");

        ensureColumn(conn, "notebook", "banner", "VARCHAR(255) NULL DEFAULT NULL COMMENT '展示页顶部背景大图'");
        ensureColumn(conn, "notebook", "visibility", "VARCHAR(20) NOT NULL DEFAULT 'PRIVATE' COMMENT '可见范围(PRIVATE/FRIENDS/PUBLIC)'");
        ensureColumn(conn, "notebook", "view_count", "INT NOT NULL DEFAULT 0 COMMENT '浏览量'");
        ensureColumn(conn, "notebook", "like_count", "INT NOT NULL DEFAULT 0 COMMENT '点赞数'");
        ensureColumn(conn, "notebook", "dislike_count", "INT NOT NULL DEFAULT 0 COMMENT '点踩数'");
        ensureColumn(conn, "notebook", "favorite_count", "INT NOT NULL DEFAULT 0 COMMENT '收藏数'");
        ensureColumn(conn, "notebook", "report_count", "INT NOT NULL DEFAULT 0 COMMENT '被举报次数'");
        ensureColumn(conn, "notebook", "updated_at", "DATETIME NULL DEFAULT NULL COMMENT '最后更新时间'");
        ensureColumn(conn, "notebook", "is_hidden", "TINYINT NOT NULL DEFAULT 0 COMMENT '是否被管理员隐藏至小黑屋(0-正常 1-隐藏)'");
        ensureColumn(conn, "notebook", "hide_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '隐藏驳回原因'");
        ensureColumn(conn, "notebook", "hidden_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '隐藏操作管理员'");
        ensureColumn(conn, "notebook", "hidden_time", "DATETIME NULL DEFAULT NULL COMMENT '隐藏时间'");
        ensureColumn(conn, "notebook", "republish_count", "INT NOT NULL DEFAULT 0 COMMENT '重新发布次数(上限2次)'");
        ensureColumn(conn, "notebook", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "notebook", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "notebook", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删除原因'");

        ensureColumn(conn, "user", "deregister_deadline", "DATETIME NULL DEFAULT NULL COMMENT '主动注销7天冷静期到期时间'");
        ensureColumn(conn, "user", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "user", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "user", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删号原因'");

        ensureColumn(conn, "admin", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "admin", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "admin", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删除原因'");
    }

    private void ensureColumn(Connection conn, String tableName, String columnName, String columnDefinition) throws Exception {
        String checkSql = "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }
        String alterSql = "ALTER TABLE `" + tableName + "` ADD COLUMN `" + columnName + "` " + columnDefinition;
        executeSql(conn, alterSql);
        log.info("自动补齐数据库字段 {}.{}", tableName, columnName);
    }

    private void executeSql(Connection conn, String sql) throws Exception {
        try (Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }
}
