package com.mediaportal.cms.article.dto;

import java.time.OffsetDateTime;

public record ArticleResponse(
        Long id,
        String title,
        String content,
        String author,
        OffsetDateTime publishedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
