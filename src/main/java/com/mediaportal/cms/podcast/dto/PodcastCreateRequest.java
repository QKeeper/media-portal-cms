package com.mediaportal.cms.podcast.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PodcastCreateRequest(
        @NotBlank @Size(max = 255) String title,
        @Valid List<@NotNull @Valid PodcastEpisodeRequest> episodes
) {
}
