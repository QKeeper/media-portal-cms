package com.mediaportal.cms.podcast.dto;

import java.time.OffsetDateTime;

public record PodcastEpisodeResponse(
        Long id,
        Integer episodeNumber,
        String title,
        String audioUrl,
        Integer durationSeconds,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
