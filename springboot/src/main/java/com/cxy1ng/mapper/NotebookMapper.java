package com.cxy1ng.mapper;

import com.cxy1ng.entity.Notebook;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

public interface NotebookMapper {

    int insert(Notebook notebook);

    int deleteById(Integer id);

    int updateById(Notebook notebook);

    Notebook selectById(Integer id);

    List<Notebook> selectAll(Notebook notebook);

    Notebook selectByIdIncludeDeleted(@Param("id") Integer id);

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

    List<Notebook> selectExpiredDeleted(@Param("cutoff") Date cutoff);

    int physicalDeleteById(@Param("id") Integer id);
}
