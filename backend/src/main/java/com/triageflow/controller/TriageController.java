package com.triageflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.triageflow.common.ApiResponse;
import com.triageflow.model.entity.TriageTicket;
import com.triageflow.model.vo.TicketDetailVO;
import com.triageflow.model.vo.TriagePresetVO;
import com.triageflow.service.TriagePresetService;
import com.triageflow.service.TriageService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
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
            @RequestParam(value = "presetKey", required = false) String presetKey,
            HttpServletRequest request
    ) throws IOException {
        if (customerIssue == null || customerIssue.isBlank()) {
            throw new IllegalArgumentException("customerIssue is required");
        }
        String combinedLog = combineLogs(logText, logFile);
        String clientIp = extractClientIp(request);
        return triageService.startAnalyzeSse(customerIssue.trim(), combinedLog, tone, clientIp, "guest");
    }

    @GetMapping("/tickets")
    public ApiResponse<Page<TriageTicket>> listTickets(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.ok(triageService.listTickets(page, size));
    }

    @GetMapping("/tickets/{id}")
    public ApiResponse<TicketDetailVO> getTicket(@PathVariable Long id) {
        return ApiResponse.ok(triageService.getTicketDetail(id));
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
