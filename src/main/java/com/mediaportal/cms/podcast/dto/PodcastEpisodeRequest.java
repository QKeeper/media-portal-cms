package com.mediaportal.cms.podcast.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PodcastEpisodeRequest(
        @NotNull @Positive Integer episodeNumber,
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 2048) @Pattern(regexp = "^https?://.+") String audioUrl,
        @NotNull @Positive Integer durationSeconds
) {
}
