package com.cxy1ng.controller;

import com.cxy1ng.common.Result;
import com.cxy1ng.entity.LoginSession;
import com.cxy1ng.service.LoginSessionService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 个人登录设备与会话信任管理控制器
 */
@RestController
@RequestMapping({"/auth/sessions", "/login-sessions"})
public class LoginSessionController {

    @Resource
    private LoginSessionService loginSessionService;

    @GetMapping
    public Result listMySessions() {
        List<LoginSession> list = loginSessionService.listMyRecentSessions();
        long activeCount = list.stream().filter(s -> "ACTIVE".equals(s.getStatus())).count();
        long otherActiveCount = list.stream()
                .filter(s -> "ACTIVE".equals(s.getStatus()) && !Boolean.TRUE.equals(s.getCurrent()))
                .count();
        return Result.success(Map.of(
                "list", list,
                "activeCount", activeCount,
                "otherActiveCount", otherActiveCount
        ));
    }

    @DeleteMapping("/others")
    public Result revokeOthers() {
        int revokedCount = loginSessionService.revokeOtherSessions();
        return Result.success(Map.of("revokedCount", revokedCount));
    }

    @DeleteMapping("/{id}")
    public Result revokeOne(@PathVariable Integer id) {
        loginSessionService.revokeOtherSessionById(id);
        return Result.success();
    }
}
