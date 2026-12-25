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
 * 自动检查并补齐 notification、audit_log、blog 系列表以及 bill/plan/plan_detail/blog/user/admin 的扩展字段，
 * 并自动完成历史 notebook_* 表结构与 NOTEBOOK 审计/通知模块标记向 blog_* / BLOG 的幂等迁移。
 */
@Component
public class DatabaseSchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSchemaInitializer.class);

    @Resource
    private DataSource dataSource;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection conn = dataSource.getConnection()) {
            migrateNotebookTablesToBlog(conn);
            ensureGovernanceTables(conn);
            ensurePlanCollabTables(conn);
            ensureGovernanceColumns(conn);
            ensurePlanAndDetailIndexesAndBackfill(conn);
            migrateNotebookModuleHistoryToBlog(conn);
        } catch (Exception e) {
            log.warn("自动数据库增量迁移检查跳过或出现异常: {}", e.getMessage());
        }
    }

    /**
     * 将历史 notebook* 表及关联列 blog_id 幂等迁移为 blog* 表体系
     */
    private void migrateNotebookTablesToBlog(Connection conn) throws Exception {
        renameLegacyTable(conn, "notebook", "blog", "理财博客");
        renameLegacyTable(conn, "notebook_reaction", "blog_reaction", "理财博客赞踩记录表");
        renameLegacyTable(conn, "notebook_favorite", "blog_favorite", "理财博客收藏表");
        renameLegacyTable(conn, "notebook_report", "blog_report", "理财博客举报工单表");

        renameColumnIfPresent(conn, "blog_reaction", "notebook_id", "blog_id", "INT NOT NULL COMMENT '博客ID'");
        renameColumnIfPresent(conn, "blog_favorite", "notebook_id", "blog_id", "INT NOT NULL COMMENT '博客ID'");
        renameColumnIfPresent(conn, "blog_report", "notebook_id", "blog_id", "INT NOT NULL COMMENT '被举报博客ID'");
    }

    /**
     * 将历史 audit_log 与 notification 中的 NOTEBOOK 模块标识及文案迁移为 BLOG
     */
    private void migrateNotebookModuleHistoryToBlog(Connection conn) throws Exception {
        if (tableExists(conn, "audit_log")) {
            executeSql(conn, """
                    UPDATE `audit_log`
                    SET `module` = 'BLOG',
                        `summary` = REPLACE(REPLACE(COALESCE(`summary`, ''), '理财日记', '理财博客'), '记账日记', '理财博客')
                    WHERE `module` = 'NOTEBOOK'
                    """);
        }
        if (tableExists(conn, "notification")) {
            executeSql(conn, """
                    UPDATE `notification`
                    SET `module` = 'BLOG',
                        `title` = REPLACE(REPLACE(COALESCE(`title`, ''), '理财日记', '理财博客'), '记账日记', '理财博客'),
                        `content` = REPLACE(REPLACE(COALESCE(`content`, ''), '理财日记', '理财博客'), '记账日记', '理财博客')
                    WHERE `module` = 'NOTEBOOK'
                    """);
        }
    }

    private void renameLegacyTable(Connection conn, String oldTable, String newTable, String tableComment) throws Exception {
        boolean oldExists = tableExists(conn, oldTable);
        if (!oldExists) {
            return;
        }
        boolean newExists = tableExists(conn, newTable);
        if (!newExists) {
            executeSql(conn, "RENAME TABLE `" + oldTable + "` TO `" + newTable + "`");
            executeSql(conn, "ALTER TABLE `" + newTable + "` COMMENT = '" + tableComment + "'");
            log.info("自动迁移历史数据表 {} -> {}", oldTable, newTable);
            return;
        }
        if (countTableRows(conn, newTable) == 0) {
            executeSql(conn, "DROP TABLE `" + newTable + "`");
            executeSql(conn, "RENAME TABLE `" + oldTable + "` TO `" + newTable + "`");
            executeSql(conn, "ALTER TABLE `" + newTable + "` COMMENT = '" + tableComment + "'");
            log.info("自动替换空表并迁移历史数据表 {} -> {}", oldTable, newTable);
        }
    }

    private void renameColumnIfPresent(Connection conn, String tableName, String oldCol, String newCol, String definition) throws Exception {
        if (!tableExists(conn, tableName)) {
            return;
        }
        if (columnExists(conn, tableName, oldCol) && !columnExists(conn, tableName, newCol)) {
            executeSql(conn, "ALTER TABLE `" + tableName + "` CHANGE COLUMN `" + oldCol + "` `" + newCol + "` " + definition);
            log.info("自动迁移数据列 {}.{} -> {}.{}", tableName, oldCol, tableName, newCol);
        }
    }

    private boolean tableExists(Connection conn, String tableName) throws Exception {
        String checkSql = "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private boolean columnExists(Connection conn, String tableName, String columnName) throws Exception {
        String checkSql = "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private long countTableRows(Connection conn, String tableName) throws Exception {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM `" + tableName + "`")) {
            return rs.next() ? rs.getLong(1) : 0L;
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
                  `module` varchar(32) NOT NULL COMMENT '业务模块(BILL/PLAN/BLOG/ACCOUNT/AUDIT/SYSTEM)',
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
                  `module` varchar(32) NOT NULL COMMENT '模块(BILL/PLAN/PLAN_DETAIL/BLOG/USER/ADMIN/SYSTEM)',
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
                CREATE TABLE IF NOT EXISTS `blog` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT 'ID',
                  `title` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '标题',
                  `cover` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '封面',
                  `banner` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '展示页顶部背景大图',
                  `visibility` varchar(20) NOT NULL DEFAULT 'PRIVATE' COMMENT '可见范围(PRIVATE/FRIENDS/PUBLIC)',
                  `content` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '内容',
                  `user_id` int DEFAULT NULL COMMENT '用户ID',
                  `date` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '发布日期',
                  PRIMARY KEY (`id`) USING BTREE
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='理财博客'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `blog_reaction` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '赞踩记录ID',
                  `blog_id` int NOT NULL COMMENT '博客ID',
                  `user_id` int NOT NULL COMMENT '操作用户ID',
                  `reaction_type` varchar(16) NOT NULL COMMENT '表态类型(LIKE/DISLIKE)',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_blog_reaction` (`blog_id`, `user_id`),
                  KEY `idx_blog_reaction_type` (`blog_id`, `reaction_type`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='理财博客赞踩记录表'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `blog_favorite` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '收藏记录ID',
                  `blog_id` int NOT NULL COMMENT '博客ID',
                  `user_id` int NOT NULL COMMENT '收藏用户ID',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_blog_favorite` (`blog_id`, `user_id`),
                  KEY `idx_blog_fav_user` (`user_id`, `create_time`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='理财博客收藏表'
                """);

        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `blog_report` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '举报记录ID',
                  `blog_id` int NOT NULL COMMENT '被举报博客ID',
                  `reporter_id` int NOT NULL COMMENT '举报用户ID',
                  `reason_tags` varchar(500) NOT NULL COMMENT '举报标签列表',
                  `reason_detail` varchar(500) DEFAULT NULL COMMENT '补充举报说明',
                  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '处理状态(PENDING/RESOLVED)',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '举报时间',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_blog_report_user` (`blog_id`, `reporter_id`),
                  KEY `idx_blog_report_status` (`blog_id`, `status`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='理财博客举报工单表'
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
        ensureColumn(conn, "plan", "plan_mode", "VARCHAR(20) NOT NULL DEFAULT 'SOLO' COMMENT '计划模式(SOLO/SHARED)'");
        ensureColumn(conn, "plan", "invite_code", "VARCHAR(32) NULL DEFAULT NULL COMMENT '多人共攒邀请码'");
        ensureColumn(conn, "plan", "max_members", "INT NOT NULL DEFAULT 10 COMMENT '共攒成员上限'");
        ensureColumn(conn, "plan", "join_policy", "VARCHAR(20) NOT NULL DEFAULT 'APPROVAL' COMMENT '共攒加入策略(APPROVAL/DIRECT)'");

        ensureColumn(conn, "plan_detail", "bill_id", "INT NULL DEFAULT NULL COMMENT '关联账单ID'");
        ensureColumn(conn, "plan_detail", "contributor_user_id", "INT NULL DEFAULT NULL COMMENT '存入成员用户ID'");
        ensureColumn(conn, "plan_detail", "bill_type", "VARCHAR(32) NULL DEFAULT NULL COMMENT '来源账单类型'");
        ensureColumn(conn, "plan_detail", "bill_category", "VARCHAR(100) NULL DEFAULT NULL COMMENT '来源账单分类快照'");
        ensureColumn(conn, "plan_detail", "bill_payee", "VARCHAR(255) NULL DEFAULT NULL COMMENT '来源账单收款方或商户快照'");
        ensureColumn(conn, "plan_detail", "bill_detail", "VARCHAR(500) NULL DEFAULT NULL COMMENT '来源账单说明快照'");
        ensureColumn(conn, "plan_detail", "bill_time", "DATETIME NULL DEFAULT NULL COMMENT '来源账单交易时间'");
        ensureColumn(conn, "plan_detail", "bill_payment", "VARCHAR(100) NULL DEFAULT NULL COMMENT '来源账单收付款方式快照'");
        ensureColumn(conn, "plan_detail", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间'");

        ensureColumn(conn, "blog", "banner", "VARCHAR(255) NULL DEFAULT NULL COMMENT '展示页顶部背景大图'");
        ensureColumn(conn, "blog", "visibility", "VARCHAR(20) NOT NULL DEFAULT 'PRIVATE' COMMENT '可见范围(PRIVATE/FRIENDS/PUBLIC)'");
        ensureColumn(conn, "blog", "view_count", "INT NOT NULL DEFAULT 0 COMMENT '浏览量'");
        ensureColumn(conn, "blog", "like_count", "INT NOT NULL DEFAULT 0 COMMENT '点赞数'");
        ensureColumn(conn, "blog", "dislike_count", "INT NOT NULL DEFAULT 0 COMMENT '点踩数'");
        ensureColumn(conn, "blog", "favorite_count", "INT NOT NULL DEFAULT 0 COMMENT '收藏数'");
        ensureColumn(conn, "blog", "report_count", "INT NOT NULL DEFAULT 0 COMMENT '被举报次数'");
        ensureColumn(conn, "blog", "updated_at", "DATETIME NULL DEFAULT NULL COMMENT '最后更新时间'");
        ensureColumn(conn, "blog", "is_hidden", "TINYINT NOT NULL DEFAULT 0 COMMENT '是否被管理员隐藏至小黑屋(0-正常 1-隐藏)'");
        ensureColumn(conn, "blog", "hide_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '隐藏驳回原因'");
        ensureColumn(conn, "blog", "hidden_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '隐藏操作管理员'");
        ensureColumn(conn, "blog", "hidden_time", "DATETIME NULL DEFAULT NULL COMMENT '隐藏时间'");
        ensureColumn(conn, "blog", "republish_count", "INT NOT NULL DEFAULT 0 COMMENT '重新发布次数(上限2次)'");
        ensureColumn(conn, "blog", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "blog", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "blog", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删除原因'");

        ensureColumn(conn, "user", "deregister_deadline", "DATETIME NULL DEFAULT NULL COMMENT '主动注销7天冷静期到期时间'");
        ensureColumn(conn, "user", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "user", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "user", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删号原因'");

        ensureColumn(conn, "admin", "deleted_at", "DATETIME NULL DEFAULT NULL COMMENT '软删除时间(30天冷静期)'");
        ensureColumn(conn, "admin", "deleted_by", "VARCHAR(100) NULL DEFAULT NULL COMMENT '删除人'");
        ensureColumn(conn, "admin", "delete_reason", "VARCHAR(500) NULL DEFAULT NULL COMMENT '删除原因'");
    }

    private void ensurePlanCollabTables(Connection conn) throws Exception {
        executeSql(conn, """
                CREATE TABLE IF NOT EXISTS `plan_member` (
                  `id` int NOT NULL AUTO_INCREMENT COMMENT '成员关系ID',
                  `plan_id` int NOT NULL COMMENT '存钱计划ID',
                  `user_id` int NOT NULL COMMENT '成员用户ID',
                  `role` varchar(20) NOT NULL DEFAULT 'COLLABORATOR' COMMENT '成员角色(OWNER/COLLABORATOR)',
                  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(PENDING/ACTIVE/REJECTED/LEFT/REMOVED)',
                  `joined_at` datetime DEFAULT NULL COMMENT '加入时间',
                  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                  PRIMARY KEY (`id`),
                  UNIQUE KEY `uk_plan_member` (`plan_id`, `user_id`),
                  KEY `idx_plan_member_user` (`user_id`, `status`),
                  KEY `idx_plan_member_plan` (`plan_id`, `status`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='多人共攒计划成员表'
                """);
    }

    private void ensurePlanAndDetailIndexesAndBackfill(Connection conn) throws Exception {
        ensureIndex(conn, "plan", "idx_plan_invite_code", "(`invite_code`)");
        ensureIndex(conn, "plan_detail", "idx_plan_detail_bill", "(`bill_id`, `deleted_at`)");
        ensureIndex(conn, "plan_detail", "idx_plan_detail_plan_date", "(`plan_id`, `date`, `deleted_at`)");
        if (tableExists(conn, "plan_detail") && tableExists(conn, "plan")) {
            executeSql(conn, """
                    UPDATE `plan_detail` pd
                    INNER JOIN `plan` p ON pd.`plan_id` = p.`id`
                    SET pd.`contributor_user_id` = p.`user_id`
                    WHERE pd.`contributor_user_id` IS NULL AND p.`user_id` IS NOT NULL
                    """);
        }
    }

    private void ensureIndex(Connection conn, String tableName, String indexName, String columnsExpr) throws Exception {
        if (!tableExists(conn, tableName) || indexExists(conn, tableName, indexName)) {
            return;
        }
        executeSql(conn, "CREATE INDEX `" + indexName + "` ON `" + tableName + "` " + columnsExpr);
        log.info("自动补齐数据库索引 {}.{}", tableName, indexName);
    }

    private boolean indexExists(Connection conn, String tableName, String indexName) throws Exception {
        String checkSql = "SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND INDEX_NAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setString(1, tableName);
            ps.setString(2, indexName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private void ensureColumn(Connection conn, String tableName, String columnName, String columnDefinition) throws Exception {
        if (columnExists(conn, tableName, columnName)) {
            return;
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
