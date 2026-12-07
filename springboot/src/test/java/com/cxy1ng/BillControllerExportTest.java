package com.cxy1ng;

import cn.hutool.core.date.DateUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.cxy1ng.controller.BillController;
import com.cxy1ng.entity.Bill;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 账单 Excel 导出格式化单元测试
 */
class BillControllerExportTest {

    @Test
    @DisplayName("导出数据构造应将交易时间转为 yyyy-MM-dd HH:mm:ss 字符串并兼容空时间与空列表")
    void testBuildExportRowsFormatsTimeAsString() {
        Bill b1 = new Bill();
        b1.setTime(DateUtil.parse("2025-05-10 15:14:12"));
        b1.setCategory("餐饮美食");
        b1.setPayee("麦当劳中国");
        b1.setDetail("麦辣鸡腿堡");
        b1.setType("支出");
        b1.setAmount(new BigDecimal("25.00"));
        b1.setPayment("微信支付");
        b1.setStatus("交易成功");
        b1.setComment(null);

        Bill b2 = new Bill();
        b2.setTime(null);
        b2.setCategory("其他");
        b2.setType("收入");
        b2.setAmount(new BigDecimal("10.50"));

        List<Map<String, Object>> rows = BillController.buildExportRows(List.of(b1, b2));
        assertEquals(2, rows.size());
        assertEquals("2025-05-10 15:14:12", rows.get(0).get("交易时间"));
        assertInstanceOf(String.class, rows.get(0).get("交易时间"));
        assertEquals("", rows.get(0).get("备注"));
        assertEquals("", rows.get(1).get("交易时间"));
        assertTrue(BillController.buildExportRows(List.of()).isEmpty());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ExcelWriter writer = ExcelUtil.getWriter(true)) {
            writer.write(rows, true);
            writer.flush(out, true);
        }
        ExcelReader reader = ExcelUtil.getReader(new ByteArrayInputStream(out.toByteArray()));
        List<Map<String, Object>> readRows = reader.readAll();
        assertEquals(2, readRows.size());
        assertEquals("2025-05-10 15:14:12", String.valueOf(readRows.get(0).get("交易时间")));
        assertEquals("25", String.valueOf(readRows.get(0).get("金额")).replace(".00", "").replace(".0", ""));
    }
}
