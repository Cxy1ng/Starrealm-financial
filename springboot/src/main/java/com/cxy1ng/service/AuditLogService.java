package com.cxy1ng.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.*;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.*;
import com.cxy1ng.utils.ClientRequestUtil;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * 全站操作审计日志与冷静期双轨撤回核心引擎（「陶片放逐」）
 * <p>
 * 规则：
 * 1. 所有关键写操作留痕；
 * 2. 普通用户仅可对本人发起的账单/存钱计划/博客敏感操作在 5 分钟内自助撤回，不可越权撤回管理员处分；
 * 3. 超级管理员可在 30 天冷静期内对全站任意可逆操作执行单项或批量无损回滚。
 */
@Service
public class AuditLogService {

    /** 普通用户本人短期误操作撤回时效：5 分钟 */
    public static final long USER_SHORT_REVOKE_MILLIS = 5 * 60 * 1000L;

    /** 超级管理员冷静期与延迟物理销毁周期：30 天 */
    public static final long ADMIN_COOLDOWN_MILLIS = 30L * 24 * 60 * 60 * 1000L;

    public static final String STATUS_NONE = "NONE";
    public static final String STATUS_ROLLED_BACK = "ROLLED_BACK";
    public static final String STATUS_EXPIRED_PURGED = "EXPIRED_PURGED";

    private static final Set<String> USER_REVOCABLE_MODULES = Set.of("BILL", "PLAN", "PLAN_DETAIL", "BLOG");

    @Resource
    private AuditLogMapper auditLogMapper;
    @Resource
    private BillMapper billMapper;
    @Resource
    private PlanMapper planMapper;
    @Resource
    private PlanDetailMapper planDetailMapper;
    @Resource
    private BlogMapper blogMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private AdminMapper adminMapper;
    @Resource
    private AcfunService acfunService;
    @Resource
    private SiteConfigService siteConfigService;
    @Resource
    private NotificationService notificationService;

    /**
     * 评估当前登录操作人此刻是否有权回滚指定审计条目（纯函数，便于单元测试校验边界）
     */
    public static boolean canActorRollback(AuditLog log, Account actor, Date now) {
        if (log == null || actor == null || actor.getPerm() == null || now == null) {
            return false;
        }
        if (!Integer.valueOf(1).equals(log.getReversible()) || !STATUS_NONE.equals(log.getRollbackStatus())) {
            return false;
        }
        PermEnum actorRole = PermEnum.getRoleByPerm(actor.getPerm());
        if (PermEnum.SUPER_ADMIN.equals(actorRole)) {
            return log.getAdminRollbackDeadline() != null && now.before(log.getAdminRollbackDeadline());
        }
        if (PermEnum.ADMIN.equals(actorRole)) {
            // 普通管理员不可私自回滚抹除记录
            return false;
        }
        // 普通用户：仅限本人操作、影响自己名下业务数据、且在 5 分钟内
        if (!"USER".equals(log.getOperatorType())) {
            return false;
        }
        if (!Objects.equals(actor.getId(), log.getOperatorId())
                || !Objects.equals(actor.getId(), log.getTargetUserId())) {
            return false;
        }
        if (!USER_REVOCABLE_MODULES.contains(log.getModule())) {
            return false;
        }
        return log.getUserRollbackDeadline() != null && !now.after(log.getUserRollbackDeadline());
    }

    /**
     * 计算目标用户显示名（供审计摘要与台账使用）
     */
    public String resolveUserName(String targetUserType, Integer targetUserId) {
        if (targetUserId == null) return null;
        if ("ADMIN".equalsIgnoreCase(targetUserType)) {
            Admin adm = adminMapper.selectByIdIncludeDeleted(targetUserId);
            return adm != null ? adm.getUsername() : ("#" + targetUserId);
        }
        User u = userMapper.selectByIdIncludeDeleted(targetUserId);
        return u != null ? u.getUsername() : ("#" + targetUserId);
    }

