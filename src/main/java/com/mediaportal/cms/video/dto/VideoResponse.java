package com.mediaportal.cms.video.dto;

import java.time.OffsetDateTime;

public record VideoResponse(
        Long id,
        String title,
        String url,
        Integer durationSeconds,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
