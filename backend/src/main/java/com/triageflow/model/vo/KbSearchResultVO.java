package com.triageflow.model.vo;

public record KbSearchResultVO(
        Long docId,
        String title,
        String category,
        double score,
        String snippet
) {
}
