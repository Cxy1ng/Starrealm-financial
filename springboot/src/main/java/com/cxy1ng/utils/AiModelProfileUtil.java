package com.cxy1ng.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 模型标识风格化解析、全站映射规则合并、思考强度规范化与端点地址工具类
 */
public final class AiModelProfileUtil {

    public static final String DEFAULT_MODEL_ID = "deepseek-chat";
    public static final String DEFAULT_BASE_URL = "https://api.deepseek.com";
    public static final String DEFAULT_REASONING_EFFORT = "medium";
    public static final String LATEST_DEEPSEEK_FLASH_BUILD = "1214";
    public static final String MODEL_MAPPINGS_CONFIG_KEY = "ai_model_display_mappings";

    private static final Set<String> VALID_EFFORTS = Set.of("off", "low", "medium", "high");
    private static final Set<String> NOISE_TOKENS = Set.of("latest", "instruct", "preview", "exp", "stable", "beta", "model", "models");
    private static final List<String> TIER_WORDS = List.of("pro", "ultra", "max", "plus", "mini", "lite", "turbo", "nano", "speciale");

    private static final Pattern TRAILING_BUILD_DIGITS = Pattern.compile("^\\d{4}$");
    private static final Pattern VERSION_TOKEN = Pattern.compile("^v?\\d+(?:\\.\\d+)*[a-z]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_8_TOKEN = Pattern.compile("^20\\d{6}$");
    private static final Pattern CLAUDE_TIER_PATTERN = Pattern.compile("\\b(sonnet|opus|haiku)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DS_SHORT_PATTERN = Pattern.compile("^ds[-_.]?(?:v?\\d|r1|chat|reasoner|flash|coder|pro|max|plus|lite|mini).*");

    private AiModelProfileUtil() {
    }

    /**
     * 模型显示结构：主名称 + 右侧角标 + 设置页连字符全称 + 品牌图标键
     */
    public record ModelDisplay(String modelId, String displayName, String badge, String dashedLabel, String brandKey) {
        public ModelDisplay(String modelId, String displayName, String badge) {
            this(
                    modelId,
                    displayName,
                    badge,
                    buildDashedLabel(displayName, badge, modelId),
                    resolveBrandKey(modelId)
            );
        }

        public String fullLabel() {
            return StrUtil.isNotBlank(badge) ? displayName + " [" + badge + "]" : displayName;
        }
    }

    /**
     * 全站可配置模型显示映射规则
     */
    public record ModelMappingRule(
            String pattern,
            String matchType,
            String displayName,
            String badge,
            String dashedLabel,
            String brandKey
    ) {
    }

    /**
     * 内置默认别名/示例映射表（供管理员初始化与未手动配置全站映射时兜底）
     */
    public static List<ModelMappingRule> defaultMappingRules() {
        return List.of(
                new ModelMappingRule("deepseek-chat", "exact", "DeepSeek V4.1 Flash", LATEST_DEEPSEEK_FLASH_BUILD, "DeepSeek-V4.1-Flash-" + LATEST_DEEPSEEK_FLASH_BUILD, "deepseek"),
                new ModelMappingRule("deepseek-flash", "exact", "DeepSeek V4.1 Flash", LATEST_DEEPSEEK_FLASH_BUILD, "DeepSeek-V4.1-Flash-" + LATEST_DEEPSEEK_FLASH_BUILD, "deepseek"),
                new ModelMappingRule("deepseek-reasoner", "exact", "DeepSeek V4.1 R1", LATEST_DEEPSEEK_FLASH_BUILD, "DeepSeek-V4.1-R1-" + LATEST_DEEPSEEK_FLASH_BUILD, "deepseek"),
                new ModelMappingRule("deepseek-v4-pro", "exact", "DeepSeek V4", "Pro", "DeepSeek-V4-Pro", "deepseek"),
                new ModelMappingRule("dsv4pro", "exact", "DeepSeek V4", "Pro", "DeepSeek-V4-Pro", "deepseek")
        );
    }

    /**
     * 解析数据库存储的模型映射 JSON；若为空或解析失败返回默认映射规则
     */
    public static List<ModelMappingRule> parseMappingRulesJson(String rawJson) {
        if (StrUtil.isBlank(rawJson)) {
            return new ArrayList<>(defaultMappingRules());
        }
        try {
            JSONArray arr = JSONUtil.parseArray(rawJson.trim());
            List<ModelMappingRule> normalized = normalizeMappingRulesList(arr);
            return normalized.isEmpty() ? new ArrayList<>(defaultMappingRules()) : normalized;
        } catch (Exception ignored) {
            return new ArrayList<>(defaultMappingRules());
        }
    }

    /**
     * 规范化前端提交的映射规则列表并去重
     */
    public static List<ModelMappingRule> normalizeMappingRulesList(List<?> rawList) {
        if (rawList == null || rawList.isEmpty()) {
            return List.of();
        }
        Map<String, ModelMappingRule> dedup = new LinkedHashMap<>();
        for (Object item : rawList) {
            JSONObject obj = (item instanceof JSONObject jo) ? jo : JSONUtil.parseObj(item);
            String pattern = StrUtil.trim(obj.getStr("pattern", ""));
            if (StrUtil.isBlank(pattern)) continue;
            String matchType = "prefix".equalsIgnoreCase(obj.getStr("matchType", "")) ? "prefix" : "exact";
            String displayName = StrUtil.trim(obj.getStr("displayName", ""));
            String badge = StrUtil.trim(obj.getStr("badge", ""));
            String dashedLabel = StrUtil.trim(obj.getStr("dashedLabel", ""));
            String brandKey = StrUtil.trim(obj.getStr("brandKey", ""));

            if (StrUtil.isBlank(displayName)) {
                ModelDisplay auto = formatModelDisplay(pattern, List.of(), null);
                displayName = auto.displayName();
                if (StrUtil.isBlank(badge)) badge = auto.badge();
            }
            if (StrUtil.isBlank(dashedLabel)) {
                dashedLabel = buildDashedLabel(displayName, badge, pattern);
            }
            if (StrUtil.isBlank(brandKey)) {
                brandKey = resolveBrandKey(pattern);
            }
            String dedupKey = matchType + "::" + pattern.toLowerCase(Locale.ROOT);
            dedup.put(dedupKey, new ModelMappingRule(pattern, matchType, displayName, badge, dashedLabel, brandKey));
        }
        return new ArrayList<>(dedup.values());
    }

    /**
     * 将规则列表转为供接口与库表存储的标准 Map 列表
     */
    public static List<Map<String, String>> toMappingRuleMaps(List<ModelMappingRule> rules) {
        List<Map<String, String>> out = new ArrayList<>();
        if (rules == null) return out;
        for (ModelMappingRule rule : rules) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("pattern", rule.pattern());
            row.put("matchType", rule.matchType());
            row.put("displayName", rule.displayName());
            row.put("badge", rule.badge() != null ? rule.badge() : "");
            row.put("dashedLabel", StrUtil.isNotBlank(rule.dashedLabel())
                    ? rule.dashedLabel()
                    : buildDashedLabel(rule.displayName(), rule.badge(), rule.pattern()));
            row.put("brandKey", StrUtil.isNotBlank(rule.brandKey())
                    ? rule.brandKey()
                    : resolveBrandKey(rule.pattern()));
            out.add(row);
        }
        return out;
    }

    /**
     * 规范化 API Base URL：去除首尾空格、末尾斜杠与多余的 /v1 后缀
     */
    public static String normalizeBaseUrl(String rawUrl, String fallbackUrl) {
        String candidate = StrUtil.isNotBlank(rawUrl) ? rawUrl : fallbackUrl;
        if (StrUtil.isBlank(candidate)) {
            return DEFAULT_BASE_URL;
        }
        String trimmed = candidate.trim().replaceAll("/+$", "");
        if (trimmed.toLowerCase(Locale.ROOT).endsWith("/v1")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return StrUtil.isNotBlank(trimmed) ? trimmed : DEFAULT_BASE_URL;
    }

    /**
     * 规范化思考强度：仅保留 off / low / medium / high，默认回退 medium
     */
    public static String normalizeReasoningEffort(String effort) {
        if (StrUtil.isBlank(effort)) {
            return DEFAULT_REASONING_EFFORT;
        }
        String lower = effort.trim().toLowerCase(Locale.ROOT);
        if ("none".equals(lower) || "close".equals(lower) || "disabled".equals(lower)) {
            return "off";
        }
        return VALID_EFFORTS.contains(lower) ? lower : DEFAULT_REASONING_EFFORT;
    }

    /**
     * 规范化选中模型 ID，空值回退为默认模型
     */
    public static String normalizeModelId(String modelId) {
        return StrUtil.isNotBlank(modelId) ? modelId.trim() : DEFAULT_MODEL_ID;
    }

    /**
     * 识别模型所属品牌 SVG 键（对齐 16 大官方矢量品牌池）
     */
    public static String resolveBrandKey(String rawModelId) {
        String rawLower = normalizeModelId(rawModelId).toLowerCase(Locale.ROOT);
        String core = stripVendorPrefix(rawLower);
        if (isDeepSeekIdentifier(core)) return "deepseek";
        if (core.contains("gemini") || core.contains("gemma")) return "gemini";
        if (core.contains("claude") || core.contains("anthropic")) return "claude";
        if (core.contains("gpt") || core.matches("^o[134](?:-.+)?$") || core.contains("openai") || rawLower.startsWith("openai/")) return "gpt";
        if (core.contains("grok") || rawLower.contains("xai/")) return "grok";
        if (core.contains("glm") || core.contains("chatglm") || core.contains("zhipu")) return "glm";
        if (core.contains("qwen") || core.startsWith("qwq")) return "qwen";
        if (core.contains("hunyuan")) return "hunyuan";
        if (core.contains("kimi") || core.contains("moonshot")) return "kimi";
        if (core.contains("doubao") || core.contains("skylark")) return "doubao";
        if (core.contains("minimax") || core.startsWith("abab")) return "minimax";
        if (core.contains("llama") || core.contains("meta")) return "meta";
        if (core.contains("mistral") || core.contains("mixtral") || core.contains("codestral") || core.contains("pixtral")) return "mistral";
        if (core.contains("perplexity") || core.contains("sonar")) return "perplexity";
        if (core.contains("wenxin") || core.contains("ernie")) return "wenxin";
        if (core.contains("stepfun") || core.matches("^step[-_]?\\d.*")) return "stepfun";
        return "generic";
    }

    /**
     * 构造设置页连字符标准名称（例如 DeepSeek-V4.1-Flash-1214 / DeepSeek-V4-Pro）
     */
    public static String buildDashedLabel(String displayName, String badge, String fallbackId) {
        String name = StrUtil.trim(displayName);
        String tag = StrUtil.trim(badge);
        if (StrUtil.isBlank(name)) {
            return StrUtil.isNotBlank(fallbackId) ? fallbackId : DEFAULT_MODEL_ID;
        }
        String joined = StrUtil.isNotBlank(tag) ? (name + " " + tag) : name;
        return joined.replaceAll("\\s+", "-");
    }

    /**
     * 解析上游 /v1/models 响应体（默认映射规则）
     */
    public static List<Map<String, String>> parseModelsResponse(String rawJson) {
        return parseModelsResponse(rawJson, defaultMappingRules());
    }

    /**
     * 解析上游 /v1/models 响应体（兼容 OpenAI data[]、Gemini models[] 与裸数组），提取原始 displayName 元数据并应用映射规则
     */
    public static List<Map<String, String>> parseModelsResponse(String rawJson, List<ModelMappingRule> customRules) {
        if (StrUtil.isBlank(rawJson)) {
            return List.of();
        }
        JSONArray arr = null;
        String trimmed = rawJson.trim();
        if (trimmed.startsWith("[")) {
            arr = JSONUtil.parseArray(trimmed);
        } else if (trimmed.startsWith("{")) {
            JSONObject obj = JSONUtil.parseObj(trimmed);
            if (obj.get("data") instanceof JSONArray dataArr) {
                arr = dataArr;
            } else if (obj.get("models") instanceof JSONArray modelsArr) {
                arr = modelsArr;
            }
        }
        if (arr == null || arr.isEmpty()) {
            return List.of();
        }

        Set<String> seen = new LinkedHashSet<>();
        List<Map<String, String>> result = new ArrayList<>();
        for (Object item : arr) {
            String rawId = null;
            String hintName = "";
            if (item instanceof JSONObject obj) {
                rawId = obj.getStr("id");
                if (StrUtil.isBlank(rawId)) {
                    rawId = obj.getStr("name");
                }
                hintName = firstNonBlank(
                        obj.getStr("displayName"),
                        obj.getStr("display_name"),
                        obj.getStr("id") != null ? obj.getStr("name") : ""
                );
            } else if (item != null) {
                rawId = String.valueOf(item);
            }
            if (StrUtil.isBlank(rawId)) continue;
            String cleanId = rawId.trim();
            if (cleanId.startsWith("models/")) {
                cleanId = cleanId.substring("models/".length());
            }
            if (cleanId.isEmpty() || !seen.add(cleanId)) continue;

            ModelDisplay display = formatModelDisplay(cleanId, customRules, hintName);
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("id", display.modelId());
            entry.put("displayName", display.displayName());
            entry.put("badge", display.badge());
            entry.put("dashedLabel", display.dashedLabel());
            entry.put("brandKey", display.brandKey());
            entry.put("label", display.dashedLabel());
            if (StrUtil.isNotBlank(hintName)) {
                entry.put("hintName", hintName);
            }
            result.add(entry);
        }
        return result;
    }

    /**
     * 管理员点击「从端点拉取并更新映射」时：保留已有手动规则，并为未覆盖的模型自动补充映射条目
     */
    public static SyncMappingResult syncMappingsFromModelsResponse(List<ModelMappingRule> existingRules, String rawJson) {
        List<ModelMappingRule> merged = new ArrayList<>();
        Set<String> existingExact = new LinkedHashSet<>();
        if (existingRules != null) {
            for (ModelMappingRule rule : existingRules) {
                if (rule != null && StrUtil.isNotBlank(rule.pattern())) {
                    merged.add(rule);
                    if (!"prefix".equalsIgnoreCase(rule.matchType())) {
                        existingExact.add(stripVendorPrefix(rule.pattern()).toLowerCase(Locale.ROOT));
                    }
                }
            }
        }

        List<Map<String, String>> fetched = parseModelsResponse(rawJson, merged);
        int addedCount = 0;
        for (Map<String, String> item : fetched) {
            String id = item.get("id");
            String coreLower = stripVendorPrefix(id).toLowerCase(Locale.ROOT);
            if (!existingExact.contains(coreLower)) {
                existingExact.add(coreLower);
                merged.add(new ModelMappingRule(
                        id,
                        "exact",
                        item.get("displayName"),
                        item.getOrDefault("badge", ""),
                        item.getOrDefault("dashedLabel", id),
                        item.getOrDefault("brandKey", resolveBrandKey(id))
                ));
                addedCount++;
            }
        }
        return new SyncMappingResult(merged, fetched.size(), addedCount);
    }

    public record SyncMappingResult(List<ModelMappingRule> rules, int fetchedCount, int addedCount) {
    }

    /**
     * 判断上游返回的 HTTP 错误是否因不支持 reasoning_effort 参数所致，仅此时触发去掉参数兜底重试
     */
    public static boolean shouldRetryWithoutReasoningEffort(int statusCode, String errorBody, boolean sentReasoningEffort) {
        if (!sentReasoningEffort) {
            return false;
        }
        if (statusCode != 400 && statusCode != 422) {
            return false;
        }
        if (StrUtil.isBlank(errorBody)) {
            return false;
        }
        String lower = errorBody.toLowerCase(Locale.ROOT);
        return lower.contains("reasoning_effort")
                || lower.contains("unknown")
                || lower.contains("unrecognized")
                || lower.contains("unsupported")
                || lower.contains("extra_forbidden")
                || lower.contains("not allowed")
                || lower.contains("invalid parameter");
    }

    /**
     * 构造发往上游 /v1/chat/completions 的请求体，思考强度为 off 或降级重试时不携带 reasoning_effort
     */
    public static Map<String, Object> buildChatRequestBody(
            String modelId,
            List<Map<String, String>> messages,
            boolean stream,
            double temperature,
            int maxTokens,
            String reasoningEffort,
            boolean includeReasoningEffort
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", normalizeModelId(modelId));
        body.put("messages", messages);
        if (stream) {
            body.put("stream", true);
        }
        body.put("temperature", temperature);
        body.put("max_tokens", maxTokens);
        String normalizedEffort = normalizeReasoningEffort(reasoningEffort);
        if (includeReasoningEffort && !"off".equals(normalizedEffort)) {
            body.put("reasoning_effort", normalizedEffort);
        }
        return body;
    }

    /**
     * 将模型 ID 解析为「主名称 + 右侧角标 + 连字符名称 + 品牌图标键」（应用默认映射表）
     */
    public static ModelDisplay formatModelDisplay(String rawModelId) {
        return formatModelDisplay(rawModelId, defaultMappingRules(), null);
    }

    /**
     * 将模型 ID 解析为显示结构（支持自定义映射表覆盖 + 上游友好名元数据 + 通用词法解析引擎）
     */
    public static ModelDisplay formatModelDisplay(
            String rawModelId,
            List<ModelMappingRule> customRules,
            String upstreamHintName
    ) {
        String modelId = normalizeModelId(rawModelId);
        String core = stripVendorPrefix(modelId);
        String colonTag = "";
        int colonIdx = core.indexOf(':');
        if (colonIdx > 0 && colonIdx < core.length() - 1) {
            colonTag = capitalizeToken(core.substring(colonIdx + 1));
            core = core.substring(0, colonIdx);
        }

        // 1. 优先匹配全站自定义映射表（精确匹配优先，再按前缀长短倒序匹配）
        ModelMappingRule matchedRule = findMatchingRule(modelId, core, customRules);
        if (matchedRule != null) {
            String badge = StrUtil.isNotBlank(matchedRule.badge()) ? matchedRule.badge() : colonTag;
            String dashed = StrUtil.isNotBlank(matchedRule.dashedLabel())
                    ? matchedRule.dashedLabel()
                    : buildDashedLabel(matchedRule.displayName(), badge, modelId);
            String brand = StrUtil.isNotBlank(matchedRule.brandKey())
                    ? matchedRule.brandKey()
                    : resolveBrandKey(modelId);
            return new ModelDisplay(modelId, matchedRule.displayName(), badge, dashed, brand);
        }

        // 2. 自动词法识别引擎（若上游提供了人类可读 displayName 且非纯 ID，用作辅助解析）
        String sourceToParse = core;
        if (StrUtil.isNotBlank(upstreamHintName)) {
            String cleanHint = stripVendorPrefix(upstreamHintName.trim()).replaceAll("\\s+", "-");
            if (cleanHint.length() >= 3 && !cleanHint.equalsIgnoreCase(core)) {
                sourceToParse = cleanHint;
            }
        }
        String brandKey = resolveBrandKey(modelId);
        ModelDisplay parsed = parseByLexicalEngine(modelId, sourceToParse, colonTag, brandKey);
        return new ModelDisplay(
                parsed.modelId(),
                parsed.displayName(),
                parsed.badge(),
                buildDashedLabel(parsed.displayName(), parsed.badge(), modelId),
                StrUtil.isNotBlank(parsed.brandKey()) ? parsed.brandKey() : brandKey
        );
    }

    private static ModelMappingRule findMatchingRule(String rawModelId, String core, List<ModelMappingRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return null;
        }
        String fullLower = rawModelId.toLowerCase(Locale.ROOT);
        String coreLower = core.toLowerCase(Locale.ROOT);

        for (ModelMappingRule rule : rules) {
            if (rule == null || StrUtil.isBlank(rule.pattern())) continue;
            if ("prefix".equalsIgnoreCase(rule.matchType())) continue;
            String pLower = stripVendorPrefix(rule.pattern()).toLowerCase(Locale.ROOT);
            if (fullLower.equalsIgnoreCase(rule.pattern()) || coreLower.equals(pLower)) {
                return rule;
            }
        }

        ModelMappingRule bestPrefix = null;
        int bestLen = -1;
        for (ModelMappingRule rule : rules) {
            if (rule == null || StrUtil.isBlank(rule.pattern())) continue;
            if (!"prefix".equalsIgnoreCase(rule.matchType())) continue;
            String pLower = stripVendorPrefix(rule.pattern()).toLowerCase(Locale.ROOT);
            if ((fullLower.startsWith(rule.pattern().toLowerCase(Locale.ROOT)) || coreLower.startsWith(pLower))
                    && pLower.length() > bestLen) {
                bestPrefix = rule;
                bestLen = pLower.length();
            }
        }
        return bestPrefix;
    }

    private static ModelDisplay parseByLexicalEngine(String modelId, String core, String colonTag, String brandKey) {
        String lower = core.toLowerCase(Locale.ROOT);
        if (isDeepSeekIdentifier(lower)) {
            return parseDeepSeek(modelId, core, lower, colonTag);
        }
        if (lower.contains("gemini")) {
            return parseVersionedBrand(modelId, core, "gemini", "Gemini", colonTag, "gemini");
        }
        if (lower.contains("gpt") || lower.matches("^o[134](?:-.+)?$")) {
            return parseGpt(modelId, core, lower, colonTag);
        }
        if (lower.contains("claude")) {
            return parseClaude(modelId, core, colonTag);
        }
        if (lower.contains("glm")) {
            return parseVersionedBrand(modelId, core, "glm", "GLM", colonTag, "glm");
        }
        if (lower.contains("qwen") || lower.startsWith("qwq")) {
            return parseQwen(modelId, core, lower, colonTag);
        }
        return parseGeneric(modelId, core, colonTag, brandKey);
    }

    private static ModelDisplay parseDeepSeek(String originalId, String core, String lower, String colonTag) {
        // 先拆分连写 DeepSeek / DS 写法，例如 DSV4Pro -> ds-v4-pro、v4.1flash1214 -> v4.1-flash-1214（保留小数点版本号）
        String expanded = lower
                .replaceAll("^deepseek[-_.]?", "deepseek-")
                .replaceAll("^ds(?=v?\\d|r1|chat|reasoner|flash|coder|pro|max|plus|lite|mini)", "ds-")
                .replaceAll("(v?\\d+(?:\\.\\d+)?)(?=[a-z])", "$1-")
                .replaceAll("(pro|ultra|max|plus|mini|lite|turbo|flash|coder|r1)(?=\\d{4}\\b)", "$1-");

        String[] parts = expanded.split("[-_\\s]+");
        String build = "";
        String version = "";
        String tier = "";
        boolean isReasoner = lower.contains("reasoner") || matchesToken(parts, "r1");
        boolean isCoder = lower.contains("coder");
        boolean isFlash = lower.contains("flash");

        for (String p : parts) {
            if (StrUtil.isBlank(p) || "deepseek".equals(p) || "ds".equals(p) || DATE_8_TOKEN.matcher(p).matches() || NOISE_TOKENS.contains(p)) {
                continue;
            }
            if (TRAILING_BUILD_DIGITS.matcher(p).matches()) {
                build = p;
            } else if (p.matches("^v?\\d+(?:\\.\\d+)*$")) {
                version = p.startsWith("v") ? ("V" + p.substring(1)) : ("V" + p);
            } else if (TIER_WORDS.contains(p)) {
                tier = capitalizeToken(p);
            }
        }

        if ("deepseek-chat".equals(lower) || "deepseek-v4.1-flash".equals(lower) || "deepseek-flash".equals(lower)) {
            return new ModelDisplay(originalId, "DeepSeek V4.1 Flash", LATEST_DEEPSEEK_FLASH_BUILD);
        }
        if ("deepseek-reasoner".equals(lower)) {
            return new ModelDisplay(originalId, "DeepSeek V4.1 R1", LATEST_DEEPSEEK_FLASH_BUILD);
        }

        if (isReasoner) {
            String main = "DeepSeek " + (StrUtil.isNotBlank(version) ? version + " " : "") + "R1";
            String badge = firstNonBlank(build, tier, StrUtil.isNotBlank(colonTag) ? colonTag : LATEST_DEEPSEEK_FLASH_BUILD);
            return new ModelDisplay(originalId, main.trim(), badge);
        }
        if (isFlash) {
            String ver = StrUtil.isNotBlank(version) ? version : "V4.1";
            String badge = firstNonBlank(build, tier, LATEST_DEEPSEEK_FLASH_BUILD);
            return new ModelDisplay(originalId, "DeepSeek " + ver + " Flash", badge);
        }
        if (isCoder) {
            String main = StrUtil.isNotBlank(version) ? ("DeepSeek " + version + " Coder") : "DeepSeek Coder";
            String badge = firstNonBlank(build, tier, colonTag);
            return new ModelDisplay(originalId, main, badge);
        }
        if (StrUtil.isNotBlank(version) && StrUtil.isNotBlank(tier)) {
            if (StrUtil.isNotBlank(build)) {
                return new ModelDisplay(originalId, "DeepSeek " + version + " " + tier, build);
            }
            return new ModelDisplay(originalId, "DeepSeek " + version, tier);
        }
        if (StrUtil.isNotBlank(version) && StrUtil.isNotBlank(build)) {
            return new ModelDisplay(originalId, "DeepSeek " + version, build);
        }
        if (StrUtil.isNotBlank(tier)) {
            return new ModelDisplay(originalId, "DeepSeek", StrUtil.isNotBlank(build) ? (tier + " " + build) : tier);
        }
        if (StrUtil.isNotBlank(build)) {
            return new ModelDisplay(originalId, "DeepSeek V4.1 Flash", build);
        }
        if (StrUtil.isNotBlank(version)) {
            return new ModelDisplay(originalId, "DeepSeek", version);
        }
        return parseGeneric(originalId, core, colonTag, "deepseek");
    }

    private static ModelDisplay parseGpt(String originalId, String core, String lower, String colonTag) {
        if (lower.matches("^o[134](?:-.+)?$")) {
            String[] tokens = splitNonEmpty(core);
            String main = "OpenAI " + tokens[0].toLowerCase(Locale.ROOT);
            String badge = tokens.length > 1 ? capitalizeToken(tokens[1]) : colonTag;
            return new ModelDisplay(originalId, main, badge, buildDashedLabel(main, badge, originalId), "gpt");
        }
        return parseVersionedBrand(originalId, core, "gpt", "GPT", colonTag, "gpt");
    }

    private static ModelDisplay parseClaude(String originalId, String core, String colonTag) {
        String cleaned = core.replaceAll("(?i)[-_]?20\\d{6}$", "").replaceAll("(?i)[-_]latest$", "");
        String tier = "";
        Matcher m = CLAUDE_TIER_PATTERN.matcher(cleaned.replace('_', '-'));
        if (m.find()) {
            tier = capitalizeToken(m.group(1));
        }

        String withoutBrand = cleaned.replaceAll("(?i)^claude[-_]*", "")
                .replaceAll("(?i)[-_]*(sonnet|opus|haiku)[-_]*", "-");
        List<String> verNums = new ArrayList<>();
        for (String tok : splitNonEmpty(withoutBrand)) {
            if (tok.matches("^\\d+(?:\\.\\d+)?$")) {
                verNums.add(tok);
            }
        }
        String version = "";
        if (verNums.size() == 2 && !verNums.get(0).contains(".") && !verNums.get(1).contains(".")) {
            version = verNums.get(0) + "." + verNums.get(1);
        } else if (!verNums.isEmpty()) {
            version = verNums.get(0);
        }

        if (StrUtil.isNotBlank(version) && StrUtil.isNotBlank(tier)) {
            return new ModelDisplay(originalId, "Claude " + version, tier);
        }
        if (StrUtil.isNotBlank(tier)) {
            return new ModelDisplay(originalId, "Claude", tier);
        }
        if (StrUtil.isNotBlank(version)) {
            return new ModelDisplay(originalId, "Claude", version);
        }
        return parseGeneric(originalId, core, colonTag, "claude");
    }

    private static ModelDisplay parseQwen(String originalId, String core, String lower, String colonTag) {
        if (lower.startsWith("qwq")) {
            return parseVersionedBrand(originalId, core, "qwq", "QwQ", colonTag, "qwen");
        }
        String normalized = core.replaceAll("(?i)^qwen(\\d)", "qwen-$1");
        return parseVersionedBrand(originalId, normalized, "qwen", "Qwen", colonTag, "qwen");
    }

    private static ModelDisplay parseVersionedBrand(
            String originalId, String core, String brandLower, String brandLabel, String colonTag, String brandKey
    ) {
        String[] rawTokens = splitNonEmpty(core);
        List<String> tokens = new ArrayList<>();
        for (String tok : rawTokens) {
            String low = tok.toLowerCase(Locale.ROOT);
            if (low.equals(brandLower) || DATE_8_TOKEN.matcher(low).matches() || NOISE_TOKENS.contains(low)) {
                continue;
            }
            tokens.add(tok);
        }

        if (tokens.isEmpty()) {
            return new ModelDisplay(originalId, brandLabel, colonTag, buildDashedLabel(brandLabel, colonTag, originalId), brandKey);
        }
        if (tokens.size() == 1) {
            String badge = formatVariantToken(tokens.get(0));
            return new ModelDisplay(originalId, brandLabel, badge, buildDashedLabel(brandLabel, badge, originalId), brandKey);
        }

        String first = tokens.get(0);
        String second = tokens.get(1);
        if (VERSION_TOKEN.matcher(first).matches()) {
            String main = brandLabel + " " + formatVersionNumber(first);
            String badge = formatVariantToken(second);
            return new ModelDisplay(originalId, main, badge, buildDashedLabel(main, badge, originalId), brandKey);
        }

        String main = brandLabel + " " + formatVariantToken(first);
        String badge = StrUtil.isNotBlank(colonTag) ? colonTag : formatVariantToken(tokens.get(tokens.size() - 1));
        return new ModelDisplay(originalId, main, badge, buildDashedLabel(main, badge, originalId), brandKey);
    }

    private static ModelDisplay parseGeneric(String originalId, String core, String colonTag, String brandKey) {
        String[] raw = splitNonEmpty(core);
        List<String> tokens = new ArrayList<>();
        for (String tok : raw) {
            String low = tok.toLowerCase(Locale.ROOT);
            if (!DATE_8_TOKEN.matcher(low).matches() && !NOISE_TOKENS.contains(low)) {
                tokens.add(tok);
            }
        }
        if (tokens.isEmpty()) {
            return new ModelDisplay(originalId, originalId, colonTag, buildDashedLabel(originalId, colonTag, originalId), brandKey);
        }
        if (tokens.size() == 1) {
            String main = capitalizeToken(tokens.get(0));
            return new ModelDisplay(originalId, main, colonTag, buildDashedLabel(main, colonTag, originalId), brandKey);
        }
        List<String> head = new ArrayList<>();
        for (int i = 0; i < tokens.size() - 1; i++) {
            head.add(capitalizeToken(tokens.get(i)));
        }
        String main = String.join(" ", head);
        String badge = StrUtil.isNotBlank(colonTag) ? colonTag : formatVariantToken(tokens.get(tokens.size() - 1));
        return new ModelDisplay(originalId, main, badge, buildDashedLabel(main, badge, originalId), brandKey);
    }

    private static boolean isDeepSeekIdentifier(String lower) {
        return lower.contains("deepseek") || DS_SHORT_PATTERN.matcher(lower).matches();
    }

    private static String stripVendorPrefix(String id) {
        if (StrUtil.isBlank(id)) return "";
        String clean = id.trim();
        if (clean.startsWith("models/")) {
            clean = clean.substring("models/".length());
        }
        return clean.contains("/") ? clean.substring(clean.lastIndexOf('/') + 1) : clean;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) return "";
        for (String v : values) {
            if (StrUtil.isNotBlank(v)) {
                return v.trim();
            }
        }
        return "";
    }

