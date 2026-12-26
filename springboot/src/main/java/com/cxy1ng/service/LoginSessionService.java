package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.LoginSession;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.LoginSessionMapper;
import com.cxy1ng.utils.ClientRequestUtil;
import com.cxy1ng.utils.TokenUtils;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * 登录设备与会话信任管理服务
 * <p>
 * 支持多端会话隔离、60 秒节流活跃时间刷新、近 30 天历史追溯、单设备撤销与一键下线其他全部设备。
 */
@Service
public class LoginSessionService {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_LOGGED_OUT = "LOGGED_OUT";
    public static final String STATUS_REVOKED = "REVOKED";
    public static final String STATUS_EXPIRED = "EXPIRED";

    /** 最近活跃时间写库节流间隔：60 秒 */
    public static final long TOUCH_INTERVAL_MILLIS = 60_000L;

    /** 历史记录查询及清理保留窗口：30 天 */
    public static final long HISTORY_RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000L;

    @Resource
    private LoginSessionMapper loginSessionMapper;

    @Resource
    private AuditLogService auditLogService;

    /**
     * 登录成功后记录一条带 jti 的设备会话
     */
    public void recordLogin(Account account, String jti, boolean rememberMe) {
        if (account == null || account.getId() == null || StrUtil.isBlank(jti)) {
            return;
        }
        Date now = new Date();
        int hours = TokenUtils.resolveExpireHours(rememberMe);
        String accountType = TokenUtils.resolveAccountType(account);
        String clientIp = ClientRequestUtil.resolveClientIp();
        String ua = ClientRequestUtil.resolveUserAgent();
        String deviceName = ClientRequestUtil.parseDeviceSummary(ua);

        // 同账号在同设备与同来源 IP 重新登录时自动替旧，防止免登录凭证重复堆积
        if (StrUtil.isNotBlank(deviceName)
                && !"未知设备".equals(deviceName)
                && StrUtil.isNotBlank(clientIp)) {
            loginSessionMapper.revokeSameDeviceActiveSessions(
                    accountType,
                    account.getId(),
                    deviceName,
                    clientIp,
                    jti,
                    now,
                    "同设备重新登录，旧会话已自动替换"
            );
        }

        LoginSession session = new LoginSession();
        session.setJti(jti);
        session.setAccountType(accountType);
        session.setAccountId(account.getId());
        session.setClientIp(clientIp);
        session.setUserAgent(ua);
        session.setDeviceName(deviceName);
        session.setRememberMe(rememberMe ? 1 : 0);
        session.setStatus(STATUS_ACTIVE);
        session.setLoginTime(now);
        session.setLastActiveTime(now);
        session.setExpireTime(DateUtil.offsetHour(now, hours));
        loginSessionMapper.insert(session);
    }

