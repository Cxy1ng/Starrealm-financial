package com.cxy1ng.controller;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.cxy1ng.common.Result;
import com.cxy1ng.common.enums.ResultCodeEnum;
import com.cxy1ng.entity.Account;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.service.SiteConfigService;
import com.cxy1ng.utils.AiModelProfileUtil;
import com.cxy1ng.utils.ApiKeyCryptoUtil;
import com.cxy1ng.utils.TokenUtils;
import jakarta.annotation.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class SiteConfigController {

    @Resource
    private SiteConfigService siteConfigService;

    /**
     * 管理员读取全部网站公共配置（脱敏返回）
     */
    @GetMapping({"/site-configs", "/site-configs/all", "/siteConfig/selectAll"})
    public Result selectAll() {
        return Result.success(siteConfigService.selectAllMasked());
    }

    /**
     * 管理员加密保存网站公共配置
     */
    @PutMapping({"/site-configs", "/siteConfig/saveBatch"})
    public Result saveBatch(@RequestBody Map<String, String> payload) {
        siteConfigService.saveBatch(payload);
        return Result.success();
    }

    /**
     * 实时汇率查询接口（仅查询单价汇率，前端本地计算具体金额）
     * 调用示例：curl -H "Authorization: Bearer YOUR_KEY" "https://api.finexly.com/v1/rate?from=USD&to=EUR"
     */
    @GetMapping({"/exchange/rate", "/exchange-rates"})
    public Result getExchangeRate(@RequestParam String from, @RequestParam String to) {
        String base = from.trim().toUpperCase();
        String target = to.trim().toUpperCase();

        Map<String, Object> resultData = new HashMap<>();
        resultData.put("from", base);
        resultData.put("to", target);

        if (base.equals(target)) {
            resultData.put("rate", 1.0);
            resultData.put("updateTime", DateUtil.now());
            return Result.success(resultData);
        }

        String finexlyKey = siteConfigService.getPlainValue("finexly_api_key", null);
        if (StrUtil.isBlank(finexlyKey)) {
            return Result.error(ResultCodeEnum.PARAM_ERROR.code,
                    "网站尚未配置 Finexly 汇率 API Key，请联系管理员前往【平台配置 -> 网站公共配置】填写密钥");
        }

        try {
            WebClient webClient = WebClient.builder()
                    .baseUrl("https://api.finexly.com")
                    .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + finexlyKey)
                    .build();

            String rawJson = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/rate")
                            .queryParam("from", base)
                            .queryParam("to", target)
                            .build())
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(10))
                    .block();

            JSONObject json = JSONUtil.parseObj(rawJson);
            Double rate = extractRateFromResponse(json, target);
            if (rate == null || rate <= 0) {
                return Result.error(ResultCodeEnum.SYSTEM_ERROR.code, "汇率解析失败，上游响应: " + rawJson);
            }

            String updatedAt = json.getStr("updated_at",
                    json.getStr("timestamp",
                            json.getStr("date", DateUtil.now())));

            resultData.put("rate", rate);
            resultData.put("updateTime", formatExchangeUpdateTime(updatedAt));
            return Result.success(resultData);
        } catch (Exception e) {
            return Result.error(ResultCodeEnum.SYSTEM_ERROR.code, "Finexly 汇率接口调用失败：" + e.getMessage());
        }
    }

    /**
     * 兼容提取 Finexly /v1/rate 返回结构中的汇率数值
     */
    private Double extractRateFromResponse(JSONObject json, String target) {
        if (json == null) return null;
        if (json.containsKey("rate") && json.getDouble("rate") != null) {
            return json.getDouble("rate");
        }
        if (json.containsKey("result") && json.getDouble("result") != null) {
            return json.getDouble("result");
        }
        if (json.containsKey("data")) {
            Object dataObj = json.get("data");
            if (dataObj instanceof Number num) {
                return num.doubleValue();
            }
            JSONObject dataJson = json.getJSONObject("data");
            if (dataJson != null) {
                if (dataJson.getDouble("rate") != null) return dataJson.getDouble("rate");
                if (dataJson.getDouble(target) != null) return dataJson.getDouble(target);
            }
        }
        if (json.containsKey("rates")) {
            JSONObject ratesJson = json.getJSONObject("rates");
            if (ratesJson != null && ratesJson.getDouble(target) != null) {
                return ratesJson.getDouble(target);
            }
        }
        return null;
    }

    /**
     * 管理员读取全站 AI 模型显示映射表
     */
    @GetMapping("/site-configs/model-mappings")
    public Result getModelMappings() {
        siteConfigService.checkAdminPerm();
        String rawJson = siteConfigService.getPlainValue(AiModelProfileUtil.MODEL_MAPPINGS_CONFIG_KEY, "");
        List<AiModelProfileUtil.ModelMappingRule> rules = AiModelProfileUtil.parseMappingRulesJson(rawJson);
        Map<String, Object> data = new HashMap<>();
        data.put("isDefault", StrUtil.isBlank(rawJson));
        data.put("mappings", AiModelProfileUtil.toMappingRuleMaps(rules));
        return Result.success(data);
    }

    /**
     * 管理员保存全站 AI 模型显示映射表（覆盖所有用户界面展示）
     */
    @PutMapping("/site-configs/model-mappings")
    public Result saveModelMappings(@RequestBody Map<String, Object> payload) {
        siteConfigService.checkAdminPerm();
        Object rawMappings = payload != null ? payload.get("mappings") : null;
        if (!(rawMappings instanceof List<?> list)) {
            return Result.error(ResultCodeEnum.PARAM_ERROR.code, "映射列表格式无效");
        }
        List<AiModelProfileUtil.ModelMappingRule> normalized = AiModelProfileUtil.normalizeMappingRulesList(list);
        if (normalized.isEmpty()) {
            return Result.error(ResultCodeEnum.PARAM_ERROR.code, "映射列表不能为空");
        }
        Account currentUser = TokenUtils.getCurrentUser();
        String operator = currentUser != null && StrUtil.isNotBlank(currentUser.getUsername())
                ? currentUser.getUsername() : "admin";
        List<Map<String, String>> ruleMaps = AiModelProfileUtil.toMappingRuleMaps(normalized);
        siteConfigService.putSystemValue(
                AiModelProfileUtil.MODEL_MAPPINGS_CONFIG_KEY,
                JSONUtil.toJsonStr(ruleMaps),
                "全站 AI 模型显示与角标映射规则表",
                operator
        );
        Map<String, Object> data = new HashMap<>();
        data.put("isDefault", false);
        data.put("mappings", ruleMaps);
        return Result.success(data);
    }

    /**
     * 管理员一键从模型端点拉取 /v1/models 并结合词法解析引擎自动生成/更新全站映射规则
     */
    @PostMapping("/site-configs/model-mappings/sync")
    public Result syncModelMappingsFromEndpoint(@RequestBody(required = false) Map<String, Object> payload) {
        siteConfigService.checkAdminPerm();
        Account currentUser = TokenUtils.getCurrentUser();

        String siteDefaultUrl = siteConfigService.getPlainValue("deepseek_base_url", AiModelProfileUtil.DEFAULT_BASE_URL);
        String reqBaseUrl = payload != null && payload.get("baseUrl") != null
                ? String.valueOf(payload.get("baseUrl")).trim() : "";
        String targetBaseUrl = AiModelProfileUtil.normalizeBaseUrl(reqBaseUrl, siteDefaultUrl);

        String reqApiKey = payload != null && payload.get("apiKey") != null
                ? String.valueOf(payload.get("apiKey")).trim() : "";
        String plainApiKey = (StrUtil.isNotBlank(reqApiKey) && !reqApiKey.contains("****"))
                ? reqApiKey
                : (currentUser != null && StrUtil.isNotBlank(currentUser.getApiKey())
                    ? ApiKeyCryptoUtil.decrypt(currentUser.getApiKey()) : "");

        try {
            WebClient.Builder builder = WebClient.builder().baseUrl(targetBaseUrl);
            if (StrUtil.isNotBlank(plainApiKey)) {
                builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + plainApiKey);
            }
            String rawJson = builder.build()
                    .get()
                    .uri("/v1/models")
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(12))
                    .block();

            String storedRaw = siteConfigService.getPlainValue(AiModelProfileUtil.MODEL_MAPPINGS_CONFIG_KEY, "");
            List<AiModelProfileUtil.ModelMappingRule> existing = AiModelProfileUtil.parseMappingRulesJson(storedRaw);
            AiModelProfileUtil.SyncMappingResult synced = AiModelProfileUtil.syncMappingsFromModelsResponse(existing, rawJson);
            if (synced.fetchedCount() == 0) {
                throw new CustomException(400, "端点未返回任何可用模型");
            }

            List<Map<String, String>> ruleMaps = AiModelProfileUtil.toMappingRuleMaps(synced.rules());
            String operator = currentUser != null && StrUtil.isNotBlank(currentUser.getUsername())
                    ? currentUser.getUsername() : "admin";
            siteConfigService.putSystemValue(
                    AiModelProfileUtil.MODEL_MAPPINGS_CONFIG_KEY,
                    JSONUtil.toJsonStr(ruleMaps),
                    "全站 AI 模型显示与角标映射规则表",
                    operator
            );

            Map<String, Object> data = new HashMap<>();
            data.put("baseUrl", targetBaseUrl);
            data.put("fetchedCount", synced.fetchedCount());
            data.put("addedCount", synced.addedCount());
            data.put("isDefault", false);
            data.put("mappings", ruleMaps);
            return Result.success(data);
        } catch (CustomException ce) {
            throw ce;
        } catch (WebClientResponseException we) {
            if ((we.getStatusCode().value() == 401 || we.getStatusCode().value() == 403) && StrUtil.isBlank(plainApiKey)) {
                throw new CustomException(400, "目标端点需要身份认证，请填写本次拉取使用的 API Key（或先为当前管理员保存个人 API Key）");
            }
            throw new CustomException(400, "拉取端点模型失败 (HTTP " + we.getStatusCode().value() + ")：请检查端点地址与 API Key");
        } catch (Exception e) {
            throw new CustomException(400, "连接模型端点失败：" + e.getMessage());
        }
    }

    /**
     * 管理员恢复全站默认模型显示映射规则
     */
    @PostMapping("/site-configs/model-mappings/reset")
    public Result resetModelMappings() {
        siteConfigService.checkAdminPerm();
        Account currentUser = TokenUtils.getCurrentUser();
        String operator = currentUser != null && StrUtil.isNotBlank(currentUser.getUsername())
                ? currentUser.getUsername() : "admin";
        List<Map<String, String>> defaults = AiModelProfileUtil.toMappingRuleMaps(AiModelProfileUtil.defaultMappingRules());
        siteConfigService.putSystemValue(
                AiModelProfileUtil.MODEL_MAPPINGS_CONFIG_KEY,
                JSONUtil.toJsonStr(defaults),
                "全站 AI 模型显示与角标映射规则表",
                operator
        );
        Map<String, Object> data = new HashMap<>();
        data.put("isDefault", true);
        data.put("mappings", defaults);
        return Result.success(data);
    }

    private String formatExchangeUpdateTime(String raw) {
        if (StrUtil.isBlank(raw)) {
            return DateUtil.now();
        }
        String trimmed = raw.trim();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        try {
            if (trimmed.matches("^\\d{10}$")) {
                return Instant.ofEpochSecond(Long.parseLong(trimmed))
                        .atZone(ZoneId.systemDefault())
                        .format(fmt);
            }
            if (trimmed.matches("^\\d{13}$")) {
                return Instant.ofEpochMilli(Long.parseLong(trimmed))
                        .atZone(ZoneId.systemDefault())
                        .format(fmt);
            }
            if (trimmed.contains("T") && (trimmed.endsWith("Z") || trimmed.contains("+"))) {
                return Instant.parse(trimmed)
                        .atZone(ZoneId.systemDefault())
                        .format(fmt);
            }
        } catch (Exception ignored) {
        }
        return trimmed;
    }
}
