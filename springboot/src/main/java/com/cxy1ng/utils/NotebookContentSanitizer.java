package com.cxy1ng.utils;

import cn.hutool.core.util.StrUtil;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 记账日记富文本安全清洗与平台媒体卡片校验工具
 * <p>
 * 强制剥离高危脚本/内联事件/本地音视频标签，白名单重构网易云音乐、Bilibili 与 YouTube 卡片属性，
 * 并提取卡片内置标题/作者文字参与本地自动初审。
 */
public final class NotebookContentSanitizer {

    private static final Pattern BLOCKED_WITH_BODY_PATTERN = Pattern.compile(
            "(?is)<(script|style|iframe|video|audio|object|embed|applet|svg)[^>]*>.*?</\\1\\s*>"
    );
    private static final Pattern BLOCKED_SELF_OR_OPEN_PATTERN = Pattern.compile(
            "(?is)</?(script|style|iframe|video|audio|source|track|object|embed|applet|svg|form)[^>]*>"
    );
    private static final Pattern INLINE_EVENT_ATTR_PATTERN = Pattern.compile(
            "(?is)\\s+on[a-z0-9_-]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"
    );
    private static final Pattern SRCDOC_ATTR_PATTERN = Pattern.compile(
            "(?is)\\s+srcdoc\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"
    );
    private static final Pattern DANGEROUS_PROTO_PATTERN = Pattern.compile(
            "(?is)\\b(href|src|poster)\\s*=\\s*(['\"])\\s*(?:javascript:|vbscript:|data:text/html)[^'\"]*\\2"
    );
    private static final Pattern CARD_BLOCK_PATTERN = Pattern.compile(
            "(?is)<div\\b([^>]*\\bdata-type\\s*=\\s*(['\"])(music-card|video-card)\\2[^>]*)>(.*?)</div>"
    );
    private static final Pattern ATTR_PATTERN = Pattern.compile(
            "(?is)([a-z0-9_-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"
    );
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");

    private static final Pattern NETEASE_ID_PATTERN = Pattern.compile("^\\d{3,16}$");
    private static final Pattern BILIBILI_ID_PATTERN = Pattern.compile("^(?:BV[A-Za-z0-9]{10}|av\\d{1,12})$");
    private static final Pattern YOUTUBE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{6,20}$");
    private static final Pattern POSITIVE_INT_PATTERN = Pattern.compile("^\\d{1,4}$");

    private NotebookContentSanitizer() {
    }

    /**
     * 清洗日记正文 HTML，仅保留安全富文本结构与白名单音乐/视频卡片节点
     */
    public static String sanitizeContentHtml(String rawHtml) {
        if (StrUtil.isBlank(rawHtml)) {
            return "";
        }
        String sanitized = BLOCKED_WITH_BODY_PATTERN.matcher(rawHtml).replaceAll("");
        sanitized = BLOCKED_SELF_OR_OPEN_PATTERN.matcher(sanitized).replaceAll("");

        // 先规范化自定义卡片块并校验其平台与 ID 白名单
        Matcher cardMatcher = CARD_BLOCK_PATTERN.matcher(sanitized);
        StringBuffer sb = new StringBuffer();
        while (cardMatcher.find()) {
            String attrsRaw = cardMatcher.group(1);
            String cardType = cardMatcher.group(3).toLowerCase();
            String rebuilt = rebuildSafeCardDiv(cardType, attrsRaw);
            cardMatcher.appendReplacement(sb, Matcher.quoteReplacement(rebuilt));
        }
        cardMatcher.appendTail(sb);
        sanitized = sb.toString();

        // 剥离所有标签上的事件触发器、srcdoc 及危险伪协议
        sanitized = INLINE_EVENT_ATTR_PATTERN.matcher(sanitized).replaceAll("");
        sanitized = SRCDOC_ATTR_PATTERN.matcher(sanitized).replaceAll("");
        sanitized = DANGEROUS_PROTO_PATTERN.matcher(sanitized).replaceAll(" $1=\"#\"");
        return sanitized.trim();
    }

    /**
     * 提取用于自动初审的纯文本（正文文本 + 音乐/视频卡片标题与作者元数据）
     */
    public static String extractModerationText(String rawOrSanitizedHtml) {
        if (StrUtil.isBlank(rawOrSanitizedHtml)) {
            return "";
        }
        StringBuilder extra = new StringBuilder();
        Matcher cardMatcher = CARD_BLOCK_PATTERN.matcher(rawOrSanitizedHtml);
        while (cardMatcher.find()) {
            Map<String, String> attrs = parseAttributes(cardMatcher.group(1));
            appendIfPresent(extra, attrs.get("data-title"));
            appendIfPresent(extra, attrs.get("data-artist"));
            appendIfPresent(extra, attrs.get("data-url"));
        }
        String withoutScripts = BLOCKED_WITH_BODY_PATTERN.matcher(rawOrSanitizedHtml).replaceAll(" ");
        String plain = HTML_TAG_PATTERN.matcher(withoutScripts).replaceAll(" ");
        plain = unescapeHtml(plain).trim();
        if (extra.length() > 0) {
            return StrUtil.isNotBlank(plain) ? plain + "\n" + extra : extra.toString();
        }
        return plain;
    }

