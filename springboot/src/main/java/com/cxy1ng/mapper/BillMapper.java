package com.cxy1ng.mapper;

import com.cxy1ng.entity.Bill;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface BillMapper {

    int insert(Bill bill);

    int deleteById(Integer id);

    int update(Bill bill);

    Bill selectById(Integer id);

    List<Bill> selectAll(Bill bill);

    List<String> selectCategoryByType(String type);

    /**
     * 查询去重后的收付款方式列表（普通用户按 userId 隔离，管理员传 null 查询全量）
     */
    List<String> selectDistinctPayments(@Param("userId") Integer userId);
}
