package com.cxy1ng.controller;

import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.Result;
import com.cxy1ng.entity.Plan;
import com.cxy1ng.entity.PlanMember;
import com.cxy1ng.service.PlanService;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/plans", "/plan"})
public class PlanController {

    @Resource
    private PlanService planService;

    @PostMapping({"", "/add", "/insert"})
    public Result add(@RequestBody Plan plan) {
        planService.add(plan);
        return Result.success();
    }

    @DeleteMapping({"/{id}", "/delete/{id}"})
    public Result deleteById(@PathVariable Integer id,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) Map<String, Object> body) {
        String finalReason = StrUtil.isNotBlank(reason)
                ? reason
                : (body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null);
        planService.deleteById(id, finalReason);
        return Result.success();
    }

    @DeleteMapping({"", "/batch", "/delete/batch"})
    public Result deleteBatch(@RequestParam(value = "reason", required = false) String queryReason,
                              @RequestBody Object body) {
        List<Integer> ids = new ArrayList<>();
        String finalReason = queryReason;
        if (body instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item != null) ids.add(Integer.valueOf(String.valueOf(item)));
            }
        } else if (body instanceof Map<?, ?> map) {
            Object rawIds = map.get("ids");
            if (rawIds instanceof List<?> idList) {
                for (Object item : idList) {
                    if (item != null) ids.add(Integer.valueOf(String.valueOf(item)));
                }
            }
            if (StrUtil.isBlank(finalReason) && map.get("reason") != null) {
                finalReason = String.valueOf(map.get("reason"));
            }
        }
        planService.deleteBatch(ids, finalReason);
        return Result.success();
    }

    @PutMapping({"", "/{id}", "/update"})
    public Result updateById(@PathVariable(required = false) Integer id, @RequestBody Plan plan) {
        if (id != null) {
            plan.setId(id);
        }
        planService.updateById(plan);
        return Result.success();
    }

    /**
     * 管理员将存钱计划隐藏至「小黑屋」
     */
    @PutMapping("/{id}/hide")
    public Result hideById(@PathVariable Integer id, @RequestBody(required = false) Map<String, Object> body) {
        String reason = body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        planService.hideById(id, reason);
        return Result.success();
    }

    /**
     * 管理员审核恢复「小黑屋」中的存钱计划
     */
    @PutMapping("/{id}/restore")
    public Result restoreById(@PathVariable Integer id, @RequestBody(required = false) Map<String, Object> body) {
        String reason = body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        planService.restoreById(id, reason);
        return Result.success();
    }

    /**
     * 普通用户修改小黑屋中的存钱计划并重新发布
     */
    @PutMapping("/{id}/republish")
    public Result republish(@PathVariable Integer id, @RequestBody Plan plan) {
        plan.setId(id);
        planService.republish(plan);
        return Result.success();
    }

    /**
     * 分页查询「小黑屋」中被隐藏的存钱计划
     */
    @GetMapping("/black-room")
    public Result selectBlackRoom(Plan plan,
                                  @RequestParam(defaultValue = "1") Integer pageNum,
                                  @RequestParam(defaultValue = "10") Integer pageSize) {
        PageInfo<Plan> page = planService.selectBlackRoomPage(plan, pageNum, pageSize);
        return Result.success(page);
    }

    /**
     * 通过邀请码申请或直接加入多人共攒存钱计划（社交共攒预埋接口）
     */
    @PostMapping("/collab/join")
    public Result joinSharedPlan(@RequestBody Map<String, Object> body) {
        String code = body != null && body.get("inviteCode") != null ? String.valueOf(body.get("inviteCode")) : "";
        return Result.success(planService.joinByInviteCode(code));
    }

    /**
     * 查询多人共攒计划成员与个人贡献汇总
     */
    @GetMapping("/{id}/members")
    public Result getPlanMembers(@PathVariable Integer id) {
        List<PlanMember> members = planService.getPlanMembers(id);
        return Result.success(members);
    }

    /**
     * 刷新多人共攒计划邀请码（仅发起人可操作）
     */
    @PostMapping("/{id}/invite-code/refresh")
    public Result refreshInviteCode(@PathVariable Integer id) {
        return Result.success(planService.refreshInviteCode(id));
    }

    /**
     * 共攒成员审批、移出或成员主动退出
     */
    @PutMapping("/{id}/members/{targetUserId}")
    public Result handleMemberAction(@PathVariable Integer id,
                                     @PathVariable Integer targetUserId,
                                     @RequestBody(required = false) Map<String, Object> body) {
        String action = body != null && body.get("action") != null ? String.valueOf(body.get("action")) : "";
        planService.handleMemberAction(id, targetUserId, action);
        return Result.success();
    }

    @GetMapping({"/{id}", "/selectById/{id}"})
    public Result selectById(@PathVariable Integer id) {
        Plan plan = planService.selectById(id);
        return Result.success(plan);
    }

    @GetMapping({"/all", "/selectAll"})
    public Result selectAll(Plan plan) {
        List<Plan> list = planService.selectAll(plan);
        return Result.success(list);
    }

    @GetMapping({"", "/selectPage"})
    public Result selectPage(Plan plan,
                             @RequestParam(defaultValue = "1") Integer pageNum,
                             @RequestParam(defaultValue = "10") Integer pageSize) {
        PageInfo<Plan> page = planService.selectPage(plan, pageNum, pageSize);
        return Result.success(page);
    }

}
