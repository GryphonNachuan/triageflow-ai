package com.triageflow.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KbDocumentRequest(
        @NotBlank(message = "title is required")
        @Size(max = 255, message = "title must be at most 255 characters")
        String title,

        @NotBlank(message = "category is required")
        @Size(max = 64, message = "category must be at most 64 characters")
        String category,

        @Size(max = 255, message = "tags must be at most 255 characters")
        String tags,

        @NotBlank(message = "contentMd is required")
        String contentMd
) {
}
