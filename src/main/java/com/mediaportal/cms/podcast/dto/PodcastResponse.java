package com.mediaportal.cms.podcast.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record PodcastResponse(
        Long id,
        String title,
        List<PodcastEpisodeResponse> episodes,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
