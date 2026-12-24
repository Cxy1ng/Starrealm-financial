package com.cxy1ng.mapper;

import com.cxy1ng.entity.Blog;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 理财博客数据访问层
 */
public interface BlogMapper {

    int insert(Blog blog);

    int deleteById(Integer id);

    int updateById(Blog blog);

    Blog selectById(Integer id);

    Blog selectDetailById(@Param("id") Integer id);

    List<Blog> selectAll(Blog blog);

    int updateVisibility(@Param("id") Integer id,
                         @Param("visibility") String visibility,
                         @Param("updatedAt") Date updatedAt);

    int incrementViewCount(@Param("id") Integer id);

    Blog selectByIdIncludeDeleted(@Param("id") Integer id);

    int hideById(@Param("id") Integer id,
                 @Param("hideReason") String hideReason,
                 @Param("hiddenBy") String hiddenBy,
                 @Param("hiddenTime") Date hiddenTime);

    int restoreHiddenById(@Param("id") Integer id,
                          @Param("incrementRepublish") boolean incrementRepublish);

    int restoreHideSnapshot(@Param("id") Integer id,
                            @Param("isHidden") Integer isHidden,
                            @Param("hideReason") String hideReason,
                            @Param("hiddenBy") String hiddenBy,
                            @Param("hiddenTime") Date hiddenTime,
                            @Param("republishCount") Integer republishCount);

    int softDeleteById(@Param("id") Integer id,
                       @Param("deletedBy") String deletedBy,
                       @Param("deleteReason") String deleteReason,
                       @Param("deletedAt") Date deletedAt);

    int restoreDeletedById(@Param("id") Integer id);

    List<Blog> selectExpiredDeleted(@Param("cutoff") Date cutoff);

    int physicalDeleteById(@Param("id") Integer id);
}
