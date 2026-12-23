package com.mediaportal.cms.article.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record ArticleCreateRequest(
        @Schema(example = "Modern Media Streaming Architectures")
        @NotBlank
        @Size(max = 255)
        String title,

        @Schema(example = "An overview of adaptive bitrate streaming and CDN caching.")
        @NotBlank
        String content,

        @Schema(example = "Elena Rostova")
        @NotBlank
        @Size(max = 150)
        String author,

        @Schema(example = "2026-01-15T10:30:00Z")
        @NotNull
        OffsetDateTime publishedAt
) {
}
