package com.mediaportal.cms.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VideoApiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullCrudLifecycle() throws Exception {
        Map<String, Object> createPayload = Map.of(
                "title", "Live Broadcast Engineering",
                "url", "https://cdn.mediaportal.example/videos/live.mp4",
                "durationSeconds", 1845
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/videos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Live Broadcast Engineering"))
                .andExpect(jsonPath("$.url").value("https://cdn.mediaportal.example/videos/live.mp4"))
                .andExpect(jsonPath("$.durationSeconds").value(1845))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.updatedAt", notNullValue()))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long videoId = createdJson.get("id").asLong();

        mockMvc.perform(get("/api/v1/videos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(videoId))
                .andExpect(jsonPath("$[0].title").value("Live Broadcast Engineering"));

        mockMvc.perform(get("/api/v1/videos/{id}", videoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(videoId))
                .andExpect(jsonPath("$.durationSeconds").value(1845));

        Map<String, Object> updatePayload = Map.of(
                "title", "Live Broadcast Engineering (Director's Cut)",
                "url", "http://cdn.mediaportal.example/videos/live-v2.mp4",
                "durationSeconds", 2100
        );

        mockMvc.perform(put("/api/v1/videos/{id}", videoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(videoId))
                .andExpect(jsonPath("$.title").value("Live Broadcast Engineering (Director's Cut)"))
                .andExpect(jsonPath("$.url").value("http://cdn.mediaportal.example/videos/live-v2.mp4"))
                .andExpect(jsonPath("$.durationSeconds").value(2100));

        mockMvc.perform(delete("/api/v1/videos/{id}", videoId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/videos/{id}", videoId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/v1/videos/" + videoId))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }

    @Test
    void validationErrorsReturn400WithFieldErrors() throws Exception {
        Map<String, Object> invalidPayload = Map.of(
                "title", "  ",
                "url", "ftp://cdn.mediaportal.example/videos/invalid.mp4",
                "durationSeconds", 0
        );

        mockMvc.perform(post("/api/v1/videos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidPayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.path").value("/api/v1/videos"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        containsInAnyOrder("title", "url", "durationSeconds")));

        Map<String, Object> negativeDurationPayload = Map.of(
                "title", "Valid Title",
                "url", "https://cdn.mediaportal.example/videos/ok.mp4",
                "durationSeconds", -5
        );

        mockMvc.perform(post("/api/v1/videos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negativeDurationPayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("durationSeconds"));
    }

    @Test
    void missingVideoReturns404OnGetPutAndDelete() throws Exception {
        long missingId = 888888L;
        String expectedPath = "/api/v1/videos/" + missingId;

        mockMvc.perform(get("/api/v1/videos/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Video not found: " + missingId))
                .andExpect(jsonPath("$.path").value(expectedPath))
                .andExpect(jsonPath("$.fieldErrors", empty()));

        Map<String, Object> validUpdate = Map.of(
                "title", "Updated Video",
                "url", "https://cdn.mediaportal.example/videos/updated.mp4",
                "durationSeconds", 600
        );

        mockMvc.perform(put("/api/v1/videos/{id}", missingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUpdate)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value(expectedPath));

        mockMvc.perform(delete("/api/v1/videos/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value(expectedPath));
    }
}
