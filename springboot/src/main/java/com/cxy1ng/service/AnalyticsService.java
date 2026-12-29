package com.cxy1ng.service;

import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.AcfunTypeEnum;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Bill;
import com.cxy1ng.entity.User;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AnalyticsMapper;
import com.cxy1ng.utils.TokenUtils;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * 双端数据看板与个人活跃统计聚合服务
 */
@Service
public class AnalyticsService {

    private static final DateTimeFormatter YMD_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MD_FMT = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter YM_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final List<String> WEEKDAY_LABELS = List.of("周一", "周二", "周三", "周四", "周五", "周六", "周日");
    private static final List<String> ADMIN_AUDIT_MODULES = List.of("BILL", "PLAN", "PLAN_DETAIL", "BLOG", "USER", "SITE_CONFIG");

    @Resource
    private AnalyticsMapper analyticsMapper;

    @Resource
    private UserService userService;

    public record DateWindow(
            String rangeKey,
            String label,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate previousStartDate,
            LocalDate previousEndDate,
            String granularity,
            long days
    ) {
        public String startTimeStr() {
            return startDate.format(YMD_FMT) + " 00:00:00";
        }

        public String endTimeStr() {
            return endDate.format(YMD_FMT) + " 23:59:59";
        }

        public String previousStartTimeStr() {
            return previousStartDate.format(YMD_FMT) + " 00:00:00";
        }

        public String previousEndTimeStr() {
            return previousEndDate.format(YMD_FMT) + " 23:59:59";
        }
    }

    /**
     * 解析并校验统计时间窗口及等价上一周期窗口（纯函数，支持单元测试）
     */
    public static DateWindow resolveDateWindow(String range, String startStr, String endStr, LocalDate today) {
        return resolveDateWindow(range, startStr, endStr, today, null);
    }

    /**
     * 解析并校验统计时间窗口（支持「全部历史」按真实最早记录起算）
     */
    public static DateWindow resolveDateWindow(String range, String startStr, String endStr, LocalDate today, LocalDate earliestDate) {
        LocalDate safeToday = today != null ? today : LocalDate.now();
        String key = StrUtil.isNotBlank(range) ? range.trim().toLowerCase(Locale.ROOT) : "90d";

        LocalDate start;
        LocalDate end = safeToday;
        String label;

        if ("custom".equals(key) && StrUtil.isNotBlank(startStr) && StrUtil.isNotBlank(endStr)) {
            LocalDate parsedStart = LocalDate.parse(startStr.trim().substring(0, 10), YMD_FMT);
            LocalDate parsedEnd = LocalDate.parse(endStr.trim().substring(0, 10), YMD_FMT);
            if (parsedStart.isAfter(parsedEnd)) {
                start = parsedEnd;
                end = parsedStart;
            } else {
                start = parsedStart;
                end = parsedEnd;
            }
            if (end.isAfter(safeToday)) {
                end = safeToday;
            }
            if (start.isAfter(end)) {
                start = end;
            }
            label = start.format(YMD_FMT) + " 至 " + end.format(YMD_FMT);
        } else if ("all".equals(key)) {
            key = "all";
            LocalDate minAllowed = safeToday.minusYears(3);
            if (earliestDate != null && !earliestDate.isAfter(safeToday)) {
                start = earliestDate.isBefore(minAllowed) ? minAllowed : earliestDate;
            } else {
                start = safeToday.minusDays(89);
            }
            label = "全部历史";
        } else if ("30d".equals(key)) {
            key = "30d";
            start = safeToday.minusDays(29);
            label = "近 30 天";
        } else if ("365d".equals(key) || "1y".equals(key)) {
            key = "365d";
            start = safeToday.minusDays(364);
            label = "近 1 年";
        } else {
            key = "90d";
            start = safeToday.minusDays(89);
            label = "近 90 天";
        }

        long days = ChronoUnit.DAYS.between(start, end) + 1;
        LocalDate prevEnd = start.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(Math.max(0, days - 1));
        String granularity = days <= 45 ? "day" : (days <= 180 ? "week" : "month");

        return new DateWindow(key, label, start, end, prevStart, prevEnd, granularity, days);
    }

    /**
     * 将原始收付款字段归并至标准四大平台 + 银行卡 + 现金及其他
     */
    public static String normalizePaymentPlatform(String rawPayment) {
        if (StrUtil.isBlank(rawPayment)) {
            return "现金及其他";
        }
        String p = rawPayment.trim();
        String lower = p.toLowerCase(Locale.ROOT);
        if (p.contains("微信")) {
            return "微信支付";
        }
        if (p.contains("支付宝") || lower.contains("alipay")) {
            return "支付宝";
        }
        if (lower.contains("paypal")) {
            return "PayPal";
        }
        if (p.contains("银行") || p.contains("储蓄卡") || p.contains("信用卡")
                || p.contains("借记卡") || p.contains("贷记卡")
                || p.contains("招行") || p.contains("工行") || p.contains("建行")
                || p.contains("中行") || p.contains("农行") || p.contains("交行")
                || p.contains("邮储") || p.contains("浦发") || p.contains("中信")
                || p.contains("光大") || p.contains("民生") || p.contains("兴业")
                || p.contains("平安") || p.contains("广发") || p.contains("华夏")
                || p.contains("尾号")) {
            return "银行卡流水";
        }
        if ("/".equals(p) || "-".equals(p)) {
            return "现金及其他";
        }
        return "现金及其他";
    }

