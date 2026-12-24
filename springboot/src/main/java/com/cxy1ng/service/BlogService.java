package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.entity.Blog;
import com.cxy1ng.entity.BlogReport;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.BlogInteractionMapper;
import com.cxy1ng.mapper.BlogMapper;
import com.cxy1ng.utils.BlogContentSanitizer;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 理财博客核心业务逻辑服务
 */
@Service
public class BlogService {

    public static final int MAX_REPUBLISH_COUNT = 2;
    public static final Set<String> VALID_VISIBILITIES = Set.of("PRIVATE", "FRIENDS", "PUBLIC");
    public static final Set<String> VALID_PRESET_GRADIENTS = Set.of(
            "gradient:neon-aurora",
            "gradient:azure-prism",
            "gradient:coral-sunset",
            "gradient:jade-aurora",
            "gradient:violet-bloom"
    );

    @Resource
    private BlogMapper blogMapper;

    @Resource
    private AdminMapper adminMapper;

    @Resource
    private BlogInteractionMapper blogInteractionMapper;

    @Resource
    private AuditLogService auditLogService;

    @Resource
    private NotificationService notificationService;

    @Resource
    private ContentModerationService contentModerationService;

    @Transactional(rollbackFor = Exception.class)
    public void add(Blog blog) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无法新建个人理财博客");
        }
        prepareAndValidateWrite(blog, true);
        blog.setUserId(currentUser.getId());
        blog.setDate(DateUtil.today());
        blog.setUpdatedAt(new Date());
        blogMapper.insert(blog);

        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    blog.getUserId(),
                    null,
                    "BLOG",
                    "CREATE",
                    blog.getId(),
                    null,
                    "新建理财博客 #" + blog.getId() + " (" + StrUtil.blankToDefault(blog.getTitle(), "-") + ")",
                    null,
                    null,
                    AuditLogService.snapshotBlog(blog),
                    true
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id) {
        deleteById(id, null);
    }

    /**
     * 软删除理财博客（冷静期内保留富文本图片以便无损回滚，物理销毁由定时清理器 30 天后执行）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            return;
        }
        if (isUser && !Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!isUser && StrUtil.isBlank(reason)) {
            throw new CustomException(400, "管理员删除理财博客必须填写操作理由");
        }
        String trimmedReason = StrUtil.trimToNull(reason);
        blogMapper.softDeleteById(
                id,
                StrUtil.blankToDefault(currentUser.getUsername(), "system"),
                trimmedReason,
                new Date()
        );
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BLOG",
                    "DELETE",
                    id,
                    null,
                    "删除理财博客 #" + id + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    trimmedReason,
                    AuditLogService.snapshotBlog(existing),
                    null,
                    true
            );
        }
        if (!isUser && notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "BLOG",
                    "DELETE",
                    id,
                    "您的理财博客已被管理员删除",
                    "理财博客「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id) + "」已被移除。",
                    trimmedReason
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> ids) {
        deleteBatch(ids, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> ids, String reason) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        if (!isUser && StrUtil.isBlank(reason)) {
            throw new CustomException(400, "管理员批量删除理财博客必须填写操作理由");
        }
        List<Blog> targets = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null) continue;
            Blog existing = blogMapper.selectById(id);
            if (existing == null) continue;
            if (isUser && !Objects.equals(existing.getUserId(), currentUser.getId())) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
            }
            targets.add(existing);
        }
        if (targets.isEmpty()) {
            return;
        }
        Date now = new Date();
        String operatorName = StrUtil.blankToDefault(currentUser.getUsername(), "system");
        String trimmedReason = StrUtil.trimToNull(reason);
        Map<Integer, List<Blog>> groupedByUser = new LinkedHashMap<>();
        for (Blog item : targets) {
            blogMapper.softDeleteById(item.getId(), operatorName, trimmedReason, now);
            groupedByUser.computeIfAbsent(item.getUserId(), k -> new ArrayList<>()).add(item);
        }
        for (Map.Entry<Integer, List<Blog>> entry : groupedByUser.entrySet()) {
            Integer targetUserId = entry.getKey();
            List<Integer> blogIds = entry.getValue().stream().map(Blog::getId).toList();
            if (auditLogService != null) {
                auditLogService.record(
                        currentUser,
                        "USER",
                        targetUserId,
                        null,
                        "BLOG",
                        "BATCH_DELETE",
                        blogIds.size() == 1 ? blogIds.get(0) : null,
                        blogIds,
                        "批量删除理财博客 " + blogIds.size() + " 篇",
                        trimmedReason,
                        null,
                        null,
                        true
                );
            }
            if (!isUser && notificationService != null && targetUserId != null) {
                notificationService.notifyUser(
                        targetUserId,
                        currentUser,
                        "BLOG",
                        "BATCH_DELETE",
                        blogIds.isEmpty() ? null : blogIds.get(0),
                        "您的 " + blogIds.size() + " 篇理财博客已被管理员批量删除",
                        "共涉及理财博客 " + blogIds.size() + " 篇（编号：" + blogIds + "）。",
                        trimmedReason
                );
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateById(Blog blog) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权编辑用户理财博客，可执行隐藏至小黑屋或删除操作");
        }
        if (blog == null || blog.getId() == null) {
            throw new CustomException(400, "理财博客 ID 不能为空");
        }
        Blog existing = blogMapper.selectById(blog.getId());
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        prepareAndValidateWrite(blog, false);
        blog.setUserId(existing.getUserId());
        blog.setUpdatedAt(new Date());
        String beforeSnap = AuditLogService.snapshotBlog(existing);
        blogMapper.updateById(blog);

        if (auditLogService != null) {
            Blog updated = blogMapper.selectById(blog.getId());
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BLOG",
                    "UPDATE",
                    blog.getId(),
                    null,
                    "编辑理财博客 #" + blog.getId() + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    null,
                    beforeSnap,
                    AuditLogService.snapshotBlog(updated),
                    true
            );
        }
    }

    /**
     * 管理员将理财博客隐藏至「小黑屋」（最多允许用户二次整改重发 2 次；满 2 次后禁止再隐藏）
     */
    @Transactional(rollbackFor = Exception.class)
    public void hideById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "隐藏理财博客必须填写操作理由");
        }
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        if (Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该理财博客已在小黑屋中");
        }
        int rep = existing.getRepublishCount() != null ? existing.getRepublishCount() : 0;
        if (rep >= MAX_REPUBLISH_COUNT) {
            throw new CustomException(400, "该博客已达到最多 2 次整改上限，不可再次隐藏，请直接执行删除");
        }
        String trimmedReason = reason.trim();
        String beforeSnap = AuditLogService.snapshotBlog(existing);
        blogMapper.hideById(id, trimmedReason, currentUser.getUsername(), new Date());
        Blog after = blogMapper.selectById(id);
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BLOG",
                    "HIDE",
                    id,
                    null,
                    "隐藏理财博客至小黑屋 #" + id + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    trimmedReason,
                    beforeSnap,
                    AuditLogService.snapshotBlog(after),
                    true
            );
        }
        if (notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "BLOG",
                    "HIDE",
                    id,
                    "您的理财博客已被移入小黑屋",
                    "理财博客「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id)
                            + "」已被隐藏。您可前往小黑屋修改后重新发布（剩余可整改次数：" + (MAX_REPUBLISH_COUNT - rep) + " 次）。",
                    trimmedReason
            );
        }
    }

    /**
     * 管理员审核恢复小黑屋中的理财博客（不消耗用户整改次数）
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        if (!Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该理财博客当前未处于隐藏状态");
        }
        String finalReason = StrUtil.blankToDefault(StrUtil.trimToNull(reason), "管理员人工审核恢复显示");
        String beforeSnap = AuditLogService.snapshotBlog(existing);
        blogMapper.restoreHiddenById(id, false);
        Blog after = blogMapper.selectById(id);
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BLOG",
                    "RESTORE",
                    id,
                    null,
                    "从小黑屋恢复理财博客 #" + id + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    finalReason,
                    beforeSnap,
                    AuditLogService.snapshotBlog(after),
                    true
            );
        }
        if (notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "BLOG",
                    "RESTORE",
                    id,
                    "您的理财博客已从「小黑屋」恢复",
                    "理财博客「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id) + "」已恢复正常展示。",
                    finalReason
            );
        }
    }

    /**
     * 普通用户在小黑屋修改并重新发布理财博客（最多 2 次，发布后通知原处理管理员）
     */
    @Transactional(rollbackFor = Exception.class)
    public void republish(Blog blog) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role) || blog == null || blog.getId() == null) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Blog existing = blogMapper.selectById(blog.getId());
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该理财博客未处于小黑屋隐藏状态");
        }
        int rep = existing.getRepublishCount() != null ? existing.getRepublishCount() : 0;
        if (rep >= MAX_REPUBLISH_COUNT) {
            throw new CustomException(400, "已达到最多 2 次修改重发上限，无法继续重发");
        }
        prepareAndValidateWrite(blog, false);
        String hiddenBy = existing.getHiddenBy();
        String beforeSnap = AuditLogService.snapshotBlog(existing);
        blog.setUserId(existing.getUserId());
        blog.setUpdatedAt(new Date());
        blogMapper.updateById(blog);
        blogMapper.restoreHiddenById(existing.getId(), true);
        Blog after = blogMapper.selectById(existing.getId());

        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BLOG",
                    "REPUBLISH",
                    existing.getId(),
                    null,
                    "小黑屋整改重发理财博客 #" + existing.getId() + "（第 " + (rep + 1) + "/" + MAX_REPUBLISH_COUNT + " 次）",
                    null,
                    beforeSnap,
                    AuditLogService.snapshotBlog(after),
                    true
            );
        }
        if (notificationService != null && StrUtil.isNotBlank(hiddenBy) && adminMapper != null) {
            Admin hiddenAdmin = adminMapper.selectByUsername(hiddenBy);
            if (hiddenAdmin != null && hiddenAdmin.getId() != null) {
                notificationService.notifyAdmin(
                        hiddenAdmin.getId(),
                        currentUser,
                        "BLOG",
                        "REPUBLISH",
                        existing.getId(),
                        "用户已整改并重新发布理财博客",
                        "用户 " + currentUser.getUsername() + " 已修改理财博客「"
                                + StrUtil.blankToDefault(after != null ? after.getTitle() : existing.getTitle(), "#" + existing.getId())
                                + "」并重新发布（第 " + (rep + 1) + "/" + MAX_REPUBLISH_COUNT + " 次）。",
                        "用户完成整改重发"
                );
            }
        }
    }

    public Blog selectById(Integer id) {
        Account currentUser = TokenUtils.getCurrentUser();
        Blog blog = blogMapper.selectDetailById(id);
        if (blog == null) {
            blog = blogMapper.selectById(id);
        }
        if (blog == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        assertReadable(blog, currentUser);
        if (blogInteractionMapper != null && currentUser != null && currentUser.getId() != null
                && PermEnum.USER.equals(PermEnum.getRoleByPerm(currentUser.getPerm()))) {
            blog.setCurrentReaction(blogInteractionMapper.selectReactionType(id, currentUser.getId()));
            blog.setFavorited(blogInteractionMapper.countFavorite(id, currentUser.getId()) > 0);
            blog.setReported(blogInteractionMapper.countReportByUser(id, currentUser.getId()) > 0);
        }
        return blog;
    }

    /**
     * 作者本人快速更新博客可见范围（PRIVATE / FRIENDS / PUBLIC）
     */
    @Transactional(rollbackFor = Exception.class)
    public String updateVisibility(Integer id, String visibility) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权调整用户博客可见范围");
        }
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        String normalized = normalizeVisibility(visibility, false);
        if (!"PRIVATE".equals(normalized) && contentModerationService != null) {
            contentModerationService.assertCleanPlain("博客标题", existing.getTitle());
            contentModerationService.assertCleanPlain("博客正文",
                    BlogContentSanitizer.extractModerationText(existing.getContent()));
        }
        String beforeSnap = AuditLogService.snapshotBlog(existing);
        blogMapper.updateVisibility(id, normalized, new Date());
        if (auditLogService != null) {
            Blog after = blogMapper.selectById(id);
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BLOG",
                    "UPDATE",
                    id,
                    null,
                    "调整博客可见范围 #" + id + " -> " + normalized,
                    null,
                    beforeSnap,
                    AuditLogService.snapshotBlog(after),
                    true
            );
        }
        return normalized;
    }

    /**
     * 登记详情页浏览量（作者本人浏览不计入访客增量）
     */
    public Integer recordView(Integer id) {
        Account currentUser = TokenUtils.getCurrentUser();
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        if (!isAuthorAccount(existing, currentUser)) {
            blogMapper.incrementViewCount(id);
            Blog refreshed = blogMapper.selectById(id);
            return refreshed != null && refreshed.getViewCount() != null ? refreshed.getViewCount() : 0;
        }
        return existing.getViewCount() != null ? existing.getViewCount() : 0;
    }

    /**
     * 切换博客点赞/点踩状态（同一状态再点即取消，互斥切换）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleReaction(Integer id, String type) {
        Account currentUser = TokenUtils.getCurrentUser();
        assertRegularUser(currentUser, "管理员账户不参与赞踩表态");
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        String targetType = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!"LIKE".equals(targetType) && !"DISLIKE".equals(targetType)) {
            throw new CustomException(400, "不支持的表态类型");
        }
        String current = blogInteractionMapper.selectReactionType(id, currentUser.getId());
        String finalReaction;
        if (targetType.equals(current)) {
            blogInteractionMapper.deleteReaction(id, currentUser.getId());
            finalReaction = null;
        } else {
            blogInteractionMapper.upsertReaction(id, currentUser.getId(), targetType);
            finalReaction = targetType;
        }
        blogInteractionMapper.syncBlogCounters(id);
        Blog refreshed = blogMapper.selectById(id);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("currentReaction", finalReaction);
        res.put("likeCount", refreshed != null && refreshed.getLikeCount() != null ? refreshed.getLikeCount() : 0);
        res.put("dislikeCount", refreshed != null && refreshed.getDislikeCount() != null ? refreshed.getDislikeCount() : 0);
        return res;
    }

    /**
     * 切换博客收藏状态
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleFavorite(Integer id) {
        Account currentUser = TokenUtils.getCurrentUser();
        assertRegularUser(currentUser, "管理员账户不参与收藏操作");
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        boolean already = blogInteractionMapper.countFavorite(id, currentUser.getId()) > 0;
        boolean nextState;
        if (already) {
            blogInteractionMapper.deleteFavorite(id, currentUser.getId());
            nextState = false;
        } else {
            blogInteractionMapper.insertFavorite(id, currentUser.getId());
            nextState = true;
        }
        blogInteractionMapper.syncBlogCounters(id);
        Blog refreshed = blogMapper.selectById(id);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("favorited", nextState);
        res.put("favoriteCount", refreshed != null && refreshed.getFavoriteCount() != null ? refreshed.getFavoriteCount() : 0);
        return res;
    }

    /**
     * 提交博客举报工单并通知平台管理员
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitReport(Integer id, List<String> reasonTags, String reasonDetail) {
        Account currentUser = TokenUtils.getCurrentUser();
        assertRegularUser(currentUser, "管理员请直接执行隐藏或删除治理操作");
        Blog existing = blogMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财博客不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        if (isAuthorAccount(existing, currentUser)) {
            throw new CustomException(400, "无法举报自己发布的理财博客");
        }
        if (blogInteractionMapper.countReportByUser(id, currentUser.getId()) > 0) {
            throw new CustomException(400, "您已提交过针对该博客的举报，请勿重复提交");
        }
        List<String> cleanTags = new ArrayList<>();
        if (reasonTags != null) {
            for (String tag : reasonTags) {
                String trimmed = StrUtil.trimToNull(tag);
                if (trimmed != null && !cleanTags.contains(trimmed)) {
                    cleanTags.add(trimmed.length() > 40 ? trimmed.substring(0, 40) : trimmed);
                }
            }
        }
        String trimmedDetail = StrUtil.trimToNull(reasonDetail);
        if (cleanTags.isEmpty() && trimmedDetail == null) {
            throw new CustomException(400, "请至少选择一项举报理由或填写补充说明");
        }
        if (trimmedDetail != null && trimmedDetail.length() > 300) {
            trimmedDetail = trimmedDetail.substring(0, 300);
        }
        if (contentModerationService != null && trimmedDetail != null) {
            contentModerationService.assertCleanPlain("举报说明", trimmedDetail);
        }
        String tagsJoined = cleanTags.isEmpty() ? "其他原因" : String.join("、", cleanTags);
        BlogReport report = new BlogReport();
        report.setBlogId(id);
        report.setReporterId(currentUser.getId());
        report.setReasonTags(tagsJoined);
        report.setReasonDetail(trimmedDetail);
        report.setStatus("PENDING");
        blogInteractionMapper.insertReport(report);
        blogInteractionMapper.syncBlogCounters(id);

        if (notificationService != null && adminMapper != null) {
            List<Admin> admins = adminMapper.selectAll(new Admin());
            if (admins != null) {
                String summaryReason = trimmedDetail != null ? tagsJoined + "：" + trimmedDetail : tagsJoined;
                for (Admin admin : admins) {
                    if (admin.getId() != null) {
                        notificationService.notifyAdmin(
                                admin.getId(),
                                currentUser,
                                "BLOG",
                                "REPORT",
                                id,
                                "收到新的理财博客举报工单",
                                "博客「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id)
                                        + "」被用户 " + currentUser.getUsername() + " 举报，请前往审核处理。",
                                summaryReason
                        );
                    }
                }
            }
        }

        Blog refreshed = blogMapper.selectById(id);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("reported", true);
        res.put("reportCount", refreshed != null && refreshed.getReportCount() != null ? refreshed.getReportCount() : 1);
        return res;
    }

    private void prepareAndValidateWrite(Blog blog, boolean isCreate) {
        if (blog == null) {
            throw new CustomException(400, "提交数据不能为空");
        }
        if (StrUtil.isBlank(blog.getTitle())) {
            throw new CustomException(400, "博客标题不能为空");
        }
        blog.setTitle(blog.getTitle().trim());
        if (blog.getCover() != null) {
            String trimmedCover = blog.getCover().trim();
            if (!trimmedCover.isEmpty() && !isValidImageUrl(trimmedCover)) {
                throw new CustomException(400, "博客封面图地址格式不合法");
            }
            blog.setCover(trimmedCover);
        }
        if (isCreate && StrUtil.isBlank(blog.getCover())) {
            throw new CustomException(400, "请先上传博客封面图或选择默认渐变");
        }
        if (blog.getBanner() != null) {
            String trimmedBanner = blog.getBanner().trim();
            if (!trimmedBanner.isEmpty() && !isValidImageUrl(trimmedBanner)) {
                throw new CustomException(400, "展示页背景图地址格式不合法");
            }
            blog.setBanner(trimmedBanner);
        }
        if (isCreate || blog.getVisibility() != null) {
            blog.setVisibility(normalizeVisibility(blog.getVisibility(), isCreate));
        }
        String sanitizedContent = BlogContentSanitizer.sanitizeContentHtml(blog.getContent());
        blog.setContent(sanitizedContent);
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("博客标题", blog.getTitle());
            contentModerationService.assertCleanPlain(
                    "博客正文",
                    BlogContentSanitizer.extractModerationText(sanitizedContent)
            );
        }
    }

    private String normalizeVisibility(String visibility, boolean defaultPrivate) {
        if (StrUtil.isBlank(visibility)) {
            if (defaultPrivate) return "PRIVATE";
            throw new CustomException(400, "请选择可见范围");
        }
        String upper = visibility.trim().toUpperCase(Locale.ROOT);
        if (!VALID_VISIBILITIES.contains(upper)) {
            throw new CustomException(400, "可见范围仅支持 PRIVATE / FRIENDS / PUBLIC");
        }
        return upper;
    }

    private boolean isValidImageUrl(String url) {
        if (VALID_PRESET_GRADIENTS.contains(url)) {
            return true;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("/files/");
    }

    private boolean isAuthorAccount(Blog blog, Account currentUser) {
        if (blog == null || currentUser == null || currentUser.getId() == null) {
            return false;
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        return PermEnum.USER.equals(role) && Objects.equals(blog.getUserId(), currentUser.getId());
    }

    private void assertRegularUser(Account currentUser, String adminMsg) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        if (!PermEnum.USER.equals(PermEnum.getRoleByPerm(currentUser.getPerm()))) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, adminMsg);
        }
    }

    private void assertReadable(Blog blog, Account currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isAdmin = !PermEnum.USER.equals(role);
        boolean isAuthor = isAuthorAccount(blog, currentUser);
        if (Integer.valueOf(1).equals(blog.getIsHidden())) {
            if (!isAuthor && !isAdmin) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "该博客正在整改审核中，暂不可访问");
            }
            return;
        }
        if (isAuthor || isAdmin) {
            return;
        }
        String vis = StrUtil.blankToDefault(blog.getVisibility(), "PRIVATE").toUpperCase(Locale.ROOT);
        if ("PRIVATE".equals(vis)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "该博客设为仅作者自己可见");
        }
    }

    public List<Blog> selectAll(Blog blog) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role)) {
                if (blog == null) blog = new Blog();
                blog.setUserId(currentUser.getId());
            }
        }
        if (blog != null && blog.getIsHidden() == null) {
            blog.setIsHidden(0);
        }
        return blogMapper.selectAll(blog);
    }

    public PageInfo<Blog> selectPage(Blog blog, Integer pageNum, Integer pageSize) {
        if (blog == null) blog = new Blog();
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.USER)) {
            blog.setUserId(currentUser.getId());
        }
        if (blog.getIsHidden() == null) {
            blog.setIsHidden(0);
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Blog> list = blogMapper.selectAll(blog);
        return PageInfo.of(list);
    }

    /**
     * 分页查询「小黑屋」中被隐藏的理财博客
     */
    public PageInfo<Blog> selectBlackRoomPage(Blog blog, Integer pageNum, Integer pageSize) {
        if (blog == null) blog = new Blog();
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            blog.setUserId(currentUser.getId());
        }
        blog.setIsHidden(1);
        PageHelper.startPage(pageNum, pageSize);
        List<Blog> list = blogMapper.selectAll(blog);
        return PageInfo.of(list);
    }

}
