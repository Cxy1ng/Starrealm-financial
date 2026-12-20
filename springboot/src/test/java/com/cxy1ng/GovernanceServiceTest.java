package com.cxy1ng;

import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.entity.*;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.*;
import com.cxy1ng.service.*;
import com.cxy1ng.utils.TokenUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 平台治理核心权限边界与冷静期业务规则单元测试
 */
class GovernanceServiceTest {

    private Account account(int id, PermEnum role) {
        Account acc = new Account();
        acc.setId(id);
        acc.setUsername(role.name().toLowerCase() + "_" + id);
        acc.setPerm(role.getMinPerm());
        acc.setRole(role.name());
        return acc;
    }

    @Test
    @DisplayName("管理员禁止编辑账单；删除账单必填理由并触发软删与用户通知")
    void testBillAdminGovernanceRules() {
        BillService service = new BillService();
        BillMapper billMapper = mock(BillMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        AcfunService acfunService = mock(AcfunService.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        NotificationService notificationService = mock(NotificationService.class);
        ReflectionTestUtils.setField(service, "billMapper", billMapper);
        ReflectionTestUtils.setField(service, "userMapper", userMapper);
        ReflectionTestUtils.setField(service, "acfunService", acfunService);
        ReflectionTestUtils.setField(service, "auditLogService", auditLogService);
        ReflectionTestUtils.setField(service, "notificationService", notificationService);

        Bill existing = new Bill();
        existing.setId(100);
        existing.setUserId(10);
        existing.setCategory("餐饮美食");
        existing.setAmount(new BigDecimal("25.50"));
        when(billMapper.selectById(100)).thenReturn(existing);

        Account admin = account(2, PermEnum.ADMIN);
        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(admin);

            // 1. 管理员禁止编辑账单
            CustomException editEx = assertThrows(CustomException.class, () -> service.update(existing));
            assertEquals(4002, editEx.getCode());
            verify(billMapper, never()).update(any());

            // 2. 管理员删除账单不填理由被拒绝
            assertThrows(CustomException.class, () -> service.deleteById(100, "   "));
            verify(billMapper, never()).softDeleteById(anyInt(), any(), any(), any());

            // 3. 管理员填写理由删除账单 -> 软删 + 通知用户
            service.deleteById(100, "重复记账核销");
            verify(billMapper).softDeleteById(eq(100), eq("admin_2"), eq("重复记账核销"), any(Date.class));
            verify(notificationService).notifyUser(eq(10), eq(admin), eq("BILL"), eq("DELETE"), eq(100), anyString(), anyString(), eq("重复记账核销"));

            // 4. 管理员代建账单不传 targetUserId 被拒绝
            Bill toInsert = new Bill();
            toInsert.setCategory("交通出行");
            toInsert.setAmount(BigDecimal.TEN);
            assertThrows(CustomException.class, () -> service.insert(toInsert));
        }
    }

    @Test
    @DisplayName("小黑屋最多重发 2 次上限与管理员禁止对满额条目再次隐藏")
    void testPlanBlackRoomRepublishCap() {
        PlanService service = new PlanService();
        PlanMapper planMapper = mock(PlanMapper.class);
        PlanDetailMapper planDetailMapper = mock(PlanDetailMapper.class);
        AdminMapper adminMapper = mock(AdminMapper.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        NotificationService notificationService = mock(NotificationService.class);
        ReflectionTestUtils.setField(service, "planMapper", planMapper);
        ReflectionTestUtils.setField(service, "planDetailMapper", planDetailMapper);
        ReflectionTestUtils.setField(service, "adminMapper", adminMapper);
        ReflectionTestUtils.setField(service, "auditLogService", auditLogService);
        ReflectionTestUtils.setField(service, "notificationService", notificationService);

        Plan exhausted = new Plan();
        exhausted.setId(55);
        exhausted.setUserId(10);
        exhausted.setName("购房基金");
        exhausted.setIsHidden(0);
        exhausted.setRepublishCount(2);
        when(planMapper.selectById(55)).thenReturn(exhausted);

        Account admin = account(2, PermEnum.ADMIN);
        Account owner = account(10, PermEnum.USER);

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(admin);
            // 满 2 次后管理员不可再隐藏
            CustomException hideEx = assertThrows(CustomException.class, () -> service.hideById(55, "仍然违规"));
            assertTrue(hideEx.getMsg().contains("2 次"));

            // 满 2 次且已在小黑屋时用户不可再重发
            exhausted.setIsHidden(1);
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            assertThrows(CustomException.class, () -> service.republish(exhausted));
        }
    }

    @Test
    @DisplayName("仅超级管理员可删除普通管理员；账号注销 7 天冷静期开启与重登自动取消")
    void testAdminDeletePrivilegeAndUserDeregisterCooldown() {
        AdminService adminService = new AdminService();
        AdminMapper adminMapper = mock(AdminMapper.class);
        SiteConfigService siteConfigService = mock(SiteConfigService.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        NotificationService notificationService = mock(NotificationService.class);
        ReflectionTestUtils.setField(adminService, "adminMapper", adminMapper);
        ReflectionTestUtils.setField(adminService, "siteConfigService", siteConfigService);
        ReflectionTestUtils.setField(adminService, "auditLogService", auditLogService);
        ReflectionTestUtils.setField(adminService, "notificationService", notificationService);

        Account normalAdmin = account(2, PermEnum.ADMIN);
        Account superAdmin = account(1, PermEnum.SUPER_ADMIN);
        Admin targetAdmin = new Admin();
        targetAdmin.setId(3);
        targetAdmin.setUsername("ops_admin");
        targetAdmin.setPerm(10);
        when(adminMapper.selectById(3)).thenReturn(targetAdmin);

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            // 普通管理员不可删除同级管理员
            mocked.when(TokenUtils::getCurrentUser).thenReturn(normalAdmin);
            assertThrows(CustomException.class, () -> adminService.deleteById(3, "测试删除"));

            // 超级管理员无理由不可删，有理由则软删
            mocked.when(TokenUtils::getCurrentUser).thenReturn(superAdmin);
            assertThrows(CustomException.class, () -> adminService.deleteById(3, " "));
            adminService.deleteById(3, "离职回收权限");
            verify(adminMapper).softDeleteById(eq(3), eq("super_admin_1"), eq("离职回收权限"), any(Date.class));
        }

        // 测试普通用户注销冷静期开启与重登自动撤回
        UserService userService = new UserService();
        UserMapper userMapper = mock(UserMapper.class);
        ReflectionTestUtils.setField(userService, "userMapper", userMapper);
        ReflectionTestUtils.setField(userService, "siteConfigService", siteConfigService);
        ReflectionTestUtils.setField(userService, "auditLogService", auditLogService);
        ReflectionTestUtils.setField(userService, "notificationService", notificationService);

        User u = new User();
        u.setId(10);
        u.setUsername("Zirconium");
        u.setPwd("12345");
        u.setPerm(1);
        u.setRole("USER");
        when(userMapper.selectById(10)).thenReturn(u);
        when(userMapper.selectByUsername("Zirconium")).thenReturn(u);

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(account(10, PermEnum.USER));
            userService.deregister("12345");
            verify(userMapper).updateDeregisterDeadline(eq(10), any(Date.class));
            verify(userMapper, never()).deleteById(anyInt());

            // 模拟冷静期仍在（deadline 未过期）时重新登录 -> 自动清除 deadline 并设置 deregisterCancelled
            u.setDeregisterDeadline(new Date(System.currentTimeMillis() + 86400_000L));
            Account loginParam = new Account();
            loginParam.setUsername("Zirconium");
            loginParam.setPwd("12345");
            loginParam.setPerm(1);
            Account logged = userService.login(loginParam);
            assertEquals(Boolean.TRUE, logged.getDeregisterCancelled());
            verify(userMapper).updateDeregisterDeadline(eq(10), isNull());
            verify(notificationService).notifyUser(eq(10), isNull(), eq("USER"), eq("DEREGISTER_CANCEL"), eq(10), anyString(), anyString(), anyString());
        }
    }
}
