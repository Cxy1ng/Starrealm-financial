package com.cxy1ng.mapper;

import com.cxy1ng.entity.BlogReport;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 理财博客互动（赞/踩、收藏、举报）数据访问层
 */
public interface BlogInteractionMapper {

    String selectReactionType(@Param("blogId") Integer blogId, @Param("userId") Integer userId);

    int upsertReaction(@Param("blogId") Integer blogId,
                       @Param("userId") Integer userId,
                       @Param("reactionType") String reactionType);

    int deleteReaction(@Param("blogId") Integer blogId, @Param("userId") Integer userId);

    int countFavorite(@Param("blogId") Integer blogId, @Param("userId") Integer userId);

    int insertFavorite(@Param("blogId") Integer blogId, @Param("userId") Integer userId);

    int deleteFavorite(@Param("blogId") Integer blogId, @Param("userId") Integer userId);

    int countReportByUser(@Param("blogId") Integer blogId, @Param("reporterId") Integer reporterId);

    int insertReport(BlogReport report);

    List<BlogReport> selectReportsByBlogId(@Param("blogId") Integer blogId);

    int syncBlogCounters(@Param("blogId") Integer blogId);

    int deleteReactionsByBlogId(@Param("blogId") Integer blogId);

    int deleteFavoritesByBlogId(@Param("blogId") Integer blogId);

    int deleteReportsByBlogId(@Param("blogId") Integer blogId);
}
