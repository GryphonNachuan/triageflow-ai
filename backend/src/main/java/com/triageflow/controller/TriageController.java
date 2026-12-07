package com.triageflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.triageflow.common.ApiResponse;
import com.triageflow.model.entity.TriageTicket;
import com.triageflow.model.vo.TicketDetailVO;
import com.triageflow.model.vo.TriagePresetVO;
import com.triageflow.service.TriagePresetService;
import com.triageflow.service.TriageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/triage")
@RequiredArgsConstructor
public class TriageController {

    private static final long MAX_LOG_FILE_BYTES = 5L * 1024 * 1024;

    private final TriagePresetService triagePresetService;
    private final TriageService triageService;

    public record RegenerateEmailRequest(
            @NotBlank(message = "tone is required") String tone,
            String language
    ) {}

    public record FeedbackRequest(@NotBlank(message = "status is required") String status) {}

    public record PromoteKbRequest(
            String title,
            String category,
            String tags,
            String contentMd,
            Boolean previewOnly
    ) {}

    @GetMapping("/presets")
    public ApiResponse<List<TriagePresetVO>> presets() {
        return ApiResponse.ok(triagePresetService.getPresets());
    }

    @PostMapping(
            value = "/analyze",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public SseEmitter analyze(
            @RequestParam("customerIssue") String customerIssue,
            @RequestParam(value = "logText", required = false) String logText,
            @RequestPart(value = "logFile", required = false) MultipartFile logFile,
            @RequestParam(value = "tone", defaultValue = "FORMAL") String tone,
            @RequestParam(value = "replyLanguage", defaultValue = "EN") String replyLanguage,
            @RequestParam(value = "uiLocale", defaultValue = "en-US") String uiLocale,
            @RequestParam(value = "presetKey", required = false) String presetKey,
            HttpServletRequest request,
            Authentication authentication
    ) throws IOException {
        if (customerIssue == null || customerIssue.isBlank()) {
            throw new IllegalArgumentException("customerIssue is required");
        }
        String combinedLog = combineLogs(logText, logFile);
        String clientIp = extractClientIp(request);
        String actor = resolveActor(authentication);
        return triageService.startAnalyzeSse(customerIssue.trim(), combinedLog, tone, replyLanguage, uiLocale, clientIp, actor);
    }

    @GetMapping("/tickets")
    public ApiResponse<Page<TriageTicket>> listTickets(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String feedbackStatus
    ) {
        return ApiResponse.ok(triageService.listTickets(page, size, keyword, feedbackStatus));
    }

    @GetMapping("/tickets/{id}")
    public ApiResponse<TicketDetailVO> getTicket(@PathVariable Long id) {
        return ApiResponse.ok(triageService.getTicketDetail(id));
    }

    @PostMapping("/tickets/{id}/regenerate-email")
    public ApiResponse<TicketDetailVO> regenerateEmail(
            @PathVariable Long id,
            @Valid @RequestBody RegenerateEmailRequest request
    ) {
        return ApiResponse.ok(triageService.regenerateEmail(id, request.tone(), request.language()));
    }

    @PostMapping("/tickets/{id}/feedback")
    public ApiResponse<TicketDetailVO> submitFeedback(
            @PathVariable Long id,
            @Valid @RequestBody FeedbackRequest request
    ) {
        return ApiResponse.ok(triageService.submitFeedback(id, request.status()));
    }

    @PostMapping("/tickets/{id}/promote-kb")
    public ApiResponse<TriageService.PromoteKbResultVO> promoteToKb(
            @PathVariable Long id,
            @RequestBody(required = false) PromoteKbRequest request,
            Authentication authentication
    ) {
        String title = request != null ? request.title() : null;
        String category = request != null ? request.category() : null;
        String tags = request != null ? request.tags() : null;
        String contentMd = request != null ? request.contentMd() : null;
        boolean previewOnly = request != null && Boolean.TRUE.equals(request.previewOnly());
        return ApiResponse.ok(triageService.promoteToKb(
                id, title, category, tags, contentMd, previewOnly, resolveActor(authentication)));
    }

    private String resolveActor(Authentication auth) {
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "guest";
    }

    private String combineLogs(String logText, MultipartFile logFile) throws IOException {
        StringBuilder sb = new StringBuilder();
        if (logText != null && !logText.isBlank()) {
            sb.append(logText);
        }
        if (logFile != null && !logFile.isEmpty()) {
            if (logFile.getSize() > MAX_LOG_FILE_BYTES) {
                throw new IllegalArgumentException("Log file exceeds 5MB limit");
            }
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            sb.append(new String(logFile.getBytes(), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
