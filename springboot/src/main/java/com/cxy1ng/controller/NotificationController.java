package com.cxy1ng.controller;

import com.cxy1ng.common.Result;
import com.cxy1ng.entity.Notification;
import com.cxy1ng.service.NotificationService;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 个人消息通知中心控制器（导航栏铃铛与通知历史页面接口）
 */
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    @Resource
    private NotificationService notificationService;

    @GetMapping("/summary")
    public Result summary() {
        return Result.success(notificationService.getMySummary());
    }

    @GetMapping
    public Result list(@RequestParam(defaultValue = "1") Integer pageNum,
                       @RequestParam(defaultValue = "10") Integer pageSize,
                       @RequestParam(required = false) Integer isRead,
                       @RequestParam(required = false) String module) {
        PageInfo<Notification> page = notificationService.selectMyPage(pageNum, pageSize, isRead, module);
        return Result.success(page);
    }

    @PutMapping("/{id}/read")
    public Result markRead(@PathVariable Integer id) {
        notificationService.markRead(id);
        return Result.success();
    }

    @PutMapping("/read-all")
    public Result markAllRead() {
        notificationService.markAllRead();
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Integer id) {
        notificationService.deleteMyNotification(id);
        return Result.success();
    }

    @DeleteMapping("/read")
    public Result clearRead() {
        notificationService.clearMyRead();
        return Result.success();
    }
}
