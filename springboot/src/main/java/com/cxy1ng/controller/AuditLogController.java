package com.cxy1ng.controller;

import com.cxy1ng.common.Result;
import com.cxy1ng.entity.AuditLog;
import com.cxy1ng.service.AuditLogService;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 全站操作审计与冷静期撤回控制器（「陶片放逐」页面接口）
 */
@RestController
@RequestMapping("/audit-logs")
public class AuditLogController {

    @Resource
    private AuditLogService auditLogService;

    @GetMapping
    public Result page(@RequestParam(defaultValue = "1") Integer pageNum,
                       @RequestParam(defaultValue = "10") Integer pageSize,
                       @RequestParam(required = false) String module,
                       @RequestParam(required = false) String action,
                       @RequestParam(required = false) String rollbackStatus,
                       @RequestParam(required = false) String keyword) {
        PageInfo<AuditLog> page = auditLogService.selectPage(pageNum, pageSize, module, action, rollbackStatus, keyword);
        return Result.success(page);
    }

    @PostMapping("/{id}/rollback")
    public Result rollbackSingle(@PathVariable Integer id) {
        auditLogService.rollbackSingle(id);
        return Result.success();
    }

    @PostMapping("/rollback/batch")
    public Result rollbackBatch(@RequestBody List<Integer> ids) {
        return Result.success(auditLogService.rollbackBatch(ids));
    }
}
