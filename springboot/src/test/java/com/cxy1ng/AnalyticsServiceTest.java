package com.cxy1ng;

import com.cxy1ng.common.enums.AcfunTypeEnum;
import com.cxy1ng.entity.Bill;
import com.cxy1ng.service.AnalyticsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 双端数据分析聚合算法单元测试
 */
class AnalyticsServiceTest {

    private Bill makeBill(String ymd, String type, String category, String payment, double amount) {
        Bill bill = new Bill();
        LocalDate ld = LocalDate.parse(ymd);
        bill.setTime(Date.from(ld.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()));
        bill.setType(type);
        bill.setCategory(category);
        bill.setPayment(payment);
        bill.setAmount(BigDecimal.valueOf(amount));
        return bill;
    }

    @Test
    @DisplayName("resolveDateWindow 正确计算默认周期、自定义倒置区间与上期等长对齐窗口")
    void testResolveDateWindow() {
        LocalDate today = LocalDate.of(2026, 12, 30);

        AnalyticsService.DateWindow w30 = AnalyticsService.resolveDateWindow("30d", null, null, today);
        assertEquals(LocalDate.of(2026, 12, 1), w30.startDate());
        assertEquals(today, w30.endDate());
        assertEquals(LocalDate.of(2026, 11, 1), w30.previousStartDate());
        assertEquals(LocalDate.of(2026, 11, 30), w30.previousEndDate());
        assertEquals("day", w30.granularity());

        AnalyticsService.DateWindow w90 = AnalyticsService.resolveDateWindow("90d", null, null, today);
        assertEquals(90L, w90.days());
        assertEquals("week", w90.granularity());

        AnalyticsService.DateWindow wCustom = AnalyticsService.resolveDateWindow("custom", "2026-12-20", "2026-12-01", today);
        assertEquals(LocalDate.of(2026, 12, 1), wCustom.startDate());
        assertEquals(LocalDate.of(2026, 12, 20), wCustom.endDate());
        assertEquals(20L, wCustom.days());

        AnalyticsService.DateWindow wAll = AnalyticsService.resolveDateWindow(
                "all", null, null, today, LocalDate.of(2025, 1, 15)
        );
        assertEquals("all", wAll.rangeKey());
        assertEquals(LocalDate.of(2025, 1, 15), wAll.startDate());
        assertEquals("month", wAll.granularity());

        AnalyticsService.DateWindow wAllEmpty = AnalyticsService.resolveDateWindow("all", null, null, today, null);
        assertEquals(LocalDate.of(2026, 10, 2), wAllEmpty.startDate());
        assertEquals(90L, wAllEmpty.days());
    }

    @Test
    @DisplayName("normalizePaymentPlatform 统一归类四大平台、带尾号银行卡与缺失值")
    void testNormalizePaymentPlatform() {
        assertEquals("微信支付", AnalyticsService.normalizePaymentPlatform("微信零钱通"));
        assertEquals("支付宝", AnalyticsService.normalizePaymentPlatform("支付宝花呗"));
        assertEquals("PayPal", AnalyticsService.normalizePaymentPlatform("PayPal Balance"));
        assertEquals("银行卡流水", AnalyticsService.normalizePaymentPlatform("招商银行信用卡(8812)"));
        assertEquals("现金及其他", AnalyticsService.normalizePaymentPlatform("/"));
        assertEquals("现金及其他", AnalyticsService.normalizePaymentPlatform(null));
    }

    @Test
    @DisplayName("detectAxisBreakSuggestion 仅在出现显著大额离群断崖时开启 Broken Axis")
    void testDetectAxisBreakSuggestion() {
        Map<String, Object> flatResult = AnalyticsService.detectAxisBreakSuggestion(
                List.of(BigDecimal.valueOf(120), BigDecimal.valueOf(240)),
                List.of(BigDecimal.valueOf(180), BigDecimal.valueOf(260), BigDecimal.valueOf(310))
        );
        assertEquals(false, flatResult.get("enabled"));

        Map<String, Object> spikeResult = AnalyticsService.detectAxisBreakSuggestion(
                List.of(BigDecimal.valueOf(150), BigDecimal.valueOf(8500), BigDecimal.valueOf(200)),
                List.of(BigDecimal.valueOf(180), BigDecimal.valueOf(240), BigDecimal.valueOf(310))
        );
        assertEquals(true, spikeResult.get("enabled"));
        long start = ((Number) spikeResult.get("start")).longValue();
        long end = ((Number) spikeResult.get("end")).longValue();
        assertTrue(start >= 310 && end < 8500 && end > start);
    }

    @Test
    @DisplayName("aggregateUserDashboard 正确汇总摘要、和弦边、习惯矩阵与环比变化率")
    void testAggregateUserDashboard() {
        AnalyticsService.DateWindow window = AnalyticsService.resolveDateWindow(
                "30d", null, null, LocalDate.of(2026, 12, 30)
        );
        List<Bill> cur = List.of(
                makeBill("2026-12-05", AcfunTypeEnum.INCOME.getValue(), "工资", "招商银行储蓄卡(0101)", 5000),
                makeBill("2026-12-07", AcfunTypeEnum.PAY.getValue(), "餐饮美食", "微信支付", 120),
                makeBill("2026-12-07", AcfunTypeEnum.PAY.getValue(), "餐饮美食", "支付宝", 80),
                makeBill("2026-12-12", AcfunTypeEnum.PAY.getValue(), "商户消费", "微信支付", 300)
        );
        List<Bill> prev = List.of(
                makeBill("2026-11-10", AcfunTypeEnum.PAY.getValue(), "餐饮美食", "微信支付", 100),
                makeBill("2026-11-15", AcfunTypeEnum.PAY.getValue(), "商户消费", "微信支付", 600)
        );

        Map<String, Object> resp = AnalyticsService.aggregateUserDashboard(
                cur, prev, window, BigDecimal.valueOf(1200), 2, 65.5
        );

        @SuppressWarnings("unchecked")
        Map<String, Object> summary = (Map<String, Object>) resp.get("summary");
        assertEquals(new BigDecimal("5000.00"), summary.get("totalIncome"));
        assertEquals(new BigDecimal("500.00"), summary.get("totalExpense"));
        assertEquals(new BigDecimal("4500.00"), summary.get("netBalance"));
        assertEquals(90.0, (double) summary.get("savingsRate"));
        assertEquals(new BigDecimal("120.00"), summary.get("medianExpense"));
        assertEquals("微信支付", summary.get("topPaymentChannel"));

        @SuppressWarnings("unchecked")
        Map<String, Object> cmp = (Map<String, Object>) resp.get("categoryComparison");
        @SuppressWarnings("unchecked")
        List<Double> rates = (List<Double>) cmp.get("changeRates");
        // 商户消费 300 vs 600 (-50%), 餐饮美食 200 vs 100 (+100%)
        assertEquals(-50.0, rates.get(0));
        assertEquals(100.0, rates.get(1));

        @SuppressWarnings("unchecked")
        Map<String, Object> chord = (Map<String, Object>) resp.get("chord");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> links = (List<Map<String, Object>>) chord.get("links");
        assertEquals(3, links.size());
    }
}
