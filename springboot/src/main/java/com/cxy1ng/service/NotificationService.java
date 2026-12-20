package com.cxy1ng.service;

import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Notification;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.NotificationMapper;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人消息通知中心服务
 * <p>
 * 负责管理员/系统向指定普通用户或管理员发送私密操作通知，并管理通知历史与已读状态。
 */
@Service
public class NotificationService {

    public static final String RECIPIENT_USER = "USER";
    public static final String RECIPIENT_ADMIN = "ADMIN";

    @Resource
    private NotificationMapper notificationMapper;

    /**
     * 向普通用户发送站内通知
     */
    public void notifyUser(Integer userId, Account sender, String module, String action,
                           Integer targetId, String title, String content, String reason) {
        if (userId == null) return;
        send(RECIPIENT_USER, userId, sender, module, action, targetId, title, content, reason);
    }

    /**
     * 向管理员发送站内通知（如超级管理员执行封禁、解封、删除或回滚等操作）
     */
    public void notifyAdmin(Integer adminId, Account sender, String module, String action,
                            Integer targetId, String title, String content, String reason) {
        if (adminId == null) return;
        send(RECIPIENT_ADMIN, adminId, sender, module, action, targetId, title, content, reason);
    }

    /**
     * 通用通知持久化入口
     */
    public void send(String recipientType, Integer recipientId, Account sender,
                     String module, String action, Integer targetId,
                     String title, String content, String reason) {
        if (recipientId == null || StrUtil.isBlank(recipientType) || StrUtil.isBlank(title)) {
            return;
        }
        Notification notif = new Notification();
        notif.setRecipientType(recipientType);
        notif.setRecipientId(recipientId);
        if (sender != null) {
            notif.setSenderName(StrUtil.blankToDefault(sender.getUsername(), "system"));
            PermEnum role = sender.getPerm() != null ? PermEnum.getRoleByPerm(sender.getPerm()) : PermEnum.ADMIN;
            notif.setSenderRole(role.name());
        } else {
            notif.setSenderName("系统");
            notif.setSenderRole("SYSTEM");
        }
        notif.setModule(StrUtil.blankToDefault(module, "SYSTEM"));
        notif.setAction(StrUtil.blankToDefault(action, "NOTICE"));
        notif.setTargetId(targetId);
        notif.setTitle(title);
        notif.setContent(content);
        notif.setReason(StrUtil.trimToNull(reason));
        notif.setIsRead(0);
        notif.setCreateTime(new Date());
        notificationMapper.insert(notif);
    }

    /**
     * 分页查询当前登录账号的通知历史（严格隔离仅限本人）
     */
    public PageInfo<Notification> selectMyPage(Integer pageNum, Integer pageSize, Integer isRead, String module) {
        Account currentUser = requireCurrentUser();
        String recipientType = resolveRecipientType(currentUser);
        PageHelper.startPage(pageNum, pageSize);
        List<Notification> list = notificationMapper.selectList(recipientType, currentUser.getId(), isRead, module);
        return PageInfo.of(list);
    }

    /**
     * 获取顶栏铃铛摘要（未读总数 + 最近 8 条消息）
     */
    public Map<String, Object> getMySummary() {
        Account currentUser = requireCurrentUser();
        String recipientType = resolveRecipientType(currentUser);
        int unreadCount = notificationMapper.countUnread(recipientType, currentUser.getId());
        PageHelper.startPage(1, 8);
        List<Notification> recent = notificationMapper.selectList(recipientType, currentUser.getId(), null, null);
        Map<String, Object> res = new HashMap<>();
        res.put("unreadCount", unreadCount);
        res.put("recent", recent);
        return res;
    }

    public void markRead(Integer id) {
        if (id == null) return;
        Account currentUser = requireCurrentUser();
        notificationMapper.markRead(id, resolveRecipientType(currentUser), currentUser.getId());
    }

    public void markAllRead() {
        Account currentUser = requireCurrentUser();
        notificationMapper.markAllRead(resolveRecipientType(currentUser), currentUser.getId());
    }

    public void deleteMyNotification(Integer id) {
        if (id == null) return;
        Account currentUser = requireCurrentUser();
        notificationMapper.deleteByIdAndRecipient(id, resolveRecipientType(currentUser), currentUser.getId());
    }

    public void clearMyRead() {
        Account currentUser = requireCurrentUser();
        notificationMapper.deleteAllRead(resolveRecipientType(currentUser), currentUser.getId());
    }

    public static String resolveRecipientType(Account account) {
        if (account == null || account.getPerm() == null) {
            return RECIPIENT_USER;
        }
        PermEnum role = PermEnum.getRoleByPerm(account.getPerm());
        return (PermEnum.ADMIN.equals(role) || PermEnum.SUPER_ADMIN.equals(role)) ? RECIPIENT_ADMIN : RECIPIENT_USER;
    }

    private Account requireCurrentUser() {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        return currentUser;
    }
}