    private static String[] splitNonEmpty(String s) {
        List<String> out = new ArrayList<>();
        for (String part : s.split("[-_]+")) {
            if (StrUtil.isNotBlank(part)) {
                out.add(part);
            }
        }
        return out.toArray(new String[0]);
    }

    private static boolean matchesToken(String[] parts, String target) {
        for (String p : parts) {
            if (target.equalsIgnoreCase(p)) {
                return true;
            }
        }
        return false;
    }

    private static String formatVersionNumber(String token) {
        if (token.matches("(?i)^v\\d.*")) {
            return "V" + token.substring(1);
        }
        return token;
    }

    private static String formatVariantToken(String token) {
        if (token.matches("^\\d+(?:\\.\\d+)*$")) {
            return token;
        }
        if (token.matches("(?i)^\\d+[bkmt]$")) {
            return token.toUpperCase(Locale.ROOT);
        }
        return capitalizeToken(token);
    }

    private static String capitalizeToken(String token) {
        if (StrUtil.isBlank(token)) return "";
        String lower = token.toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "gpt" -> "GPT";
            case "glm" -> "GLM";
            case "ai" -> "AI";
            case "deepseek" -> "DeepSeek";
            case "qwen" -> "Qwen";
            case "qwq" -> "QwQ";
            case "4o" -> "4o";
            case "pro" -> "Pro";
            default -> Character.toUpperCase(token.charAt(0)) + token.substring(1);
        };
    }
}
