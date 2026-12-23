package com.mediaportal.cms.video.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record VideoCreateRequest(
        @Schema(example = "Behind the Scenes: Live Broadcast Engineering")
        @NotBlank
        @Size(max = 255)
        String title,

        @Schema(example = "https://cdn.mediaportal.example/videos/live-broadcast.mp4")
        @NotBlank
        @Size(max = 2048)
        @Pattern(regexp = "^https?://.+")
        String url,

        @Schema(example = "1845")
        @NotNull
        @Positive
        Integer durationSeconds
) {
}