    /**
     * 记录一条完整审计日志
     */
    public AuditLog record(Account operator,
                           String targetUserType,
                           Integer targetUserId,
                           String targetUserName,
                           String module,
                           String action,
                           Integer targetId,
                           List<Integer> targetIds,
                           String summary,
                           String reason,
                           String beforeSnapshot,
                           String afterSnapshot,
                           boolean reversible) {
        Date now = new Date();
        AuditLog entry = new AuditLog();
        if (operator != null) {
            PermEnum opRole = operator.getPerm() != null ? PermEnum.getRoleByPerm(operator.getPerm()) : PermEnum.USER;
            entry.setOperatorType(opRole.name());
            entry.setOperatorId(operator.getId());
            entry.setOperatorName(StrUtil.blankToDefault(operator.getUsername(), "unknown"));
        } else {
            entry.setOperatorType("SYSTEM");
            entry.setOperatorId(null);
            entry.setOperatorName("SYSTEM");
        }
        entry.setTargetUserType(StrUtil.blankToDefault(targetUserType, "USER"));
        entry.setTargetUserId(targetUserId);
        entry.setTargetUserName(StrUtil.isNotBlank(targetUserName) ? targetUserName : resolveUserName(entry.getTargetUserType(), targetUserId));
        entry.setModule(module);
        entry.setAction(action);
        entry.setTargetId(targetId);
        if (targetIds != null && !targetIds.isEmpty()) {
            entry.setTargetIds(JSONUtil.toJsonStr(targetIds));
        }
        entry.setSummary(StrUtil.maxLength(StrUtil.blankToDefault(summary, action), 480));
        entry.setReason(StrUtil.trimToNull(reason));
        entry.setBeforeSnapshot(beforeSnapshot);
        entry.setAfterSnapshot(afterSnapshot);
        entry.setClientIp(ClientRequestUtil.resolveClientIp());
        entry.setReversible(reversible ? 1 : 0);
        entry.setRollbackStatus(STATUS_NONE);
        if (reversible) {
            // 仅当普通用户自己操作允许范围模块时配置 5 分钟自主撤回截止
            if ("USER".equals(entry.getOperatorType()) && USER_REVOCABLE_MODULES.contains(module)) {
                entry.setUserRollbackDeadline(new Date(now.getTime() + USER_SHORT_REVOKE_MILLIS));
            }
            entry.setAdminRollbackDeadline(new Date(now.getTime() + ADMIN_COOLDOWN_MILLIS));
        }
        entry.setCreateTime(now);
        auditLogMapper.insert(entry);
        return entry;
    }