    /**
     * 校验指定 JWT jti 对应会话是否有效，并按 60 秒节流刷新最近活跃时间
     */
    public void validateAndTouch(String jti) {
        if (StrUtil.isBlank(jti)) {
            throw new CustomException(ResultCodeEnum.TOKEN_CHECK_ERROR);
        }
        LoginSession session = loginSessionMapper.selectByJti(jti);
        if (session == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_CHECK_ERROR);
        }
        Date now = new Date();
        if (STATUS_REVOKED.equals(session.getStatus())) {
            throw new CustomException(401, "当前设备的登录授权已被撤销，请重新登录");
        }
        if (STATUS_LOGGED_OUT.equals(session.getStatus())) {
            throw new CustomException(401, "登录会话已退出，请重新登录");
        }
        if (!STATUS_ACTIVE.equals(session.getStatus())
                || (session.getExpireTime() != null && now.after(session.getExpireTime()))) {
            if (STATUS_ACTIVE.equals(session.getStatus())) {
                loginSessionMapper.updateStatusByJti(jti, STATUS_EXPIRED, session.getExpireTime(), "登录会话自然过期");
            }
            throw new CustomException(ResultCodeEnum.TOKEN_CHECK_ERROR);
        }
        Date lastActive = session.getLastActiveTime();
        if (lastActive == null || (now.getTime() - lastActive.getTime()) >= TOUCH_INTERVAL_MILLIS) {
            loginSessionMapper.updateLastActiveTime(jti, now);
        }
    }

    /**
     * 主动退出登录时把当前设备会话标记为已退出
     */
    public void markLoggedOut(String jti) {
        if (StrUtil.isBlank(jti)) {
            return;
        }
        loginSessionMapper.updateStatusByJti(jti, STATUS_LOGGED_OUT, new Date(), "用户主动退出登录");
    }

    /**
     * 查询当前账号近 30 天内在线及历史登录设备列表，并标出当前正在使用的设备
     */
    public List<LoginSession> listMyRecentSessions() {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        Date now = new Date();
        loginSessionMapper.markExpiredSessions(now);

        String accountType = TokenUtils.resolveAccountType(currentUser);
        String currentJti = TokenUtils.extractCurrentJti();
        Date since = new Date(now.getTime() - HISTORY_RETENTION_MILLIS);

        List<LoginSession> list = loginSessionMapper.selectRecentByAccount(accountType, currentUser.getId(), since);
        if (list == null) {
            return Collections.emptyList();
        }
        for (LoginSession item : list) {
            item.setCurrent(StrUtil.isNotBlank(currentJti) && Objects.equals(currentJti, item.getJti()));
        }
        return list;
    }

    /**
     * 撤销指定其他设备的登录信任（禁止通过该接口撤销当前本机设备）
     */
    @Transactional(rollbackFor = Exception.class)
    public void revokeOtherSessionById(Integer sessionId) {
        if (sessionId == null) {
            throw new CustomException(ResultCodeEnum.PARAM_LOST_ERROR);
        }
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        String accountType = TokenUtils.resolveAccountType(currentUser);
        LoginSession target = loginSessionMapper.selectById(sessionId);
        if (target == null
                || !Objects.equals(accountType, target.getAccountType())
                || !Objects.equals(currentUser.getId(), target.getAccountId())) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        String currentJti = TokenUtils.extractCurrentJti();
        if (StrUtil.isNotBlank(currentJti) && Objects.equals(currentJti, target.getJti())) {
            throw new CustomException(400, "无法在此撤销当前正在使用的本机设备，请通过退出登录下线");
        }
        if (!STATUS_ACTIVE.equals(target.getStatus())) {
            throw new CustomException(400, "该设备会话已处于非活跃状态");
        }
        String reason = "用户在个人中心撤销该设备信任";
        int updated = loginSessionMapper.revokeByIdAndAccount(sessionId, accountType, currentUser.getId(), new Date(), reason);
        if (updated > 0 && auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    accountType,
                    currentUser.getId(),
                    currentUser.getUsername(),
                    "AUTH",
                    "REVOKE_SESSION",
                    sessionId,
                    null,
                    "撤销其他设备登录信任：" + StrUtil.blankToDefault(target.getDeviceName(), "未知设备")
                            + " (" + StrUtil.blankToDefault(target.getClientIp(), "-") + ")",
                    reason,
                    null,
                    null,
                    false
            );
        }
    }

    /**
     * 一键下线除本机外的所有其他在线设备会话
     */
    @Transactional(rollbackFor = Exception.class)
    public int revokeOtherSessions() {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        String currentJti = TokenUtils.extractCurrentJti();
        if (StrUtil.isBlank(currentJti)) {
            throw new CustomException(ResultCodeEnum.TOKEN_CHECK_ERROR);
        }
        String accountType = TokenUtils.resolveAccountType(currentUser);
        String reason = "用户一键下线除本机外的其他全部设备";
        int count = loginSessionMapper.revokeOtherSessions(accountType, currentUser.getId(), currentJti, new Date(), reason);
        if (count > 0 && auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    accountType,
                    currentUser.getId(),
                    currentUser.getUsername(),
                    "AUTH",
                    "REVOKE_OTHER_SESSIONS",
                    null,
                    null,
                    "一键下线其他全部登录设备，共 " + count + " 台",
                    reason,
                    null,
                    null,
                    false
            );
        }
        return count;
    }

    /**
     * 安全联动：改密、封禁或提交注销时同步撤销该账号下所有在线设备会话
     */
    public void revokeAllForAccount(String accountType, Integer accountId, String reason) {
        if (StrUtil.isBlank(accountType) || accountId == null) {
            return;
        }
        loginSessionMapper.revokeAllByAccount(
                accountType,
                accountId,
                new Date(),
                StrUtil.blankToDefault(reason, "账号安全状态变更导致会话失效")
        );
    }
}
