package com.cxy1ng.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.Constants;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.entity.User;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.mapper.UserMapper;
import com.cxy1ng.mapper.NotebookMapper;
import com.cxy1ng.mapper.BillMapper;
import com.cxy1ng.mapper.PlanMapper;
import com.cxy1ng.entity.Notebook;
import com.cxy1ng.entity.Bill;
import com.cxy1ng.entity.Plan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.cxy1ng.utils.ApiKeyCryptoUtil;
import com.cxy1ng.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.apache.poi.util.StringUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class UserService {

    public static final long DEREGISTER_COOLDOWN_MILLIS = 7L * 24 * 60 * 60 * 1000L;

    @Resource
    private UserMapper userMapper;

    @Resource
    private SiteConfigService siteConfigService;

    @Resource
    private NotebookMapper notebookMapper;

    @Resource
    private BillMapper billMapper;

    @Resource
    private PlanMapper planMapper;

    @Resource
    private AuditLogService auditLogService;

    @Resource
    private NotificationService notificationService;

    @Resource
    private LoginSessionService loginSessionService;

    @Resource
    private ContentModerationService contentModerationService;

    private static final long WINDOW_24H_MS = 24L * 60 * 60 * 1000;
    private static final int AUTO_BAN_THRESHOLD = 10;

    public static long getDurationMsByLevel(int level) {
        return switch (level) {
            case 1 -> 24L * 60 * 60 * 1000L;           // 一次：24小时
            case 2 -> 3L * 24 * 60 * 60 * 1000L;       // 二次：3天
            case 3 -> 30L * 24 * 60 * 60 * 1000L;      // 三次：1个月(30天)
            default -> -1L;                            // 四次及以上：永久
        };
    }

    public static String getDurationLabelByLevel(int level) {
        return switch (level) {
            case 1 -> "24小时";
            case 2 -> "3天";
            case 3 -> "1个月";
            default -> "永久";
        };
    }

    public void populateBanInfo(User user) {
        if (user == null || user.getId() == null) return;

        // 1. 读取整个账号封禁状态（仅针对存钱日记、存钱计划、个人简介内容违规）
        String accRaw = siteConfigService.getPlainValue("account_ban_" + user.getId(), "");
        if (StrUtil.isNotBlank(accRaw)) {
            try {
                cn.hutool.json.JSONObject accObj = cn.hutool.json.JSONUtil.parseObj(accRaw);
                int isAccBanned = accObj.getInt("banned", 0);
                String accReason = accObj.getStr("banReason", "");
                String accTime = accObj.getStr("banTime", "");
                user.setAccountBanned(isAccBanned);
                user.setAccountBanReason(accReason);
                user.setAccountBanTime(accTime);
                user.setBanned(isAccBanned);
                user.setBanReason(accReason);
                user.setBanTime(accTime);
            } catch (Exception ignored) {
                user.setAccountBanned(0);
                user.setBanned(0);
            }
        } else {
            user.setAccountBanned(0);
            user.setBanned(0);
        }

        // 2. 读取 AI 对话功能封禁状态（阶梯式：1次24h、2次3天、3次1个月、4次永久）
        String aiKey = "ai_ban_" + user.getId();
        String aiRaw = siteConfigService.getPlainValue(aiKey, "");
        if (StrUtil.isBlank(aiRaw)) {
            // 兼容旧版 user_ban_ 键并自动迁移为 ai_ban_
            String legacyRaw = siteConfigService.getPlainValue("user_ban_" + user.getId(), "");
            if (StrUtil.isNotBlank(legacyRaw)) {
                aiRaw = legacyRaw;
            }
        }
        if (StrUtil.isNotBlank(aiRaw)) {
            try {
                cn.hutool.json.JSONObject aiObj = cn.hutool.json.JSONUtil.parseObj(aiRaw);
                int aiBanned = aiObj.getInt("aiBanned", aiObj.getInt("banned", 0));
                int aiBanCount = aiObj.getInt("aiBanCount", aiBanned == 1 ? 1 : 0);
                int aiBanLevel = aiObj.getInt("aiBanLevel", aiBanCount > 0 ? Math.min(4, aiBanCount) : 0);
                String aiBanReason = aiObj.getStr("aiBanReason", aiObj.getStr("banReason", ""));
                String aiBanTime = aiObj.getStr("aiBanTime", aiObj.getStr("banTime", ""));
                String aiBanDuration = aiObj.getStr("aiBanDuration", aiBanLevel > 0 ? getDurationLabelByLevel(aiBanLevel) : "");
                String aiBanExpireTime = aiObj.getStr("aiBanExpireTime", aiBanLevel >= 4 ? "永久" : "");
                long expireMs = aiObj.getLong("aiBanExpireMs", -1L);

                // 检查非永久封禁是否已自然到期
                if (aiBanned == 1 && expireMs > 0 && System.currentTimeMillis() >= expireMs) {
                    aiBanned = 0;
                    aiObj.set("aiBanned", 0);
                    aiObj.set("banned", 0);
                    siteConfigService.putSystemValue(aiKey, aiObj.toString(), "用户AI对话阶梯封禁状态", "auto-expire");
                }

                user.setAiBanned(aiBanned);
                user.setAiBanCount(aiBanCount);
                user.setAiBanLevel(aiBanLevel);
                user.setAiBanReason(aiBanReason);
                user.setAiBanTime(aiBanTime);
                user.setAiBanDuration(aiBanDuration);
                user.setAiBanExpireTime(aiBanExpireTime);
            } catch (Exception ignored) {
                user.setAiBanned(0);
                user.setAiBanCount(0);
                user.setAiBanLevel(0);
            }
        } else {
            user.setAiBanned(0);
            user.setAiBanCount(0);
            user.setAiBanLevel(0);
        }

        // 3. 读取并滚动过滤 24 小时内的 AI 违规行为记录（绑定用户，管理员可见）
        String vioRaw = siteConfigService.getPlainValue("user_violations_" + user.getId(), "");
        cn.hutool.json.JSONArray validLogs = new cn.hutool.json.JSONArray();
        if (StrUtil.isNotBlank(vioRaw)) {
            long cutoff = System.currentTimeMillis() - WINDOW_24H_MS;
            try {
                cn.hutool.json.JSONArray arr = cn.hutool.json.JSONUtil.parseArray(vioRaw);
                for (int i = 0; i < arr.size(); i++) {
                    cn.hutool.json.JSONObject item = arr.getJSONObject(i);
                    if (item != null && item.getLong("ts", 0L) >= cutoff) {
                        validLogs.add(item);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        user.setViolationCount24h(validLogs.size());
        user.setViolationLogs(validLogs.toString());

        // 4. 读取管理员创建普通账号的首次登录重置密码标记（自主注册用户无此标记）
        String needPwdVal = siteConfigService.getPlainValue("user_need_change_pwd_" + user.getId(), "");
        if (("1".equals(needPwdVal != null ? needPwdVal.trim() : "")) || Constants.USER_DEFAULT_PASSWORD.equals(user.getPwd())) {
            user.setNeedChangePwd(1);
        } else {
            user.setNeedChangePwd(0);
        }
    }

    /**
     * 构造并持久化指定等级的 AI 封禁记录
     */
    private cn.hutool.json.JSONObject applyAiBanByLevel(Integer userId, int banCount, int level, String reason, String operator) {
        int clampedLevel = Math.max(1, Math.min(4, level));
        long nowMs = System.currentTimeMillis();
        String nowStr = DateUtil.now();
        long durationMs = getDurationMsByLevel(clampedLevel);
        String durationLabel = getDurationLabelByLevel(clampedLevel);
        long expireMs = durationMs > 0 ? (nowMs + durationMs) : -1L;
        String expireTimeStr = durationMs > 0
                ? DateUtil.formatDateTime(new java.util.Date(expireMs))
                : "永久";

        cn.hutool.json.JSONObject banObj = new cn.hutool.json.JSONObject();
        banObj.set("aiBanned", 1);
        banObj.set("banned", 1);
        banObj.set("aiBanCount", Math.max(banCount, clampedLevel));
        banObj.set("aiBanLevel", clampedLevel);
        banObj.set("aiBanReason", reason);
        banObj.set("aiBanTime", nowStr);
        banObj.set("aiBanStartMs", nowMs);
        banObj.set("aiBanDuration", durationLabel);
        banObj.set("aiBanExpireTime", expireTimeStr);
        banObj.set("aiBanExpireMs", expireMs);

        siteConfigService.putSystemValue("ai_ban_" + userId, banObj.toString(), "用户AI对话阶梯封禁状态", operator);
        return banObj;
    }

    /**
     * 记录一次用户 AI 违规行为（24 小时滚动窗口），若 24h 内未处分的累计违规超过 10 次则自动按阶梯封禁其 AI 对话功能
     * （一次：24小时，二次：3天，三次：1个月，四次：永久）
     */
    public synchronized java.util.Map<String, Object> recordAiViolation(Integer userId, String category, String snippet, String source) {
        java.util.Map<String, Object> res = new java.util.HashMap<>();
        if (userId == null) {
            res.put("violationCount24h", 0);
            res.put("aiBanned", 0);
            res.put("banned", 0);
            return res;
        }
        long nowMs = System.currentTimeMillis();
        long cutoff = nowMs - WINDOW_24H_MS;
        String vioKey = "user_violations_" + userId;
        String vioRaw = siteConfigService.getPlainValue(vioKey, "");
        cn.hutool.json.JSONArray validLogs = new cn.hutool.json.JSONArray();
        int uncountedCount = 0;

        if (StrUtil.isNotBlank(vioRaw)) {
            try {
                cn.hutool.json.JSONArray arr = cn.hutool.json.JSONUtil.parseArray(vioRaw);
                for (int i = 0; i < arr.size(); i++) {
                    cn.hutool.json.JSONObject item = arr.getJSONObject(i);
                    if (item != null && item.getLong("ts", 0L) >= cutoff) {
                        validLogs.add(item);
                        if (!item.getBool("settled", false)) {
                            uncountedCount++;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        String safeSnippet = snippet != null ? snippet.replaceAll("\\s+", " ").trim() : "";
        if (safeSnippet.length() > 140) {
            safeSnippet = safeSnippet.substring(0, 140) + "...";
        }

        cn.hutool.json.JSONObject newEntry = new cn.hutool.json.JSONObject();
        newEntry.set("ts", nowMs);
        newEntry.set("time", DateUtil.now());
        newEntry.set("category", StrUtil.isNotBlank(category) ? category : "违反《星界用户服务协议》");
        newEntry.set("source", StrUtil.isNotBlank(source) ? source : "前端拦截");
        newEntry.set("snippet", safeSnippet);
        newEntry.set("settled", false);
        validLogs.add(newEntry);
        uncountedCount++;

        int count24h = validLogs.size();

        // 读取当前 AI 封禁状态与历史累计封禁次数
        User tempUser = new User();
        tempUser.setId(userId);
        populateBanInfo(tempUser);

        int currentAiBanned = tempUser.getAiBanned() != null ? tempUser.getAiBanned() : 0;
        int prevBanCount = tempUser.getAiBanCount() != null ? tempUser.getAiBanCount() : 0;

        // 当 24 小时内累计违规超过 10 次（即 > 10）且当前未封禁时，触发自动阶梯封禁
        if (uncountedCount > AUTO_BAN_THRESHOLD && currentAiBanned != 1) {
            int nextBanCount = prevBanCount + 1;
            int nextLevel = Math.min(4, nextBanCount);
            String autoReason = "24 小时内多次发送违反《星界用户服务协议》的受限或敏感内容";

            // 将本轮触发封禁的违规记录标记为已结算，保留在 24h 列表供管理员审查
            for (int i = 0; i < validLogs.size(); i++) {
                cn.hutool.json.JSONObject item = validLogs.getJSONObject(i);
                if (item != null) {
                    item.set("settled", true);
                }
            }
            siteConfigService.putSystemValue(vioKey, validLogs.toString(), "用户24h内AI违规记录", "guardrail");
            applyAiBanByLevel(userId, nextBanCount, nextLevel, autoReason, "auto-guardrail");
            populateBanInfo(tempUser);
        } else {
            siteConfigService.putSystemValue(vioKey, validLogs.toString(), "用户24h内AI违规记录", "guardrail");
        }

        res.put("violationCount24h", count24h);
        res.put("uncountedCount24h", uncountedCount);
        res.put("threshold", AUTO_BAN_THRESHOLD);
        res.put("aiBanned", tempUser.getAiBanned());
        res.put("banned", tempUser.getAiBanned());
        res.put("aiBanLevel", tempUser.getAiBanLevel());
        res.put("aiBanCount", tempUser.getAiBanCount());
        res.put("aiBanReason", tempUser.getAiBanReason());
        res.put("banReason", tempUser.getAiBanReason());
        res.put("aiBanTime", tempUser.getAiBanTime());
        res.put("banTime", tempUser.getAiBanTime());
        res.put("aiBanDuration", tempUser.getAiBanDuration());
        res.put("aiBanExpireTime", tempUser.getAiBanExpireTime());
        return res;
    }

    /**
     * 管理员更新用户「账号封禁」状态（仅限存钱日记、存钱计划、个人简介等社区内容违规）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateBanStatus(User req) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.ADMIN.equals(role) && !PermEnum.SUPER_ADMIN.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (req == null || req.getId() == null) {
            throw new CustomException(ResultCodeEnum.PARAM_LOST_ERROR);
        }
        User target = userMapper.selectById(req.getId());
        if (target == null) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        int banned = (req.getBanned() != null && req.getBanned() == 1) || (req.getAccountBanned() != null && req.getAccountBanned() == 1) ? 1 : 0;
        String reason = StrUtil.isNotBlank(req.getBanReason()) ? req.getBanReason().trim()
                : (StrUtil.isNotBlank(req.getAccountBanReason()) ? req.getAccountBanReason().trim() : null);
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, banned == 1 ? "封禁用户账号必须填写操作理由" : "解封用户账号必须填写操作理由");
        }
        String key = "account_ban_" + req.getId();
        String operator = currentUser.getUsername();
        String oldValue = siteConfigService.getPlainValue(key, "");
        String beforeSnap = cn.hutool.json.JSONUtil.createObj()
                .set("siteConfigKey", key)
                .set("oldValue", oldValue)
                .toString();
        if (banned == 1) {
            cn.hutool.json.JSONObject obj = new cn.hutool.json.JSONObject();
            obj.set("banned", 1);
            obj.set("banReason", reason);
            obj.set("banTime", DateUtil.now());
            siteConfigService.putSystemValue(key, obj.toString(), "用户账号封禁状态(日记/计划/简介违规)", operator);
        } else {
            siteConfigService.putSystemValue(key, "", "用户账号封禁状态(日记/计划/简介违规)", operator);
        }
        if (auditLogService != null) {
            String action = banned == 1 ? "BAN" : "UNBAN";
            auditLogService.record(
                    currentUser,
                    "USER",
                    target.getId(),
                    target.getUsername(),
                    "USER",
                    action,
                    target.getId(),
                    null,
                    (banned == 1 ? "封禁用户账号：" : "解封用户账号：") + target.getUsername(),
                    reason,
                    beforeSnap,
                    null,
                    true
            );
        }
        if (notificationService != null) {
            notificationService.notifyUser(
                    target.getId(),
                    currentUser,
                    "USER",
                    banned == 1 ? "BAN" : "UNBAN",
                    target.getId(),
                    banned == 1 ? "您的账号已被封禁" : "您的账号已解除封禁",
                    banned == 1 ? "您的账号已被管理员限制登录使用。" : "您的账号封禁状态已解除，现可正常登录。",
                    reason
            );
        }
        if (banned == 1 && loginSessionService != null) {
            loginSessionService.revokeAllForAccount("USER", target.getId(), "账号被封禁，会话失效");
        }
    }

    /**
     * 管理员审核、解除、降级或手动调整用户的 AI 对话功能封禁
     */
    public void auditAiBan(java.util.Map<String, Object> payload) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!PermEnum.ADMIN.equals(role) && !PermEnum.SUPER_ADMIN.equals(role)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        Integer userId = payload.get("userId") != null ? Integer.valueOf(String.valueOf(payload.get("userId"))) : null;
        if (userId == null) {
            throw new CustomException(ResultCodeEnum.PARAM_LOST_ERROR);
        }
        User existingUser = userMapper.selectById(userId);
        String action = String.valueOf(payload.getOrDefault("action", "UNBAN")).toUpperCase();
        String reason = String.valueOf(payload.getOrDefault("reason", "")).trim();
        String operator = currentUser.getUsername();

        User target = new User();
        target.setId(userId);
        populateBanInfo(target);
        int currentCount = target.getAiBanCount() != null ? target.getAiBanCount() : 0;
        int currentLevel = target.getAiBanLevel() != null ? target.getAiBanLevel() : 0;

        if ("CLEAR_VIOLATIONS".equals(action)) {
            siteConfigService.putSystemValue("user_violations_" + userId, "[]", "用户24h内AI违规记录", operator);
            return;
        }

        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "执行 AI 权限审核操作（封禁/降级/解封）必须填写处理理由");
        }

        if ("UNBAN".equals(action)) {
            boolean resetCount = Boolean.parseBoolean(String.valueOf(payload.getOrDefault("resetCount", "false")));
            int nextCount = resetCount ? 0 : currentCount;
            cn.hutool.json.JSONObject obj = new cn.hutool.json.JSONObject();
            obj.set("aiBanned", 0);
            obj.set("banned", 0);
            obj.set("aiBanCount", nextCount);
            obj.set("aiBanLevel", 0);
            obj.set("aiBanReason", "");
            obj.set("aiBanTime", "");
            obj.set("aiBanDuration", "");
            obj.set("aiBanExpireTime", "");
            obj.set("aiBanExpireMs", -1L);
            siteConfigService.putSystemValue("ai_ban_" + userId, obj.toString(), "用户AI对话阶梯封禁状态", operator);
            siteConfigService.putSystemValue("user_ban_" + userId, "", "旧版AI封禁清理", operator);

            // 将当前 24h 违规记录全部标记为已结算（管理员仍可查看历史，但不会立刻再次触发自动封禁）
            String vioKey = "user_violations_" + userId;
            String vioRaw = siteConfigService.getPlainValue(vioKey, "");
            if (StrUtil.isNotBlank(vioRaw)) {
                try {
                    cn.hutool.json.JSONArray arr = cn.hutool.json.JSONUtil.parseArray(vioRaw);
                    for (int i = 0; i < arr.size(); i++) {
                        cn.hutool.json.JSONObject item = arr.getJSONObject(i);
                        if (item != null) item.set("settled", true);
                    }
                    siteConfigService.putSystemValue(vioKey, arr.toString(), "用户24h内AI违规记录", operator);
                } catch (Exception ignored) {
                }
            }
            if (auditLogService != null) {
                auditLogService.record(currentUser, "USER", userId,
                        existingUser != null ? existingUser.getUsername() : null,
                        "USER", "AI_UNBAN", userId, null,
                        "解除用户 AI 对话封禁：" + (existingUser != null ? existingUser.getUsername() : "#" + userId),
                        reason, null, null, false);
            }
            if (notificationService != null) {
                notificationService.notifyUser(userId, currentUser, "USER", "AI_UNBAN", userId,
                        "您的 AI 对话权限已解除限制",
                        "管理员已审核解除您的 AI 对话封禁，现可继续使用智能账单分析功能。",
                        reason);
            }
            return;
        }

        if ("DOWNGRADE".equals(action) || "BAN".equals(action)) {
            int targetLevel = payload.get("targetLevel") != null
                    ? Integer.parseInt(String.valueOf(payload.get("targetLevel")))
                    : Math.max(1, currentLevel - 1);
            targetLevel = Math.max(1, Math.min(4, targetLevel));
            applyAiBanByLevel(userId, targetLevel, targetLevel, reason, operator);
            siteConfigService.putSystemValue("user_ban_" + userId, "", "旧版AI封禁清理", operator);
            if (auditLogService != null) {
                auditLogService.record(currentUser, "USER", userId,
                        existingUser != null ? existingUser.getUsername() : null,
                        "USER", "AI_" + action, userId, null,
                        ("DOWNGRADE".equals(action) ? "降级用户 AI 封禁至第 " : "调整用户 AI 封禁为第 ") + targetLevel + " 档（" + getDurationLabelByLevel(targetLevel) + "）",
                        reason, null, null, false);
            }
            if (notificationService != null) {
                notificationService.notifyUser(userId, currentUser, "USER", "AI_" + action, userId,
                        "DOWNGRADE".equals(action) ? "您的 AI 对话封禁档位已降级调整" : "您的 AI 对话权限已被限制",
                        "处分档位：第 " + targetLevel + " 档（" + getDurationLabelByLevel(targetLevel) + "）。",
                        reason);
            }
        }
    }

    public List<User> selectAll(User user) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.ADMIN) || role.equals(PermEnum.SUPER_ADMIN)) {
            List<User> list = userMapper.selectAll(user);
            list.forEach(this::populateBanInfo);
            return list;
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
    }

    public User selectById(Integer id) {
        User user = userMapper.selectById(id);
        if (user != null) {
            user.setHasApiKey(StrUtil.isNotBlank(user.getApiKey()));
            populateBanInfo(user);
        }
        return user;
    }

    public PageInfo<User> selectPage(User user, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.ADMIN) || role.equals(PermEnum.SUPER_ADMIN)) {
            PageHelper.startPage(pageNum, pageSize);
            List<User> list = userMapper.selectAll(user);
            list.forEach(this::populateBanInfo);
            return PageInfo.of(list);
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
    }

    public String insert(User user) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (role.equals(PermEnum.ADMIN) || role.equals(PermEnum.SUPER_ADMIN)) {
            User dbUser = userMapper.selectByUsername(user.getUsername());
            if (ObjectUtil.isNotNull(dbUser)) {
                throw new CustomException(ResultCodeEnum.USER_EXIST_ERROR);
            }
            if (ObjectUtil.isEmpty(user.getUsername())) {
                user.setUsername(user.getUsername());
            }
            if (ObjectUtil.isEmpty(user.getNickname())) {
                user.setNickname(user.getUsername());
            }
            String defaultPwd = Constants.USER_DEFAULT_PASSWORD;
            if (ObjectUtil.isEmpty(user.getPwd())) {
                user.setPwd(defaultPwd);
            } else {
                defaultPwd = user.getPwd();
            }
            user.setPerm(PermEnum.USER.getMinPerm());
            user.setRole(String.valueOf(PermEnum.getRoleByPerm(user.getPerm())));
            if (contentModerationService != null) {
                contentModerationService.assertCleanPlain("用户名", user.getUsername());
                contentModerationService.assertCleanPlain("昵称", user.getNickname());
                contentModerationService.assertCleanPlain("个人简介", user.getDescriptiontext());
            }
            userMapper.insert(user);
            User created = userMapper.selectByUsername(user.getUsername());
            if (created != null && created.getId() != null) {
                siteConfigService.putSystemValue("user_need_change_pwd_" + created.getId(), "1", "管理员创建普通用户需首次登录重置密码", currentUser != null ? currentUser.getUsername() : "system");
            }
            return defaultPwd;
        } else {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
    }

    public void update(User user) {
        if ("__CLEAR__".equals(user.getApiKey())) {
            user.setApiKey("");
        } else if (StrUtil.isNotBlank(user.getApiKey())) {
            // 如果包含脱敏星号则不覆盖原数据库值
            if (user.getApiKey().contains("****")) {
                user.setApiKey(null);
            } else {
                user.setApiKey(ApiKeyCryptoUtil.encrypt(user.getApiKey()));
            }
        } else {
            user.setApiKey(null);
        }
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("昵称", user.getNickname());
            contentModerationService.assertCleanPlain("个人简介", user.getDescriptiontext());
        }
        userMapper.update(user);
    }

    public void deleteById(Integer id) {
        deleteById(id, null);
    }

    /**
     * 软删除用户账号（30天冷静期内保留文件与业务数据，可由超管无损回滚；管理员删除必填理由）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!role.equals(PermEnum.ADMIN) && !role.equals(PermEnum.SUPER_ADMIN)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "删除用户必须填写操作理由");
        }
        User dbUser = userMapper.selectById(id);
        if (dbUser == null) {
            return;
        }
        String trimmedReason = reason.trim();
        userMapper.softDeleteById(id, currentUser.getUsername(), trimmedReason, new Date());
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    id,
                    dbUser.getUsername(),
                    "USER",
                    "DELETE",
                    id,
                    null,
                    "删除用户账号：" + dbUser.getUsername() + " (#" + id + ")",
                    trimmedReason,
                    null,
                    null,
                    true
            );
        }
    }

    /**
     * 用户自主注销账户（开启 7 天冷静期，不立即删除数据；冷静期内重新登录自动取消，到期由定时任务清理）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deregister(String pwd) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser == null || currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        User dbUser = userMapper.selectById(currentUser.getId());
        if (dbUser == null) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!pwd.equals(dbUser.getPwd())) {
            throw new CustomException(400, "密码校验失败，无法提交注销申请");
        }
        Date deadline = new Date(System.currentTimeMillis() + DEREGISTER_COOLDOWN_MILLIS);
        userMapper.updateDeregisterDeadline(dbUser.getId(), deadline);
        if (loginSessionService != null) {
            loginSessionService.revokeAllForAccount("USER", dbUser.getId(), "账号进入注销冷静期，会话失效");
        }
        if (auditLogService != null) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    dbUser.getId(),
                    dbUser.getUsername(),
                    "USER",
                    "DEREGISTER_REQUEST",
                    dbUser.getId(),
                    null,
                    "申请注销账号：" + dbUser.getUsername() + "（7天冷静期至 " + DateUtil.formatDateTime(deadline) + "）",
                    "用户自主申请注销",
                    null,
                    null,
                    false
            );
        }
        if (notificationService != null) {
            notificationService.notifyUser(
                    dbUser.getId(),
                    currentUser,
                    "USER",
                    "DEREGISTER_REQUEST",
                    dbUser.getId(),
                    "账号已进入 7 天注销冷静期",
                    "您的账号将于 " + DateUtil.formatDateTime(deadline) + " 后永久注销。如在此期间重新登录，将自动取消注销并恢复使用。",
                    "用户自主申请注销"
            );
        }
    }

    /**
     * 级联清理用户本地媒体文件（头像、富文本日记插图）及全部关联业务数据
     */
    public void cleanupUserFilesAndData(User dbUser) {
        if (dbUser == null || dbUser.getId() == null) return;
        Integer userId = dbUser.getId();

        // 1. 物理清理该用户存储在 ./files/ 下的头像文件
        String avatar = dbUser.getAvatar();
        if (StrUtil.isNotBlank(avatar) && avatar.contains("/files/")) {
            String fileName = avatar.substring(avatar.lastIndexOf("/files/") + 7);
            String filePath = System.getProperty("user.dir") + "/files/" + fileName;
            try {
                cn.hutool.core.io.FileUtil.del(filePath);
            } catch (Exception ignored) {}
        }

        // 2. 物理清理理财日记富文本中上传的本地插图，并级联清理日记记录
        try {
            Notebook queryNb = new Notebook();
            queryNb.setUserId(userId);
            List<Notebook> nbList = notebookMapper.selectAll(queryNb);
            if (nbList != null) {
                for (Notebook nb : nbList) {
                    cleanupHtmlImages(nb.getContent());
                    notebookMapper.deleteById(nb.getId());
                }
            }
        } catch (Exception ignored) {}

        // 3. 级联清理账单与存钱计划
        try {
            Bill queryBill = new Bill();
            queryBill.setUserId(userId);
            List<Bill> billList = billMapper.selectAll(queryBill);
            if (billList != null) {
                for (Bill b : billList) {
                    billMapper.deleteById(b.getId());
                }
            }
        } catch (Exception ignored) {}

        try {
            Plan queryPlan = new Plan();
            queryPlan.setUserId(userId);
            List<Plan> planList = planMapper.selectAll(queryPlan);
            if (planList != null) {
                for (Plan p : planList) {
                    planMapper.deleteById(p.getId());
                }
            }
        } catch (Exception ignored) {}

        // 4. 清理 site_config 中该用户相关的配置项
        try {
            siteConfigService.putSystemValue("user_need_change_pwd_" + userId, "0", "用户已注销", "system");
        } catch (Exception ignored) {}

        // 5. 删除用户表主记录
        userMapper.deleteById(userId);
    }

    /**
     * 解析富文本 HTML 中引用本地 ./files/ 的图片并执行磁盘物理删除
     */
    public static void cleanupHtmlImages(String content) {
        if (StrUtil.isBlank(content)) return;
        Pattern imgPattern = Pattern.compile("<img[^>]+src=['\"]([^'\"]+)['\"]", Pattern.CASE_INSENSITIVE);
        Matcher matcher = imgPattern.matcher(content);
        String baseDir = System.getProperty("user.dir") + "/files/";
        while (matcher.find()) {
            String src = matcher.group(1);
            if (StrUtil.isNotBlank(src) && src.contains("/files/")) {
                String fileName = src.substring(src.lastIndexOf("/files/") + 7);
                try {
                    cn.hutool.core.io.FileUtil.del(baseDir + fileName);
                } catch (Exception ignored) {}
            }
        }
    }

    public void deleteBatch(List<Integer> ids) {
        deleteBatch(ids, null);
    }

    /**
     * 批量软删除用户账号（30天冷静期保护，必填理由）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Integer> ids, String reason) {
        Account currentUser = TokenUtils.getCurrentUser();
        PermEnum role = PermEnum.getRoleByPerm(currentUser.getPerm());
        if (!role.equals(PermEnum.ADMIN) && !role.equals(PermEnum.SUPER_ADMIN)) {
            throw new CustomException(ResultCodeEnum.PERMISSION_ERROR);
        }
        if (ids == null || ids.isEmpty()) {
            return;
        }
        if (StrUtil.isBlank(reason)) {
            throw new CustomException(400, "批量删除用户必须填写操作理由");
        }
        String trimmedReason = reason.trim();
        Date now = new Date();
        List<Integer> deletedIds = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null) continue;
            User dbUser = userMapper.selectById(id);
            if (dbUser != null) {
                userMapper.softDeleteById(id, currentUser.getUsername(), trimmedReason, now);
                deletedIds.add(id);
            }
        }
        if (auditLogService != null && !deletedIds.isEmpty()) {
            auditLogService.record(
                    currentUser,
                    "USER",
                    deletedIds.size() == 1 ? deletedIds.get(0) : null,
                    null,
                    "USER",
                    "BATCH_DELETE",
                    deletedIds.size() == 1 ? deletedIds.get(0) : null,
                    deletedIds,
                    "批量删除用户账号 " + deletedIds.size() + " 个",
                    trimmedReason,
                    null,
                    null,
                    true
            );
        }
    }

    public Account login(Account account) {
        User dbUser = userMapper.selectByUsername(account.getUsername());
        if (ObjectUtil.isNull(dbUser)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!account.getPwd().equals(dbUser.getPwd())) {
            throw new CustomException(ResultCodeEnum.USER_ACCOUNT_ERROR);
        }
        populateBanInfo(dbUser);
        if (Integer.valueOf(1).equals(dbUser.getAccountBanned())) {
            String reason = StrUtil.isNotBlank(dbUser.getAccountBanReason())
                    ? dbUser.getAccountBanReason()
                    : "您的账号因存钱计划、理财日记或个人简介内容违规已被封禁";
            throw new CustomException(ResultCodeEnum.USER_BANNED_ERROR.code, "账号已被封禁：" + reason);
        }
        if (dbUser.getDeregisterDeadline() != null) {
            userMapper.updateDeregisterDeadline(dbUser.getId(), null);
            dbUser.setDeregisterDeadline(null);
            dbUser.setDeregisterCancelled(true);
            if (auditLogService != null) {
                auditLogService.record(
                        dbUser,
                        "USER",
                        dbUser.getId(),
                        dbUser.getUsername(),
                        "USER",
                        "DEREGISTER_CANCEL",
                        dbUser.getId(),
                        null,
                        "用户在 7 天冷静期内重新登录，自动取消注销：" + dbUser.getUsername(),
                        "冷静期内重新登录自动撤销注销",
                        null,
                        null,
                        false
                );
            }
            if (notificationService != null) {
                notificationService.notifyUser(
                        dbUser.getId(),
                        null,
                        "USER",
                        "DEREGISTER_CANCEL",
                        dbUser.getId(),
                        "已自动取消账号注销申请",
                        "检测到您在 7 天注销冷静期内重新登录，系统已为您自动取消注销并恢复账号正常状态。",
                        "冷静期内重新登录"
                );
            }
        }
        if (StrUtil.isBlank(dbUser.getRole())) {
            dbUser.setRole(String.valueOf(PermEnum.getRoleByPerm(dbUser.getPerm())));
        }
        String tokenData = dbUser.getId() + "-" + dbUser.getPerm() + "-" + dbUser.getRole();
        boolean rememberMe = Boolean.TRUE.equals(account.getRememberMe());
        String jti = TokenUtils.newJti();
        String token = TokenUtils.createToken(tokenData, dbUser.getPwd(), rememberMe, jti);
        if (loginSessionService != null) {
            loginSessionService.recordLogin(dbUser, jti, rememberMe);
        }
        dbUser.setToken(token);
        dbUser.setHasApiKey(StrUtil.isNotBlank(dbUser.getApiKey()));
        dbUser.setApiKey(ApiKeyCryptoUtil.mask(dbUser.getApiKey()));
        return dbUser;
    }

    public void register(Account account) {
        User dbUser = userMapper.selectByUsername(account.getUsername());
        if (ObjectUtil.isNotNull(dbUser)) {
            throw new CustomException(ResultCodeEnum.USER_EXIST_ERROR);
        }
        if (!com.cxy1ng.utils.PasswordValidator.isValid(account.getPwd())) {
            throw new CustomException(400, "密码必须为8-20位，且同时包含大写字母、小写字母、数字和至少一个特殊符号");
        }
        User user = new User();
        user.setUsername(account.getUsername());
        user.setNickname(StrUtil.isNotBlank(account.getUsername()) ? account.getUsername() : "新用户");
        if (contentModerationService != null) {
            contentModerationService.assertCleanPlain("用户名", user.getUsername());
        }
        user.setPwd(account.getPwd());
        user.setPerm(PermEnum.USER.getMinPerm());
        user.setRole(String.valueOf(PermEnum.USER));
        userMapper.insert(user);
    }

    public void updatePwd(Account account) {
        User dbUser = this.selectById(account.getId());
        if (ObjectUtil.isNull(dbUser)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!account.getPwd().equals(dbUser.getPwd())) {
            throw new CustomException(ResultCodeEnum.PARAM_PASSWORD_ERROR);
        }
        if (!com.cxy1ng.utils.PasswordValidator.isValid(account.getNewPwd())) {
            throw new CustomException(400, "新密码必须为8-20位，且同时包含大写字母、小写字母、数字和至少一个特殊符号");
        }
        dbUser.setPwd(account.getNewPwd());
        this.update(dbUser);
        if (loginSessionService != null) {
            loginSessionService.revokeAllForAccount("USER", dbUser.getId(), "修改登录密码后全端会话自动失效");
        }
        siteConfigService.putSystemValue("user_need_change_pwd_" + dbUser.getId(), "0", "普通用户初始密码已重置", account.getUsername() != null ? account.getUsername() : "system");
    }
}
