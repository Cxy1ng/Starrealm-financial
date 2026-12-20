package com.cxy1ng;

import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.mapper.BillMapper;
import com.cxy1ng.service.BillService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 账单已导入收付款方式去重接口的数据隔离单元测试
 */
class BillServicePaymentsTest {

    @Test
    @DisplayName("普通用户仅按自身 userId 查询渠道，管理员可查全量，未登录直接返回空集合")
    void testSelectDistinctPaymentsTenantIsolation() {
        AtomicReference<Integer> capturedUserId = new AtomicReference<>(-1);
        AtomicBoolean invoked = new AtomicBoolean(false);

        BillMapper stubMapper = (BillMapper) Proxy.newProxyInstance(
                BillMapper.class.getClassLoader(),
                new Class<?>[]{BillMapper.class},
                (proxy, method, args) -> {
                    if ("selectDistinctPayments".equals(method.getName())) {
                        invoked.set(true);
                        capturedUserId.set((Integer) args[0]);
                        return capturedUserId.get() == null
                                ? List.of("零钱", "农业银行储蓄卡(6276)", "工商银行储蓄卡(9525)")
                                : List.of("零钱通", "农业银行储蓄卡(1078)");
                    }
                    return null;
                }
        );

        assertTrue(BillService.selectDistinctPayments(null, stubMapper).isEmpty());
        assertFalse(invoked.get(), "未登录用户不应触发数据库查询");

        Account normalUser = new Account();
        normalUser.setId(7);
        normalUser.setPerm(PermEnum.USER.getMinPerm());
        List<String> userPayments = BillService.selectDistinctPayments(normalUser, stubMapper);
        assertEquals(7, capturedUserId.get());
        assertEquals(List.of("零钱通", "农业银行储蓄卡(1078)"), userPayments);

        Account adminUser = new Account();
        adminUser.setId(1);
        adminUser.setPerm(PermEnum.ADMIN.getMinPerm());
        List<String> adminPayments = BillService.selectDistinctPayments(adminUser, stubMapper);
        assertNull(capturedUserId.get(), "管理员查询不应限制单一 userId");
        assertEquals(3, adminPayments.size());
    }
}
