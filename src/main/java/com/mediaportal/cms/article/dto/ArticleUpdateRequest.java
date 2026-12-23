package com.mediaportal.cms.article.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record ArticleUpdateRequest(
        @Schema(example = "Modern Media Streaming Architectures (Updated)")
        @NotBlank
        @Size(max = 255)
        String title,

        @Schema(example = "Updated overview covering low-latency HLS and edge caching.")
        @NotBlank
        String content,

        @Schema(example = "Elena Rostova")
        @NotBlank
        @Size(max = 150)
        String author,

        @Schema(example = "2026-01-16T12:00:00Z")
        @NotNull
        OffsetDateTime publishedAt
) {
}
