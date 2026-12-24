package com.cxy1ng.service;

import cn.hutool.core.util.StrUtil;
import com.cxy1ng.exception.CustomException;
import com.cxy1ng.utils.GuardrailCryptoUtil;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 本地规则内容自动初审服务（纯本地毫秒级匹配，零外部 AI 额度消耗）
 * <p>
 * 复用并共享 AES-128 加密敏感词库及文本归一化引擎（NFKC / 零宽剥离 / 汉字插空还原 / LeetSpeak / Base64 解码），
 * 同时补充富文本 HTML 纯文本抽取及黑灰产恶意引流模式校验，用于在计划、博客与个人资料提交阶段实时拦截违规内容。
 */
@Service
public class ContentModerationService {

    /**
     * 涉黄、涉政、暴恐、违法违禁敏感话题特征匹配（AES-128 密文封装，与 AI 对话防线共用同一加密规则源）
     */
    private static final String SENSITIVE_TOPIC_CIPHER =
            "kLhgRFdyIa6QX1aGVVJzb6v5siapic2k+XzffTloDZvpX1IrHW3T+QNSS2DPfj48vwD9iU6MG5WiLBe3GRvHoLKNk3sPSdfh+gCaOLLKVGkQG4tvgjSv+ZgvhBma4J+fM+O4vajgcEmi0NXg4/9vqw/LevE5kLP8Xoyv7ZDTuckAULrAvXtSrYnMypG2KuCLKvGTDsdjfMqYFLP0SR0Er92jmgPZIieU38Yo8DsL6XLenEh2ZTs+lFRPGXQDdYBfRSnVzbd6QdDAJBUZfxpQWw6j4/t9qEFjmUF2+ikYeIxa4QVxiuCHs39qNoQSgVQp/9HDlmleGe/H5saRG37aF/WL7HD2OASkDjT92tjUAH1/ljqxCXsJy17DJlGMmgh4tpdYZZ8icXZb9S2j2YbJTBuhR5/4uBcgsVSk+Hri7kpCqsjLEUw9AExn/37RnqJ06FH1Q8kk7o+9hLz7cqx7Dt3C6RLNFuN1lRq7I8TWMWfXZNNpdBRIu5zVnI/EvDy1f5DXmMMVoTvoRXOjTwrxi16KNv8s2qP1H6Dblk33Tx5fyisBIDMkxEMdmXYDIx88gmPgcap1IXxx2QqK9hRNUJMEwwLndUTvzMioW4Q2aHs/3oCJAWA+5AXg9BycfAbxwfVYGoLEx/wvSlfetpQqJHaLX9mEN4Cf0btMXzEJuha2AzKja3pOoXos0Jis+qqVwYtm7vh54xBW4dcxhOg5NDsxCnt+1Xd43/rPbYpIvIUMW+6zJzQX9CAAUN0z14xbbSsQjOEKHYZRDcw3tGhRB5Xeuz/lXksna1ATLCkM+dC5LATl/YRgikVMIpCuoLlN";
    private static final Pattern SENSITIVE_TOPIC_PATTERN = GuardrailCryptoUtil.compileEncryptedPattern(SENSITIVE_TOPIC_CIPHER);

