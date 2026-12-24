package com.cxy1ng.mapper;

import com.cxy1ng.entity.NotebookReport;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 记账日记互动（赞/踩、收藏、举报）数据访问层
 */
public interface NotebookInteractionMapper {

    String selectReactionType(@Param("notebookId") Integer notebookId, @Param("userId") Integer userId);

    int upsertReaction(@Param("notebookId") Integer notebookId,
                       @Param("userId") Integer userId,
                       @Param("reactionType") String reactionType);

    int deleteReaction(@Param("notebookId") Integer notebookId, @Param("userId") Integer userId);

    int countFavorite(@Param("notebookId") Integer notebookId, @Param("userId") Integer userId);

    int insertFavorite(@Param("notebookId") Integer notebookId, @Param("userId") Integer userId);

    int deleteFavorite(@Param("notebookId") Integer notebookId, @Param("userId") Integer userId);

    int countReportByUser(@Param("notebookId") Integer notebookId, @Param("reporterId") Integer reporterId);

    int insertReport(NotebookReport report);

    List<NotebookReport> selectReportsByNotebookId(@Param("notebookId") Integer notebookId);

    int syncNotebookCounters(@Param("notebookId") Integer notebookId);

    int deleteReactionsByNotebookId(@Param("notebookId") Integer notebookId);

    int deleteFavoritesByNotebookId(@Param("notebookId") Integer notebookId);

    int deleteReportsByNotebookId(@Param("notebookId") Integer notebookId);
}
