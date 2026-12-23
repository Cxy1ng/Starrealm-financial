package com.cxy1ng.utils;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 客户端请求元数据提取工具（统一解析客户端 IP 与设备/浏览器摘要）
 */
public final class ClientRequestUtil {

    private ClientRequestUtil() {
    }

    /**
     * 获取当前请求绑定的 HttpServletRequest（无 Web 上下文时返回 null）
     */
    public static HttpServletRequest currentRequest() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            return attrs != null ? attrs.getRequest() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 提取当前请求的客户端真实 IP（将 IPv6 本地回环地址规整为 127.0.0.1）
     */
    public static String resolveClientIp() {
        HttpServletRequest req = currentRequest();
        if (req == null) {
            return "system";
        }
        return resolveClientIp(req);
    }

    public static String resolveClientIp(HttpServletRequest req) {
        if (req == null) {
            return "system";
        }
        try {
            String xff = req.getHeader("X-Forwarded-For");
            if (StrUtil.isNotBlank(xff) && !"unknown".equalsIgnoreCase(xff)) {
                return normalizeLoopback(xff.split(",")[0].trim());
            }
            String realIp = req.getHeader("X-Real-IP");
            if (StrUtil.isNotBlank(realIp) && !"unknown".equalsIgnoreCase(realIp)) {
                return normalizeLoopback(realIp.trim());
            }
            String remote = StrUtil.blankToDefault(req.getRemoteAddr(), "unknown");
            return normalizeLoopback(remote.trim());
        } catch (Exception e) {
            return "unknown";
        }
    }

    private static String normalizeLoopback(String ip) {
        if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
            return "127.0.0.1";
        }
        return StrUtil.maxLength(ip, 64);
    }

    public static String resolveUserAgent() {
        return resolveUserAgent(currentRequest());
    }

    public static String resolveUserAgent(HttpServletRequest req) {
        if (req == null) {
            return null;
        }
        String ua = req.getHeader("User-Agent");
        return StrUtil.isNotBlank(ua) ? StrUtil.maxLength(ua.trim(), 480) : null;
    }

    /**
     * 将 User-Agent 解析为简洁可读的“系统 · 浏览器”设备摘要
     */
    public static String parseDeviceSummary(String userAgent) {
        if (StrUtil.isBlank(userAgent)) {
            return "未知设备";
        }
        String ua = userAgent.trim();
        String lower = ua.toLowerCase();

        String os;
        if (lower.contains("iphone")) {
            os = "iPhone";
        } else if (lower.contains("ipad")) {
            os = "iPad";
        } else if (lower.contains("android")) {
            os = "Android";
        } else if (lower.contains("windows")) {
            os = "Windows";
        } else if (lower.contains("mac os x") || lower.contains("macintosh")) {
            os = "macOS";
        } else if (lower.contains("linux") || lower.contains("x11")) {
            os = "Linux";
        } else {
            os = "";
        }

        String browser;
        if (lower.contains("micromessenger")) {
            browser = "微信浏览器";
        } else if (lower.contains("playwright") || lower.contains("headlesschrome")) {
            browser = "Headless Chrome";
        } else if (lower.contains("edg/") || lower.contains("edga/") || lower.contains("edgios/")) {
            browser = "Edge";
        } else if (lower.contains("opr/") || lower.contains("opera/")) {
            browser = "Opera";
        } else if (lower.contains("firefox/") || lower.contains("fxios/")) {
            browser = "Firefox";
        } else if (lower.contains("chrome/") || lower.contains("crios/")) {
            browser = "Chrome";
        } else if (lower.contains("safari/")) {
            browser = "Safari";
        } else if (lower.contains("curl/") || lower.contains("python") || lower.contains("postman")) {
            browser = "API 客户端";
        } else {
            browser = "";
        }

        if (StrUtil.isNotBlank(os) && StrUtil.isNotBlank(browser)) {
            return StrUtil.maxLength(os + " · " + browser, 120);
        }
        if (StrUtil.isNotBlank(os)) {
            return os;
        }
        if (StrUtil.isNotBlank(browser)) {
            return browser;
        }
        return StrUtil.maxLength(ua, 64);
    }
}