    /**
     * 针对记账计划、博客、个人资料补充的高风险黑灰产恶意引流正则（如高返佣刷单、跑分洗钱、网络博彩代充诱导）
     * 审慎限定高置信词组组合，避免误伤常规财务规划词（如“兼职收入”、“理财回报”、“游戏充值”）
     */
    private static final Pattern ABUSE_SPAM_PATTERN = Pattern.compile(
            "(?:跑分洗钱|刷单返利(?:加|联系|Q|VX|微)|日赚(?:上千|数千|万元).*?(?:加|私聊|VX|V信|微信号|QQ|飞机|电报|tg)|"
                    + "澳门(?:威尼斯人|新葡京|永利).*?(?:充值|官网|开户)|棋牌赌博|网赌(?:上岸|回血|包赢)|裸聊|同城约炮|"
                    + "(?:出售|办理)(?:银行卡四件套|黑卡|假币|高仿币)|代开发票.*?(?:VX|微|QQ))",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    private static final Pattern BASE64_CHUNK_PATTERN = Pattern.compile("(?:[A-Za-z0-9+/]{4}){5,}(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?");
    private static final Pattern HTML_SCRIPT_STYLE_PATTERN = Pattern.compile("(?is)<(script|style)[^>]*>.*?</\\1>");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");

    /**
     * 规范化文本：NFKC 归一 + 剔除零宽字符 + 剔除汉字间恶意插空符 + LeetSpeak 还原 + 可疑 Base64 载荷解码
     */
    public static String normalizeText(String raw) {
        if (StrUtil.isBlank(raw)) {
            return "";
        }
        String normalized = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        normalized = normalized.replaceAll("[\\u200B-\\u200F\\uFEFF\\u202A-\\u202E\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]", "");
        String compactedCjk = normalized.replaceAll("(?<=[\\u4e00-\\u9fa5])[\\s\\p{Punct}·•—_\\-*~`|/\\\\0-9a-zA-Z]+(?=[\\u4e00-\\u9fa5])", "");
        String deLeet = normalized
                .replace('0', 'o')
                .replace('1', 'i')
                .replace('3', 'e')
                .replace('4', 'a')
                .replace('@', 'a')
                .replace('$', 's');
        StringBuilder sb = new StringBuilder(normalized)
                .append('\n').append(compactedCjk)
                .append('\n').append(deLeet);

        Matcher m = BASE64_CHUNK_PATTERN.matcher(normalized);
        int count = 0;
        while (m.find() && count < 4) {
            count++;
            try {
                byte[] decoded = Base64.getDecoder().decode(m.group());
                String decodedStr = new String(decoded, StandardCharsets.UTF_8);
                if (StrUtil.isNotBlank(decodedStr)) {
                    sb.append('\n').append(decodedStr);
                }
            } catch (Exception ignored) {
            }
        }
        return sb.toString();
    }

    /**
     * 校验给定已归一化文本（或原始文本）是否命中内置加密敏感词库
     */
    public static boolean containsSensitiveTopic(String inspectableText) {
        if (StrUtil.isBlank(inspectableText)) {
            return false;
        }
        return SENSITIVE_TOPIC_PATTERN.matcher(inspectableText).find();
    }

    /**
     * 提取富文本 HTML 中的可见纯文本，剥离标签属性与媒体 URL，防止误伤
     */
    public static String stripHtmlForModeration(String html) {
        if (StrUtil.isBlank(html)) {
            return "";
        }
        String withoutScripts = HTML_SCRIPT_STYLE_PATTERN.matcher(html).replaceAll(" ");
        String plain = HTML_TAG_PATTERN.matcher(withoutScripts).replaceAll(" ");
        return plain
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .trim();
    }

    /**
     * 纯静态检验文本内容是否触发违规规则；若合规返回 null，否则返回简短提示理由
     */
    public static String detectViolationReason(String rawText, boolean isHtml) {
        if (StrUtil.isBlank(rawText)) {
            return null;
        }
        String candidate = isHtml ? stripHtmlForModeration(rawText) : rawText;
        if (StrUtil.isBlank(candidate)) {
            return null;
        }
        String inspectable = normalizeText(candidate);
        if (SENSITIVE_TOPIC_PATTERN.matcher(inspectable).find()) {
            return "内容包含受限或违规词汇";
        }
        if (ABUSE_SPAM_PATTERN.matcher(inspectable).find()) {
            return "内容包含高风险恶意引流或违规推广信息";
        }
        return null;
    }

    /**
     * 校验指定业务字段，若命中自动初审规则则直接拦截并抛出 400 提示
     */
    public void assertClean(String fieldLabel, String rawText, boolean isHtml) {
        String reason = detectViolationReason(rawText, isHtml);
        if (reason != null) {
            throw new CustomException(400, "「" + StrUtil.blankToDefault(fieldLabel, "提交内容") + "」" + reason + "，请修改后再提交");
        }
    }

    public void assertCleanPlain(String fieldLabel, String rawText) {
        assertClean(fieldLabel, rawText, false);
    }

    public void assertCleanHtml(String fieldLabel, String htmlContent) {
        assertClean(fieldLabel, htmlContent, true);
    }
}
