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
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 存钱计划封面校验、真实账单关联记账、共攒单向锁与冲突回滚拦截单元测试
 */
class PlanBillCollabTest {

    private Account user(int id, String username) {
        Account a = new Account();
        a.setId(id);
        a.setUsername(username);
        a.setPerm(PermEnum.USER.getMinPerm());
        a.setRole(PermEnum.USER.name());
        return a;
    }

    private Bill bill(int id, int userId, String type, String amount, String dateTimeStr, String category, String payee) {
        Bill b = new Bill();
        b.setId(id);
        b.setUserId(userId);
        b.setType(type);
        b.setAmount(new BigDecimal(amount));
        b.setTime(Timestamp.valueOf(dateTimeStr));
        b.setCategory(category);
        b.setPayee(payee);
        b.setDetail("账单测试说明#" + id);
        b.setPayment("微信支付");
        return b;
    }

    @Test
    @DisplayName("禁止手动输入任意金额；批量选账单时收入正向计入、支出扣减且按原账单日期计算累计金额")
    void testBatchDepositRealBillsIncomePlusExpenseMinusAndChronologicalSum() {
        PlanDetailService service = new PlanDetailService();
        PlanDetailMapper detailMapper = mock(PlanDetailMapper.class);
        PlanMapper planMapper = mock(PlanMapper.class);
        PlanMemberMapper memberMapper = mock(PlanMemberMapper.class);
        BillMapper billMapper = mock(BillMapper.class);
        AuditLogService auditLogService = mock(AuditLogService.class);

        ReflectionTestUtils.setField(service, "planDetailMapper", detailMapper);
        ReflectionTestUtils.setField(service, "planMapper", planMapper);
        ReflectionTestUtils.setField(service, "planMemberMapper", memberMapper);
        ReflectionTestUtils.setField(service, "billMapper", billMapper);
        ReflectionTestUtils.setField(service, "auditLogService", auditLogService);

        Account owner = user(10, "alice");
        Plan activePlan = new Plan();
        activePlan.setId(1);
        activePlan.setUserId(10);
        activePlan.setName("旅行基金");
        activePlan.setEnd(LocalDate.now().plusDays(30).toString());
        when(planMapper.selectById(1)).thenReturn(activePlan);

        // 1. 禁止不带 billId 的手工任意金额提交
        PlanDetail manual = new PlanDetail();
        manual.setPlanId(1);
        manual.setMoney(new BigDecimal("888"));
        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            assertThrows(CustomException.class, () -> service.add(manual));
        }

        // 2. 批量选中一笔收入（12-10 +500）与一笔支出（12-15 -120.50）
        Bill incBill = bill(101, 10, "收入", "500.00", "2026-12-10 09:30:00", "工资", "公司财务");
        Bill payBill = bill(102, 10, "支出", "120.50", "2026-12-15 18:45:00", "餐饮美食", "火锅店");
        when(billMapper.selectByIdsForUpdate(List.of(101, 102))).thenReturn(new ArrayList<>(List.of(payBill, incBill)));
        when(detailMapper.selectBoundBillIds(List.of(101, 102))).thenReturn(List.of());

