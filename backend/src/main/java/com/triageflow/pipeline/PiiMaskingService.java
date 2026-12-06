package com.triageflow.pipeline;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Line-streaming PII redaction service. Masks JWTs, API keys/Bearer tokens,
 * credentials, emails, IPv4 addresses, and phone numbers before any LLM call or DB storage.
 */
@Service
public class PiiMaskingService {

    private static final Pattern JWT_PATTERN =
            Pattern.compile("eyJ[a-zA-Z0-9_-]{8,}\\.[a-zA-Z0-9_-]{8,}\\.[a-zA-Z0-9_-]{8,}");
    private static final Pattern BEARER_PATTERN =
            Pattern.compile("(?i)Bearer\\s+[a-zA-Z0-9._\\-+/=]{8,}");
    private static final Pattern API_KEY_PATTERN =
            Pattern.compile("\\bsk-[a-zA-Z0-9_-]{16,}\\b");
    private static final Pattern CREDENTIAL_KV_PATTERN =
            Pattern.compile("(?i)\\b(password|passwd|pwd|secret|api[_-]?key|access[_-]?token|webhook[_-]?secret)\\s*([:=])\\s*\"?([^\\s,\"';&}]+)\"?");
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("\\b[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}\\b");
    private static final Pattern IPV4_PATTERN =
            Pattern.compile("\\b(?:(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\b");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?<!\\d)(?:\\+\\d{1,3}[-\\s]?)?(?:1[3-9]\\d{9}|\\(\\d{3}\\)\\s*\\d{3}-\\d{4})(?!\\d)");

    public record PiiMaskingResult(
            String maskedText,
            int totalMaskedCount,
            Map<String, Integer> breakdown,
            int totalLines
    ) {}

    public PiiMaskingResult maskText(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return new PiiMaskingResult("", 0, Map.of(), 0);
        }
        try (BufferedReader reader = new BufferedReader(new StringReader(rawText))) {
            return maskStream(reader);
        } catch (IOException e) {
            throw new IllegalStateException("Unexpected error reading log text", e);
        }
    }

    public PiiMaskingResult maskInputStream(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            return new PiiMaskingResult("", 0, Map.of(), 0);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            return maskStream(reader);
        }
    }

    private PiiMaskingResult maskStream(BufferedReader reader) throws IOException {
        StringBuilder sb = new StringBuilder();
        Map<String, Integer> counts = new LinkedHashMap<>();
        int lines = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            if (lines > 0) {
                sb.append('\n');
            }
            lines++;
            String masked = maskLine(line, counts);
            sb.append(masked);
        }
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        return new PiiMaskingResult(sb.toString(), total, counts, lines);
    }

    private String maskLine(String line, Map<String, Integer> counts) {
        String current = line;
        current = replaceAndCount(current, JWT_PATTERN, "[REDACTED_JWT]", "JWT", counts);
        current = replaceAndCount(current, BEARER_PATTERN, "Bearer [REDACTED_SECRET]", "SECRET", counts);
        current = replaceAndCount(current, API_KEY_PATTERN, "[REDACTED_SECRET]", "SECRET", counts);
        current = replaceCredentialKv(current, counts);
        current = replaceAndCount(current, EMAIL_PATTERN, "[REDACTED_EMAIL]", "Email", counts);
        current = replaceAndCount(current, IPV4_PATTERN, "[REDACTED_IP]", "IP", counts);
        current = replaceAndCount(current, PHONE_PATTERN, "[REDACTED_CREDENTIAL]", "Phone", counts);
        return current;
    }

    private String replaceAndCount(String input, Pattern pattern, String replacement,
                                   String category, Map<String, Integer> counts) {
        Matcher m = pattern.matcher(input);
        int found = 0;
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            found++;
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        if (found == 0) {
            return input;
        }
        m.appendTail(sb);
        counts.merge(category, found, Integer::sum);
        return sb.toString();
    }

    private String replaceCredentialKv(String input, Map<String, Integer> counts) {
        Matcher m = CREDENTIAL_KV_PATTERN.matcher(input);
        int found = 0;
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String value = m.group(3);
            if (value.startsWith("[REDACTED_")) {
                continue;
            }
            found++;
            String replacement = m.group(1) + m.group(2) + "[REDACTED_CREDENTIAL]";
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        if (found == 0) {
            return input;
        }
        m.appendTail(sb);
        counts.merge("Credential", found, Integer::sum);
        return sb.toString();
    }
}
