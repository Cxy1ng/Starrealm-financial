package com.cxy1ng.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.cxy1ng.exception.CustomException;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 外部正版媒体链接识别与元数据辅助解析服务
 * <p>
 * 仅允许解析网易云音乐、Bilibili 与 YouTube 链接/ID，禁止任意域名 SSRF 请求；
 * 上游抓取失败或超时自动静默降级，确保前端随时可手填标题完成插入。
 */
@Service
public class NotebookMediaResolveService {

    private static final Pattern NETEASE_URL_PATTERN = Pattern.compile(
            "(?i)(?:music\\.163\\.com|163cn\\.tv)[^\\s]*?(?:[?&]id=|/song/)(\\d{3,16})"
    );
    private static final Pattern BILIBILI_BV_PATTERN = Pattern.compile("(?i)\\b(BV[0-9A-Za-z]{10})\\b");
    private static final Pattern BILIBILI_AV_PATTERN = Pattern.compile("(?i)bilibili\\.com/video/(av\\d{1,12})");
    private static final Pattern BILIBILI_PAGE_PATTERN = Pattern.compile("[?&]p=(\\d{1,4})");
    private static final Pattern YOUTUBE_WATCH_PATTERN = Pattern.compile(
            "(?i)(?:youtube\\.com/watch\\?(?:[^#\\s]*&)?v=|youtu\\.be/|youtube\\.com/shorts/|youtube\\.com/embed/|youtube-nocookie\\.com/embed/)([A-Za-z0-9_-]{6,20})"
    );
    private static final Pattern PURE_YOUTUBE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{11}$");

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(2000))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /**
     * 解析并可选拉取媒体元数据
     */
    public Map<String, Object> resolveMediaInput(String rawInput) {
        ParsedMedia parsed = parseMediaDescriptor(rawInput);
        if (parsed == null) {
            throw new CustomException(400, "暂仅支持识别网易云音乐、Bilibili 或 YouTube 链接/视频号");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("kind", parsed.kind());
        result.put("platform", parsed.platform());
        result.put("mediaId", parsed.mediaId());
        result.put("page", parsed.page());
        result.put("title", "");
        result.put("artist", "");
        result.put("cover", "");
        result.put("resolved", false);

        try {
            if ("bilibili".equals(parsed.platform())) {
                fetchBilibiliMeta(parsed.mediaId(), result);
            } else if ("netease".equals(parsed.platform())) {
                fetchNeteaseMeta(parsed.mediaId(), result);
            } else if ("youtube".equals(parsed.platform())) {
                fetchYoutubeMeta(parsed.mediaId(), result);
            }
        } catch (Exception ignored) {
            // 上游防爬或国内网络限制时保持降级空标题由用户手填
        }
        return result;
    }

    /**
     * 按尽可能高音质（最高请求 320kbps）获取网易云单曲公开直链
     */
    public Map<String, Object> resolveNeteaseAudioStream(String songId) {
        String id = StrUtil.nullToEmpty(songId).trim();
        if (!id.matches("^\\d{3,16}$")) {
            throw new CustomException(400, "无效的网易云歌曲 ID");
        }
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("songId", id);
        fallback.put("playable", false);
        fallback.put("audioUrl", "");
        fallback.put("bitrate", 0);
        fallback.put("bitrateLabel", "");
        fallback.put("freeTrial", false);

        try {
            String encodedIds = URLEncoder.encode("[" + id + "]", StandardCharsets.UTF_8);
            String api = "https://music.163.com/api/song/enhance/player/url?ids=" + encodedIds + "&br=320000";
            String body = getJsonText(api, "https://music.163.com/");
            return parseNeteaseAudioJson(id, body);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    /**
     * 解析网易云音源响应 JSON，无版权或被拦截时返回不可直播状态供前端切换官方外链
     */
    public static Map<String, Object> parseNeteaseAudioJson(String songId, String body) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("songId", songId);
        out.put("playable", false);
        out.put("audioUrl", "");
        out.put("bitrate", 0);
        out.put("bitrateLabel", "");
        out.put("freeTrial", false);
        if (StrUtil.isBlank(body)) {
            return out;
        }
        JSONObject root = JSONUtil.parseObj(body);
        JSONArray list = root.getJSONArray("data");
        if (list == null || list.isEmpty()) {
            return out;
        }
        JSONObject item = list.getJSONObject(0);
        String rawUrl = StrUtil.nullToEmpty(item.getStr("url")).trim();
        if (StrUtil.isBlank(rawUrl)) {
            return out;
        }
        int br = item.getInt("br", 0);
        boolean freeTrial = item.get("freeTrialInfo") != null && !JSONUtil.isNull(item.get("freeTrialInfo"));
        out.put("playable", true);
        out.put("audioUrl", toHttpsUrl(rawUrl));
        out.put("bitrate", br);
        out.put("bitrateLabel", formatBitrateLabel(br));
        out.put("freeTrial", freeTrial);
        return out;
    }

    private static String formatBitrateLabel(int br) {
        if (br >= 320000) return "320kbps 极高";
        if (br >= 192000) return "192kbps 较高";
        if (br > 0) return (br / 1000) + "kbps 标准";
        return "";
    }

    private static String toHttpsUrl(String url) {
        String trimmed = StrUtil.blankToDefault(url, "").trim();
        if (trimmed.startsWith("http://")) {
            return "https://" + trimmed.substring(7);
        }
        return trimmed;
    }

    /**
     * 纯本地正则提取媒体平台与标识
     */
    public static ParsedMedia parseMediaDescriptor(String rawInput) {
        if (StrUtil.isBlank(rawInput)) {
            return null;
        }
        String text = rawInput.trim();

        Matcher neteaseMatcher = NETEASE_URL_PATTERN.matcher(text);
        if (neteaseMatcher.find()) {
            return new ParsedMedia("music", "netease", neteaseMatcher.group(1), "1");
        }

        Matcher bvMatcher = BILIBILI_BV_PATTERN.matcher(text);
        if (bvMatcher.find()) {
            String page = extractPageParam(text);
            return new ParsedMedia("video", "bilibili", bvMatcher.group(1), page);
        }

        Matcher avMatcher = BILIBILI_AV_PATTERN.matcher(text);
        if (avMatcher.find()) {
            String page = extractPageParam(text);
            return new ParsedMedia("video", "bilibili", avMatcher.group(1).toLowerCase(), page);
        }

        Matcher ytMatcher = YOUTUBE_WATCH_PATTERN.matcher(text);
        if (ytMatcher.find()) {
            return new ParsedMedia("video", "youtube", ytMatcher.group(1), "1");
        }

        if (text.matches("^\\d{4,16}$")) {
            return new ParsedMedia("music", "netease", text, "1");
        }

        if (PURE_YOUTUBE_ID_PATTERN.matcher(text).matches()) {
            return new ParsedMedia("video", "youtube", text, "1");
        }
        return null;
    }

    private static String extractPageParam(String text) {
        Matcher pm = BILIBILI_PAGE_PATTERN.matcher(text);
        if (pm.find()) {
            int p = Integer.parseInt(pm.group(1));
            if (p > 0) return String.valueOf(p);
        }
        return "1";
    }

    private void fetchBilibiliMeta(String videoId, Map<String, Object> result) throws Exception {
        String queryParam = videoId.startsWith("av")
                ? "aid=" + URLEncoder.encode(videoId.substring(2), StandardCharsets.UTF_8)
                : "bvid=" + URLEncoder.encode(videoId, StandardCharsets.UTF_8);
        String api = "https://api.bilibili.com/x/web-interface/view?" + queryParam;
        String body = getJsonText(api, "https://www.bilibili.com/");
        if (StrUtil.isBlank(body)) return;
        JSONObject root = JSONUtil.parseObj(body);
        if (root.getInt("code", -1) == 0 && root.getJSONObject("data") != null) {
            JSONObject data = root.getJSONObject("data");
            result.put("title", StrUtil.blankToDefault(data.getStr("title"), ""));
            result.put("cover", toHttpsUrl(data.getStr("pic")));
            JSONObject owner = data.getJSONObject("owner");
            result.put("artist", owner != null ? StrUtil.blankToDefault(owner.getStr("name"), "") : "");
            result.put("resolved", StrUtil.isNotBlank((String) result.get("title")));
        }
    }

    private void fetchNeteaseMeta(String songId, Map<String, Object> result) throws Exception {
        String encodedIds = URLEncoder.encode("[" + songId + "]", StandardCharsets.UTF_8);
        String api = "https://music.163.com/api/song/detail/?id=" + songId + "&ids=" + encodedIds;
        String body = getJsonText(api, "https://music.163.com/");
        if (StrUtil.isBlank(body)) return;
        JSONObject root = JSONUtil.parseObj(body);
        JSONArray songs = root.getJSONArray("songs");
        if (songs != null && !songs.isEmpty()) {
            JSONObject song = songs.getJSONObject(0);
            result.put("title", StrUtil.blankToDefault(song.getStr("name"), ""));
            JSONArray artists = song.getJSONArray("artists");
            if (artists != null && !artists.isEmpty()) {
                result.put("artist", StrUtil.blankToDefault(artists.getJSONObject(0).getStr("name"), ""));
            }
            JSONObject album = song.getJSONObject("album");
            if (album != null) {
                result.put("cover", toHttpsUrl(album.getStr("picUrl")));
            }
            result.put("resolved", StrUtil.isNotBlank((String) result.get("title")));
        }
    }

    private void fetchYoutubeMeta(String videoId, Map<String, Object> result) throws Exception {
        String targetUrl = URLEncoder.encode("https://www.youtube.com/watch?v=" + videoId, StandardCharsets.UTF_8);
        String api = "https://www.youtube.com/oembed?url=" + targetUrl + "&format=json";
        String body = getJsonText(api, null);
        if (StrUtil.isBlank(body)) return;
        JSONObject root = JSONUtil.parseObj(body);
        result.put("title", StrUtil.blankToDefault(root.getStr("title"), ""));
        result.put("artist", StrUtil.blankToDefault(root.getStr("author_name"), ""));
        result.put("cover", toHttpsUrl(root.getStr("thumbnail_url")));
        result.put("resolved", StrUtil.isNotBlank((String) result.get("title")));
    }

    private String getJsonText(String url, String referer) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofMillis(2500))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0.0.0 Safari/537.36");
        if (StrUtil.isNotBlank(referer)) {
            builder.header("Referer", referer);
        }
        HttpResponse<String> resp = httpClient.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return resp.statusCode() == 200 ? resp.body() : null;
    }

    public record ParsedMedia(String kind, String platform, String mediaId, String page) {
    }
}
