package com.cxy1ng.mapper;

import com.cxy1ng.entity.Admin;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;

public interface AdminMapper {

    List<Admin> selectAll(Admin admin);

    Admin selectById(Integer id);

    int insert(Admin admin);

    int update(Admin admin);

    int deleteById(Integer id);

    @Select("select * from admin where username = #{username} and deleted_at is null")
    Admin selectByUsername(String Username);

    Admin selectByIdIncludeDeleted(@Param("id") Integer id);

    int softDeleteById(@Param("id") Integer id,
                       @Param("deletedBy") String deletedBy,
                       @Param("deleteReason") String deleteReason,
                       @Param("deletedAt") Date deletedAt);

    int restoreDeletedById(@Param("id") Integer id);

    List<Admin> selectExpiredDeletedAdmins(@Param("cutoff") Date cutoff);

    int physicalDeleteById(@Param("id") Integer id);
}
