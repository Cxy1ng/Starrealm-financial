package com.cxy1ng.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.cxy1ng.common.Result;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.service.SiteConfigService;
import com.cxy1ng.utils.TokenUtils;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 登录账户个人语言、日期格式与主货币偏好接口
 */
@RestController
@RequestMapping("/account")
public class AccountPrefsController {

    public static final String DEFAULT_LOCALE = "zh-CN";
    public static final String DEFAULT_DATE_FORMAT = "auto";
    public static final String DEFAULT_CURRENCY = "CNY";

    private static final Set<String> ALLOWED_LOCALES = Set.of("zh-CN", "en-US", "ja-JP", "de-DE");
    private static final Set<String> ALLOWED_DATE_FORMATS = Set.of("auto", "iso", "us", "de");
    private static final Set<String> ALLOWED_CURRENCIES = Set.of("CNY", "USD", "JPY", "EUR");

    @Resource
    private SiteConfigService siteConfigService;

    /**
     * 查询当前登录账户的语言、日期格式与主货币偏好
     */
    @GetMapping("/locale-prefs")
    public Result getLocalePrefs() {
        Account currentUser = TokenUtils.getCurrentUser();
        String key = resolveLocalePrefsKey(currentUser);
        if (StrUtil.isBlank(key)) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        String raw = siteConfigService.getPlainValue(key, "");
        return Result.success(parseLocalePrefs(raw));
    }

    /**
     * 保存当前登录账户的语言、日期格式与主货币偏好
     */
    @PutMapping("/locale-prefs")
    public Result saveLocalePrefs(@RequestBody(required = false) Map<String, Object> payload) {
        Account currentUser = TokenUtils.getCurrentUser();
        String key = resolveLocalePrefsKey(currentUser);
        if (StrUtil.isBlank(key)) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        Map<String, String> normalized = normalizeLocalePrefs(
                payload != null ? strVal(payload.get("locale")) : null,
                payload != null ? strVal(payload.get("dateFormat")) : null,
                payload != null ? strVal(payload.get("currency")) : null
        );
        String operator = StrUtil.isNotBlank(currentUser.getUsername())
                ? currentUser.getUsername()
                : String.valueOf(currentUser.getId());
        siteConfigService.putSystemValue(
                key,
                JSONUtil.toJsonStr(normalized),
                "用户语言与地区偏好",
                operator
        );
        return Result.success(normalized);
    }

    /**
     * 构建隔离普通用户与管理员命名空间的个人偏好存储键
     */
    public static String resolveLocalePrefsKey(Account account) {
        if (account == null || account.getId() == null) {
            return null;
        }
        String rolePrefix = (account.getPerm() != null && account.getPerm() >= 10) ? "admin_" : "user_";
        return "user_locale_prefs_" + rolePrefix + account.getId();
    }

    /**
     * 解析持久化 JSON 字符串并回退缺失字段为安全默认值
     */
    public static Map<String, String> parseLocalePrefs(String rawJson) {
        if (StrUtil.isBlank(rawJson)) {
            return normalizeLocalePrefs(null, null, null);
        }
        try {
            JSONObject obj = JSONUtil.parseObj(rawJson);
            return normalizeLocalePrefs(
                    obj.getStr("locale", null),
                    obj.getStr("dateFormat", null),
                    obj.getStr("currency", null)
            );
        } catch (Exception ignored) {
            return normalizeLocalePrefs(null, null, null);
        }
    }

    /**
     * 按白名单归一化语言、日期格式与主货币参数
     */
    public static Map<String, String> normalizeLocalePrefs(String locale, String dateFormat, String currency) {
        String normLocale = normalizeLocaleCode(locale);
        String rawFmt = StrUtil.trimToEmpty(dateFormat).toLowerCase(Locale.ROOT);
        String normDateFmt = ALLOWED_DATE_FORMATS.contains(rawFmt) ? rawFmt : DEFAULT_DATE_FORMAT;
        String rawCurr = StrUtil.trimToEmpty(currency).toUpperCase(Locale.ROOT);
        String normCurr = ALLOWED_CURRENCIES.contains(rawCurr) ? rawCurr : DEFAULT_CURRENCY;

        Map<String, String> result = new LinkedHashMap<>();
        result.put("locale", normLocale);
        result.put("dateFormat", normDateFmt);
        result.put("currency", normCurr);
        return result;
    }

    private static String normalizeLocaleCode(String raw) {
        String trimmed = StrUtil.trimToEmpty(raw);
        if (trimmed.isEmpty()) {
            return DEFAULT_LOCALE;
        }
        if (ALLOWED_LOCALES.contains(trimmed)) {
            return trimmed;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("en")) return "en-US";
        if (lower.startsWith("ja")) return "ja-JP";
        if (lower.startsWith("de")) return "de-DE";
        if (lower.startsWith("zh")) return "zh-CN";
        return DEFAULT_LOCALE;
    }

    private static String strVal(Object val) {
        return val == null ? null : String.valueOf(val);
    }
}
