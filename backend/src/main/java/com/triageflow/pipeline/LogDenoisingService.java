package com.triageflow.pipeline;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Log denoising & feature extraction service.
 * Keeps ERROR/WARN/FATAL/Exception/HTTP error lines with +-3 lines context,
 * extracts Request-ID/Trace-ID, HTTP status codes, and timestamps,
 * deduplicates repeated frames, and caps output at 6,000 characters.
 */
@Service
public class LogDenoisingService {

    public static final int MAX_OUTPUT_CHARS = 6000;
    private static final int CONTEXT_WINDOW = 3;

    private static final Pattern IMPORTANT_LINE_PATTERN = Pattern.compile(
            "(?i)\\b(ERROR|WARN|FATAL|CRITICAL|SEVERE|Exception|Caused by|Timeout|timed out|NotAllowedError|HMAC mismatch|WEBHOOK_SIGNATURE_INVALID|HikariPool|500|502|503|504|401|403)\\b"
    );
    private static final Pattern STACK_FRAME_PATTERN = Pattern.compile("^\\s+at\\s+.+");
    private static final Pattern TRACE_ID_PATTERN = Pattern.compile(
            "(?i)(?:X-Request-ID|request[_-]?id|trace[_-]?id|correlation[_-]?id)\\s*[:=]\\s*([a-zA-Z0-9_\\-]{6,64})|\\b(req_[a-zA-Z0-9_-]{6,48}|tr_[a-zA-Z0-9_-]{6,48})\\b"
    );
    private static final Pattern HTTP_STATUS_PATTERN = Pattern.compile(
            "(?i)(?:status(?:Code)?|HTTP/\\d\\.\\d|HTTP)\\s*[:=]?\\s*([45]\\d{2})\\b"
    );
    private static final Pattern TIMESTAMP_PATTERN = Pattern.compile(
            "\\b(\\d{4}[-/]\\d{2}[-/]\\d{2}[T\\s]\\d{2}:\\d{2}:\\d{2}(?:\\.\\d{1,6})?Z?)\\b"
    );

    public record LogDenoisingResult(
            String denoisedLog,
            int originalLineCount,
            int retainedLineCount,
            List<String> traceIds,
            List<String> httpStatuses,
            String timeWindow
    ) {}

    public LogDenoisingResult denoise(String maskedLog) {
        if (maskedLog == null || maskedLog.isBlank()) {
            return new LogDenoisingResult("", 0, 0, List.of(), List.of(), "");
        }

        String[] lines = maskedLog.replace("\r\n", "\n").split("\n");
        int totalLines = lines.length;

        Set<String> traceIds = new LinkedHashSet<>();
        Set<String> httpStatuses = new LinkedHashSet<>();
        String firstTimestamp = null;
        String lastTimestamp = null;

        boolean[] keep = new boolean[totalLines];
        boolean anyImportant = false;

        for (int i = 0; i < totalLines; i++) {
            String line = lines[i];
            extractMetadata(line, traceIds, httpStatuses);

            if (IMPORTANT_LINE_PATTERN.matcher(line).find() || STACK_FRAME_PATTERN.matcher(line).find()) {
                anyImportant = true;
                String ts = extractTimestamp(line);
                if (ts != null) {
                    if (firstTimestamp == null) {
                        firstTimestamp = ts;
                    }
                    lastTimestamp = ts;
                }
                int from = Math.max(0, i - CONTEXT_WINDOW);
                int to = Math.min(totalLines - 1, i + CONTEXT_WINDOW);
                for (int j = from; j <= to; j++) {
                    keep[j] = true;
                }
            }
        }

        // Fallback: if no error/warn keywords found, keep the tail lines so context is not lost
        if (!anyImportant) {
            int start = Math.max(0, totalLines - 40);
            for (int i = start; i < totalLines; i++) {
                keep[i] = true;
            }
        }

        List<String> retained = new ArrayList<>();
        String prevNormalized = null;
        int duplicateStreak = 0;

        for (int i = 0; i < totalLines; i++) {
            if (!keep[i]) {
                continue;
            }
            String line = lines[i];
            String normalized = normalizeForDedup(line);
            if (normalized.equals(prevNormalized)) {
                duplicateStreak++;
                continue;
            }
            if (duplicateStreak > 0) {
                retained.add("... (" + duplicateStreak + " similar lines omitted)");
                duplicateStreak = 0;
            }
            retained.add(line);
            prevNormalized = normalized;
        }
        if (duplicateStreak > 0) {
            retained.add("... (" + duplicateStreak + " similar lines omitted)");
        }

        String joined = String.join("\n", retained);
        if (joined.length() > MAX_OUTPUT_CHARS) {
            joined = joined.substring(0, MAX_OUTPUT_CHARS - 45) + "\n... [truncated to 6,000 characters limit]";
        }

        String timeWindow = "";
        if (firstTimestamp != null) {
            timeWindow = firstTimestamp.equals(lastTimestamp)
                    ? firstTimestamp
                    : firstTimestamp + " ~ " + lastTimestamp;
        }

        return new LogDenoisingResult(
                joined,
                totalLines,
                retained.size(),
                new ArrayList<>(traceIds),
                new ArrayList<>(httpStatuses),
                timeWindow
        );
    }

    private void extractMetadata(String line, Set<String> traceIds, Set<String> httpStatuses) {
        Matcher traceMatcher = TRACE_ID_PATTERN.matcher(line);
        while (traceMatcher.find()) {
            String id = traceMatcher.group(1) != null ? traceMatcher.group(1) : traceMatcher.group(2);
            if (id != null && traceIds.size() < 10) {
                traceIds.add(id);
            }
        }
        Matcher statusMatcher = HTTP_STATUS_PATTERN.matcher(line);
        while (statusMatcher.find()) {
            if (httpStatuses.size() < 10) {
                httpStatuses.add(statusMatcher.group(1));
            }
        }
    }

    private String extractTimestamp(String line) {
        Matcher m = TIMESTAMP_PATTERN.matcher(line);
        return m.find() ? m.group(1) : null;
    }

    private String normalizeForDedup(String line) {
        return TIMESTAMP_PATTERN.matcher(line).replaceAll("<TS>").trim();
    }
}
