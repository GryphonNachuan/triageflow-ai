package com.triageflow.model.ai;

import java.util.List;

/**
 * Dual-perspective structured AI output schema (R&D Chinese Brief + Customer English Reply).
 */
public record DiagnosisAiOutput(
        RdBrief rdBrief,
        CustomerReply customerReply
) {
    public record RdBrief(
            String issueSummaryZh,
            String suspectedRootCauseZh,
            String severity,
            int confidenceScore,
            List<String> keyErrorEvidence,
            List<String> nextDebugCommands,
            List<String> referencedKbTitles
    ) {}

    public record CustomerReply(
            String subjectEn,
            String emailBodyEn,
            List<String> infoNeededFromCustomerEn
    ) {}
}