        List<PlanDetail> insertedRows = new ArrayList<>();
        doAnswer(inv -> {
            PlanDetail d = inv.getArgument(0, PlanDetail.class);
            d.setId(1000 + insertedRows.size());
            insertedRows.add(d);
            return 1;
        }).when(detailMapper).insert(any(PlanDetail.class));
        when(detailMapper.selectActiveAscByPlanId(1)).thenReturn(insertedRows);
        when(detailMapper.selectTotalSumByPlanId(1)).thenReturn(new BigDecimal("379.50"));

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            Map<String, Object> res = service.addBatchFromBills(1, List.of(101, 102));
            assertEquals(2, res.get("insertedCount"));
            assertEquals(0, new BigDecimal("379.50").compareTo((BigDecimal) res.get("netDelta")));
            assertEquals(0, new BigDecimal("379.50").compareTo((BigDecimal) res.get("savedAmount")));
        }

        // 应按原账单时间排序与正负计价
        assertEquals(2, insertedRows.size());
        assertEquals("2026-12-10", insertedRows.get(0).getDate());
        assertEquals(0, new BigDecimal("500.00").compareTo(insertedRows.get(0).getMoney()));
        assertEquals("2026-12-15", insertedRows.get(1).getDate());
        assertEquals(0, new BigDecimal("-120.50").compareTo(insertedRows.get(1).getMoney()));

        verify(detailMapper).updateSumById(1000, new BigDecimal("500.00"));
        verify(detailMapper).updateSumById(1001, new BigDecimal("379.50"));

        // 3. 同一账单重复关联时直接拦截
        when(billMapper.selectByIdsForUpdate(List.of(101))).thenReturn(List.of(incBill));
        when(detailMapper.selectBoundBillIds(List.of(101))).thenReturn(List.of(101));
        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            CustomException dupEx = assertThrows(CustomException.class, () -> service.addBatchFromBills(1, List.of(101)));
            assertTrue(dupEx.getMsg().contains("不可重复"));
        }
    }

    @Test
    @DisplayName("多人共攒开启后不可切回个人；协作者可使用自己账单共攒且删除权限受隔离")
    void testCoSavingOneWayLockAndCollaboratorIsolation() {
        PlanService planService = new PlanService();
        PlanMapper planMapper = mock(PlanMapper.class);
        PlanMemberMapper memberMapper = mock(PlanMemberMapper.class);
        NotificationService notificationService = mock(NotificationService.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        ReflectionTestUtils.setField(planService, "planMapper", planMapper);
        ReflectionTestUtils.setField(planService, "planMemberMapper", memberMapper);
        ReflectionTestUtils.setField(planService, "notificationService", notificationService);
        ReflectionTestUtils.setField(planService, "auditLogService", auditLogService);

        Account owner = user(10, "alice");
        Account collab = user(20, "bob");

        // 1. 创建多人共攒自动生成邀请码并写 OWNER 成员记录
        Plan toCreate = new Plan();
        toCreate.setName("家庭应急池");
        toCreate.setCover("gradient:neon-aurora");
        toCreate.setMoney(new BigDecimal("10000"));
        toCreate.setStart(LocalDate.now().toString());
        toCreate.setEnd(LocalDate.now().plusDays(60).toString());
        toCreate.setPlanMode("SHARED");
        toCreate.setJoinPolicy("DIRECT");
        toCreate.setMaxMembers(5);
        doAnswer(inv -> {
            Plan p = inv.getArgument(0, Plan.class);
            p.setId(99);
            return 1;
        }).when(planMapper).insert(any(Plan.class));

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            planService.add(toCreate);
        }
        assertEquals("SHARED", toCreate.getPlanMode());
        assertNotNull(toCreate.getInviteCode());
        assertEquals(8, toCreate.getInviteCode().length());
        verify(memberMapper).insert(argThat(m -> m.getUserId().equals(10) && PlanMember.ROLE_OWNER.equals(m.getRole())));

        // 2. 共攒计划尝试切换回 SOLO -> 必须拦截
        when(planMapper.selectById(99)).thenReturn(toCreate);
        Plan downgrade = new Plan();
        downgrade.setId(99);
        downgrade.setName("家庭应急池");
        downgrade.setCover("gradient:neon-aurora");
        downgrade.setMoney(new BigDecimal("10000"));
        downgrade.setStart(toCreate.getStart());
        downgrade.setEnd(toCreate.getEnd());
        downgrade.setPlanMode("SOLO");
        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(owner);
            CustomException ex = assertThrows(CustomException.class, () -> planService.updateById(downgrade));
            assertTrue(ex.getMsg().contains("不可切换回"));
        }

        // 3. 共攒成员用邀请码直加 & 只能删自己存入的明细
        when(planMapper.selectByInviteCode(toCreate.getInviteCode())).thenReturn(toCreate);
        when(memberMapper.countActiveByPlanId(99)).thenReturn(1);
        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(collab);
            Map<String, Object> joinRes = planService.joinByInviteCode(toCreate.getInviteCode());
            assertEquals(PlanMember.STATUS_ACTIVE, joinRes.get("status"));
            verify(memberMapper).insert(argThat(m -> m.getUserId().equals(20) && PlanMember.STATUS_ACTIVE.equals(m.getStatus())));
        }

        PlanDetailService detailService = new PlanDetailService();
        PlanDetailMapper detailMapper = mock(PlanDetailMapper.class);
        BillMapper billMapper = mock(BillMapper.class);
        ReflectionTestUtils.setField(detailService, "planDetailMapper", detailMapper);
        ReflectionTestUtils.setField(detailService, "planMapper", planMapper);
        ReflectionTestUtils.setField(detailService, "planMemberMapper", memberMapper);
        ReflectionTestUtils.setField(detailService, "billMapper", billMapper);

        PlanMember activeBob = new PlanMember();
        activeBob.setPlanId(99);
        activeBob.setUserId(20);
        activeBob.setStatus(PlanMember.STATUS_ACTIVE);
        when(memberMapper.selectByPlanAndUser(99, 20)).thenReturn(activeBob);

        PlanDetail aliceDetail = new PlanDetail();
        aliceDetail.setId(501);
        aliceDetail.setPlanId(99);
        aliceDetail.setContributorUserId(10);
        when(detailMapper.selectById(501)).thenReturn(aliceDetail);

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(collab);
            CustomException delEx = assertThrows(CustomException.class, () -> detailService.deleteById(501));
            assertEquals(4002, delEx.getCode());
        }
    }

    @Test
    @DisplayName("陶片放逐撤回删除存钱明细时，若原账单已被重新关联则返回 409 冲突拦截")
    void testRollbackPlanDetailBlocksBillConflict() {
        AuditLogService auditLogService = new AuditLogService();
        PlanDetailMapper detailMapper = mock(PlanDetailMapper.class);
        AuditLogMapper auditLogMapper = mock(AuditLogMapper.class);
        ReflectionTestUtils.setField(auditLogService, "planDetailMapper", detailMapper);
        ReflectionTestUtils.setField(auditLogService, "auditLogMapper", auditLogMapper);

        AuditLog entry = new AuditLog();
        entry.setId(77);
        entry.setOperatorType("USER");
        entry.setOperatorId(10);
        entry.setTargetUserType("USER");
        entry.setTargetUserId(10);
        entry.setModule("PLAN_DETAIL");
        entry.setAction("DELETE");
        entry.setTargetId(300);
        entry.setReversible(1);
        entry.setRollbackStatus(AuditLogService.STATUS_NONE);
        entry.setUserRollbackDeadline(new Date(System.currentTimeMillis() + 120_000L));
        entry.setAdminRollbackDeadline(new Date(System.currentTimeMillis() + AuditLogService.ADMIN_COOLDOWN_MILLIS));
        when(auditLogMapper.selectById(77)).thenReturn(entry);

        PlanDetail deleted = new PlanDetail();
        deleted.setId(300);
        deleted.setPlanId(1);
        deleted.setBillId(888);
        when(detailMapper.selectByIdIncludeDeleted(300)).thenReturn(deleted);
        when(detailMapper.countActiveByBillId(888)).thenReturn(1);

        try (MockedStatic<TokenUtils> mocked = Mockito.mockStatic(TokenUtils.class)) {
            mocked.when(TokenUtils::getCurrentUser).thenReturn(user(10, "alice"));
            CustomException conflict = assertThrows(CustomException.class, () -> auditLogService.rollbackSingle(77));
            assertEquals(409, conflict.getCode());
            verify(detailMapper, never()).restoreDeletedById(anyInt());
        }
    }
}
