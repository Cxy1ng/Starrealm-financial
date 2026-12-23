package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.entity.Notebook;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.mapper.NotebookMapper;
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

    @Resource
    private NotebookMapper notebookMapper;

    @Resource
    private AdminMapper adminMapper;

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
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("日记标题", notebook.getTitle());
            contentModerationService.assertCleanHtml("日记正文", notebook.getContent());
        }
        notebook.setUserId(currentUser.getId());
        notebook.setDate(DateUtil.today());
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
        Notebook existing = notebookMapper.selectById(notebook.getId());
        if (existing == null) {
            throw new CustomException(404, "理财日记不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("日记标题", notebook.getTitle());
            contentModerationService.assertCleanHtml("日记正文", notebook.getContent());
        }
        notebook.setUserId(existing.getUserId());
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
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("日记标题", notebook.getTitle());
            contentModerationService.assertCleanHtml("日记正文", notebook.getContent());
        }
        String hiddenBy = existing.getHiddenBy();
        String beforeSnap = AuditLogService.snapshotNotebook(existing);
        notebook.setUserId(existing.getUserId());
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
        Notebook nb = notebookMapper.selectById(id);
        if (nb != null && currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role) && !Objects.equals(nb.getUserId(), currentUser.getId())) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
            }
        }
        return nb;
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
