package com.mediaportal.cms.podcast.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PodcastUpdateRequest(
        @NotBlank @Size(max = 255) String title,
        @NotNull @Valid List<@NotNull @Valid PodcastEpisodeRequest> episodes
) {
}
