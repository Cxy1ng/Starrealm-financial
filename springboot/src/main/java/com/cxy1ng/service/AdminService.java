package com.cxy1ng.service;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.Constants;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.Admin;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.AdminMapper;
import com.cxy1ng.utils.ApiKeyCryptoUtil;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AdminService {

    @Resource
    private AdminMapper adminMapper;

    @Resource
    private SiteConfigService siteConfigService;

    @Resource
    private AuditLogService auditLogService;

    @Resource
    private NotificationService notificationService;

    @Resource
    private LoginSessionService loginSessionService;

    @Resource
    private ContentModerationService contentModerationService;

    private void fillAdminBanStatus(Admin a) {
        if (a == null || a.getId() == null) return;
        String val = siteConfigService.getPlainValue("admin_ban_" + a.getId(), "0");
        if (cn.hutool.core.util.StrUtil.isNotBlank(val) && "1".equals(val.trim())) {
            a.setBanned(1);
        } else {
            a.setBanned(0);
        }
        String needPwdVal = siteConfigService.getPlainValue("admin_need_change_pwd_" + a.getId(), "0");
        if (cn.hutool.core.util.StrUtil.isNotBlank(needPwdVal) && "1".equals(needPwdVal.trim())) {
            a.setNeedChangePwd(1);
        } else {
            a.setNeedChangePwd(0);
        }
    }

    public List<Admin> selectAll(Admin admin) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.ADMIN) || role.equals(PermEnum.SUPER_ADMIN)) {
            List<Admin> list = adminMapper.selectAll(admin);
            if (list != null) {
                list.forEach(this::fillAdminBanStatus);
            }
            return list;
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
    }

    public Admin selectById(Integer id) {
        Admin a = adminMapper.selectById(id);
        fillAdminBanStatus(a);
        return a;
    }

    public PageInfo<Admin> selectPage(Admin admin, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.ADMIN) || role.equals(PermEnum.SUPER_ADMIN)) {
            PageHelper.startPage(pageNum, pageSize);
            List<Admin> list = adminMapper.selectAll(admin);
            if (list != null) {
                list.forEach(this::fillAdminBanStatus);
            }
            return PageInfo.of(list);
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
    }

    public String insert(Admin admin) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.SUPER_ADMIN)) {
            Admin dbAdmin = adminMapper.selectByUsername(admin.getUsername());
            if (ObjectUtil.isNotNull(dbAdmin)) {
                throw new CustomException(ResultCodeEnum.USER_EXIST_ERROR);
            }
            if (ObjectUtil.isNotNull(admin.getUsername())) {
                admin.setUsername(admin.getUsername());
            }
            if (StrUtil.isBlank(admin.getNickname())) {
                admin.setNickname(admin.getUsername());
            }
            // 自动生成符合强密码规则的随机临时密码（8-20位，含大写、小写、数字、特殊符号）
            String tempPwd = com.cxy1ng.utils.PasswordValidator.generateStrongTempPassword();
            admin.setPwd(tempPwd);
            if (admin.getPerm() == null) {
                admin.setPerm(PermEnum.ADMIN.getMinPerm());
            }
            if (contentModerationService != null) {
                contentModerationService.assertCleanPlain("用户名", admin.getUsername());
                contentModerationService.assertCleanPlain("昵称", admin.getNickname());
            }
            adminMapper.insert(admin);
            Admin created = adminMapper.selectByUsername(admin.getUsername());
            if (created != null && created.getId() != null) {
                siteConfigService.putSystemValue("admin_need_change_pwd_" + created.getId(), "1", "管理员需首次登录重置密码", currentUser != null ? currentUser.getUsername() : "system");
            }
            return tempPwd;
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }

    }

    public void update(Admin admin) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum currentRole = PermEnum.getRoleByPerm(currentUser.getPerm());
        
        // 如果当前操作者是普通管理员(ADMIN，perm 10-14)，且目标更新的是超级管理员(SUPER_ADMIN，perm 15)或另一个管理员但权限高于等于自己，则拒绝
        if (currentRole.equals(PermEnum.ADMIN)) {
            if (admin.getPerm() != null && admin.getPerm() >= 15) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
            }
            Admin targetDb = adminMapper.selectById(admin.getId());
            if (targetDb != null && targetDb.getPerm() >= 15) {
                throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
            }
        }

        if (currentUser.getPerm() >= admin.getPerm() || (currentRole.equals(PermEnum.ADMIN) && admin.getPerm() < 15)) {
            if ("__CLEAR__".equals(admin.getApiKey())) {
                admin.setApiKey("");
            } else if (StrUtil.isNotBlank(admin.getApiKey())) {
                if (admin.getApiKey().contains("****")) {
                    admin.setApiKey(null);
                } else {
                    admin.setApiKey(ApiKeyCryptoUtil.encrypt(admin.getApiKey()));
                }
            } else {
                admin.setApiKey(null);
            }
            if (contentModerationService != null) {
                contentModerationService.assertCleanPlain("昵称", admin.getNickname());
            }
            adminMapper.update(admin);
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }

    }

    public void deleteById(Integer id) {
        deleteById(id, null);
    }

    /**
     * 仅超级管理员可删除普通管理员账号（软删除 30 天冷静期保护，必填理由）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.SUPER_ADMIN.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅超级管理员可删除管理员账号");
        }
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "删除管理员必须填写操作理由");
        }
        Admin target = adminMapper.selectById(id);
        if (target == null) {
            return;
        }
        if (target.getPerm() != null && target.getPerm() >= 15) {
            throw new CustomException(400, "不可删除超级管理员账号");
        }
        String trimmedReason = reason.trim();
        adminMapper.softDeleteById(id, currentUser.getUsername(), trimmedReason, new Date());
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "ADMIN",
                    id,
                    target.getUsername(),
                    "ADMIN",
                    "DELETE",
                    id,
                    null,
                    "删除管理员账号：" + target.getUsername() + " (#" + id + ")",
                    trimmedReason,
                    null,
                    null,
                    true
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateBanStatus(Admin req) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.SUPER_ADMIN.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅超级管理员可封禁或解封管理员账号");
        }
        if (req == null || req.getId() == null) {
            throw new CustomException(ResultCodeEnum.PARAM_LOST_ERROR);
        }
        Admin target = adminMapper.selectById(req.getId());
        if (target == null) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (target.getPerm() != null && target.getPerm() >= 15) {
            throw new CustomException(400, "不可封禁超级管理员账号");
        }
        int banned = (req.getBanned() != null && req.getBanned() == 1) ? 1 : 0;
        if (StrUtil.isBlank(req.getBanReason())) {
            throw new CustomException(400, banned == 1 ? "封禁管理员必须填写操作理由" : "解封管理员必须填写操作理由");
        }
        String reason = req.getBanReason().trim();
        String key = "admin_ban_" + req.getId();
        String oldValue = siteConfigService.getPlainValue(key, "0");
        String beforeSnap = cn.hutool.json.JSONUtil.createObj()
                .set("siteConfigKey", key)
                .set("oldValue", oldValue)
                .toString();
        String operator = currentUser.getUsername();
        if (banned == 1) {
            siteConfigService.putSystemValue(key, "1", "管理员账号封禁状态", operator);
        } else {
            siteConfigService.putSystemValue(key, "0", "管理员账号封禁状态", operator);
        }
        if (auditLogService != null) {
            String action = banned == 1 ? "BAN" : "UNBAN";
            auditLogService.record(
                    currentUser,
                    "ADMIN",
                    target.getId(),
                    target.getUsername(),
                    "ADMIN",
                    action,
                    target.getId(),
                    null,
                    (banned == 1 ? "封禁管理员账号：" : "解封管理员账号：") + target.getUsername(),
                    reason,
                    beforeSnap,
                    null,
                    true
            );
        }
        if (notificationService != null) {
            notificationService.notifyAdmin(
                    target.getId(),
                    currentUser,
                    "ADMIN",
                    banned == 1 ? "BAN" : "UNBAN",
                    target.getId(),
                    banned == 1 ? "您的管理员账号已被封禁" : "您的管理员账号已解除封禁",
                    banned == 1 ? "超级管理员已封禁您的后台管理员权限。" : "超级管理员已解除对您管理员账号的封禁。",
                    reason
            );
        }
        if (banned == 1 && loginSessionService != null) {
            loginSessionService.revokeAllForAccount("ADMIN", target.getId(), "管理员账号被封禁，会话失效");
        }
    }

    public void deleteBatch(List<Integer> ids) {
        deleteBatch(ids, null);
    }

    /**
     * 仅超级管理员可批量软删除普通管理员账号
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> ids, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.SUPER_ADMIN.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR.code, "仅超级管理员可删除管理员账号");
        }
        if (ids == null || ids.isEmpty()) {
            return;
        }
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "批量删除管理员必须填写操作理由");
        }
        String trimmedReason = reason.trim();
        Date now = new Date();
        List<Integer> deletedIds = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null) continue;
            Admin target = adminMapper.selectById(id);
            if (target == null) continue;
            if (target.getPerm() != null && target.getPerm() >= 15) {
                throw new CustomException(400, "不可删除超级管理员账号");
            }
            adminMapper.softDeleteById(id, currentUser.getUsername(), trimmedReason, now);
            deletedIds.add(id);
        }
        if (auditLogService != null && !deletedIds.isEmpty()) {
            auditLogService.record(
                    currentUser,
                    "ADMIN",
                    deletedIds.size() == 1 ? deletedIds.get(0) : null,
                    null,
                    "ADMIN",
                    "BATCH_DELETE",
                    deletedIds.size() == 1 ? deletedIds.get(0) : null,
                    deletedIds,
                    "批量删除管理员账号 " + deletedIds.size() + " 个",
                    trimmedReason,
                    null,
                    null,
                    true
            );
        }
    }

    public Admin login(Account account) {
        Admin dbAdmin = adminMapper.selectByUsername(account.getUsername());
        if (ObjectUtil.isNull(dbAdmin)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!account.getPwd().equals(dbAdmin.getPwd())) {
            throw new CustomException(ResultCodeEnum.USER_ACCOUNT_ERROR);
        }
        fillAdminBanStatus(dbAdmin);
        if (Integer.valueOf(1).equals(dbAdmin.getBanned())) {
            throw new CustomException(401, "您的管理员账号已被超级管理员封禁，无法登录系统后台");
        }
        if (StrUtil.isBlank(dbAdmin.getRole())) {
            dbAdmin.setRole(String.valueOf(PermEnum.getRoleByPerm(dbAdmin.getPerm())));
        }
        String tokenData = dbAdmin.getId() + "-" + dbAdmin.getPerm() + "-" + dbAdmin.getRole();
        boolean rememberMe = Boolean.TRUE.equals(account.getRememberMe());
        String jti = TokenUtils.newJti();
        String token = TokenUtils.createToken(tokenData, dbAdmin.getPwd(), rememberMe, jti);
        if (loginSessionService != null) {
            loginSessionService.recordLogin(dbAdmin, jti, rememberMe);
        }
        dbAdmin.setToken(token);
        dbAdmin.setHasApiKey(StrUtil.isNotBlank(dbAdmin.getApiKey()));
        dbAdmin.setApiKey(ApiKeyCryptoUtil.mask(dbAdmin.getApiKey()));
        return dbAdmin;
    }

    public void updatePwd(Account account) {
        Admin dbAdmin = adminMapper.selectByUsername(account.getUsername());
        if(ObjectUtil.isNull(dbAdmin)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!account.getPwd().equals(dbAdmin.getPwd())) {
            throw new CustomException(ResultCodeEnum.PARAM_PASSWORD_ERROR);
        }
        if (!com.cxy1ng.utils.PasswordValidator.isValid(account.getNewPwd())) {
            throw new CustomException(400, "新密码必须为8-20位，且同时包含大写字母、小写字母、数字和至少一个特殊符号");
        }
        dbAdmin.setPwd(account.getNewPwd());
        adminMapper.update(dbAdmin);
        if (loginSessionService != null) {
            loginSessionService.revokeAllForAccount("ADMIN", dbAdmin.getId(), "修改登录密码后全端会话自动失效");
        }
        // 清除临时密码重置标记
        siteConfigService.putSystemValue("admin_need_change_pwd_" + dbAdmin.getId(), "0", "管理员初始临时密码已重置", account.getUsername() != null ? account.getUsername() : "system");
    }
}
