package com.triageflow.model.vo;

public record SseStepEventVO(
        int step,
        String code,
        String status,
        String message
) {
}
