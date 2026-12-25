package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.AcfunTypeEnum;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Acfun;
import com.cxy1ng.entity.Bill;
import com.cxy1ng.entity.User;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.BillMapper;
import com.cxy1ng.mapper.UserMapper;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class BillService {

    @Resource
    private BillMapper billMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    AcfunService acfunService;
    @Resource
    private AuditLogService auditLogService;
    @Resource
    private NotificationService notificationService;

    /**
     * 重新计算并同步指定用户的账户收支汇总（确保新增、修改、删除与回滚账单后余额强一致）
     */
    public void syncUserAcfun(Integer userId) {
        syncUserAcfun(userId, billMapper, acfunService);
    }

    /**
     * 静态余额重算助手，供账单服务与陶片放逐回滚服务复用，避免循环依赖
     */
    public static void syncUserAcfun(Integer userId, BillMapper billMapper, AcfunService acfunService) {
        if (userId == null || billMapper == null || acfunService == null) {
            return;
        }
        Bill query = new Bill();
        query.setUserId(userId);
        List<Bill> userBills = billMapper.selectAll(query);

        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalPay = BigDecimal.ZERO;
        for (Bill b : userBills) {
            if (b.getAmount() == null) continue;
            if (AcfunTypeEnum.PAY.getValue().equals(b.getType())) {
                totalPay = totalPay.add(b.getAmount());
            } else {
                totalIncome = totalIncome.add(b.getAmount());
            }
        }
        BigDecimal balance = totalIncome.subtract(totalPay);

        Acfun acfun = acfunService.selectByUserId(userId);
        if (acfun == null) {
            acfun = new Acfun();
            acfun.setUserId(userId);
            acfun.setIncome(totalIncome);
            acfun.setPay(totalPay);
            acfun.setBalance(balance);
            acfunService.insert(acfun);
        } else {
            acfun.setIncome(totalIncome);
            acfun.setPay(totalPay);
            acfun.setBalance(balance);
            acfunService.update(acfun);
        }
    }

    /**
     * 校验管理员代操作的归属普通用户是否真实存在且处于正常可用状态
     */
    public User requireValidTargetUser(Integer targetUserId) {
        if (targetUserId == null) {
            throw new CustomException(400, "请选择归属的普通用户");
        }
        User target = userMapper != null ? userMapper.selectById(targetUserId) : null;
        if (target == null || target.getDeregisterDeadline() != null) {
            throw new CustomException(400, "指定的普通用户不存在或处于注销冷静期内");
        }
        return target;
    }

    @Transactional
    public void insert(Bill bill) {
        if (bill.getTime() == null) {
            bill.setTime(DateUtil.date());
        }
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        if (isUser) {
            bill.setUserId(currentUser.getId());
        } else {
            requireValidTargetUser(bill.getUserId());
        }
        billMapper.insert(bill);
        syncUserAcfun(bill.getUserId());

        if (auditLogService != null) {
            String action = isUser ? "CREATE" : "CREATE_ON_BEHALF";
            String summary = (isUser ? "新增账单 #" : "管理员代建账单 #")
                    + bill.getId() + " (" + StrUtil.blankToDefault(bill.getCategory(), "其他")
                    + " ¥" + (bill.getAmount() != null ? bill.getAmount().toPlainString() : "0") + ")";
            auditLogService.record(
                    currentUser,
                    "USER",
                    bill.getUserId(),
                    null,
                    "BILL",
                    action,
                    bill.getId(),
                    null,
                    summary,
                    null,
                    null,
                    AuditLogService.snapshotBill(bill),
                    true
            );
        }
        if (!isUser && notificationService != null && bill.getUserId() != null) {
            notificationService.notifyUser(
                    bill.getUserId(),
                    currentUser,
                    "BILL",
                    "CREATE_ON_BEHALF",
                    bill.getId(),
                    "管理员为您新增了一笔账单",
                    "分类：" + StrUtil.blankToDefault(bill.getCategory(), "其他")
                            + "，金额：" + (bill.getAmount() != null ? bill.getAmount().toPlainString() : "0")
                            + " 元，收款方：" + StrUtil.blankToDefault(bill.getPayee(), "-"),
                    null
            );
        }
    }

    @Transactional
    public int insertBatch(List<Bill> billList, Integer userId) {
        if (billList == null || billList.isEmpty()) {
            return 0;
        }
        Account currentUser = TokenUtils.getCurrentUser();
        boolean hasActor = currentUser != null && currentUser.getId() != null;
        PermEnum role = hasActor ? PermEnum.getRoleByPerm(currentUser.getPerm()) : PermEnum.USER;
        boolean isAdminOp = hasActor && !PermEnum.USER.equals(role);
        if (isAdminOp && userMapper != null) {
            requireValidTargetUser(userId);
        }

        int count = 0;
        List<Integer> insertedIds = new ArrayList<>(billList.size());
        for (Bill bill : billList) {
            if (bill.getTime() == null) {
                bill.setTime(DateUtil.date());
            }
            if (userId != null) {
                bill.setUserId(userId);
            }
            billMapper.insert(bill);
            if (bill.getId() != null) {
                insertedIds.add(bill.getId());
            }
            count++;
        }
        if (userId != null) {
            syncUserAcfun(userId);
        }
        if (auditLogService != null && count > 0) {
            String action = isAdminOp ? "IMPORT_ON_BEHALF" : "IMPORT";
            String summary = (isAdminOp ? "管理员代导入账单 " : "批量导入账单 ") + count + " 笔";
            auditLogService.record(
                    hasActor ? currentUser : null,
                    "USER",
                    userId,
                    null,
                    "BILL",
                    action,
                    insertedIds.size() == 1 ? insertedIds.get(0) : null,
                    insertedIds,
                    summary,
                    null,
                    null,
                    null,
                    true
            );
        }
        if (isAdminOp && notificationService != null && userId != null && count > 0) {
            notificationService.notifyUser(
                    userId,
                    currentUser,
                    "BILL",
                    "IMPORT_ON_BEHALF",
                    insertedIds.isEmpty() ? null : insertedIds.get(0),
                    "管理员为您导入了 " + count + " 笔账单",
                    "已入账 " + count + " 条收支流水并自动同步账户统计汇总。",
                    null
            );
        }
        return count;
    }

    @Transactional
    public void deleteById(Integer id) {
        deleteById(id, null);
    }

    /**
     * 软删除单笔账单（保留 30 天冷静期/用户 5 分钟误操作撤回窗口；管理员操作必填理由并通知用户）
     */
    @Transactional
    public void deleteById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        Bill existing = billMapper.selectById(id);
        if (existing == null) {
            return;
        }
        if (isUser && !Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (!isUser && StrUtil.isBlank(reason)) {
            throw new CustomException(400, "管理员删除账单必须填写操作理由");
        }
        billMapper.softDeleteById(
                id,
                StrUtil.blankToDefault(currentUser.getUsername(), "system"),
                StrUtil.trimToNull(reason),
                new Date()
        );
        syncUserAcfun(existing.getUserId());

        if (auditLogService != null) {
            String summary = "删除账单 #" + id + " (" + StrUtil.blankToDefault(existing.getCategory(), "其他")
                    + " ¥" + (existing.getAmount() != null ? existing.getAmount().toPlainString() : "0") + ")";
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BILL",
                    "DELETE",
                    id,
                    null,
                    summary,
                    reason,
                    AuditLogService.snapshotBill(existing),
                    null,
                    true
            );
        }
        if (!isUser && notificationService != null && existing.getUserId() != null) {
            notificationService.notifyUser(
                    existing.getUserId(),
                    currentUser,
                    "BILL",
                    "DELETE",
                    id,
                    "您的一笔账单已被管理员删除",
                    "账单 #" + id + "（" + StrUtil.blankToDefault(existing.getCategory(), "其他")
                            + " ¥" + (existing.getAmount() != null ? existing.getAmount().toPlainString() : "0")
                            + "，商户：" + StrUtil.blankToDefault(existing.getPayee(), "-") + "）已被移除。",
                    reason
            );
        }
    }

    @Transactional
    public void deleteBatch(List<Integer> ids) {
        deleteBatch(ids, null);
    }

    /**
     * 批量软删除账单（按归属用户合并记录审计日志，并在管理员操作时发送通知与校验理由）
     */
    @Transactional
    public void deleteBatch(List<Integer> ids, String reason) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        boolean isUser = PermEnum.USER.equals(role);
        if (!isUser && StrUtil.isBlank(reason)) {
            throw new CustomException(400, "管理员批量删除账单必须填写操作理由");
        }

        List<Bill> targets = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null) continue;
            Bill existing = billMapper.selectById(id);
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
        Map<Integer, List<Bill>> groupedByUser = new LinkedHashMap<>();
        for (Bill item : targets) {
            billMapper.softDeleteById(item.getId(), operatorName, trimmedReason, now);
            groupedByUser.computeIfAbsent(item.getUserId(), k -> new ArrayList<>()).add(item);
        }
        for (Map.Entry<Integer, List<Bill>> entry : groupedByUser.entrySet()) {
            Integer targetUserId = entry.getKey();
            List<Bill> userBills = entry.getValue();
            syncUserAcfun(targetUserId);

            List<Integer> billIds = userBills.stream().map(Bill::getId).toList();
            if (auditLogService != null) {
                auditLogService.record(
                        currentUser,
                        "USER",
                        targetUserId,
                        null,
                        "BILL",
                        "BATCH_DELETE",
                        billIds.size() == 1 ? billIds.get(0) : null,
                        billIds,
                        "批量删除账单 " + billIds.size() + " 笔",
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
                        "BILL",
                        "BATCH_DELETE",
                        billIds.isEmpty() ? null : billIds.get(0),
                        "您的 " + billIds.size() + " 笔账单已被管理员批量删除",
                        "共涉及账单 " + billIds.size() + " 笔（编号：" + billIds + "），账户收支汇总已同步重算。",
                        trimmedReason
                );
            }
        }
    }

    @Transactional
    public void update(Bill bill) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "管理员无权编辑用户账单，仅可执行新增或删除操作");
        }
        Bill existing = billMapper.selectById(bill.getId());
        if (existing == null) {
            return;
        }
        if (!Objects.equals(existing.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        bill.setUserId(existing.getUserId());
        String beforeSnap = AuditLogService.snapshotBill(existing);
        billMapper.update(bill);
        syncUserAcfun(existing.getUserId());

        if (auditLogService != null) {
            Bill updated = billMapper.selectById(bill.getId());
            String summary = "编辑账单 #" + bill.getId() + " (" + StrUtil.blankToDefault(existing.getCategory(), "其他")
                    + " ¥" + (existing.getAmount() != null ? existing.getAmount().toPlainString() : "0") + ")";
            auditLogService.record(
                    currentUser,
                    "USER",
                    existing.getUserId(),
                    null,
                    "BILL",
                    "UPDATE",
                    bill.getId(),
                    null,
                    summary,
                    null,
                    beforeSnap,
                    AuditLogService.snapshotBill(updated),
                    true
            );
        }
    }

    public Bill selectById(Integer id) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        Bill bill = billMapper.selectById(id);
        if (role.equals(PermEnum.USER) && bill != null && !Objects.equals(bill.getUserId(), currentUser.getId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        return bill;
    }

    public List<Bill> selectAll(Bill bill) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser != null && currentUser.getId() != null) {
            PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
            if (PermEnum.USER.equals(role)) {
                if (bill == null) {
                    bill = new Bill();
                }
                bill.setUserId(currentUser.getId());
            }
        }
        return billMapper.selectAll(bill);
    }

    public PageInfo<Bill> selectPage(Bill bill, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.USER)) {
            bill.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Bill> list = billMapper.selectAll(bill);
        return PageInfo.of(list);
    }

    /**
     * 查询当前用户可用于存入存钱计划的真实账单（排除已被有效存钱明细占用的账单）
     */
    public Map<String, Object> selectAvailableForPlan(Bill bill, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.USER.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅普通用户可挑选本人账单存入存钱计划");
        }
        if (bill == null) {
            bill = new Bill();
        }
        bill.setUserId(currentUser.getId());
        bill.setExcludePlanBound(true);
        PageHelper.startPage(pageNum, pageSize);
        List<Bill> list = billMapper.selectAll(bill);
        PageInfo<Bill> page = PageInfo.of(list);
        boolean hasAnyBill = billMapper.countActiveByUserId(currentUser.getId()) > 0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("page", page);
        result.put("hasAnyBill", hasAnyBill);
        return result;
    }

    /**
     * 获取当前可见范围内的去重收付款方式清单（自动执行普通用户数据隔离）
     */
    public List<String> selectDistinctPayments() {
        return selectDistinctPayments(TokenUtils.getCurrentUser(), billMapper);
    }

    /**
     * 按登录账户权限隔离查询去重收付款方式（提取包内可测方法，便于无库单测权限边界）
     */
    public static List<String> selectDistinctPayments(Account currentUser, BillMapper mapper) {
        if (currentUser == null || mapper == null) {
            return List.of();
        }
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        Integer userId = PermEnum.USER.equals(role) ? currentUser.getId() : null;
        List<String> list = mapper.selectDistinctPayments(userId);
        return list != null ? list : List.of();
    }

    public List<Bill> count(String type) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.USER)) {
            Bill bill = new Bill();
            bill.setUserId(currentUser.getId());
            bill.setType(type);
            List<Bill> billList = billMapper.selectAll(bill);
            BigDecimal sum = billList.stream()
                    .map(Bill::getAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal::add)
                    .orElse(BigDecimal.ZERO);
            List<String> categoryList = billList.stream()
                    .map(Bill::getCategory)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            List<Bill> list = new ArrayList<>();
            for (String category : categoryList) {
                Bill b = new Bill();
                b.setCategory(category);
                BigDecimal categorySum = billList.stream()
                        .filter(bi -> category.equals(bi.getCategory()) && bi.getAmount() != null)
                        .map(Bill::getAmount)
                        .reduce(BigDecimal::add)
                        .orElse(BigDecimal.ZERO);
                b.setAmount(categorySum);
                if (sum.compareTo(BigDecimal.ZERO) > 0) {
                    b.setPercent(categorySum.divide(sum, 2, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).intValue());
                } else {
                    b.setPercent(0);
                }
                list.add(b);
            }
            return list;
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
    }
}
