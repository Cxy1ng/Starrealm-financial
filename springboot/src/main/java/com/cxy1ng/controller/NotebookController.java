package com.cxy1ng.controller;

import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.Result;
import com.cxy1ng.entity.Notebook;
import com.cxy1ng.service.NotebookMediaResolveService;
import com.cxy1ng.service.NotebookService;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping({"/notebooks", "/notebook"})
public class NotebookController {

    @Resource
    private NotebookService notebookService;

    @Resource
    private NotebookMediaResolveService notebookMediaResolveService;

    /**
     * 解析外部音乐/视频链接元数据（仅限网易云音乐、Bilibili、YouTube 白名单域名）
     */
    @GetMapping("/media/resolve")
    public Result resolveMedia(@RequestParam("url") String url) {
        return Result.success(notebookMediaResolveService.resolveMediaInput(url));
    }

    /**
     * 获取网易云单曲尽可能高音质（最高 320kbps）公开直链
     */
    @GetMapping("/media/netease/audio")
    public Result resolveNeteaseAudio(@RequestParam("songId") String songId) {
        return Result.success(notebookMediaResolveService.resolveNeteaseAudioStream(songId));
    }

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

    /**
     * 调整日记可见范围（作者本人）
     */
    @RequestMapping(value = "/{id}/visibility", method = {RequestMethod.PUT, RequestMethod.PATCH})
    public Result updateVisibility(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        String visibility = body != null && body.get("visibility") != null ? String.valueOf(body.get("visibility")) : null;
        String finalVisibility = notebookService.updateVisibility(id, visibility);
        return Result.success(Map.of("visibility", finalVisibility));
    }

    /**
     * 登记详情页浏览量
     */
    @PostMapping("/{id}/view")
    public Result recordView(@PathVariable Integer id) {
        Integer viewCount = notebookService.recordView(id);
        return Result.success(Map.of("viewCount", viewCount));
    }

    /**
     * 切换赞/踩状态
     */
    @PostMapping("/{id}/reaction")
    public Result toggleReaction(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        String type = body != null && body.get("type") != null ? String.valueOf(body.get("type")) : null;
        return Result.success(notebookService.toggleReaction(id, type));
    }

    /**
     * 切换收藏状态
     */
    @PostMapping("/{id}/favorite")
    public Result toggleFavorite(@PathVariable Integer id) {
        return Result.success(notebookService.toggleFavorite(id));
    }

    /**
     * 提交举报（支持多选标签与补充说明）
     */
    @PostMapping("/{id}/report")
    @SuppressWarnings("unchecked")
    public Result submitReport(@PathVariable Integer id, @RequestBody(required = false) Map<String, Object> body) {
        List<String> reasonTags = null;
        String reasonDetail = null;
        if (body != null) {
            Object rawTags = body.get("reasonTags");
            if (rawTags instanceof List<?> list) {
                reasonTags = list.stream().filter(Objects::nonNull).map(String::valueOf).toList();
            }
            if (body.get("reasonDetail") != null) {
                reasonDetail = String.valueOf(body.get("reasonDetail"));
            }
        }
        return Result.success(notebookService.submitReport(id, reasonTags, reasonDetail));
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
