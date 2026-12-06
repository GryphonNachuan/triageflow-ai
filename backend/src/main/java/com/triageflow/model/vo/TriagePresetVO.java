package com.triageflow.model.vo;

public record TriagePresetVO(
        String presetKey,
        String title,
        String titleZh,
        String category,
        String customerIssue,
        String customerIssueZh,
        String sampleLog,
        String defaultTone
) {
}
