package com.cxy1ng.mapper;

import com.cxy1ng.entity.Bill;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

public interface BillMapper {

    int insert(Bill bill);

    int deleteById(Integer id);

    int update(Bill bill);

    Bill selectById(Integer id);

    List<Bill> selectByIdsForUpdate(@Param("ids") List<Integer> ids);

    int countActiveByUserId(@Param("userId") Integer userId);

    List<Bill> selectAll(Bill bill);

    List<String> selectCategoryByType(String type);

    /**
     * 查询去重后的收付款方式列表（普通用户按 userId 隔离，管理员传 null 查询全量）
     */
    List<String> selectDistinctPayments(@Param("userId") Integer userId);

    /**
     * 按 ID 查询账单（包含已软删除进入冷静期的记录）
     */
    Bill selectByIdIncludeDeleted(@Param("id") Integer id);

    /**
     * 软删除账单并写入删除元数据（进入 30 天冷静期）
     */
    int softDeleteById(@Param("id") Integer id,
                       @Param("deletedBy") String deletedBy,
                       @Param("deleteReason") String deleteReason,
                       @Param("deletedAt") Date deletedAt);

    /**
     * 从冷静期回滚恢复软删除账单
     */
    int restoreDeletedById(@Param("id") Integer id);

    /**
     * 查询超过 30 天冷静期的待清理账单
     */
    List<Bill> selectExpiredDeleted(@Param("cutoff") Date cutoff);

    /**
     * 到期彻底物理删除账单
     */
    int physicalDeleteById(@Param("id") Integer id);
}
