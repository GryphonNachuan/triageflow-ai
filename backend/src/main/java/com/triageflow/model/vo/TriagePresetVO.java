package com.triageflow.model.vo;

public record TriagePresetVO(
        String presetKey,
        String title,
        String category,
        String customerIssue,
        String sampleLog,
        String defaultTone
) {
}
