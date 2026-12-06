package com.triageflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.triageflow.common.ApiResponse;
import com.triageflow.model.dto.KbDocumentRequest;
import com.triageflow.model.entity.KbDocument;
import com.triageflow.model.vo.KbSearchResultVO;
import com.triageflow.service.KbDocumentService;
import com.triageflow.service.KbSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/v1/kb")
@RequiredArgsConstructor
public class KbController {

    private static final Pattern H1_PATTERN = Pattern.compile("(?m)^#\\s+(.+)$");

    private final KbDocumentService kbDocumentService;
    private final KbSearchService kbSearchService;

    @GetMapping("/documents")
    public ApiResponse<Page<KbDocument>> listDocuments(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.ok(kbDocumentService.listDocuments(category, keyword, page, size));
    }

    @GetMapping("/documents/{id}")
    public ApiResponse<KbDocument> getDocument(@PathVariable Long id) {
        return ApiResponse.ok(kbDocumentService.getDocument(id));
    }

    @PostMapping("/documents")
    public ApiResponse<KbDocument> createDocument(@Valid @RequestBody KbDocumentRequest request) {
        KbDocument created = kbDocumentService.createDocument(
                request.title(),
                request.category(),
                request.tags(),
                request.contentMd(),
                null,
                "admin"
        );
        return ApiResponse.ok(created);
    }

    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<KbDocument> uploadMarkdown(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(defaultValue = "General") String category,
            @RequestParam(required = false) String tags
    ) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded Markdown file must not be empty");
        }
        String contentMd = new String(file.getBytes(), StandardCharsets.UTF_8);
        String resolvedTitle = resolveTitle(title, contentMd, file.getOriginalFilename());
        KbDocument created = kbDocumentService.createDocument(
                resolvedTitle,
                category,
                tags,
                contentMd,
                null,
                "admin"
        );
        return ApiResponse.ok(created);
    }

    @PutMapping("/documents/{id}")
    public ApiResponse<KbDocument> updateDocument(
            @PathVariable Long id,
            @Valid @RequestBody KbDocumentRequest request
    ) {
        return ApiResponse.ok(kbDocumentService.updateDocument(id, request));
    }

    @PostMapping("/documents/{id}/reindex")
    public ApiResponse<KbDocument> reindexDocument(@PathVariable Long id) {
        return ApiResponse.ok(kbDocumentService.reindexDocument(id));
    }

    @DeleteMapping("/documents/{id}")
    public ApiResponse<Void> deleteDocument(@PathVariable Long id) {
        kbDocumentService.deleteDocument(id);
        return ApiResponse.ok("deleted", null);
    }

    @GetMapping("/search")
    public ApiResponse<List<KbSearchResultVO>> search(
            @RequestParam String query,
            @RequestParam(defaultValue = "3") int topK,
            @RequestParam(defaultValue = "0.55") double threshold
    ) {
        return ApiResponse.ok(kbSearchService.search(query, topK, threshold));
    }

    private String resolveTitle(String explicitTitle, String contentMd, String filename) {
        if (explicitTitle != null && !explicitTitle.isBlank()) {
            return explicitTitle.trim();
        }
        Matcher matcher = H1_PATTERN.matcher(contentMd);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        if (filename != null && !filename.isBlank()) {
            return filename.replaceFirst("\\.[^.]+$", "");
        }
        return "Untitled Knowledge Article";
    }
}
