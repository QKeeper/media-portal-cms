package com.mediaportal.cms.video.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record VideoUpdateRequest(
        @Schema(example = "Behind the Scenes: Live Broadcast Engineering (Director's Cut)")
        @NotBlank
        @Size(max = 255)
        String title,

        @Schema(example = "https://cdn.mediaportal.example/videos/live-broadcast-v2.mp4")
        @NotBlank
        @Size(max = 2048)
        @Pattern(regexp = "^https?://.+")
        String url,

        @Schema(example = "2100")
        @NotNull
        @Positive
        Integer durationSeconds
) {
}
