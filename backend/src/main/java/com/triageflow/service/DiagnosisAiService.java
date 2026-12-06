package com.triageflow.service;

import com.triageflow.model.ai.DiagnosisAiOutput;
import com.triageflow.model.vo.KbSearchResultVO;
import com.triageflow.pipeline.LogDenoisingService.LogDenoisingResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DiagnosisAiService {

    private final ChatClient chatClient;
    private final String systemPrompt;

    public record RcaDraft(
            String title,
            String category,
            String tags,
            String contentMd
    ) {}

    public DiagnosisAiService(
            ChatClient chatClient,
            @Value("classpath:prompts/triage-system.st") Resource systemPromptResource
    ) throws IOException {
        this.chatClient = chatClient;
        this.systemPrompt = systemPromptResource.getContentAsString(StandardCharsets.UTF_8);
    }

    public DiagnosisAiOutput diagnose(
            String customerIssue,
            LogDenoisingResult logResult,
            List<KbSearchResultVO> matchedKb,
            String tone,
            String replyLanguage
    ) {
        String normalizedTone = normalizeTone(tone);
        String normalizedLang = normalizeLanguage(replyLanguage);
        String userPrompt = buildUserPrompt(customerIssue, logResult, matchedKb, normalizedTone, normalizedLang);

        // Attempt 1: Structured JSON output via Spring AI .entity()
        try {
            DiagnosisAiOutput output = chatClient.prompt()
                    .system(systemPrompt)
                    .user(userPrompt)
                    .call()
                    .entity(DiagnosisAiOutput.class);
            if (output != null && output.rdBrief() != null && output.customerReply() != null) {
                return output;
            }
        } catch (Exception firstEx) {
            log.warn("First structured LLM call failed, retrying once: {}", firstEx.getMessage());
        }

        // Attempt 2: Retry once with explicit strict JSON reminder
        try {
            DiagnosisAiOutput retryOutput = chatClient.prompt()
                    .system(systemPrompt + "\nReturn ONLY valid JSON matching the exact requested schema without markdown fences.")
                    .user(userPrompt)
                    .call()
                    .entity(DiagnosisAiOutput.class);
            if (retryOutput != null && retryOutput.rdBrief() != null && retryOutput.customerReply() != null) {
                return retryOutput;
            }
        } catch (Exception retryEx) {
            log.error("Second structured LLM call failed, falling back to plain-text wrap: {}", retryEx.getMessage());
        }

        // Final graceful degradation: plain text call wrapped into valid DTO
        return fallbackPlainText(userPrompt, matchedKb, normalizedLang);
    }

    public DiagnosisAiOutput buildRateLimitedFallback(
            String customerIssue,
            LogDenoisingResult logResult,
            List<KbSearchResultVO> matchedKb,
            String rateLimitReason,
            String replyLanguage
    ) {
        boolean isZh = "ZH".equals(normalizeLanguage(replyLanguage));
        List<String> kbTitles = matchedKb.stream().map(KbSearchResultVO::title).distinct().toList();
        String topKbHint = matchedKb.isEmpty()
                ? "未命中内部知识库文档，请研发结合脱敏日志进一步排查。"
                : "已命中相关知识库：" + String.join("；", kbTitles) + "。建议优先按知识库中的排查步骤处理。";

        DiagnosisAiOutput.RdBrief rdBrief = new DiagnosisAiOutput.RdBrief(
                "【限流降级模式】" + rateLimitReason,
                "客户反馈：" + truncate(customerIssue, 200) + "\n" + topKbHint,
                "P2",
                matchedKb.isEmpty() ? 45 : 70,
                extractKeyLines(logResult.denoisedLog()),
                List.of("grep -iE 'ERROR|WARN|504|401' /var/log/app/application.log | tail -n 30"),
                kbTitles
        );

        DiagnosisAiOutput.CustomerReply reply = isZh
                ? new DiagnosisAiOutput.CustomerReply(
                        "关于您反馈问题的处理进展更新",
                        "您好，\n\n感谢您反馈并提供了相关日志信息。我们的技术支持团队已收到您的工单，并正在结合系统诊断结果展开排查。\n\n为帮助我们更快定位问题，烦请补充问题发生时的具体时间点及请求 Request-ID（如有）。有进一步进展我们将第一时间向您同步。\n\n祝好，\n技术支持团队",
                        List.of("问题发生的具体时间点", "相关 Request-ID 或浏览器控制台报错截图")
                )
                : new DiagnosisAiOutput.CustomerReply(
                        "Update on Your Support Request — Initial Triage in Progress",
                        "Hi there,\n\nThank you for reaching out and sharing the details of the issue. "
                                + "Our support engineering team has received your report and initiated an investigation based on our diagnostics.\n\n"
                                + "To help us resolve this as quickly as possible, could you please confirm the exact UTC timestamp and any Request-ID observed?\n\n"
                                + "Best regards,\nTechnical Support Team",
                        List.of("Exact UTC timestamp when the issue occurred", "Request-ID or browser console error details")
                );

        return new DiagnosisAiOutput(rdBrief, reply);
    }

    public DiagnosisAiOutput.CustomerReply regenerateCustomerReply(
            String customerIssue,
            String rdBriefJson,
            String currentEmail,
            String newTone,
            String replyLanguage
    ) {
        String normalizedTone = normalizeTone(newTone);
        String normalizedLang = normalizeLanguage(replyLanguage);
        boolean isZh = "ZH".equals(normalizedLang);
        String langInstruction = isZh
                ? "Write the ENTIRE response (`subjectEn`, `emailBodyEn`, `infoNeededFromCustomerEn`) in polite, natural, professional Simplified Chinese."
                : "Write the ENTIRE response (`subjectEn`, `emailBodyEn`, `infoNeededFromCustomerEn`) in natural, idiomatic, polite English (no Chinglish).";

        String prompt = """
                Rewrite the customer support email below in the requested tone (%s) and language (%s).
                Rules:
                - %s
                - Preserve all factual technical details and Request-IDs; do NOT invent new facts.
                - Tone definitions:
                  * FORMAL: Professional, structured, reassuring enterprise support tone.
                  * APOLOGETIC: Empathetic, sincerely apologetic for the disruption, proactive with mitigation steps.
                  * CONCISE: Brief, direct, bullet-pointed, action-oriented for busy engineering stakeholders.

                Customer Issue:
                %s

                Internal R&D Brief Context (JSON):
                %s

                Current Email Draft:
                %s
                """.formatted(normalizedTone, normalizedLang, langInstruction, customerIssue, rdBriefJson, currentEmail);

        try {
            DiagnosisAiOutput.CustomerReply reply = chatClient.prompt()
                    .system("You are a Staff TSE writing customer-facing support emails. Return valid JSON matching the schema.")
                    .user(prompt)
                    .call()
                    .entity(DiagnosisAiOutput.CustomerReply.class);
            if (reply != null && reply.emailBodyEn() != null && !reply.emailBodyEn().isBlank()) {
                return reply;
            }
        } catch (Exception ex) {
            log.warn("Structured tone regeneration failed, falling back to plain text: {}", ex.getMessage());
        }

        String text = chatClient.prompt()
                .system("Rewrite the email in a " + normalizedTone + " tone in " + (isZh ? "Simplified Chinese" : "natural English") + ". Return only the email body.")
                .user(prompt)
                .call()
                .content();
        return new DiagnosisAiOutput.CustomerReply(
                isZh ? "关于您支持工单的回复更新（" + normalizedTone + "）" : "Update on Your Support Request (" + normalizedTone + ")",
                text != null ? text.trim() : currentEmail,
                List.of()
        );
    }

    public RcaDraft generateRcaDraft(
            String ticketNo,
            String customerIssue,
            String sanitizedLogSummary,
            String rdBriefJson
    ) {
        String prompt = """
                Convert this resolved support ticket into a clean, reusable English Root Cause Analysis (RCA) Markdown article for an internal engineering knowledge base.
                Rules:
                - `title`: Concise English RCA title (e.g., "RCA: Webhook HMAC-SHA256 Signature Verification Failure").
                - `category`: Single short category word (e.g., Nginx, Webhook, Database, Mobile, Auth, General).
                - `tags`: Comma-separated lowercase keywords (3-6 tags).
                - `contentMd`: Well-structured English Markdown with headings:
                  # <Title>
                  ## Symptoms
                  ## Root Cause
                  ## Diagnostic Commands
                  ## Resolution & Remediation
                  ## Customer Communication Guidance
                - NEVER include raw PII; only use the sanitized details provided.

                Ticket No: %s
                Customer Issue:
                %s

                Sanitized Log Summary:
                %s

                R&D Brief (JSON):
                %s
                """.formatted(ticketNo, customerIssue, sanitizedLogSummary, rdBriefJson);

        try {
            RcaDraft draft = chatClient.prompt()
                    .system("You are a Staff Site Reliability Engineer authoring standardized English RCA Markdown articles. Return valid JSON matching the schema.")
                    .user(prompt)
                    .call()
                    .entity(RcaDraft.class);
            if (draft != null && draft.contentMd() != null && !draft.contentMd().isBlank()) {
                return draft;
            }
        } catch (Exception ex) {
            log.warn("Structured RCA generation failed, using template fallback: {}", ex.getMessage());
        }

        String fallbackMd = """
                # RCA: Ticket %s

                ## Symptoms
                %s

                ## Sanitized Log Evidence
                ```text
                %s
                ```

                ## R&D Analysis
                ```json
                %s
                ```
                """.formatted(ticketNo, customerIssue, sanitizedLogSummary, rdBriefJson);
        return new RcaDraft("RCA: " + ticketNo, "General", "rca,triage", fallbackMd);
    }

    private DiagnosisAiOutput fallbackPlainText(String userPrompt, List<KbSearchResultVO> matchedKb, String replyLanguage) {
        boolean isZh = "ZH".equals(normalizeLanguage(replyLanguage));
        String rawText;
        try {
            rawText = chatClient.prompt()
                    .system("Provide a concise technical triage summary for the issue.")
                    .user(userPrompt)
                    .call()
                    .content();
        } catch (Exception e) {
            rawText = "AI service temporarily unavailable: " + e.getMessage();
        }
        List<String> kbTitles = matchedKb.stream().map(KbSearchResultVO::title).distinct().toList();
        return new DiagnosisAiOutput(
                new DiagnosisAiOutput.RdBrief(
                        "结构化解析降级（纯文本兜底）",
                        rawText != null ? rawText : "No AI response",
                        "P2",
                        50,
                        List.of(),
                        List.of(),
                        kbTitles
                ),
                isZh
                        ? new DiagnosisAiOutput.CustomerReply(
                                "关于您支持工单的跟进更新",
                                "您好，\n\n感谢您联系我们。我们的工程团队正在核查您提供的日志信息，将在确认后第一时间为您同步详细排查结论。\n\n祝好，\n技术支持团队",
                                List.of("问题发生的大致时间", "受影响的接口或终端环境")
                        )
                        : new DiagnosisAiOutput.CustomerReply(
                                "Update on Your Support Request",
                                "Hi there,\n\nThank you for contacting us. Our engineering team is actively reviewing the logs you provided and will follow up shortly with a detailed update.\n\nBest regards,\nTechnical Support Team",
                                List.of("Approximate UTC timestamp", "Affected endpoint or user environment")
                        )
        );
    }

    private String buildUserPrompt(
            String customerIssue,
            LogDenoisingResult logResult,
            List<KbSearchResultVO> matchedKb,
            String tone,
            String replyLanguage
    ) {
        String kbSection = matchedKb.isEmpty()
                ? "None matched above similarity threshold."
                : matchedKb.stream()
                .map(kb -> String.format("- [%s] %s (similarity=%.2f):\n%s",
                        kb.category(), kb.title(), kb.score(), kb.snippet()))
                .collect(Collectors.joining("\n\n"));

        return """
                === REQUESTED EMAIL TONE ===
                %s

                === REQUESTED REPLY LANGUAGE ===
                %s (%s)

                === CUSTOMER ISSUE DESCRIPTION ===
                %s

                === EXTRACTED LOG METADATA ===
                - Trace / Request IDs: %s
                - HTTP Status Codes: %s
                - Error Time Window: %s
                - Log Compression: %d original lines -> %d core lines

                === SANITIZED & DENOISED LOGS ===
                %s

                === MATCHED INTERNAL KNOWLEDGE BASE (RAG) ===
                %s
                """.formatted(
                tone,
                replyLanguage,
                "ZH".equals(replyLanguage) ? "Simplified Chinese" : "English",
                customerIssue,
                logResult.traceIds().isEmpty() ? "None" : String.join(", ", logResult.traceIds()),
                logResult.httpStatuses().isEmpty() ? "None" : String.join(", ", logResult.httpStatuses()),
                logResult.timeWindow().isEmpty() ? "Not detected" : logResult.timeWindow(),
                logResult.originalLineCount(),
                logResult.retainedLineCount(),
                logResult.denoisedLog().isBlank() ? "(No logs provided)" : logResult.denoisedLog(),
                kbSection
        );
    }

    public String normalizeLanguage(String lang) {
        if (lang == null || lang.isBlank()) {
            return "EN";
        }
        String upper = lang.trim().toUpperCase();
        if (upper.startsWith("ZH") || upper.equals("CN")) {
            return "ZH";
        }
        return "EN";
    }

    private List<String> extractKeyLines(String denoisedLog) {
        if (denoisedLog == null || denoisedLog.isBlank()) {
            return List.of();
        }
        return denoisedLog.lines()
                .filter(l -> l.contains("ERROR") || l.contains("WARN") || l.contains("Exception") || l.contains("NotAllowedError"))
                .limit(5)
                .toList();
    }

    private String normalizeTone(String tone) {
        if (tone == null || tone.isBlank()) {
            return "FORMAL";
        }
        String upper = tone.trim().toUpperCase();
        return switch (upper) {
            case "APOLOGETIC", "CONCISE", "FORMAL" -> upper;
            default -> "FORMAL";
        };
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
