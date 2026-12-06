package com.triageflow.pipeline;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownChunkerTest {

    private final MarkdownChunker chunker = new MarkdownChunker();

    @Test
    void returnsEmptyListForBlankInput() {
        assertThat(chunker.chunk(null)).isEmpty();
        assertThat(chunker.chunk("   \n\t  ")).isEmpty();
    }

    @Test
    void keepsShortMarkdownAsSingleChunk() {
        String md = "# Short RCA\n\nSimple root cause description.";
        List<String> chunks = chunker.chunk(md);
        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0)).contains("Short RCA");
    }

    @Test
    void splitsMultiHeadingMarkdownWithinTargetSize() {
        String md = """
                # RCA-001: Sample Issue

                ## Symptoms
                %s

                ## Root Cause
                %s

                ## Resolution
                %s
                """.formatted(
                "Error 504 timeout observed on upstream gateway. ".repeat(15),
                "Missing composite index on orders table causes full scan. ".repeat(15),
                "Create composite index online with ALGORITHM=INPLACE. ".repeat(15)
        );

        List<String> chunks = chunker.chunk(md, 700, 100);
        assertThat(chunks).hasSizeGreaterThanOrEqualTo(3);
        assertThat(chunks).allSatisfy(c -> assertThat(c.length()).isLessThanOrEqualTo(750));
    }

    @Test
    void splitsOversizedSingleSectionWithOverlap() {
        String longSection = "# Huge Section\n" + "Line of diagnostic details about webhook HMAC signature mismatch.\n".repeat(40);
        List<String> chunks = chunker.chunk(longSection, 600, 100);
        assertThat(chunks).hasSizeGreaterThan(2);
        // Verify overlap: tail of chunk 0 overlaps with head of chunk 1
        String tailOfFirst = chunks.get(0).substring(chunks.get(0).length() - 40);
        assertThat(chunks.get(1)).contains(tailOfFirst.trim());
    }
}
