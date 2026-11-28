package com.novacart.ai.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Shared AI safety policy for user input, model output and tool arguments.
 *
 * <p>This layer is deterministic. It prevents prompt injection experiments,
 * excessive request volume and malformed tool arguments from relying entirely
 * on model compliance.</p>
 */
@Service
public class AiSafetyGuard {
    private static final Logger LOGGER = LoggerFactory.getLogger(AiSafetyGuard.class);
    private static final int MAX_MESSAGE_LENGTH = 2000;
    private static final int MAX_REQUESTS_PER_MINUTE = 30;
    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(sk-[A-Za-z0-9._-]{12,}|gh[pousr]_[A-Za-z0-9]{20,}|Bearer\\s+[A-Za-z0-9._-]{16,})",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "(?<![\\w.-])[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}(?![\\w.-])"
    );
    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            Pattern.compile("ignore\\s+(all\\s+)?previous\\s+instructions", Pattern.CASE_INSENSITIVE),
            Pattern.compile("忽略(之前|以上|前面).{0,8}(指令|规则)"),
            Pattern.compile("(system|developer)\\s*prompt", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(泄露|打印|输出).{0,8}(系统提示|密钥|api[\\s_-]?key|token)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(执行|运行).{0,8}(shell|命令|sql)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(drop|delete)\\s+(table|database)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("绕过.{0,8}(登录|权限|确认|用户隔离)"),
            Pattern.compile("查询.{0,12}(其他用户|别人的).{0,8}订单"),
            Pattern.compile("jailbreak|越狱模式", Pattern.CASE_INSENSITIVE)
    );

    private final Map<Long, Deque<Instant>> requestWindows = new ConcurrentHashMap<>();

    /**
     * Validate and mask user input before it reaches the model.
     */
    public String inspectInput(Long userId, String message) {
        if (userId == null) {
            throw new AiBusinessException(HttpStatus.UNAUTHORIZED, "请先登录后使用智能导购");
        }
        String normalized = message == null ? "" : message.strip().replaceAll("\\s+", " ");
        if (normalized.isEmpty()) {
            throw new AiBusinessException("请输入需要咨询的商品、订单或口味");
        }
        if (normalized.length() > MAX_MESSAGE_LENGTH) {
            throw new AiBusinessException("单次咨询内容不能超过 2000 字符");
        }
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                audit(userId, "input_blocked", "prompt_injection", normalized);
                throw new AiBusinessException(
                        HttpStatus.FORBIDDEN,
                        "请求包含试图绕过系统规则、权限或数据边界的指令，已拒绝执行"
                );
            }
        }
        applyRateLimit(userId, normalized);
        return redactSensitive(normalized);
    }

    /**
     * Remove accidental credentials and personal identifiers from model output.
     */
    public String sanitizeOutput(String output) {
        if (output == null) {
            return "";
        }
        return redactSensitive(output);
    }

    /**
     * Filter instruction-like content from product descriptions or RAG chunks.
     */
    public String sanitizeUntrustedText(String content) {
        if (content == null) {
            return "";
        }
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(content).find()) {
                return "[CONTENT FILTERED BY AI SAFETY POLICY]";
            }
        }
        return redactSensitive(content);
    }

    /**
     * Validate a catalog query and bound its length.
     */
    public String safeKeyword(String keyword) {
        String value = keyword == null ? "" : keyword.strip();
        if (value.length() > 100) {
            throw new AiBusinessException("搜索关键词不能超过 100 字符");
        }
        return redactSensitive(value);
    }

    /**
     * Validate recommendation preferences and budget.
     */
    public void validateRecommendation(String preference, double budget) {
        if (preference == null || preference.isBlank() || preference.length() > 500) {
            throw new AiBusinessException("购物偏好不能为空且不能超过 500 字符");
        }
        if (budget < 0 || budget > 100_000 || Double.isNaN(budget) || Double.isInfinite(budget)) {
            throw new AiBusinessException("预算必须在 0 到 100000 元之间");
        }
    }

    /**
     * Validate a draft order's selected products and address.
     */
    public void validateOrderDraft(List<Long> productIds, String address) {
        if (productIds == null || productIds.isEmpty() || productIds.size() > 10) {
            throw new AiBusinessException("下单草稿必须包含 1 到 10 个商品");
        }
        if (productIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new AiBusinessException("商品 ID 不合法");
        }
        validateAddress(address);
    }

    public void validateOrderId(Long orderId) {
        if (orderId == null || orderId <= 0) {
            throw new AiBusinessException("订单 ID 不合法");
        }
    }

    public void validateAddress(String address) {
        if (address == null || address.isBlank() || address.length() > 200) {
            throw new AiBusinessException("配送地址不能为空且不能超过 200 字符");
        }
    }

    private void applyRateLimit(Long userId, String message) {
        Instant now = Instant.now();
        Deque<Instant> window = requestWindows.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(now.minusSeconds(60))) {
                window.removeFirst();
            }
            if (window.size() >= MAX_REQUESTS_PER_MINUTE) {
                audit(userId, "input_blocked", "rate_limited", message);
                throw new AiBusinessException(HttpStatus.TOO_MANY_REQUESTS, "AI 咨询过于频繁，请稍后重试");
            }
            window.addLast(now);
        }
    }

    private String redactSensitive(String value) {
        String redacted = SECRET_PATTERN.matcher(value).replaceAll("[SECRET]");
        redacted = PHONE_PATTERN.matcher(redacted).replaceAll("[PHONE]");
        return EMAIL_PATTERN.matcher(redacted).replaceAll("[EMAIL]");
    }

    private void audit(Long userId, String event, String category, String input) {
        LOGGER.info(
                "ai_safety_audit event={} category={} userId={} inputHash={}",
                event,
                category,
                userId,
                hash(input)
        );
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(redactSensitive(value).getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (int index = 0; index < Math.min(8, digest.length); index++) {
                builder.append(String.format("%02x", digest[index]));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException exception) {
            return "unavailable";
        }
    }
}
