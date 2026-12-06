package com.triageflow.model.vo;

import com.triageflow.model.ai.DiagnosisAiOutput;

import java.time.OffsetDateTime;
import java.util.List;

public record TicketDetailVO(
        Long id,
        String ticketNo,
        String customerIssue,
        String rawLogSummary,
        int piiMaskedCount,
        List<String> extractedTraceIds,
        List<KbRef> matchedKbDocs,
        DiagnosisAiOutput.RdBrief rdBrief,
        DiagnosisAiOutput.CustomerReply customerReply,
        String emailTone,
        String replyLanguage,
        String feedbackStatus,
        boolean promotedToKb,
        boolean rateLimited,
        String createdBy,
        OffsetDateTime createdAt
) {
    public record KbRef(Long docId, String title, String category, double score) {}
}