    /**
     * 根据非零趋势峰值与上四分位间距自动计算 Broken Axis 折断区间（无显著断崖时关闭折断）
     */
    public static Map<String, Object> detectAxisBreakSuggestion(List<BigDecimal> incomeSeries, List<BigDecimal> expenseSeries) {
        List<Double> positives = new ArrayList<>();
        if (incomeSeries != null) {
            for (BigDecimal v : incomeSeries) {
                if (v != null && v.doubleValue() > 0) positives.add(v.doubleValue());
            }
        }
        if (expenseSeries != null) {
            for (BigDecimal v : expenseSeries) {
                if (v != null && v.doubleValue() > 0) positives.add(v.doubleValue());
            }
        }
        if (positives.size() < 4) {
            return Map.of("enabled", false);
        }
        Collections.sort(positives);
        int q75Index = Math.min(positives.size() - 1, (int) Math.floor((positives.size() - 1) * 0.75));
        double p75 = positives.get(q75Index);
        double maxVal = positives.get(positives.size() - 1);

        // 寻找排序相邻数值中的最大绝对跨度，且下界处于常规波峰以上
        double bestGap = 0;
        double gapStart = 0;
        double gapEnd = 0;
        for (int i = 0; i < positives.size() - 1; i++) {
            double lo = positives.get(i);
            double hi = positives.get(i + 1);
            double gap = hi - lo;
            if (gap > bestGap && lo >= Math.max(50, p75 * 0.6)) {
                bestGap = gap;
                gapStart = lo;
                gapEnd = hi;
            }
        }

        boolean shouldBreak = maxVal >= Math.max(500.0, p75 * 3.0) && bestGap >= maxVal * 0.36;
        if (!shouldBreak) {
            return Map.of("enabled", false);
        }

        long niceStart = Math.max(10L, (long) Math.ceil(gapStart * 1.18 / 50.0) * 50L);
        long niceEnd = Math.max(niceStart + 100L, (long) Math.floor(gapEnd * 0.86 / 100.0) * 100L);
        if (niceEnd - niceStart < 100L) {
            return Map.of("enabled", false);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", true);
        result.put("start", niceStart);
        result.put("end", niceEnd);
        result.put("p75", round2(BigDecimal.valueOf(p75)));
        result.put("maxPeak", round2(BigDecimal.valueOf(maxVal)));
        return result;
    }

    /**
     * 聚合普通用户核心财务看板（纯计算核心，便于无库单元测试）
     */
    public static Map<String, Object> aggregateUserDashboard(List<Bill> currentBills,
                                                             List<Bill> previousBills,
                                                             DateWindow window,
                                                             BigDecimal planSavedInRange,
                                                             int activePlanCount,
                                                             double avgPlanProgressPct) {
        List<Bill> safeCurrent = currentBills != null ? currentBills : List.of();
        List<Bill> safePrevious = previousBills != null ? previousBills : List.of();

        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpense = BigDecimal.ZERO;
        List<BigDecimal> expenseAmounts = new ArrayList<>();
        Map<String, BigDecimal> expenseCatMap = new LinkedHashMap<>();
        Map<String, BigDecimal> incomeCatMap = new LinkedHashMap<>();
        Map<String, BigDecimal> paymentTotalMap = new LinkedHashMap<>();
        Map<String, Integer> paymentCountMap = new LinkedHashMap<>();
        Map<String, Map<String, BigDecimal>> channelToCatMap = new LinkedHashMap<>();

        // 按时间分桶构造趋势序列
        List<String> bucketKeys = buildBucketKeys(window);
        List<String> bucketLabels = buildBucketLabels(bucketKeys, window.granularity());
        Map<String, BigDecimal> bucketIncome = new LinkedHashMap<>();
        Map<String, BigDecimal> bucketExpense = new LinkedHashMap<>();
        for (String bk : bucketKeys) {
            bucketIncome.put(bk, BigDecimal.ZERO);
            bucketExpense.put(bk, BigDecimal.ZERO);
        }

        // 星期 × 分类 矩阵积累 [weekdayIdx 0..6][category]
        Map<String, double[]> catWeekdayAmounts = new LinkedHashMap<>();
        Map<String, int[]> catWeekdayCounts = new LinkedHashMap<>();

        for (Bill bill : safeCurrent) {
            if (bill == null || bill.getAmount() == null || bill.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal amt = bill.getAmount();
            String cat = StrUtil.isNotBlank(bill.getCategory()) ? bill.getCategory().trim() : "未分类";
            String platform = normalizePaymentPlatform(bill.getPayment());
            boolean isPay = AcfunTypeEnum.PAY.getValue().equals(bill.getType());

            paymentTotalMap.merge(platform, amt, BigDecimal::add);
            paymentCountMap.merge(platform, 1, Integer::sum);

            LocalDate txDate = bill.getTime() != null
                    ? bill.getTime().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
                    : null;
            String bucketKey = txDate != null ? toBucketKey(txDate, window.granularity()) : null;

            if (isPay) {
                totalExpense = totalExpense.add(amt);
                expenseAmounts.add(amt);
                expenseCatMap.merge(cat, amt, BigDecimal::add);
                channelToCatMap.computeIfAbsent(platform, k -> new LinkedHashMap<>()).merge(cat, amt, BigDecimal::add);
                if (bucketKey != null && bucketExpense.containsKey(bucketKey)) {
                    bucketExpense.put(bucketKey, bucketExpense.get(bucketKey).add(amt));
                }
                if (txDate != null) {
                    int wdIdx = txDate.getDayOfWeek().getValue() - 1;
                    catWeekdayAmounts.computeIfAbsent(cat, k -> new double[7])[wdIdx] += amt.doubleValue();
                    catWeekdayCounts.computeIfAbsent(cat, k -> new int[7])[wdIdx] += 1;
                }
            } else {
                totalIncome = totalIncome.add(amt);
                incomeCatMap.merge(cat, amt, BigDecimal::add);
                if (bucketKey != null && bucketIncome.containsKey(bucketKey)) {
                    bucketIncome.put(bucketKey, bucketIncome.get(bucketKey).add(amt));
                }
            }
        }

        BigDecimal netBalance = totalIncome.subtract(totalExpense);
        double savingsRate = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? netBalance.divide(totalIncome, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue()
                : 0.0;
        BigDecimal dailyAvgExpense = window.days() > 0
                ? totalExpense.divide(BigDecimal.valueOf(window.days()), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal medianExpense = computeMedian(expenseAmounts);

        String topChannel = paymentCountMap.entrySet().stream()
                .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(e -> paymentTotalMap.getOrDefault(e.getKey(), BigDecimal.ZERO)))
                .map(Map.Entry::getKey)
                .orElse("暂无流水");

        // 趋势序列与智能轴断建议
        List<BigDecimal> incTrend = new ArrayList<>(bucketKeys.size());
        List<BigDecimal> expTrend = new ArrayList<>(bucketKeys.size());
        List<BigDecimal> netTrend = new ArrayList<>(bucketKeys.size());
        for (String bk : bucketKeys) {
            BigDecimal inc = round2(bucketIncome.get(bk));
            BigDecimal exp = round2(bucketExpense.get(bk));
            incTrend.add(inc);
            expTrend.add(exp);
            netTrend.add(round2(inc.subtract(exp)));
        }

        // Top 分类排序用于环比与矩阵
        List<Map.Entry<String, BigDecimal>> sortedExpenseCats = expenseCatMap.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .toList();

        // 构造和弦图节点与流向边（取前 7 消费分类，其余归「其他支出」）
        Set<String> chordTopCats = new LinkedHashSet<>();
        for (int i = 0; i < Math.min(7, sortedExpenseCats.size()); i++) {
            chordTopCats.add(sortedExpenseCats.get(i).getKey());
        }
        Map<String, BigDecimal> chordChannelTotals = new LinkedHashMap<>();
        Map<String, BigDecimal> chordCatTotals = new LinkedHashMap<>();
        List<Map<String, Object>> chordLinks = new ArrayList<>();
        for (Map.Entry<String, Map<String, BigDecimal>> chEntry : channelToCatMap.entrySet()) {
            String channel = chEntry.getKey();
            Map<String, BigDecimal> mergedCatForCh = new LinkedHashMap<>();
            for (Map.Entry<String, BigDecimal> cEntry : chEntry.getValue().entrySet()) {
                String targetCat = chordTopCats.contains(cEntry.getKey()) ? cEntry.getKey() : "其他支出";
                mergedCatForCh.merge(targetCat, cEntry.getValue(), BigDecimal::add);
            }
            for (Map.Entry<String, BigDecimal> edge : mergedCatForCh.entrySet()) {
                if (edge.getValue().compareTo(BigDecimal.ZERO) <= 0) continue;
                String catName = edge.getKey();
                // 防止渠道名与分类名重名造成图节点冲突
                String targetNode = chordChannelTotals.containsKey(catName) || channel.equals(catName)
                        ? catName + " "
                        : catName;
                chordChannelTotals.merge(channel, edge.getValue(), BigDecimal::add);
                chordCatTotals.merge(targetNode, edge.getValue(), BigDecimal::add);
                Map<String, Object> linkMap = new LinkedHashMap<>();
                linkMap.put("source", channel);
                linkMap.put("target", targetNode);
                linkMap.put("value", round2(edge.getValue()));
                chordLinks.add(linkMap);
            }
        }
        List<Map<String, Object>> chordNodes = new ArrayList<>();
        chordChannelTotals.keySet().forEach(ch -> chordNodes.add(Map.of("name", ch, "kind", "channel")));
        chordCatTotals.keySet().forEach(cat -> chordNodes.add(Map.of("name", cat, "kind", "category")));

        // 构造星期 × Top6 消费分类习惯矩阵
        List<String> matrixCategories = new ArrayList<>();
        for (int i = 0; i < Math.min(6, sortedExpenseCats.size()); i++) {
            matrixCategories.add(sortedExpenseCats.get(i).getKey());
        }
        List<Map<String, Object>> matrixCells = new ArrayList<>();
        double matrixMaxAmount = 0;
        for (String cat : matrixCategories) {
            double[] wdAmts = catWeekdayAmounts.getOrDefault(cat, new double[7]);
            int[] wdCnts = catWeekdayCounts.getOrDefault(cat, new int[7]);
            for (int w = 0; w < 7; w++) {
                double val = round2Double(wdAmts[w]);
                if (val > matrixMaxAmount) matrixMaxAmount = val;
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("weekday", WEEKDAY_LABELS.get(w));
                cell.put("category", cat);
                cell.put("amount", val);
                cell.put("count", wdCnts[w]);
                matrixCells.add(cell);
            }
        }

        // 本期 vs 上期 Top6 分类环比对比
        Map<String, BigDecimal> prevExpenseCatMap = new LinkedHashMap<>();
        for (Bill pb : safePrevious) {
            if (pb != null && AcfunTypeEnum.PAY.getValue().equals(pb.getType()) && pb.getAmount() != null && pb.getAmount().compareTo(BigDecimal.ZERO) > 0) {
                String pCat = StrUtil.isNotBlank(pb.getCategory()) ? pb.getCategory().trim() : "未分类";
                prevExpenseCatMap.merge(pCat, pb.getAmount(), BigDecimal::add);
            }
        }
        List<String> cmpCategories = new ArrayList<>(matrixCategories);
        List<BigDecimal> cmpCurrent = new ArrayList<>();
        List<BigDecimal> cmpPrevious = new ArrayList<>();
        List<Double> cmpRates = new ArrayList<>();
        for (String cat : cmpCategories) {
            BigDecimal cur = round2(expenseCatMap.getOrDefault(cat, BigDecimal.ZERO));
            BigDecimal prev = round2(prevExpenseCatMap.getOrDefault(cat, BigDecimal.ZERO));
            cmpCurrent.add(cur);
            cmpPrevious.add(prev);
            double rate = prev.compareTo(BigDecimal.ZERO) > 0
                    ? round2Double(cur.subtract(prev).divide(prev, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue())
                    : (cur.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0);
            cmpRates.add(rate);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalIncome", round2(totalIncome));
        summary.put("totalExpense", round2(totalExpense));
        summary.put("netBalance", round2(netBalance));
        summary.put("savingsRate", round2Double(savingsRate));
        summary.put("billCount", safeCurrent.size());
        summary.put("expenseCount", expenseAmounts.size());
        summary.put("dailyAvgExpense", round2(dailyAvgExpense));
        summary.put("medianExpense", round2(medianExpense));
        summary.put("planSavedAmount", round2(planSavedInRange != null ? planSavedInRange : BigDecimal.ZERO));
        summary.put("activePlanCount", activePlanCount);
        summary.put("avgPlanProgressPct", round2Double(avgPlanProgressPct));
        summary.put("topPaymentChannel", topChannel);

        Map<String, Object> trend = new LinkedHashMap<>();
        trend.put("granularity", window.granularity());
        trend.put("dates", bucketLabels);
        trend.put("income", incTrend);
        trend.put("expense", expTrend);
        trend.put("net", netTrend);
        trend.put("breakSuggestion", detectAxisBreakSuggestion(incTrend, expTrend));

        Map<String, Object> chord = new LinkedHashMap<>();
        chord.put("nodes", chordNodes);
        chord.put("links", chordLinks);

        Map<String, Object> habitMatrix = new LinkedHashMap<>();
        habitMatrix.put("weekdays", WEEKDAY_LABELS);
        habitMatrix.put("categories", matrixCategories);
        habitMatrix.put("cells", matrixCells);
        habitMatrix.put("maxAmount", round2Double(matrixMaxAmount));

        Map<String, Object> categoryComparison = new LinkedHashMap<>();
        categoryComparison.put("categories", cmpCategories);
        categoryComparison.put("current", cmpCurrent);
        categoryComparison.put("previous", cmpPrevious);
        categoryComparison.put("changeRates", cmpRates);

        Map<String, Object> donuts = new LinkedHashMap<>();
        donuts.put("expenseCategories", toCategoryAmountList(expenseCatMap));
        donuts.put("incomeCategories", toCategoryAmountList(incomeCatMap));
        donuts.put("paymentDistribution", toCategoryAmountList(paymentTotalMap));

        Map<String, Object> rangeMeta = new LinkedHashMap<>();
        rangeMeta.put("rangeKey", window.rangeKey());
        rangeMeta.put("label", window.label());
        rangeMeta.put("startDate", window.startDate().format(YMD_FMT));
        rangeMeta.put("endDate", window.endDate().format(YMD_FMT));
        rangeMeta.put("days", window.days());
        rangeMeta.put("granularity", window.granularity());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("rangeMeta", rangeMeta);
        resp.put("summary", summary);
        resp.put("trend", trend);
        resp.put("chord", chord);
        resp.put("habitMatrix", habitMatrix);
        resp.put("categoryComparison", categoryComparison);
        resp.put("donuts", donuts);
        return resp;
    }

    /**
     * 获取当前普通用户数据看板聚合数据（严格隔离为 USER 本人）
     */
    public Map<String, Object> getUserOverview(String range, String start, String end) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅普通用户可查看个人账务数据看板");
        }

        Integer userId = currentUser.getId();
        LocalDate earliest = "all".equalsIgnoreCase(range)
                ? parseOptionalYmd(analyticsMapper.selectUserEarliestBillDate(userId))
                : null;
        DateWindow window = resolveDateWindow(range, start, end, LocalDate.now(), earliest);

        List<Bill> curBills = analyticsMapper.selectUserBillsInRange(userId, window.startTimeStr(), window.endTimeStr());
        List<Bill> prevBills = analyticsMapper.selectUserBillsInRange(userId, window.previousStartTimeStr(), window.previousEndTimeStr());

        Map<String, Object> pdStats = analyticsMapper.selectUserPlanDetailStatsInRange(
                userId,
                window.startDate().format(YMD_FMT),
                window.endDate().format(YMD_FMT)
        );
        BigDecimal planSaved = toBigDecimal(pdStats != null ? pdStats.get("netSaved") : null);

        List<Map<String, Object>> plans = analyticsMapper.selectUserPlanProgressSummary(userId);
        int activePlans = 0;
        double progressSum = 0;
        if (plans != null) {
            for (Map<String, Object> p : plans) {
                BigDecimal target = toBigDecimal(p.get("targetMoney"));
                BigDecimal saved = toBigDecimal(p.get("savedMoney"));
                activePlans++;
                if (target.compareTo(BigDecimal.ZERO) > 0) {
                    double pct = Math.min(100.0, saved.divide(target, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue());
                    progressSum += Math.max(0.0, pct);
                }
            }
        }
        double avgProgress = activePlans > 0 ? progressSum / activePlans : 0.0;

        return aggregateUserDashboard(curBills, prevBills, window, planSaved, activePlans, avgProgress);
    }

    /**
     * 获取当前普通用户在个人中心简介下方展示的全站账户使用概况与近 180 天活跃日历
     */
    public Map<String, Object> getUserProfileActivity() {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅普通用户可查看个人账户使用画像");
        }

        Integer userId = currentUser.getId();
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(179);
        String startDateStr = start.format(YMD_FMT);
        String endDateStr = end.format(YMD_FMT);

        int billCount = analyticsMapper.countUserActiveBills(userId);
        List<Map<String, Object>> paymentCounts = analyticsMapper.selectUserPaymentCounts(userId);
        String topPayment = "暂无";
        if (paymentCounts != null && !paymentCounts.isEmpty()) {
            topPayment = normalizePaymentPlatform(String.valueOf(paymentCounts.get(0).get("payment")));
        }

        List<Map<String, Object>> plans = analyticsMapper.selectUserPlanProgressSummary(userId);
        int planTotal = plans != null ? plans.size() : 0;
        int planDone = 0;
        BigDecimal planTotalSaved = BigDecimal.ZERO;
        if (plans != null) {
            for (Map<String, Object> p : plans) {
                BigDecimal target = toBigDecimal(p.get("targetMoney"));
                BigDecimal saved = toBigDecimal(p.get("savedMoney"));
                planTotalSaved = planTotalSaved.add(saved);
                if (target.compareTo(BigDecimal.ZERO) > 0 && saved.compareTo(target) >= 0) {
                    planDone++;
                }
            }
        }

        Map<String, Object> planDetailStats = analyticsMapper.selectUserPlanDetailStatsInRange(userId, "1970-01-01", endDateStr);
        int planDetailCount = toInt(planDetailStats != null ? planDetailStats.get("detailCount") : 0);

        Map<String, Object> blogStats = analyticsMapper.selectUserBlogSummary(userId);
        int blogTotal = toInt(blogStats != null ? blogStats.get("totalCount") : 0);
        int blogPublic = toInt(blogStats != null ? blogStats.get("publicCount") : 0);
        int blogPrivate = toInt(blogStats != null ? blogStats.get("privateCount") : 0);
        int blogViews = toInt(blogStats != null ? blogStats.get("viewTotal") : 0);

        int activeSessions = analyticsMapper.countUserActiveSessions(userId);
        int userRollbacks = analyticsMapper.countUserSelfRollbacks(userId);

        // 统计近 180 天三域合并日活（账单记账 + 存钱明细 + 博客发布）
        List<Bill> recentBills = analyticsMapper.selectUserBillsInRange(userId, startDateStr + " 00:00:00", endDateStr + " 23:59:59");
        List<Map<String, Object>> dailyPlans = analyticsMapper.selectUserDailyPlanDetailCounts(userId, startDateStr, endDateStr);
        List<Map<String, Object>> dailyBlogs = analyticsMapper.selectUserDailyBlogCounts(userId, startDateStr, endDateStr);

        Map<String, int[]> dayMatrix = new LinkedHashMap<>();
        for (int i = 0; i < 180; i++) {
            String d = start.plusDays(i).format(YMD_FMT);
            dayMatrix.put(d, new int[3]);
        }
        if (recentBills != null) {
            for (Bill b : recentBills) {
                if (b.getTime() == null) continue;
                String d = b.getTime().toInstant().atZone(ZoneId.systemDefault()).toLocalDate().format(YMD_FMT);
                int[] arr = dayMatrix.get(d);
                if (arr != null) arr[0] += 1;
            }
        }
        if (dailyPlans != null) {
            for (Map<String, Object> row : dailyPlans) {
                String d = String.valueOf(row.get("dayStr"));
                int[] arr = dayMatrix.get(d);
                if (arr != null) arr[1] += toInt(row.get("cnt"));
            }
        }
        if (dailyBlogs != null) {
            for (Map<String, Object> row : dailyBlogs) {
                String d = String.valueOf(row.get("dayStr"));
                int[] arr = dayMatrix.get(d);
                if (arr != null) arr[2] += toInt(row.get("cnt"));
            }
        }

        List<Map<String, Object>> calendarDays = new ArrayList<>(180);
        int activeDaysCount = 0;
        for (Map.Entry<String, int[]> entry : dayMatrix.entrySet()) {
            int[] arr = entry.getValue();
            int total = arr[0] + arr[1] + arr[2];
            if (total > 0) activeDaysCount++;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", entry.getKey());
            item.put("total", total);
            item.put("billCount", arr[0]);
            item.put("planCount", arr[1]);
            item.put("blogCount", arr[2]);
            calendarDays.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("billCount", billCount);
        result.put("topPaymentChannel", topPayment);
        result.put("planTotalCount", planTotal);
        result.put("planCompletedCount", planDone);
        result.put("planDetailCount", planDetailCount);
        result.put("planTotalSaved", round2(planTotalSaved));
        result.put("blogTotalCount", blogTotal);
        result.put("blogPublicCount", blogPublic);
        result.put("blogPrivateCount", blogPrivate);
        result.put("blogViewTotal", blogViews);
        result.put("activeSessionCount", activeSessions);
        result.put("userRollbackCount", userRollbacks);
        result.put("activeDays180", activeDaysCount);
        result.put("rangeStart", startDateStr);
        result.put("rangeEnd", endDateStr);
        result.put("calendarDays", calendarDays);
        return result;
    }

    /**
     * 获取管理端全站运营与活跃监控数据（仅聚合统计，严禁穿透个人流水内容）
     */
    public Map<String, Object> getAdminOverview(String range, String start, String end) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.ADMIN.equals(role) && !PermEnum.SUPER_ADMIN.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅管理员可查看全站运营数据看板");
        }

        LocalDate earliest = "all".equalsIgnoreCase(range)
                ? parseOptionalYmd(analyticsMapper.selectAdminEarliestActivityDate())
                : null;
        DateWindow window = resolveDateWindow(range, start, end, LocalDate.now(), earliest);
        LocalDate sevenDaysAgo = LocalDate.now().minusDays(6);

        Map<String, Object> accOverview = analyticsMapper.selectAdminAccountOverview(sevenDaysAgo.format(YMD_FMT) + " 00:00:00");
        Map<String, Object> sessOverview = analyticsMapper.selectAdminSessionOverview();
        Map<String, Object> govStats = analyticsMapper.selectAdminGovernanceStats(window.startTimeStr(), window.endTimeStr());

        // 统计全站当前 AI 封禁与账号封禁账户总数（走 UserService 动态解码 site_config JSON）
        int aiBannedCount = 0;
        int accountBannedCount = 0;
        List<User> allUsers = userService.selectAll(new User());
        if (allUsers != null) {
            for (User u : allUsers) {
                if (Integer.valueOf(1).equals(u.getAiBanned())) aiBannedCount++;
                if (Integer.valueOf(1).equals(u.getAccountBanned())) accountBannedCount++;
            }
        }

        // 全站每日活跃登录会话与新增业务写入（最多展示近 30 日内逐日，或按窗口天数逐日配 DataZoom）
        List<Map<String, Object>> activeDaily = analyticsMapper.selectAdminDailyActiveAccounts(window.startTimeStr(), window.endTimeStr());
        List<Map<String, Object>> billDaily = analyticsMapper.selectAdminDailyBillCounts(window.startTimeStr(), window.endTimeStr());
        List<Map<String, Object>> planBlogDaily = analyticsMapper.selectAdminDailyPlanAndBlogCounts(
                window.startDate().format(YMD_FMT),
                window.endDate().format(YMD_FMT)
        );

        Map<String, Integer> activeByDay = toDayCountMap(activeDaily);
        Map<String, Integer> billByDay = toDayCountMap(billDaily);
        Map<String, Integer> planBlogByDay = toDayCountMap(planBlogDaily);

        List<String> trendDates = new ArrayList<>();
        List<Integer> trendActiveUsers = new ArrayList<>();
        List<Integer> trendBillWrites = new ArrayList<>();
        List<Integer> trendPlanBlogWrites = new ArrayList<>();
        int totalBillWrites = 0;
        int totalPlanBlogWrites = 0;

        for (long d = 0; d < window.days(); d++) {
            LocalDate cur = window.startDate().plusDays(d);
            String fullDate = cur.format(YMD_FMT);
            trendDates.add(cur.format(MD_FMT));
            int dau = activeByDay.getOrDefault(fullDate, 0);
            int bw = billByDay.getOrDefault(fullDate, 0);
            int pbw = planBlogByDay.getOrDefault(fullDate, 0);
            totalBillWrites += bw;
            totalPlanBlogWrites += pbw;
            trendActiveUsers.add(dau);
            trendBillWrites.add(bw);
            trendPlanBlogWrites.add(pbw);
        }

        // 全站账单支付平台来源笔数构成
        List<Map<String, Object>> rawPayments = analyticsMapper.selectAdminBillPaymentCounts(window.startTimeStr(), window.endTimeStr());
        Map<String, BigDecimal> channelCountMap = new LinkedHashMap<>();
        if (rawPayments != null) {
            for (Map<String, Object> row : rawPayments) {
                String platform = normalizePaymentPlatform(String.valueOf(row.get("payment")));
                int cnt = toInt(row.get("cnt"));
                if (cnt > 0) {
                    channelCountMap.merge(platform, BigDecimal.valueOf(cnt), BigDecimal::add);
                }
            }
        }

        // 模块 × 星期 审计密度矩阵
        List<Map<String, Object>> rawMatrix = analyticsMapper.selectAdminAuditModuleWeekdayMatrix(window.startTimeStr(), window.endTimeStr());
        Map<String, int[]> matrixCounts = new LinkedHashMap<>();
        for (String mod : ADMIN_AUDIT_MODULES) {
            matrixCounts.put(mod, new int[7]);
        }
        if (rawMatrix != null) {
            for (Map<String, Object> row : rawMatrix) {
                String mod = String.valueOf(row.get("module"));
                int dow = toInt(row.get("dow")); // MySQL DAYOFWEEK: 1=周日, 2=周一 ... 7=周六
                int cnt = toInt(row.get("cnt"));
                if (!matrixCounts.containsKey(mod) || dow < 1 || dow > 7) continue;
                int wdIdx = dow == 1 ? 6 : dow - 2;
                matrixCounts.get(mod)[wdIdx] += cnt;
            }
        }
        List<Map<String, Object>> matrixCells = new ArrayList<>();
        int matrixMaxCount = 0;
        for (String mod : ADMIN_AUDIT_MODULES) {
            int[] arr = matrixCounts.get(mod);
            for (int w = 0; w < 7; w++) {
                if (arr[w] > matrixMaxCount) matrixMaxCount = arr[w];
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("weekday", WEEKDAY_LABELS.get(w));
                cell.put("module", mod);
                cell.put("count", arr[w]);
                matrixCells.add(cell);
            }
        }

        int normalAudit = toInt(govStats != null ? govStats.get("normalAuditCount") : 0);
        int userRollback = toInt(govStats != null ? govStats.get("userRollbackCount") : 0);
        int adminRollback = toInt(govStats != null ? govStats.get("adminRollbackCount") : 0);
        int purged = toInt(govStats != null ? govStats.get("purgedCount") : 0);
        int hiddenPlans = toInt(govStats != null ? govStats.get("hiddenPlansCount") : 0);
        int hiddenBlogs = toInt(govStats != null ? govStats.get("hiddenBlogsCount") : 0);
        int republished = toInt(govStats != null ? govStats.get("republishedCount") : 0);

        int userCount = toInt(accOverview != null ? accOverview.get("userCount") : 0);
        int recentActive7d = toInt(accOverview != null ? accOverview.get("recentActiveUsers7d") : 0);
        double activeRate7d = userCount > 0 ? round2Double((double) recentActive7d * 100.0 / userCount) : 0.0;

        int activeSessionCount = toInt(sessOverview != null ? sessOverview.get("activeSessionCount") : 0);
        int rememberMeSessionCount = toInt(sessOverview != null ? sessOverview.get("rememberMeSessionCount") : 0);
        double rememberMeRatio = activeSessionCount > 0 ? round2Double((double) rememberMeSessionCount * 100.0 / activeSessionCount) : 0.0;

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("userCount", userCount);
        summary.put("recentActiveUsers7d", recentActive7d);
        summary.put("activeRate7d", activeRate7d);
        summary.put("adminCount", toInt(accOverview != null ? accOverview.get("adminCount") : 0));
        summary.put("superAdminCount", toInt(accOverview != null ? accOverview.get("superAdminCount") : 0));
        summary.put("activeSessionCount", activeSessionCount);
        summary.put("rememberMeSessionCount", rememberMeSessionCount);
        summary.put("rememberMeRatio", rememberMeRatio);
        summary.put("autoReplacedCount", toInt(sessOverview != null ? sessOverview.get("autoReplacedCount") : 0));
        summary.put("totalNewBills", totalBillWrites);
        summary.put("totalNewPlanAndBlogs", totalPlanBlogWrites);
        summary.put("hiddenTotalCount", hiddenPlans + hiddenBlogs);
        summary.put("hiddenPlansCount", hiddenPlans);
        summary.put("hiddenBlogsCount", hiddenBlogs);
        summary.put("aiBannedCount", aiBannedCount);
        summary.put("accountBannedCount", accountBannedCount);

        Map<String, Object> dailyTrend = new LinkedHashMap<>();
        dailyTrend.put("dates", trendDates);
        dailyTrend.put("activeUsers", trendActiveUsers);
        dailyTrend.put("billWrites", trendBillWrites);
        dailyTrend.put("planAndBlogWrites", trendPlanBlogWrites);

        Map<String, Object> moduleMatrix = new LinkedHashMap<>();
        moduleMatrix.put("weekdays", WEEKDAY_LABELS);
        moduleMatrix.put("modules", ADMIN_AUDIT_MODULES);
        moduleMatrix.put("cells", matrixCells);
        moduleMatrix.put("maxCount", matrixMaxCount);

        Map<String, Object> governance = new LinkedHashMap<>();
        governance.put("items", List.of(
                Map.of("label", "正常流转记录", "value", normalAudit, "color", "#10b981"),
                Map.of("label", "用户 5 分钟自撤回", "value", userRollback, "color", "#06b6d4"),
                Map.of("label", "小黑屋整改重发", "value", republished, "color", "#8b5cf6"),
                Map.of("label", "超管 30 天回滚", "value", adminRollback, "color", "#f59e0b"),
                Map.of("label", "当前小黑屋待改", "value", hiddenPlans + hiddenBlogs, "color", "#ec4899"),
                Map.of("label", "冷静期到期销毁", "value", purged, "color", "#ef4444")
        ));

        Map<String, Object> rangeMeta = new LinkedHashMap<>();
        rangeMeta.put("rangeKey", window.rangeKey());
        rangeMeta.put("label", window.label());
        rangeMeta.put("startDate", window.startDate().format(YMD_FMT));
        rangeMeta.put("endDate", window.endDate().format(YMD_FMT));
        rangeMeta.put("days", window.days());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("rangeMeta", rangeMeta);
        resp.put("summary", summary);
        resp.put("dailyTrend", dailyTrend);
        resp.put("moduleMatrix", moduleMatrix);
        resp.put("billChannels", toCategoryAmountList(channelCountMap));
        resp.put("governance", governance);
        return resp;
    }

    private static List<String> buildBucketKeys(DateWindow window) {
        List<String> keys = new ArrayList<>();
        LocalDate cursor = window.startDate();
        LocalDate end = window.endDate();
        Set<String> seen = new LinkedHashSet<>();
        while (!cursor.isAfter(end)) {
            String key = toBucketKey(cursor, window.granularity());
            if (seen.add(key)) {
                keys.add(key);
            }
            cursor = switch (window.granularity()) {
                case "day" -> cursor.plusDays(1);
                case "week" -> cursor.plusWeeks(1);
                default -> cursor.plusMonths(1).withDayOfMonth(1);
            };
        }
        String lastKey = toBucketKey(end, window.granularity());
        if (!keys.contains(lastKey)) {
            keys.add(lastKey);
        }
        return keys;
    }

    private static List<String> buildBucketLabels(List<String> keys, String granularity) {
        List<String> labels = new ArrayList<>(keys.size());
        for (String key : keys) {
            if ("month".equals(granularity)) {
                labels.add(key);
            } else {
                LocalDate d = LocalDate.parse(key, YMD_FMT);
                labels.add(d.format(MD_FMT));
            }
        }
        return labels;
    }

    private static String toBucketKey(LocalDate date, String granularity) {
        if ("month".equals(granularity)) {
            return date.format(YM_FMT);
        }
        if ("week".equals(granularity)) {
            LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return monday.format(YMD_FMT);
        }
        return date.format(YMD_FMT);
    }

    private static BigDecimal computeMedian(List<BigDecimal> values) {
        if (values == null || values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        List<BigDecimal> sorted = new ArrayList<>(values);
        sorted.sort(Comparator.naturalOrder());
        int n = sorted.size();
        if (n % 2 == 1) {
            return sorted.get(n / 2);
        }
        return sorted.get(n / 2 - 1).add(sorted.get(n / 2)).divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
    }

    private static List<Map<String, Object>> toCategoryAmountList(Map<String, BigDecimal> source) {
        return source.entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("category", e.getKey());
                    m.put("amount", round2(e.getValue()));
                    return m;
                })
                .toList();
    }

    private static Map<String, Integer> toDayCountMap(List<Map<String, Object>> rows) {
        Map<String, Integer> map = new HashMap<>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                if (row.get("dayStr") != null) {
                    map.put(String.valueOf(row.get("dayStr")), toInt(row.get("cnt")));
                }
            }
        }
        return map;
    }

    private static LocalDate parseOptionalYmd(String ymd) {
        if (StrUtil.isBlank(ymd) || ymd.trim().length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(ymd.trim().substring(0, 10), YMD_FMT);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static BigDecimal round2(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private static double round2Double(double val) {
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static int toInt(Object obj) {
        if (obj == null) return 0;
        if (obj instanceof Number num) return num.intValue();
        try {
            return Integer.parseInt(String.valueOf(obj));
        } catch (Exception ignored) {
            return 0;
        }
    }

    private static BigDecimal toBigDecimal(Object obj) {
        if (obj == null) return BigDecimal.ZERO;
        if (obj instanceof BigDecimal bd) return bd;
        try {
            return new BigDecimal(String.valueOf(obj));
        } catch (Exception ignored) {
            return BigDecimal.ZERO;
        }
    }
}
