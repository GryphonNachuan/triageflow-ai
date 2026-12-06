package com.triageflow.config;

import com.triageflow.service.KbDocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Automatically imports seed RCA Markdown documents from knowledge-base/ on startup (idempotent).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KbSeedLoader implements ApplicationRunner {

    private static final Pattern H1_PATTERN = Pattern.compile("(?m)^#\\s+(.+)$");
    private static final Pattern CATEGORY_PATTERN = Pattern.compile("(?m)^-\\s+\\*\\*Category\\*\\*:\\s*(.+)$");
    private static final Pattern TAGS_PATTERN = Pattern.compile("(?m)^-\\s+\\*\\*Tags\\*\\*:\\s*(.+)$");

    private final KbDocumentService kbDocumentService;

    @Value("${triageflow.kb.seed-enabled:true}")
    private boolean seedEnabled;

    @Value("${triageflow.kb.seed-dir:../knowledge-base}")
    private String configuredSeedDir;

    @Override
    public void run(ApplicationArguments args) {
        if (!seedEnabled) {
            log.info("KB seed auto-import disabled by config.");
            return;
        }
        Path seedDir = resolveSeedDirectory();
        if (seedDir == null) {
            log.warn("KB seed directory not found (configured={}); skipping auto-import.", configuredSeedDir);
            return;
        }

        List<Path> mdFiles;
        try (Stream<Path> stream = Files.list(seedDir)) {
            mdFiles = stream
                    .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".md"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        } catch (IOException e) {
            log.error("Failed to scan KB seed directory {}", seedDir, e);
            return;
        }

        int imported = 0;
        for (Path file : mdFiles) {
            try {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                String title = extract(H1_PATTERN, content, file.getFileName().toString().replace(".md", ""));
                if (kbDocumentService.existsByTitle(title)) {
                    log.debug("KB seed already exists, skipping: {}", title);
                    continue;
                }
                String category = extract(CATEGORY_PATTERN, content, "General");
                String tags = extract(TAGS_PATTERN, content, "");
                kbDocumentService.createDocument(title, category, tags, content, null, "system-seed");
                imported++;
            } catch (Exception e) {
                log.error("Failed to import KB seed file {}", file.getFileName(), e);
            }
        }
        log.info("KB seed loader completed: scanned {} files, imported {} new articles from {}",
                mdFiles.size(), imported, seedDir.toAbsolutePath().normalize());
    }

    private Path resolveSeedDirectory() {
        List<Path> candidates = List.of(
                Path.of(configuredSeedDir),
                Path.of("knowledge-base"),
                Path.of("/app/knowledge-base")
        );
        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private String extract(Pattern pattern, String content, String fallback) {
        Matcher m = pattern.matcher(content);
        return m.find() ? m.group(1).trim() : fallback;
    }
}
