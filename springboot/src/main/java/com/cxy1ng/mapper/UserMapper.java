package com.cxy1ng.mapper;

import com.cxy1ng.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;

public interface UserMapper {

    List<User> selectAll(User user);

    User selectById(Integer id);

    int insert(User user);

    int update(User user);

    int deleteById(Integer id);

    @Select("select * from user where username = #{username} and deleted_at is null")
    User selectByUsername(String username);

    User selectByIdIncludeDeleted(@Param("id") Integer id);

    int updateDeregisterDeadline(@Param("id") Integer id, @Param("deadline") Date deadline);

    int softDeleteById(@Param("id") Integer id,
                       @Param("deletedBy") String deletedBy,
                       @Param("deleteReason") String deleteReason,
                       @Param("deletedAt") Date deletedAt);

    int restoreDeletedById(@Param("id") Integer id);

    List<User> selectExpiredDeregisterUsers(@Param("now") Date now);

    List<User> selectExpiredDeletedUsers(@Param("cutoff") Date cutoff);

    int physicalDeleteById(@Param("id") Integer id);
}
