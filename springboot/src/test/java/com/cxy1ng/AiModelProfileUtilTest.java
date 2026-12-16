package com.cxy1ng.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiModelProfileUtilTest {

    @Test
    void formatDeepSeekModels() {
        var latestAlias = AiModelProfileUtil.formatModelDisplay("deepseek-chat");
        assertEquals("DeepSeek V4.1 Flash", latestAlias.displayName());
        assertEquals("1214", latestAlias.badge());

        var v1214 = AiModelProfileUtil.formatModelDisplay("deepseek-v4.1-flash-1214");
        assertEquals("DeepSeek V4.1 Flash", v1214.displayName());
        assertEquals("1214", v1214.badge());

        var v1017 = AiModelProfileUtil.formatModelDisplay("deepseek-v4.1-flash-1017");
        assertEquals("DeepSeek V4.1 Flash", v1017.displayName());
        assertEquals("1017", v1017.badge());

        var reasoner = AiModelProfileUtil.formatModelDisplay("deepseek-reasoner");
        assertEquals("DeepSeek V4.1 R1", reasoner.displayName());
        assertEquals("1214", reasoner.badge());
        assertEquals("DeepSeek-V4.1-Flash-1214", latestAlias.dashedLabel());

        var dsv4pro = AiModelProfileUtil.formatModelDisplay("DSV4Pro");
        assertEquals("DeepSeek V4", dsv4pro.displayName());
        assertEquals("Pro", dsv4pro.badge());
        assertEquals("DeepSeek-V4-Pro", dsv4pro.dashedLabel());
        assertEquals("deepseek", dsv4pro.brandKey());

        var dsDashedPro = AiModelProfileUtil.formatModelDisplay("deepseek-v4.1-pro");
        assertEquals("DeepSeek V4.1", dsDashedPro.displayName());
        assertEquals("Pro", dsDashedPro.badge());
        assertEquals("DeepSeek-V4.1-Pro", dsDashedPro.dashedLabel());

        var syncRes = AiModelProfileUtil.syncMappingsFromModelsResponse(
                AiModelProfileUtil.defaultMappingRules(),
                "{\"data\":[{\"id\":\"deepseek-chat\"},{\"id\":\"gemini-4.5-plasma\",\"displayName\":\"Gemini 4.5 Plasma\"}]}"
        );
        assertEquals(2, syncRes.fetchedCount());
        assertEquals(1, syncRes.addedCount());
        var added = syncRes.rules().stream().filter(r -> "gemini-4.5-plasma".equals(r.pattern())).findFirst().orElseThrow();
        assertEquals("Gemini 4.5", added.displayName());
        assertEquals("Plasma", added.badge());
        assertEquals("Gemini-4.5-Plasma", added.dashedLabel());
        assertEquals("gemini", added.brandKey());
    }

    @Test
    void formatGeminiGptClaudeGlmQwenModels() {
        var gHydrogen = AiModelProfileUtil.formatModelDisplay("gemini-4-hydrogen");
        assertEquals("Gemini 4", gHydrogen.displayName());
        assertEquals("Hydrogen", gHydrogen.badge());

        var gCarbon = AiModelProfileUtil.formatModelDisplay("google/gemini-4-carbon");
        assertEquals("Gemini 4", gCarbon.displayName());
        assertEquals("Carbon", gCarbon.badge());

        var gNeon = AiModelProfileUtil.formatModelDisplay("gemini-4-neon");
        assertEquals("Gemini 4", gNeon.displayName());
        assertEquals("Neon", gNeon.badge());

        var gptAstra = AiModelProfileUtil.formatModelDisplay("gpt-6.3-astra");
        assertEquals("GPT 6.3", gptAstra.displayName());
        assertEquals("Astra", gptAstra.badge());

        var gptTerra = AiModelProfileUtil.formatModelDisplay("openai/gpt-6.3-terra");
        assertEquals("GPT 6.3", gptTerra.displayName());
        assertEquals("Terra", gptTerra.badge());
        assertEquals("gpt", gptTerra.brandKey());
        assertEquals("kimi", AiModelProfileUtil.resolveBrandKey("kimi-k2"));
        assertEquals("grok", AiModelProfileUtil.resolveBrandKey("grok-4"));
        assertEquals("doubao", AiModelProfileUtil.resolveBrandKey("doubao-pro"));

        var claudeSonnet = AiModelProfileUtil.formatModelDisplay("claude-5.5-sonnet");
        assertEquals("Claude 5.5", claudeSonnet.displayName());
        assertEquals("Sonnet", claudeSonnet.badge());

        var claudeOpus = AiModelProfileUtil.formatModelDisplay("claude-opus-5-5-20260901");
        assertEquals("Claude 5.5", claudeOpus.displayName());
        assertEquals("Opus", claudeOpus.badge());

        var glm53 = AiModelProfileUtil.formatModelDisplay("glm-5.3");
        assertEquals("GLM", glm53.displayName());
        assertEquals("5.3", glm53.badge());

        var qwen4 = AiModelProfileUtil.formatModelDisplay("qwen-4");
        assertEquals("Qwen", qwen4.displayName());
        assertEquals("4", qwen4.badge());

        var qwenCompact = AiModelProfileUtil.formatModelDisplay("qwen4-max");
        assertEquals("Qwen 4", qwenCompact.displayName());
        assertEquals("Max", qwenCompact.badge());
    }

    @Test
    void normalizeHelpers() {
        assertEquals("https://relay.example.com", AiModelProfileUtil.normalizeBaseUrl(" https://relay.example.com/v1/ ", null));
        assertEquals("https://api.deepseek.com", AiModelProfileUtil.normalizeBaseUrl("", "https://api.deepseek.com/"));
        assertEquals("medium", AiModelProfileUtil.normalizeReasoningEffort(null));
        assertEquals("off", AiModelProfileUtil.normalizeReasoningEffort("none"));
        assertEquals("high", AiModelProfileUtil.normalizeReasoningEffort("HIGH"));
        assertEquals("medium", AiModelProfileUtil.normalizeReasoningEffort("unknown"));
    }

    @Test
    void parseModelsResponseAndReasoningFallback() {
        String openaiJson = "{\"data\":[{\"id\":\"deepseek-chat\"},{\"id\":\"gemini-4-neon\"},{\"id\":\"deepseek-chat\"}]}";
        var models = AiModelProfileUtil.parseModelsResponse(openaiJson);
        assertEquals(2, models.size());
        assertEquals("deepseek-chat", models.get(0).get("id"));
        assertEquals("DeepSeek V4.1 Flash", models.get(0).get("displayName"));
        assertEquals("1214", models.get(0).get("badge"));
        assertEquals("Gemini 4", models.get(1).get("displayName"));
        assertEquals("Neon", models.get(1).get("badge"));

        String geminiJson = "{\"models\":[{\"name\":\"models/gemini-4-carbon\"}]}";
        var geminiModels = AiModelProfileUtil.parseModelsResponse(geminiJson);
        assertEquals(1, geminiModels.size());
        assertEquals("gemini-4-carbon", geminiModels.get(0).get("id"));
        assertEquals("Carbon", geminiModels.get(0).get("badge"));

        assertTrue(AiModelProfileUtil.shouldRetryWithoutReasoningEffort(400, "{\"error\":{\"message\":\"Unknown parameter: reasoning_effort\"}}", true));
        assertFalse(AiModelProfileUtil.shouldRetryWithoutReasoningEffort(401, "Unknown parameter: reasoning_effort", true));
        assertFalse(AiModelProfileUtil.shouldRetryWithoutReasoningEffort(400, "Unknown parameter: reasoning_effort", false));

        var offBody = AiModelProfileUtil.buildChatRequestBody("deepseek-chat", java.util.List.of(), true, 0.7, 1536, "off", true);
        assertFalse(offBody.containsKey("reasoning_effort"));
        var highBody = AiModelProfileUtil.buildChatRequestBody("gpt-6.3-astra", java.util.List.of(), true, 0.7, 1536, "high", true);
        assertEquals("high", highBody.get("reasoning_effort"));
    }
}
