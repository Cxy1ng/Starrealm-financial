package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.entity.Notebook;
import com.cxy1ng.entity.NotebookReport;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.NotebookInteractionMapper;
import com.cxy1ng.mapper.NotebookMapper;
import com.cxy1ng.utils.NotebookContentSanitizer;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class NotebookService {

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
    private NotebookMapper notebookMapper;

    @Resource
    private AdminMapper adminMapper;

    @Resource
    private NotebookInteractionMapper notebookInteractionMapper;

    @Resource
    private AuditLogService auditLogService;

    @Resource
    private NotificationService notificationService;

    @Resource
    private ContentModerationService contentModerationService;

    @Transactional(rollbackFor = Exception.class)
    public void add(Notebook notebook) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无法新建个人理财日记");
        }
        prepareAndValidateWrite(notebook, true);
        notebook.setUserId(currentUser.getId());
        notebook.setDate(DateUtil.today());
        notebook.setUpdatedAt(new Date());
        notebookMapper.insert(notebook);

        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    notebook.getUserId(),
                    null,
                    "NOTEBOOK",
                    "CREATE",
                    notebook.getId(),
                    null,
                    "新建理财日记 #" + notebook.getId() + " (" + StrUtil.blankToDefault(notebook.getTitle(), "-") + ")",
                    null,
                    null,
                    AuditLogService.snapshotNotebook(notebook),
                    true
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id) {
        deleteById(id, null);
    }

    /**
     * 软删除理财日记（冷静期内保留富文本图片以便无损回滚，物理销毁由定时清理器 30 天后执行）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            return;
        }
        if (isUser && !Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!isUser && StrUtil.isBlank(reason)) {
            throw new CustomException(400, "管理员删除理财日记必须填写操作理由");
        }
        String trimmedReason = StrUtil.trimToNull(reason);
        notebookMapper.softDeleteById(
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
                    "NOTEBOOK",
                    "DELETE",
                    id,
                    null,
                    "删除理财日记 #" + id + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    trimmedReason,
                    AuditLogService.snapshotNotebook(existing),
                    null,
                    true
            );
        }
        if (!isUser && notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "NOTEBOOK",
                    "DELETE",
                    id,
                    "您的理财日记已被管理员删除",
                    "理财日记「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id) + "」已被移除。",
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
            throw new CustomException(400, "管理员批量删除理财日记必须填写操作理由");
        }
        List<Notebook> targets = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null) continue;
            Notebook existing = notebookMapper.selectById(id);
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
        Map<Integer, List<Notebook>> groupedByUser = new LinkedHashMap<>();
        for (Notebook nb : targets) {
            notebookMapper.softDeleteById(nb.getId(), operatorName, trimmedReason, now);
            groupedByUser.computeIfAbsent(nb.getUserId(), k -> new ArrayList<>()).add(nb);
        }
        for (Map.Entry<Integer, List<Notebook>> entry : groupedByUser.entrySet()) {
            Integer targetUserId = entry.getKey();
            List<Integer> nbIds = entry.getValue().stream().map(Notebook::getId).toList();
            if (auditLogService != null) {
                auditLogService.record(
                        currentUser,
                        "USER",
                        targetUserId,
                        null,
                        "NOTEBOOK",
                        "BATCH_DELETE",
                        nbIds.size() == 1 ? nbIds.get(0) : null,
                        nbIds,
                        "批量删除理财日记 " + nbIds.size() + " 篇",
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
                        "NOTEBOOK",
                        "BATCH_DELETE",
                        nbIds.isEmpty() ? null : nbIds.get(0),
                        "您的 " + nbIds.size() + " 篇理财日记已被管理员批量删除",
                        "共涉及理财日记 " + nbIds.size() + " 篇（编号：" + nbIds + "）。",
                        trimmedReason
                );
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateById(Notebook notebook) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权编辑用户理财日记，可执行隐藏至小黑屋或删除操作");
        }
        if (notebook == null || notebook.getId() == null) {
            throw new CustomException(400, "理财日记 ID 不能为空");
        }
        Notebook existing = notebookMapper.selectById(notebook.getId());
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        prepareAndValidateWrite(notebook, false);
        notebook.setUserId(existing.getUserId());
        notebook.setUpdatedAt(new Date());
        String beforeSnap = AuditLogService.snapshotNotebook(existing);
        notebookMapper.updateById(notebook);

        if (auditLogService != null) {
            Notebook updated = notebookMapper.selectById(notebook.getId());
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "NOTEBOOK",
                    "UPDATE",
                    notebook.getId(),
                    null,
                    "编辑理财日记 #" + notebook.getId() + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    null,
                    beforeSnap,
                    AuditLogService.snapshotNotebook(updated),
                    true
            );
        }
    }

    /**
     * 管理员将理财日记隐藏至「小黑屋」（最多允许用户二次整改重发 2 次；满 2 次后禁止再隐藏）
     */
    @Transactional(rollbackFor = Exception.class)
    public void hideById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "隐藏理财日记必须填写操作理由");
        }
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        if (Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该理财日记已在小黑屋中");
        }
        int rep = existing.getRepublishCount() != null ? existing.getRepublishCount() : 0;
        if (rep >= MAX_REPUBLISH_COUNT) {
            throw new CustomException(400, "该日记已达到最多 2 次整改上限，不可再次隐藏，请直接执行删除");
        }
        String trimmedReason = reason.trim();
        String beforeSnap = AuditLogService.snapshotNotebook(existing);
        notebookMapper.hideById(id, trimmedReason, currentUser.getUsername(), new Date());
        Notebook after = notebookMapper.selectById(id);
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "NOTEBOOK",
                    "HIDE",
                    id,
                    null,
                    "隐藏理财日记至小黑屋 #" + id + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    trimmedReason,
                    beforeSnap,
                    AuditLogService.snapshotNotebook(after),
                    true
            );
        }
        if (notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "NOTEBOOK",
                    "HIDE",
                    id,
                    "您的理财日记已被移入小黑屋",
                    "理财日记「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id)
                            + "」已被隐藏。您可前往小黑屋修改后重新发布（剩余可整改次数：" + (MAX_REPUBLISH_COUNT - rep) + " 次）。",
                    trimmedReason
            );
        }
    }

    /**
     * 管理员审核恢复小黑屋中的理财日记（不消耗用户整改次数）
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        if (!Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该理财日记当前未处于隐藏状态");
        }
        String finalReason = StrUtil.blankToDefault(StrUtil.trimToNull(reason), "管理员人工审核恢复显示");
        String beforeSnap = AuditLogService.snapshotNotebook(existing);
        notebookMapper.restoreHiddenById(id, false);
        Notebook after = notebookMapper.selectById(id);
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "NOTEBOOK",
                    "RESTORE",
                    id,
                    null,
                    "从小黑屋恢复理财日记 #" + id + " (" + StrUtil.blankToDefault(existing.getTitle(), "-") + ")",
                    finalReason,
                    beforeSnap,
                    AuditLogService.snapshotNotebook(after),
                    true
            );
        }
        if (notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "NOTEBOOK",
                    "RESTORE",
                    id,
                    "您的理财日记已从「小黑屋」恢复",
                    "理财日记「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id) + "」已恢复正常展示。",
                    finalReason
            );
        }
    }

    /**
     * 普通用户在小黑屋修改并重新发布理财日记（最多 2 次，发布后通知原处理管理员）
     */
    @Transactional(rollbackFor = Exception.class)
    public void republish(Notebook notebook) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role) || notebook == null || notebook.getId() == null) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Notebook existing = notebookMapper.selectById(notebook.getId());
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!Integer.valueOf(1).equals(existing.getIsHidden())) {
            throw new CustomException(400, "该理财日记未处于小黑屋隐藏状态");
        }
        int rep = existing.getRepublishCount() != null ? existing.getRepublishCount() : 0;
        if (rep >= MAX_REPUBLISH_COUNT) {
            throw new CustomException(400, "已达到最多 2 次修改重发上限，无法继续重发");
        }
        prepareAndValidateWrite(notebook, false);
        String hiddenBy = existing.getHiddenBy();
        String beforeSnap = AuditLogService.snapshotNotebook(existing);
        notebook.setUserId(existing.getUserId());
        notebook.setUpdatedAt(new Date());
        notebookMapper.updateById(notebook);
        notebookMapper.restoreHiddenById(existing.getId(), true);
        Notebook after = notebookMapper.selectById(existing.getId());

        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "NOTEBOOK",
                    "REPUBLISH",
                    existing.getId(),
                    null,
                    "小黑屋整改重发理财日记 #" + existing.getId() + "（第 " + (rep + 1) + "/" + MAX_REPUBLISH_COUNT + " 次）",
                    null,
                    beforeSnap,
                    AuditLogService.snapshotNotebook(after),
                    true
            );
        }
        if (notificationService != null && StrUtil.isNotBlank(hiddenBy) && adminMapper != null) {
            Admin hiddenAdmin = adminMapper.selectByUsername(hiddenBy);
            if (hiddenAdmin != null && hiddenAdmin.getId() != null) {
                notificationService.notifyAdmin(
                        hiddenAdmin.getId(),
                        currentUser,
                        "NOTEBOOK",
                        "REPUBLISH",
                        existing.getId(),
                        "用户已整改并重新发布理财日记",
                        "用户 " + currentUser.getUsername() + " 已修改理财日记「"
                                + StrUtil.blankToDefault(after != null ? after.getTitle() : existing.getTitle(), "#" + existing.getId())
                                + "」并重新发布（第 " + (rep + 1) + "/" + MAX_REPUBLISH_COUNT + " 次）。",
                        "用户完成整改重发"
                );
            }
        }
    }

    public Notebook selectById(Integer id) {
        Account currentUser = TokenUtils.getCurrentUser();
        Notebook nb = notebookMapper.selectDetailById(id);
        if (nb == null) {
            nb = notebookMapper.selectById(id);
        }
        if (nb == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        assertReadable(nb, currentUser);
        if (notebookInteractionMapper != null && currentUser != null && currentUser.getId() != null
                && PermEnum.USER.equals(PermEnum.getRoleByPerm(currentUser.getPerm()))) {
            nb.setCurrentReaction(notebookInteractionMapper.selectReactionType(id, currentUser.getId()));
            nb.setFavorited(notebookInteractionMapper.countFavorite(id, currentUser.getId()) > 0);
            nb.setReported(notebookInteractionMapper.countReportByUser(id, currentUser.getId()) > 0);
        }
        return nb;
    }

    /**
     * 作者本人快速更新日记可见范围（PRIVATE / FRIENDS / PUBLIC）
     */
    @Transactional(rollbackFor = Exception.class)
    public String updateVisibility(Integer id, String visibility) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权调整用户日记可见范围");
        }
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        String normalized = normalizeVisibility(visibility, false);
        if (!"PRIVATE".equals(normalized) && contentModerationService != null) {
            contentModerationService.assertCleanPlain("日记标题", existing.getTitle());
            contentModerationService.assertCleanPlain("日记正文",
                    NotebookContentSanitizer.extractModerationText(existing.getContent()));
        }
        String beforeSnap = AuditLogService.snapshotNotebook(existing);
        notebookMapper.updateVisibility(id, normalized, new Date());
        if (auditLogService != null) {
            Notebook after = notebookMapper.selectById(id);
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "NOTEBOOK",
                    "UPDATE",
                    id,
                    null,
                    "调整日记可见范围 #" + id + " -> " + normalized,
                    null,
                    beforeSnap,
                    AuditLogService.snapshotNotebook(after),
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
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        if (!isAuthorAccount(existing, currentUser)) {
            notebookMapper.incrementViewCount(id);
            Notebook refreshed = notebookMapper.selectById(id);
            return refreshed != null && refreshed.getViewCount() != null ? refreshed.getViewCount() : 0;
        }
        return existing.getViewCount() != null ? existing.getViewCount() : 0;
    }

    /**
     * 切换日记点赞/点踩状态（同一状态再点即取消，互斥切换）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleReaction(Integer id, String type) {
        Account currentUser = TokenUtils.getCurrentUser();
        assertRegularUser(currentUser, "管理员账户不参与赞踩表态");
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        String targetType = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!"LIKE".equals(targetType) && !"DISLIKE".equals(targetType)) {
            throw new CustomException(400, "不支持的表态类型");
        }
        String current = notebookInteractionMapper.selectReactionType(id, currentUser.getId());
        String finalReaction;
        if (targetType.equals(current)) {
            notebookInteractionMapper.deleteReaction(id, currentUser.getId());
            finalReaction = null;
        } else {
            notebookInteractionMapper.upsertReaction(id, currentUser.getId(), targetType);
            finalReaction = targetType;
        }
        notebookInteractionMapper.syncNotebookCounters(id);
        Notebook refreshed = notebookMapper.selectById(id);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("currentReaction", finalReaction);
        res.put("likeCount", refreshed != null && refreshed.getLikeCount() != null ? refreshed.getLikeCount() : 0);
        res.put("dislikeCount", refreshed != null && refreshed.getDislikeCount() != null ? refreshed.getDislikeCount() : 0);
        return res;
    }

    /**
     * 切换日记收藏状态
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleFavorite(Integer id) {
        Account currentUser = TokenUtils.getCurrentUser();
        assertRegularUser(currentUser, "管理员账户不参与收藏操作");
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        boolean already = notebookInteractionMapper.countFavorite(id, currentUser.getId()) > 0;
        boolean nextState;
        if (already) {
            notebookInteractionMapper.deleteFavorite(id, currentUser.getId());
            nextState = false;
        } else {
            notebookInteractionMapper.insertFavorite(id, currentUser.getId());
            nextState = true;
        }
        notebookInteractionMapper.syncNotebookCounters(id);
        Notebook refreshed = notebookMapper.selectById(id);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("favorited", nextState);
        res.put("favoriteCount", refreshed != null && refreshed.getFavoriteCount() != null ? refreshed.getFavoriteCount() : 0);
        return res;
    }

    /**
     * 提交日记举报工单并通知平台管理员
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitReport(Integer id, List<String> reasonTags, String reasonDetail) {
        Account currentUser = TokenUtils.getCurrentUser();
        assertRegularUser(currentUser, "管理员请直接执行隐藏或删除治理操作");
        Notebook existing = notebookMapper.selectById(id);
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        assertReadable(existing, currentUser);
        if (isAuthorAccount(existing, currentUser)) {
            throw new CustomException(400, "无法举报自己发布的理财日记");
        }
        if (notebookInteractionMapper.countReportByUser(id, currentUser.getId()) > 0) {
            throw new CustomException(400, "您已提交过针对该日记的举报，请勿重复提交");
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
        NotebookReport report = new NotebookReport();
        report.setNotebookId(id);
        report.setReporterId(currentUser.getId());
        report.setReasonTags(tagsJoined);
        report.setReasonDetail(trimmedDetail);
        report.setStatus("PENDING");
        notebookInteractionMapper.insertReport(report);
        notebookInteractionMapper.syncNotebookCounters(id);

        if (notificationService != null && adminMapper != null) {
            List<Admin> admins = adminMapper.selectAll(new Admin());
            if (admins != null) {
                String summaryReason = trimmedDetail != null ? tagsJoined + "：" + trimmedDetail : tagsJoined;
                for (Admin admin : admins) {
                    if (admin.getId() != null) {
                        notificationService.notifyAdmin(
                                admin.getId(),
                                currentUser,
                                "NOTEBOOK",
                                "REPORT",
                                id,
                                "收到新的理财日记举报工单",
                                "日记「" + StrUtil.blankToDefault(existing.getTitle(), "#" + id)
                                        + "」被用户 " + currentUser.getUsername() + " 举报，请前往审核处理。",
                                summaryReason
                        );
                    }
                }
            }
        }

        Notebook refreshed = notebookMapper.selectById(id);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("reported", true);
        res.put("reportCount", refreshed != null && refreshed.getReportCount() != null ? refreshed.getReportCount() : 1);
        return res;
    }

    private void prepareAndValidateWrite(Notebook notebook, boolean isCreate) {
        if (notebook == null) {
            throw new CustomException(400, "提交数据不能为空");
        }
        if (StrUtil.isBlank(notebook.getTitle())) {
            throw new CustomException(400, "日记标题不能为空");
        }
        notebook.setTitle(notebook.getTitle().trim());
        if (notebook.getCover() != null) {
            String trimmedCover = notebook.getCover().trim();
            if (!trimmedCover.isEmpty() && !isValidImageUrl(trimmedCover)) {
                throw new CustomException(400, "日记封面图地址格式不合法");
            }
            notebook.setCover(trimmedCover);
        }
        if (isCreate && StrUtil.isBlank(notebook.getCover())) {
            throw new CustomException(400, "请先上传日记封面图或选择默认渐变");
        }
        if (notebook.getBanner() != null) {
            String trimmedBanner = notebook.getBanner().trim();
            if (!trimmedBanner.isEmpty() && !isValidImageUrl(trimmedBanner)) {
                throw new CustomException(400, "展示页背景图地址格式不合法");
            }
            notebook.setBanner(trimmedBanner);
        }
        if (isCreate || notebook.getVisibility() != null) {
            notebook.setVisibility(normalizeVisibility(notebook.getVisibility(), isCreate));
        }
        String sanitizedContent = NotebookContentSanitizer.sanitizeContentHtml(notebook.getContent());
        notebook.setContent(sanitizedContent);
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("日记标题", notebook.getTitle());
            contentModerationService.assertCleanPlain(
                    "日记正文",
                    NotebookContentSanitizer.extractModerationText(sanitizedContent)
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

    private boolean isAuthorAccount(Notebook nb, Account currentUser) {
        if (nb == null || currentUser == null || currentUser.getId() == null) {
            return false;
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        return PermEnum.USER.equals(role) && Objects.equals(nb.getUserId(), currentUser.getId());
    }

    private void assertRegularUser(Account currentUser, String adminMsg) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        if (!PermEnum.USER.equals(PermEnum.getRoleByPerm(currentUser.getPerm()))) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, adminMsg);
        }
    }

    private void assertReadable(Notebook nb, Account currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isAdmin = !PermEnum.USER.equals(role);
        boolean isAuthor = isAuthorAccount(nb, currentUser);
        if (Integer.valueOf(1).equals(nb.getIsHidden())) {
            if (!isAuthor && !isAdmin) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "该日记正在整改审核中，暂不可访问");
            }
            return;
        }
        if (isAuthor || isAdmin) {
            return;
        }
        String vis = StrUtil.blankToDefault(nb.getVisibility(), "PRIVATE").toUpperCase(Locale.ROOT);
        if ("PRIVATE".equals(vis)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "该日记设为仅作者自己可见");
        }
    }

    public List<Notebook> selectAll(Notebook notebook) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role)) {
                if (notebook == null) notebook = new Notebook();
                notebook.setUserId(currentUser.getId());
            }
        }
        if (notebook != null && notebook.getIsHidden() == null) {
            notebook.setIsHidden(0);
        }
        return notebookMapper.selectAll(notebook);
    }

    public PageInfo<Notebook> selectPage(Notebook notebook, Integer pageNum, Integer pageSize) {
        if (notebook == null) notebook = new Notebook();
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.USER)) {
            notebook.setUserId(currentUser.getId());
        }
        if (notebook.getIsHidden() == null) {
            notebook.setIsHidden(0);
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Notebook> list = notebookMapper.selectAll(notebook);
        return PageInfo.of(list);
    }

    /**
     * 分页查询「小黑屋」中被隐藏的理财日记
     */
    public PageInfo<Notebook> selectBlackRoomPage(Notebook notebook, Integer pageNum, Integer pageSize) {
        if (notebook == null) notebook = new Notebook();
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (PermEnum.USER.equals(role)) {
            notebook.setUserId(currentUser.getId());
        }
        notebook.setIsHidden(1);
        PageHelper.startPage(pageNum, pageSize);
        List<Notebook> list = notebookMapper.selectAll(notebook);
        return PageInfo.of(list);
    }

}
