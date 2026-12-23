package com.cxy1ng.utils;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.cxy1ng.common.Constants;
import com.cxy1ng.common.enums.PermEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.service.AdminService;
import com.cxy1ng.service.UserService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.UUID;

@Component
public class TokenUtils {

    private static final Logger log = LoggerFactory.getLogger(TokenUtils.class);

    public static final String AUTH_COOKIE_NAME = "sr_auth_token";
    public static final int DEFAULT_TOKEN_EXPIRE_HOURS = 12;
    public static final int REMEMBER_ME_TOKEN_EXPIRE_HOURS = 24 * 7;

    private static AdminService staticAdminService;
    private static UserService staticUserService;

    @Resource
    AdminService adminService;

    @Resource
    UserService userService;

    @PostConstruct
    public void setUserService() {
        staticAdminService = adminService;
        staticUserService = userService;
    }

    public static int resolveExpireHours(boolean rememberMe) {
        return rememberMe ? REMEMBER_ME_TOKEN_EXPIRE_HOURS : DEFAULT_TOKEN_EXPIRE_HOURS;
    }

    public static String newJti() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public static String createToken(String data, String sign) {
        return createToken(data, sign, DEFAULT_TOKEN_EXPIRE_HOURS, newJti());
    }

    /**
     * 按是否勾选“7天内自动登录”签发对应有效期的 JWT（未勾选 12 小时，勾选 7 天）
     */
    public static String createToken(String data, String sign, boolean rememberMe) {
        return createToken(data, sign, resolveExpireHours(rememberMe), newJti());
    }

    public static String createToken(String data, String sign, boolean rememberMe, String jti) {
        return createToken(data, sign, resolveExpireHours(rememberMe), jti);
    }

    public static String createToken(String data, String sign, int expireHours) {
        return createToken(data, sign, expireHours, newJti());
    }

    public static String createToken(String data, String sign, int expireHours, String jti) {
        int hours = expireHours > 0 ? expireHours : DEFAULT_TOKEN_EXPIRE_HOURS;
        String finalJti = StrUtil.isNotBlank(jti) ? jti : newJti();
        return JWT.create()
                .withAudience(data)
                .withJWTId(finalJti)
                .withExpiresAt(DateUtil.offsetHour(new Date(), hours))
                .sign(Algorithm.HMAC256(sign));
    }

    /**
     * 按 Header -> 请求参数 -> HttpOnly Cookie 顺序提取登录 Token
     */
    public static String resolveToken(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String token = request.getHeader(Constants.TOKEN);
        if (ObjectUtil.isEmpty(token)) {
            token = request.getParameter(Constants.TOKEN);
        }
        if (ObjectUtil.isEmpty(token) && request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (AUTH_COOKIE_NAME.equals(cookie.getName()) && ObjectUtil.isNotEmpty(cookie.getValue())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }
        return token;
    }

    public static String extractJti(String token) {
        if (StrUtil.isBlank(token)) {
            return null;
        }
        try {
            return JWT.decode(token).getId();
        } catch (Exception e) {
            return null;
        }
    }

    public static String extractCurrentJti() {
        return extractJti(resolveToken(ClientRequestUtil.currentRequest()));
    }

    public static String resolveAccountType(Account account) {
        if (account == null || account.getPerm() == null) {
            return "USER";
        }
        return PermEnum.USER.equals(PermEnum.getRoleByPerm(account.getPerm())) ? "USER" : "ADMIN";
    }

    public static Account getCurrentUser() {
        try {
            HttpServletRequest request = ClientRequestUtil.currentRequest();
            String token = resolveToken(request);
            if (ObjectUtil.isNotEmpty(token)) {
                String userInfo = JWT.decode(token).getAudience().get(0);
                String userId = userInfo.split("-")[0];
                int perm = Integer.parseInt(userInfo.split("-")[1]);
                String userRole = userInfo.split("-")[2];
                PermEnum role = PermEnum.getRoleByPerm(perm);
                if (userRole.equals(String.valueOf(role))) {
                    if (role.equals(PermEnum.ADMIN) || role.equals(PermEnum.SUPER_ADMIN)) {
                        return staticAdminService.selectById(Integer.valueOf(userId));
                    } else if (role.equals(PermEnum.USER)) {
                        return staticUserService.selectById(Integer.valueOf(userId));
                    }
                }
            }
        } catch (Exception e) {
            log.error("获取当前用户信息出错", e);
        }
        return new Account();
    }
}
