package com.cxy1ng;

import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.AuditLog;
import com.cxy1ng.service.AuditLogService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 「陶片放逐」双轨撤回权限与冷静期时效边界单元测试
 */
class AuditLogRollbackTest {

    private Account makeAccount(int id, PermEnum role) {
        Account acc = new Account();
        acc.setId(id);
        acc.setUsername("user" + id);
        acc.setPerm(role.getMinPerm());
        return acc;
    }

    @Test
    @DisplayName("普通用户仅可撤回本人 5 分钟内自身操作，超时或管理员处分操作禁止用户撤回；超管 30 天内可撤回")
    void testCanActorRollbackDualTrackWindow() {
        long nowMs = 1_700_000_000_000L;
        Date now = new Date(nowMs);
        Account owner = makeAccount(10, PermEnum.USER);
        Account otherUser = makeAccount(20, PermEnum.USER);
        Account normalAdmin = makeAccount(2, PermEnum.ADMIN);
        Account superAdmin = makeAccount(1, PermEnum.SUPER_ADMIN);

        // 1. 普通用户本人删除账单（第 3 分钟内）-> 本人可撤回、超管可撤回，他人与普通管理员不可撤回
        AuditLog selfBillDelete = new AuditLog();
        selfBillDelete.setOperatorType("USER");
        selfBillDelete.setOperatorId(10);
        selfBillDelete.setTargetUserType("USER");
        selfBillDelete.setTargetUserId(10);
        selfBillDelete.setModule("BILL");
        selfBillDelete.setAction("DELETE");
        selfBillDelete.setReversible(1);
        selfBillDelete.setRollbackStatus(AuditLogService.STATUS_NONE);
        selfBillDelete.setUserRollbackDeadline(new Date(nowMs + 2 * 60_000L));
        selfBillDelete.setAdminRollbackDeadline(new Date(nowMs + AuditLogService.ADMIN_COOLDOWN_MILLIS));

        assertTrue(AuditLogService.canActorRollback(selfBillDelete, owner, now));
        assertTrue(AuditLogService.canActorRollback(selfBillDelete, superAdmin, now));
        assertFalse(AuditLogService.canActorRollback(selfBillDelete, otherUser, now));
        assertFalse(AuditLogService.canActorRollback(selfBillDelete, normalAdmin, now));

        // 超过 5 分钟 -> 普通用户不可再撤回，超管在 30 天内仍可回滚
        Date afterFiveMin = new Date(nowMs + AuditLogService.USER_SHORT_REVOKE_MILLIS + 1000L);
        assertFalse(AuditLogService.canActorRollback(selfBillDelete, owner, afterFiveMin));
        assertTrue(AuditLogService.canActorRollback(selfBillDelete, superAdmin, afterFiveMin));

        // 超过 30 天 -> 超管亦不可回滚
        Date afterThirtyDays = new Date(nowMs + AuditLogService.ADMIN_COOLDOWN_MILLIS + 1000L);
        assertFalse(AuditLogService.canActorRollback(selfBillDelete, superAdmin, afterThirtyDays));

        // 2. 管理员因违规删除或隐藏用户内容 -> 普通用户即使在 1 秒内也绝不可自行绕过撤回，仅超管可回滚
        AuditLog adminAction = new AuditLog();
        adminAction.setOperatorType("ADMIN");
        adminAction.setOperatorId(2);
        adminAction.setTargetUserType("USER");
        adminAction.setTargetUserId(10);
        adminAction.setModule("NOTEBOOK");
        adminAction.setAction("HIDE");
        adminAction.setReversible(1);
        adminAction.setRollbackStatus(AuditLogService.STATUS_NONE);
        adminAction.setUserRollbackDeadline(new Date(nowMs + 5 * 60_000L));
        adminAction.setAdminRollbackDeadline(new Date(nowMs + AuditLogService.ADMIN_COOLDOWN_MILLIS));

        assertFalse(AuditLogService.canActorRollback(adminAction, owner, now));
        assertFalse(AuditLogService.canActorRollback(adminAction, normalAdmin, now));
        assertTrue(AuditLogService.canActorRollback(adminAction, superAdmin, now));
    }
}
