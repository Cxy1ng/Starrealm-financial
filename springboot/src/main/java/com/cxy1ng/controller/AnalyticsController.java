package com.cxy1ng.controller;

import com.cxy1ng.common.Result;
import com.cxy1ng.service.AnalyticsService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 双端数据看板与个人活跃统计控制器
 */
@RestController
@RequestMapping("/analytics")
public class AnalyticsController {

    @Resource
    private AnalyticsService analyticsService;

    /**
     * 普通用户个人数据看板聚合接口
     */
    @GetMapping("/user/overview")
    public Result getUserOverview(@RequestParam(defaultValue = "90d") String range,
                                  @RequestParam(required = false) String start,
                                  @RequestParam(required = false) String end) {
        return Result.success(analyticsService.getUserOverview(range, start, end));
    }

    /**
     * 普通用户个人中心简介下方「全站账户使用概况与活跃日历」
     */
    @GetMapping("/user/profile-activity")
    public Result getUserProfileActivity() {
        return Result.success(analyticsService.getUserProfileActivity());
    }

    /**
     * 管理端全站运营与活跃监控看板聚合接口（严格返回平台级聚合统计）
     */
    @GetMapping("/admin/overview")
    public Result getAdminOverview(@RequestParam(defaultValue = "90d") String range,
                                   @RequestParam(required = false) String start,
                                   @RequestParam(required = false) String end) {
        return Result.success(analyticsService.getAdminOverview(range, start, end));
    }
}
