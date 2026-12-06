package com.triageflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.triageflow.common.RateLimitGuard;
import com.triageflow.common.RateLimitGuard.RateLimitDecision;
import com.triageflow.mapper.TriageTicketMapper;
import com.triageflow.model.ai.DiagnosisAiOutput;
import com.triageflow.model.entity.TriageTicket;
import com.triageflow.model.vo.KbSearchResultVO;
import com.triageflow.model.vo.SseStepEventVO;
import com.triageflow.model.vo.TicketDetailVO;
import com.triageflow.pipeline.LogDenoisingService;
import com.triageflow.pipeline.LogDenoisingService.LogDenoisingResult;
import com.triageflow.pipeline.PiiMaskingService;
import com.triageflow.pipeline.PiiMaskingService.PiiMaskingResult;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TriageService {

    private static final DateTimeFormatter TICKET_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final PiiMaskingService piiMaskingService;
    private final LogDenoisingService logDenoisingService;
    private final KbSearchService kbSearchService;
    private final KbDocumentService kbDocumentService;
    private final DiagnosisAiService diagnosisAiService;
    private final RateLimitGuard rateLimitGuard;
    private final TriageTicketMapper triageTicketMapper;
    private final ObjectMapper objectMapper;

    public record PromoteKbResultVO(
            Long ticketId,
            boolean previewOnly,
            DiagnosisAiService.RcaDraft draft,
            com.triageflow.model.entity.KbDocument kbDocument
    ) {}

    private final ExecutorService sseExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @PreDestroy
    void shutdown() {
        sseExecutor.shutdown();
    }

    public SseEmitter startAnalyzeSse(
            String customerIssue,
            String combinedRawLog,
            String tone,
            String replyLanguage,
            String clientIp,
            String createdBy
    ) {
        SseEmitter emitter = new SseEmitter(180_000L);
        String resolvedTone = normalizeTone(tone);
        String resolvedLang = diagnosisAiService.normalizeLanguage(replyLanguage);
        String resolvedUser = (createdBy == null || createdBy.isBlank()) ? "guest" : createdBy;

        sseExecutor.submit(() -> {
            try {
                // Step 1: PII Masking
                sendStep(emitter, 1, "PII_MASKING", "RUNNING", "Scanning and redacting PII sensitive data...");
                PiiMaskingResult piiResult = piiMaskingService.maskText(combinedRawLog);
                String maskMsg = formatMaskMessage(piiResult);
                sendStep(emitter, 1, "PII_MASKING", "DONE", maskMsg);

                // Step 2: Log Denoising & Metadata Extraction
                sendStep(emitter, 2, "LOG_DENOISING", "RUNNING", "Filtering noise and extracting core error frames...");
                LogDenoisingResult logResult = logDenoisingService.denoise(piiResult.maskedText());
                String denoiseMsg = String.format("Reduced %d lines to %d core lines (found %d Trace/Request IDs)",
                        logResult.originalLineCount(), logResult.retainedLineCount(), logResult.traceIds().size());
                sendStep(emitter, 2, "LOG_DENOISING", "DONE", denoiseMsg);

                // Step 3: RAG Knowledge Base Retrieval
                sendStep(emitter, 3, "RAG_RETRIEVAL", "RUNNING", "Searching internal RCA knowledge base...");
                String ragQuery = buildRagQuery(customerIssue, logResult);
                List<KbSearchResultVO> matchedKb = kbSearchService.search(ragQuery);
                List<TicketDetailVO.KbRef> kbRefs = deduplicateKbRefs(matchedKb);
                sendStep(emitter, 3, "RAG_RETRIEVAL", "DONE",
                        "Matched " + kbRefs.size() + " knowledge base article(s)");

                // Step 4: Dual-Perspective LLM Generation (with Caffeine RateLimitGuard)
                sendStep(emitter, 4, "LLM_GENERATION", "RUNNING",
                        "Generating R&D brief & " + ("ZH".equals(resolvedLang) ? "Chinese" : "English") + " customer reply...");
                RateLimitDecision decision = rateLimitGuard.tryAcquire(clientIp);
                DiagnosisAiOutput aiOutput;
                boolean rateLimited = false;
                if (decision.allowed()) {
                    aiOutput = diagnosisAiService.diagnose(customerIssue, logResult, matchedKb, resolvedTone, resolvedLang);
                    sendStep(emitter, 4, "LLM_GENERATION", "DONE", "Diagnosis & dual-perspective output completed");
                } else {
                    rateLimited = true;
                    aiOutput = diagnosisAiService.buildRateLimitedFallback(
                            customerIssue, logResult, matchedKb, decision.reason(), resolvedLang);
                    sendStep(emitter, 4, "LLM_GENERATION", "DONE", decision.reason());
                }

                // Persist sanitized ticket (NEVER store raw unmasked logs)
                TriageTicket saved = persistTicket(
                        customerIssue, logResult, piiResult.totalMaskedCount(),
                        kbRefs, aiOutput, resolvedTone, resolvedUser
                );

                TicketDetailVO detailVO = buildDetailVO(saved, logResult.traceIds(), kbRefs, aiOutput, resolvedLang, rateLimited);
                emitter.send(SseEmitter.event().name("result").data(detailVO));
                emitter.send(SseEmitter.event().name("done").data(Map.of(
                        "ticketId", saved.getId(),
                        "ticketNo", saved.getTicketNo()
                )));
                emitter.complete();
            } catch (Exception ex) {
                log.error("SSE triage pipeline failed", ex);
                try {
                    emitter.send(SseEmitter.event().name("error").data(Map.of(
                            "message", ex.getMessage() != null ? ex.getMessage() : "Diagnosis failed"
                    )));
                    emitter.complete();
                } catch (IOException ignored) {
                    emitter.completeWithError(ex);
                }
            }
        });

        return emitter;
    }

    public Page<TriageTicket> listTickets(int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        return triageTicketMapper.selectPage(
                new Page<>(safePage, safeSize),
                new LambdaQueryWrapper<TriageTicket>().orderByDesc(TriageTicket::getCreatedAt, TriageTicket::getId)
        );
    }

    public TicketDetailVO getTicketDetail(Long id) {
        TriageTicket ticket = triageTicketMapper.selectById(id);
        if (ticket == null) {
            throw new IllegalArgumentException("Triage ticket not found: id=" + id);
        }
        return toDetailVO(ticket);
    }

    public TicketDetailVO regenerateEmail(Long ticketId, String tone, String replyLanguage) {
        TriageTicket ticket = triageTicketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new IllegalArgumentException("Triage ticket not found: id=" + ticketId);
        }
        String normalizedTone = normalizeTone(tone);
        String resolvedLang = (replyLanguage != null && !replyLanguage.isBlank())
                ? diagnosisAiService.normalizeLanguage(replyLanguage)
                : detectReplyLanguage(ticket.getCustomerEmailEn());
        DiagnosisAiOutput.CustomerReply updatedReply = diagnosisAiService.regenerateCustomerReply(
                ticket.getCustomerIssue(),
                ticket.getRdBriefJson(),
                ticket.getCustomerEmailEn(),
                normalizedTone,
                resolvedLang
        );
        ticket.setEmailTone(normalizedTone);
        ticket.setCustomerEmailEn(formatCustomerEmailForStorage(updatedReply));
        triageTicketMapper.updateById(ticket);

        TicketDetailVO vo = toDetailVO(ticket);
        return new TicketDetailVO(
                vo.id(), vo.ticketNo(), vo.customerIssue(), vo.rawLogSummary(),
                vo.piiMaskedCount(), vo.extractedTraceIds(), vo.matchedKbDocs(),
                vo.rdBrief(), updatedReply, vo.emailTone(), resolvedLang, vo.feedbackStatus(),
                vo.promotedToKb(), false, vo.createdBy(), vo.createdAt()
        );
    }

    public TicketDetailVO submitFeedback(Long ticketId, String status) {
        TriageTicket ticket = triageTicketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new IllegalArgumentException("Triage ticket not found: id=" + ticketId);
        }
        String normalized = status != null ? status.trim().toUpperCase() : "";
        if (!normalized.equals("ACCURATE") && !normalized.equals("INACCURATE")) {
            throw new IllegalArgumentException("Feedback status must be ACCURATE or INACCURATE");
        }
        ticket.setFeedbackStatus(normalized);
        triageTicketMapper.updateById(ticket);
        return toDetailVO(ticket);
    }

    public PromoteKbResultVO promoteToKb(
            Long ticketId,
            String overrideCategory,
            String overrideTags,
            boolean previewOnly,
            String actor
    ) {
        TriageTicket ticket = triageTicketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new IllegalArgumentException("Triage ticket not found: id=" + ticketId);
        }
        DiagnosisAiService.RcaDraft generated = diagnosisAiService.generateRcaDraft(
                ticket.getTicketNo(),
                ticket.getCustomerIssue(),
                ticket.getRawLogSummary(),
                ticket.getRdBriefJson()
        );

        String finalCategory = (overrideCategory != null && !overrideCategory.isBlank())
                ? overrideCategory.trim()
                : (generated.category() != null && !generated.category().isBlank() ? generated.category() : "General");
        String finalTags = (overrideTags != null && !overrideTags.isBlank())
                ? overrideTags.trim()
                : (generated.tags() != null ? generated.tags() : "");

        DiagnosisAiService.RcaDraft finalDraft = new DiagnosisAiService.RcaDraft(
                generated.title(),
                finalCategory,
                finalTags,
                generated.contentMd()
        );

        if (previewOnly) {
            return new PromoteKbResultVO(ticketId, true, finalDraft, null);
        }

        var kbDoc = kbDocumentService.createDocument(
                finalDraft.title(),
                finalDraft.category(),
                finalDraft.tags(),
                finalDraft.contentMd(),
                ticketId,
                actor != null ? actor : "admin"
        );
        ticket.setPromotedToKb(true);
        triageTicketMapper.updateById(ticket);
        return new PromoteKbResultVO(ticketId, false, finalDraft, kbDoc);
    }

    public TicketDetailVO toDetailVO(TriageTicket ticket) {
        List<String> traceIds = readJson(ticket.getExtractedTraceIds(), new TypeReference<>() {}, List.of());
        List<TicketDetailVO.KbRef> kbRefs = readJson(ticket.getMatchedKbDocs(), new TypeReference<>() {}, List.of());
        DiagnosisAiOutput.RdBrief rdBrief = readJson(ticket.getRdBriefJson(), new TypeReference<>() {}, null);
        DiagnosisAiOutput.CustomerReply customerReply = parseStoredCustomerEmail(ticket.getCustomerEmailEn());
        String detectedLang = detectReplyLanguage(ticket.getCustomerEmailEn());
        return new TicketDetailVO(
                ticket.getId(),
                ticket.getTicketNo(),
                ticket.getCustomerIssue(),
                ticket.getRawLogSummary(),
                ticket.getPiiMaskedCount() != null ? ticket.getPiiMaskedCount() : 0,
                traceIds,
                kbRefs,
                rdBrief,
                customerReply,
                ticket.getEmailTone(),
                detectedLang,
                ticket.getFeedbackStatus(),
                Boolean.TRUE.equals(ticket.getPromotedToKb()),
                false,
                ticket.getCreatedBy(),
                ticket.getCreatedAt()
        );
    }

    private TriageTicket persistTicket(
            String customerIssue,
            LogDenoisingResult logResult,
            int piiMaskedCount,
            List<TicketDetailVO.KbRef> kbRefs,
            DiagnosisAiOutput aiOutput,
            String tone,
            String createdBy
    ) {
        TriageTicket ticket = new TriageTicket();
        ticket.setTicketNo(generateTicketNo());
        ticket.setCustomerIssue(customerIssue);
        ticket.setRawLogSummary(logResult.denoisedLog());
        ticket.setPiiMaskedCount(piiMaskedCount);
        ticket.setExtractedTraceIds(writeJson(logResult.traceIds(), "[]"));
        ticket.setMatchedKbDocs(writeJson(kbRefs, "[]"));
        ticket.setRdBriefJson(writeJson(aiOutput.rdBrief(), "{}"));
        ticket.setCustomerEmailEn(formatCustomerEmailForStorage(aiOutput.customerReply()));
        ticket.setEmailTone(tone);
        ticket.setFeedbackStatus("NONE");
        ticket.setPromotedToKb(false);
        ticket.setCreatedBy(createdBy);
        ticket.setCreatedAt(OffsetDateTime.now());
        triageTicketMapper.insert(ticket);
        return ticket;
    }

    private TicketDetailVO buildDetailVO(
            TriageTicket saved,
            List<String> traceIds,
            List<TicketDetailVO.KbRef> kbRefs,
            DiagnosisAiOutput aiOutput,
            String replyLanguage,
            boolean rateLimited
    ) {
        return new TicketDetailVO(
                saved.getId(),
                saved.getTicketNo(),
                saved.getCustomerIssue(),
                saved.getRawLogSummary(),
                saved.getPiiMaskedCount(),
                traceIds,
                kbRefs,
                aiOutput.rdBrief(),
                aiOutput.customerReply(),
                saved.getEmailTone(),
                replyLanguage,
                saved.getFeedbackStatus(),
                Boolean.TRUE.equals(saved.getPromotedToKb()),
                rateLimited,
                saved.getCreatedBy(),
                saved.getCreatedAt()
        );
    }

    private String detectReplyLanguage(String text) {
        if (text != null && text.chars().anyMatch(ch -> ch >= 0x4E00 && ch <= 0x9FFF)) {
            return "ZH";
        }
        return "EN";
    }

    private void sendStep(SseEmitter emitter, int step, String code, String status, String message) throws IOException {
        emitter.send(SseEmitter.event()
                .name("step")
                .data(new SseStepEventVO(step, code, status, message)));
    }

    private String formatMaskMessage(PiiMaskingResult res) {
        if (res.totalMaskedCount() == 0) {
            return "Scanned " + res.totalLines() + " lines, no sensitive PII detected";
        }
        String types = String.join("/", res.breakdown().keySet());
        return String.format("Masked %d sensitive items (%s)", res.totalMaskedCount(), types);
    }

    private String buildRagQuery(String customerIssue, LogDenoisingResult logResult) {
        String keyErrors = logResult.denoisedLog().lines()
                .filter(l -> l.contains("ERROR") || l.contains("WARN") || l.contains("Exception") || l.contains("NotAllowedError"))
                .limit(5)
                .collect(Collectors.joining("\n"));
        String combined = customerIssue + (keyErrors.isBlank() ? "" : "\n" + keyErrors);
        return combined.length() > 1500 ? combined.substring(0, 1500) : combined;
    }

    private List<TicketDetailVO.KbRef> deduplicateKbRefs(List<KbSearchResultVO> matchedKb) {
        return matchedKb.stream()
                .collect(Collectors.toMap(
                        KbSearchResultVO::docId,
                        kb -> new TicketDetailVO.KbRef(kb.docId(), kb.title(), kb.category(), kb.score()),
                        (a, b) -> a.score() >= b.score() ? a : b
                ))
                .values()
                .stream()
                .sorted((a, b) -> Double.compare(b.score(), a.score()))
                .toList();
    }

    private String generateTicketNo() {
        String datePart = LocalDate.now().format(TICKET_DATE_FMT);
        int rand = ThreadLocalRandom.current().nextInt(1000, 10000);
        return "TF-" + datePart + "-" + rand;
    }

    private String formatCustomerEmailForStorage(DiagnosisAiOutput.CustomerReply reply) {
        if (reply == null) {
            return "";
        }
        String subject = reply.subjectEn() != null ? reply.subjectEn() : "";
        String body = reply.emailBodyEn() != null ? reply.emailBodyEn() : "";
        return "Subject: " + subject + "\n\n" + body;
    }

    private DiagnosisAiOutput.CustomerReply parseStoredCustomerEmail(String stored) {
        if (stored == null || stored.isBlank()) {
            return new DiagnosisAiOutput.CustomerReply("", "", List.of());
        }
        if (stored.startsWith("Subject: ")) {
            int splitIdx = stored.indexOf("\n\n");
            if (splitIdx > 0) {
                String subject = stored.substring("Subject: ".length(), splitIdx).trim();
                String body = stored.substring(splitIdx + 2).trim();
                return new DiagnosisAiOutput.CustomerReply(subject, body, List.of());
            }
        }
        return new DiagnosisAiOutput.CustomerReply("Support Update", stored, List.of());
    }

    private String normalizeTone(String tone) {
        if (tone == null || tone.isBlank()) {
            return "FORMAL";
        }
        return switch (tone.trim().toUpperCase()) {
            case "APOLOGETIC", "CONCISE", "FORMAL" -> tone.trim().toUpperCase();
            default -> "FORMAL";
        };
    }

    private String writeJson(Object obj, String fallback) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return fallback;
        }
    }

    private <T> T readJson(String json, TypeReference<T> typeRef, T fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            return fallback;
        }
    }
}
