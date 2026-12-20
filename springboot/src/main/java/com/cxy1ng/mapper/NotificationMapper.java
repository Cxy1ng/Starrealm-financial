package com.cxy1ng.mapper;

import com.cxy1ng.entity.Notification;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 个人消息通知数据访问接口
 */
public interface NotificationMapper {

    int insert(Notification notification);

    List<Notification> selectList(@Param("recipientType") String recipientType,
                                  @Param("recipientId") Integer recipientId,
                                  @Param("isRead") Integer isRead,
                                  @Param("module") String module);

    int countUnread(@Param("recipientType") String recipientType,
                    @Param("recipientId") Integer recipientId);

    int markRead(@Param("id") Integer id,
                 @Param("recipientType") String recipientType,
                 @Param("recipientId") Integer recipientId);

    int markAllRead(@Param("recipientType") String recipientType,
                    @Param("recipientId") Integer recipientId);

    int deleteByIdAndRecipient(@Param("id") Integer id,
                               @Param("recipientType") String recipientType,
                               @Param("recipientId") Integer recipientId);

    int deleteAllRead(@Param("recipientType") String recipientType,
                      @Param("recipientId") Integer recipientId);
}
