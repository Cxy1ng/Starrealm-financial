package com.cxy1ng.controller;

import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.Result;
import com.cxy1ng.entity.Notebook;
import com.cxy1ng.service.NotebookService;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/notebooks", "/notebook"})
public class NotebookController {

    @Resource
    private NotebookService notebookService;

    @PostMapping({"", "/add", "/insert"})
    public Result add(@RequestBody Notebook notebook) {
        notebookService.add(notebook);
        return Result.success();
    }

    @DeleteMapping({"/{id}", "/delete/{id}"})
    public Result deleteById(@PathVariable Integer id,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) Map<String, Object> body) {
        String finalReason = StrUtil.isNotBlank(reason)
                ? reason
                : (body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null);
        notebookService.deleteById(id, finalReason);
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
        notebookService.deleteBatch(ids, finalReason);
        return Result.success();
    }

    @PutMapping({"", "/{id}", "/update"})
    public Result updateById(@PathVariable(required = false) Integer id, @RequestBody Notebook notebook) {
        if (id != null) {
            notebook.setId(id);
        }
        notebookService.updateById(notebook);
        return Result.success();
    }

    /**
     * 管理员将理财日记隐藏至「小黑屋」
     */
    @PutMapping("/{id}/hide")
    public Result hideById(@PathVariable Integer id, @RequestBody(required = false) Map<String, Object> body) {
        String reason = body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        notebookService.hideById(id, reason);
        return Result.success();
    }

    /**
     * 管理员审核恢复「小黑屋」中的理财日记
     */
    @PutMapping("/{id}/restore")
    public Result restoreById(@PathVariable Integer id, @RequestBody(required = false) Map<String, Object> body) {
        String reason = body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        notebookService.restoreById(id, reason);
        return Result.success();
    }

    /**
     * 普通用户修改小黑屋中的理财日记并重新发布
     */
    @PutMapping("/{id}/republish")
    public Result republish(@PathVariable Integer id, @RequestBody Notebook notebook) {
        notebook.setId(id);
        notebookService.republish(notebook);
        return Result.success();
    }

    /**
     * 分页查询「小黑屋」中被隐藏的理财日记
     */
    @GetMapping("/black-room")
    public Result selectBlackRoom(Notebook notebook,
                                  @RequestParam(defaultValue = "1") Integer pageNum,
                                  @RequestParam(defaultValue = "10") Integer pageSize) {
        PageInfo<Notebook> page = notebookService.selectBlackRoomPage(notebook, pageNum, pageSize);
        return Result.success(page);
    }

    @GetMapping({"/{id}", "/selectById/{id}"})
    public Result selectById(@PathVariable Integer id) {
        Notebook notebook = notebookService.selectById(id);
        return Result.success(notebook);
    }

    @GetMapping({"/all", "/selectAll"})
    public Result selectAll(Notebook notebook) {
        List<Notebook> list = notebookService.selectAll(notebook);
        return Result.success(list);
    }

    @GetMapping({"", "/selectPage"})
    public Result selectPage(Notebook notebook,
                             @RequestParam(defaultValue = "1") Integer pageNum,
                             @RequestParam(defaultValue = "10") Integer pageSize) {
        PageInfo<Notebook> page = notebookService.selectPage(notebook, pageNum, pageSize);
        return Result.success(page);
    }

}