    private static String rebuildSafeCardDiv(String cardType, String attrsRaw) {
        Map<String, String> attrs = parseAttributes(attrsRaw);
        if ("music-card".equals(cardType)) {
            String platform = StrUtil.blankToDefault(attrs.get("data-platform"), "").trim().toLowerCase();
            String songId = StrUtil.blankToDefault(attrs.get("data-song-id"), "").trim();
            if (!"netease".equals(platform) || !NETEASE_ID_PATTERN.matcher(songId).matches()) {
                return "";
            }
            String title = cleanShortText(attrs.get("data-title"), 120, "网易云音乐 #" + songId);
            String artist = cleanShortText(attrs.get("data-artist"), 80, "");
            String cover = cleanMediaUrl(attrs.get("data-cover"));
            return "<div data-type=\"music-card\" data-platform=\"netease\" data-song-id=\"" + escapeAttr(songId)
                    + "\" data-title=\"" + escapeAttr(title)
                    + "\" data-artist=\"" + escapeAttr(artist)
                    + "\" data-cover=\"" + escapeAttr(cover) + "\"></div>";
        }

        if ("video-card".equals(cardType)) {
            String platform = StrUtil.blankToDefault(attrs.get("data-platform"), "").trim().toLowerCase();
            String videoId = StrUtil.blankToDefault(attrs.get("data-video-id"), "").trim();
            boolean valid = ("bilibili".equals(platform) && BILIBILI_ID_PATTERN.matcher(videoId).matches())
                    || ("youtube".equals(platform) && YOUTUBE_ID_PATTERN.matcher(videoId).matches());
            if (!valid) {
                return "";
            }
            String pageRaw = StrUtil.blankToDefault(attrs.get("data-page"), "1").trim();
            String page = POSITIVE_INT_PATTERN.matcher(pageRaw).matches() && Integer.parseInt(pageRaw) > 0 ? pageRaw : "1";
            String defaultTitle = ("bilibili".equals(platform) ? "Bilibili 视频 " : "YouTube 视频 ") + videoId;
            String title = cleanShortText(attrs.get("data-title"), 140, defaultTitle);
            String cover = cleanMediaUrl(attrs.get("data-cover"));
            return "<div data-type=\"video-card\" data-platform=\"" + escapeAttr(platform)
                    + "\" data-video-id=\"" + escapeAttr(videoId)
                    + "\" data-page=\"" + escapeAttr(page)
                    + "\" data-title=\"" + escapeAttr(title)
                    + "\" data-cover=\"" + escapeAttr(cover) + "\"></div>";
        }
        return "";
    }

    private static Map<String, String> parseAttributes(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        if (StrUtil.isBlank(raw)) {
            return map;
        }
        Matcher m = ATTR_PATTERN.matcher(raw);
        while (m.find()) {
            String key = m.group(1).toLowerCase();
            String val = m.group(2) != null ? m.group(2) : (m.group(3) != null ? m.group(3) : m.group(4));
            map.put(key, unescapeHtml(StrUtil.nullToEmpty(val)));
        }
        return map;
    }

    private static String cleanShortText(String val, int maxLen, String fallback) {
        String plain = HTML_TAG_PATTERN.matcher(StrUtil.nullToEmpty(val)).replaceAll("").trim();
        if (StrUtil.isBlank(plain)) {
            return fallback;
        }
        return plain.length() > maxLen ? plain.substring(0, maxLen) : plain;
    }

    private static String cleanMediaUrl(String url) {
        String trimmed = StrUtil.nullToEmpty(url).trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        String lower = trimmed.toLowerCase();
        if (lower.startsWith("https://") || lower.startsWith("http://") || lower.startsWith("/files/")) {
            return trimmed.length() > 500 ? "" : trimmed;
        }
        return "";
    }

    private static void appendIfPresent(StringBuilder sb, String value) {
        if (StrUtil.isNotBlank(value)) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(value.trim());
        }
    }

    private static String escapeAttr(String value) {
        if (value == null) return "";
        return value
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private static String unescapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .replace("&nbsp;", " ");
    }
}
