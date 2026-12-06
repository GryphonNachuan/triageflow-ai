package com.triageflow.pipeline;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Heading-aware Markdown chunker producing ~500-800 character chunks with 100-character overlap.
 */
@Component
public class MarkdownChunker {

    public static final int DEFAULT_MAX_CHUNK_SIZE = 750;
    public static final int DEFAULT_MIN_MERGE_SIZE = 450;
    public static final int DEFAULT_OVERLAP = 100;

    private static final Pattern HEADING_PATTERN = Pattern.compile("(?m)^(?=#{1,3}\\s+)");

    public List<String> chunk(String markdown) {
        return chunk(markdown, DEFAULT_MAX_CHUNK_SIZE, DEFAULT_OVERLAP);
    }

    public List<String> chunk(String markdown, int maxChunkSize, int overlap) {
        if (markdown == null || markdown.isBlank()) {
            return List.of();
        }
        String normalized = markdown.replace("\r\n", "\n").trim();
        if (normalized.length() <= maxChunkSize) {
            return List.of(normalized);
        }

        List<String> sections = splitByHeadings(normalized);
        List<String> merged = mergeSmallSections(sections, maxChunkSize);

        List<String> result = new ArrayList<>();
        for (String section : merged) {
            if (section.length() <= maxChunkSize) {
                result.add(section);
            } else {
                result.addAll(splitWithOverlap(section, maxChunkSize, overlap));
            }
        }
        return result;
    }

    private List<String> splitByHeadings(String text) {
        List<String> sections = new ArrayList<>();
        Matcher matcher = HEADING_PATTERN.matcher(text);
        List<Integer> starts = new ArrayList<>();
        while (matcher.find()) {
            starts.add(matcher.start());
        }
        if (starts.isEmpty()) {
            sections.add(text);
            return sections;
        }
        if (starts.get(0) > 0) {
            String preamble = text.substring(0, starts.get(0)).trim();
            if (!preamble.isEmpty()) {
                sections.add(preamble);
            }
        }
        for (int i = 0; i < starts.size(); i++) {
            int start = starts.get(i);
            int end = (i + 1 < starts.size()) ? starts.get(i + 1) : text.length();
            String part = text.substring(start, end).trim();
            if (!part.isEmpty()) {
                sections.add(part);
            }
        }
        return sections;
    }

    private List<String> mergeSmallSections(List<String> sections, int maxChunkSize) {
        List<String> merged = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();

        for (String section : sections) {
            if (buffer.isEmpty()) {
                buffer.append(section);
            } else if (buffer.length() < DEFAULT_MIN_MERGE_SIZE
                    && buffer.length() + 2 + section.length() <= maxChunkSize) {
                buffer.append("\n\n").append(section);
            } else {
                merged.add(buffer.toString());
                buffer.setLength(0);
                buffer.append(section);
            }
        }
        if (!buffer.isEmpty()) {
            merged.add(buffer.toString());
        }
        return merged;
    }

    private List<String> splitWithOverlap(String text, int maxChunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        int safeOverlap = Math.min(Math.max(overlap, 0), maxChunkSize / 2);
        int start = 0;
        int len = text.length();

        while (start < len) {
            int end = Math.min(start + maxChunkSize, len);
            if (end < len) {
                int breakPos = findNaturalBreak(text, start, end);
                if (breakPos > start + maxChunkSize / 2) {
                    end = breakPos;
                }
            }
            String piece = text.substring(start, end).trim();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            if (end >= len) {
                break;
            }
            start = Math.max(end - safeOverlap, start + 1);
        }
        return chunks;
    }

    private int findNaturalBreak(String text, int start, int end) {
        int doubleNewline = text.lastIndexOf("\n\n", end);
        if (doubleNewline > start) {
            return doubleNewline;
        }
        int singleNewline = text.lastIndexOf('\n', end);
        if (singleNewline > start) {
            return singleNewline;
        }
        int space = text.lastIndexOf(' ', end);
        return space > start ? space : end;
    }
}