    /**
     * 分页查询「陶片放逐」日志台账（按登录角色严格过滤范围并附带实时 canRollback 标志）
     */
    public PageInfo<AuditLog> selectPage(Integer pageNum, Integer pageSize,
                                         String module, String action,
                                         String rollbackStatus, String keyword) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        PageHelper.startPage(pageNum, pageSize);
        List<AuditLog> list = auditLogMapper.selectList(
                isUser ? "USER" : role.name(),
                currentUser.getId(),
                module,
                action,
                rollbackStatus,
                keyword,
                isUser
        );
        Date now = new Date();
        if (list != null) {
            for (AuditLog item : list) {
                item.setCanRollback(canActorRollback(item, currentUser, now));
            }
        }
        return PageInfo.of(list);
    }

    /**
     * 单项撤回 / 回滚操作（用户 5 分钟内撤回自身误操作，超管 30 天内撤回全站任意可逆操作）
     */
    @Transactional(rollbackFor = Exception.class)
    public void rollbackSingle(Integer logId) {
        Account actor = TokenUtils.getCurrentUser();
        if (actor == null || actor.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        AuditLog entry = auditLogMapper.selectById(logId);
        if (entry == null) {
            throw new CustomException(404, "未找到对应的操作审计记录");
        }
        Date now = new Date();
        if (!canActorRollback(entry, actor, now)) {
            if (!Integer.valueOf(1).equals(entry.getReversible())) {
                throw new CustomException(400, "该类型操作不支持撤回");
            }
            if (!STATUS_NONE.equals(entry.getRollbackStatus())) {
                throw new CustomException(400, "该记录已回滚或已超过保留期并永久销毁");
            }
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "无权撤回或已超过撤回时效");
        }
        executeRollback(entry, actor, now);
    }

    /**
     * 超级管理员批量回滚选中的冷静期记录
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rollbackBatch(List<Integer> logIds) {
        Account actor = TokenUtils.getCurrentUser();
        if (actor == null || actor.getPerm() == null || !PermEnum.SUPER_ADMIN.equals(PermEnum.getRoleByPerm(actor.getPerm()))) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅超级管理员可执行批量冷静期回滚");
        }
        if (logIds == null || logIds.isEmpty()) {
            throw new CustomException(400, "请选择至少一条操作记录");
        }
        int successCount = 0;
        int skippedCount = 0;
        Date now = new Date();
        for (Integer logId : logIds) {
            AuditLog entry = auditLogMapper.selectById(logId);
            if (entry != null && canActorRollback(entry, actor, now)) {
                executeRollback(entry, actor, now);
                successCount++;
            } else {
                skippedCount++;
            }
        }
        Map<String, Object> res = new HashMap<>();
        res.put("successCount", successCount);
        res.put("skippedCount", skippedCount);
        return res;
    }

    private void executeRollback(AuditLog entry, Account actor, Date now) {
        String module = entry.getModule();
        String action = entry.getAction();
        boolean isSuperAdminActor = PermEnum.SUPER_ADMIN.equals(PermEnum.getRoleByPerm(actor.getPerm()));

        switch (module) {
            case "BILL" -> rollbackBill(entry, action, actor, now);
            case "PLAN" -> rollbackPlan(entry, action, actor, now);
            case "PLAN_DETAIL" -> rollbackPlanDetail(entry, action, now);
            case "BLOG" -> rollbackBlog(entry, action, actor, now);
            case "USER" -> rollbackUser(entry, action);
            case "ADMIN" -> rollbackAdmin(entry, action);
            default -> throw new CustomException(400, "暂不支持该模块的回滚操作: " + module);
        }

        int updated = auditLogMapper.markRolledBack(entry.getId(), actor.getUsername(), now);
        if (updated == 0) {
            throw new CustomException(409, "该记录已被其他请求回滚，请刷新后重试");
        }

        // 记录回滚事件本身（不可再次套娃回滚）
        record(
                actor,
                entry.getTargetUserType(),
                entry.getTargetUserId(),
                entry.getTargetUserName(),
                entry.getModule(),
                "ROLLBACK",
                entry.getTargetId(),
                parseIdList(entry.getTargetIds()),
                "撤回操作 #" + entry.getId() + "：" + entry.getSummary(),
                isSuperAdminActor ? "超级管理员冷静期回滚" : "用户短期误操作自助撤回",
                null,
                null,
                false
        );

        // 超级管理员帮他人回滚（或撤销管理员对用户的操作）后通知被影响账户
        if (isSuperAdminActor && entry.getTargetUserId() != null
                && !(NotificationService.resolveRecipientType(actor).equals(entry.getTargetUserType())
                && Objects.equals(actor.getId(), entry.getTargetUserId()))) {
            notificationService.send(
                    StrUtil.blankToDefault(entry.getTargetUserType(), NotificationService.RECIPIENT_USER),
                    entry.getTargetUserId(),
                    actor,
                    entry.getModule(),
                    "ROLLBACK",
                    entry.getTargetId(),
                    "超级管理员已撤销并恢复您的相关数据",
                    "已撤销此前操作「" + entry.getSummary() + "」，相关记录与状态已恢复。",
                    "超级管理员冷静期操作回滚"
            );
        }
    }

    private void rollbackBill(AuditLog entry, String action, Account actor, Date now) {
        Set<Integer> affectedUsers = new LinkedHashSet<>();
        if ("DELETE".equals(action) || "BATCH_DELETE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                Bill b = billMapper.selectByIdIncludeDeleted(id);
                if (b != null) {
                    billMapper.restoreDeletedById(id);
                    if (b.getUserId() != null) affectedUsers.add(b.getUserId());
                }
            }
        } else if ("CREATE".equals(action) || "CREATE_ON_BEHALF".equals(action)
                || "IMPORT".equals(action) || "IMPORT_ON_BEHALF".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                Bill b = billMapper.selectByIdIncludeDeleted(id);
                if (b != null && b.getDeletedAt() == null) {
                    billMapper.softDeleteById(id, actor.getUsername(), "撤回新建/导入账单", now);
                    if (b.getUserId() != null) affectedUsers.add(b.getUserId());
                }
            }
        } else if ("UPDATE".equals(action) && StrUtil.isNotBlank(entry.getBeforeSnapshot())) {
            JSONObject snap = JSONUtil.parseObj(entry.getBeforeSnapshot());
            Bill oldBill = new Bill();
            oldBill.setId(entry.getTargetId());
            if (snap.getLong("timeMs") != null) oldBill.setTime(new Date(snap.getLong("timeMs")));
            oldBill.setCategory(snap.getStr("category"));
            oldBill.setPayee(snap.getStr("payee"));
            oldBill.setDetail(snap.getStr("detail"));
            oldBill.setType(snap.getStr("type"));
            if (snap.getStr("amount") != null) oldBill.setAmount(new BigDecimal(snap.getStr("amount")));
            oldBill.setPayment(snap.getStr("payment"));
            oldBill.setStatus(snap.getStr("status"));
            oldBill.setComment(snap.getStr("comment"));
            billMapper.update(oldBill);
            if (entry.getTargetUserId() != null) affectedUsers.add(entry.getTargetUserId());
        }
        if (entry.getTargetUserId() != null) {
            affectedUsers.add(entry.getTargetUserId());
        }
        for (Integer uid : affectedUsers) {
            BillService.syncUserAcfun(uid, billMapper, acfunService);
        }
    }

    private void rollbackPlan(AuditLog entry, String action, Account actor, Date now) {
        if ("DELETE".equals(action) || "BATCH_DELETE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                List<Integer> deletedBillIds = planDetailMapper.selectDistinctDeletedBillIdsByPlanId(id);
                if (deletedBillIds != null && !deletedBillIds.isEmpty()) {
                    List<Integer> conflicts = planDetailMapper.selectBoundBillIds(deletedBillIds);
                    if (conflicts != null && !conflicts.isEmpty()) {
                        throw new CustomException(409, "计划关联的账单 #" + conflicts.get(0) + " 已被其他存钱明细占用，无法恢复该计划");
                    }
                }
                planMapper.restoreDeletedById(id);
                planDetailMapper.restoreDeletedByPlanId(id);
            }
        } else if ("HIDE".equals(action) || "RESTORE".equals(action) || "REPUBLISH".equals(action)) {
            if (StrUtil.isNotBlank(entry.getBeforeSnapshot()) && entry.getTargetId() != null) {
                JSONObject snap = JSONUtil.parseObj(entry.getBeforeSnapshot());
                Date hiddenTime = snap.getLong("hiddenTimeMs") != null ? new Date(snap.getLong("hiddenTimeMs")) : null;
                planMapper.restoreHideSnapshot(
                        entry.getTargetId(),
                        snap.getInt("isHidden", 0),
                        snap.getStr("hideReason"),
                        snap.getStr("hiddenBy"),
                        hiddenTime,
                        snap.getInt("republishCount", 0)
                );
            }
        } else if ("UPDATE".equals(action) && StrUtil.isNotBlank(entry.getBeforeSnapshot())) {
            JSONObject snap = JSONUtil.parseObj(entry.getBeforeSnapshot());
            Plan p = new Plan();
            p.setId(entry.getTargetId());
            p.setName(snap.getStr("name"));
            p.setCover(snap.getStr("cover"));
            if (snap.getStr("money") != null) p.setMoney(new BigDecimal(snap.getStr("money")));
            p.setStart(snap.getStr("start"));
            p.setEnd(snap.getStr("end"));
            p.setDate(snap.getStr("date"));
            if (snap.getStr("planMode") != null) p.setPlanMode(snap.getStr("planMode"));
            if (snap.getStr("inviteCode") != null) p.setInviteCode(snap.getStr("inviteCode"));
            if (snap.getInt("maxMembers") != null) p.setMaxMembers(snap.getInt("maxMembers"));
            if (snap.getStr("joinPolicy") != null) p.setJoinPolicy(snap.getStr("joinPolicy"));
            planMapper.updateById(p);
        } else if ("CREATE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                planMapper.softDeleteById(id, actor.getUsername(), "撤回新建计划", now);
                planDetailMapper.softDeleteByPlanId(id, now);
            }
        }
    }

    private void rollbackPlanDetail(AuditLog entry, String action, Date now) {
        Set<Integer> affectedPlanIds = new LinkedHashSet<>();
        if ("DELETE".equals(action) || "BATCH_DELETE".equals(action)) {
            List<PlanDetail> toRestore = new ArrayList<>();
            for (Integer id : collectTargetIds(entry)) {
                PlanDetail d = planDetailMapper.selectByIdIncludeDeleted(id);
                if (d != null) {
                    if (d.getBillId() != null && planDetailMapper.countActiveByBillId(d.getBillId()) > 0) {
                        throw new CustomException(409, "关联账单 #" + d.getBillId() + " 已被其他存钱明细占用，无法撤回恢复");
                    }
                    toRestore.add(d);
                }
            }
            for (PlanDetail d : toRestore) {
                planDetailMapper.restoreDeletedById(d.getId());
                if (d.getPlanId() != null) affectedPlanIds.add(d.getPlanId());
            }
        } else if ("CREATE".equals(action) || "BATCH_CREATE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                PlanDetail d = planDetailMapper.selectByIdIncludeDeleted(id);
                if (d != null) {
                    planDetailMapper.softDeleteById(id, now);
                    if (d.getPlanId() != null) affectedPlanIds.add(d.getPlanId());
                }
            }
        }
        for (Integer pid : affectedPlanIds) {
            PlanDetailService.recalculatePlanSums(pid, planDetailMapper);
        }
    }

    private void rollbackBlog(AuditLog entry, String action, Account actor, Date now) {
        if ("DELETE".equals(action) || "BATCH_DELETE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                blogMapper.restoreDeletedById(id);
            }
        } else if ("HIDE".equals(action) || "RESTORE".equals(action) || "REPUBLISH".equals(action)) {
            if (StrUtil.isNotBlank(entry.getBeforeSnapshot()) && entry.getTargetId() != null) {
                JSONObject snap = JSONUtil.parseObj(entry.getBeforeSnapshot());
                Date hiddenTime = snap.getLong("hiddenTimeMs") != null ? new Date(snap.getLong("hiddenTimeMs")) : null;
                blogMapper.restoreHideSnapshot(
                        entry.getTargetId(),
                        snap.getInt("isHidden", 0),
                        snap.getStr("hideReason"),
                        snap.getStr("hiddenBy"),
                        hiddenTime,
                        snap.getInt("republishCount", 0)
                );
            }
        } else if ("UPDATE".equals(action) && StrUtil.isNotBlank(entry.getBeforeSnapshot())) {
            JSONObject snap = JSONUtil.parseObj(entry.getBeforeSnapshot());
            Blog blog = new Blog();
            blog.setId(entry.getTargetId());
            blog.setTitle(snap.getStr("title"));
            blog.setCover(snap.getStr("cover"));
            if (snap.containsKey("banner")) {
                blog.setBanner(StrUtil.nullToEmpty(snap.getStr("banner")));
            }
            blog.setVisibility(snap.getStr("visibility"));
            blog.setContent(snap.getStr("content"));
            blog.setDate(snap.getStr("date"));
            blog.setUpdatedAt(snap.getLong("updatedAtMs") != null ? new Date(snap.getLong("updatedAtMs")) : now);
            blogMapper.updateById(blog);
        } else if ("CREATE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                blogMapper.softDeleteById(id, actor.getUsername(), "撤回新建博客", now);
            }
        }
    }

    private void rollbackUser(AuditLog entry, String action) {
        if ("DELETE".equals(action) || "BATCH_DELETE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                userMapper.restoreDeletedById(id);
            }
        } else if (("BAN".equals(action) || "UNBAN".equals(action)) && StrUtil.isNotBlank(entry.getBeforeSnapshot())) {
            JSONObject snap = JSONUtil.parseObj(entry.getBeforeSnapshot());
            String configKey = snap.getStr("siteConfigKey");
            String oldVal = snap.getStr("oldValue", "");
            if (StrUtil.isNotBlank(configKey)) {
                siteConfigService.putSystemValue(configKey, oldVal, "超管回滚账号封禁状态", "system-rollback");
            }
        }
    }

    private void rollbackAdmin(AuditLog entry, String action) {
        if ("DELETE".equals(action) || "BATCH_DELETE".equals(action)) {
            for (Integer id : collectTargetIds(entry)) {
                adminMapper.restoreDeletedById(id);
            }
        } else if (("BAN".equals(action) || "UNBAN".equals(action)) && StrUtil.isNotBlank(entry.getBeforeSnapshot())) {
            JSONObject snap = JSONUtil.parseObj(entry.getBeforeSnapshot());
            String configKey = snap.getStr("siteConfigKey");
            String oldVal = snap.getStr("oldValue", "0");
            if (StrUtil.isNotBlank(configKey)) {
                siteConfigService.putSystemValue(configKey, oldVal, "超管回滚管理员封禁状态", "system-rollback");
            }
        }
    }

    private List<Integer> collectTargetIds(AuditLog entry) {
        Set<Integer> ids = new LinkedHashSet<>();
        if (entry.getTargetId() != null) {
            ids.add(entry.getTargetId());
        }
        ids.addAll(parseIdList(entry.getTargetIds()));
        return new ArrayList<>(ids);
    }

    private List<Integer> parseIdList(String jsonArr) {
        if (StrUtil.isBlank(jsonArr)) return List.of();
        try {
            JSONArray arr = JSONUtil.parseArray(jsonArr);
            List<Integer> list = new ArrayList<>();
            for (Object item : arr) {
                if (item != null) {
                    list.add(Integer.valueOf(String.valueOf(item)));
                }
            }
            return list;
        } catch (Exception e) {
            return List.of();
        }
    }

    public static String snapshotBill(Bill b) {
        if (b == null) return null;
        return JSONUtil.createObj()
                .set("id", b.getId())
                .set("timeMs", b.getTime() != null ? b.getTime().getTime() : null)
                .set("category", b.getCategory())
                .set("payee", b.getPayee())
                .set("detail", b.getDetail())
                .set("type", b.getType())
                .set("amount", b.getAmount() != null ? b.getAmount().toPlainString() : null)
                .set("payment", b.getPayment())
                .set("status", b.getStatus())
                .set("comment", b.getComment())
                .set("userId", b.getUserId())
                .toString();
    }

    public static String snapshotPlan(Plan p) {
        if (p == null) return null;
        return JSONUtil.createObj()
                .set("id", p.getId())
                .set("name", p.getName())
                .set("cover", p.getCover())
                .set("money", p.getMoney() != null ? p.getMoney().toPlainString() : null)
                .set("start", p.getStart())
                .set("end", p.getEnd())
                .set("date", p.getDate())
                .set("userId", p.getUserId())
                .set("isHidden", p.getIsHidden())
                .set("hideReason", p.getHideReason())
                .set("hiddenBy", p.getHiddenBy())
                .set("hiddenTimeMs", p.getHiddenTime() != null ? p.getHiddenTime().getTime() : null)
                .set("republishCount", p.getRepublishCount())
                .set("planMode", p.getPlanMode())
                .set("inviteCode", p.getInviteCode())
                .set("maxMembers", p.getMaxMembers())
                .set("joinPolicy", p.getJoinPolicy())
                .toString();
    }

    public static String snapshotBlog(Blog blog) {
        if (blog == null) return null;
        return JSONUtil.createObj()
                .set("id", blog.getId())
                .set("title", blog.getTitle())
                .set("cover", blog.getCover())
                .set("banner", blog.getBanner())
                .set("visibility", blog.getVisibility())
                .set("content", blog.getContent())
                .set("date", blog.getDate())
                .set("updatedAtMs", blog.getUpdatedAt() != null ? blog.getUpdatedAt().getTime() : null)
                .set("userId", blog.getUserId())
                .set("isHidden", blog.getIsHidden())
                .set("hideReason", blog.getHideReason())
                .set("hiddenBy", blog.getHiddenBy())
                .set("hiddenTimeMs", blog.getHiddenTime() != null ? blog.getHiddenTime().getTime() : null)
                .set("republishCount", blog.getRepublishCount())
                .toString();
    }
}
