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

class ArticleApiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullCrudLifecycle() throws Exception {
        Map<String, Object> createPayload = Map.of(
                "title", "Modern Streaming Architecture",
                "content", "Adaptive bitrate streaming over global CDNs.",
                "author", "Elena Rostova",
                "publishedAt", "2026-01-15T10:30:00Z"
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Modern Streaming Architecture"))
                .andExpect(jsonPath("$.content").value("Adaptive bitrate streaming over global CDNs."))
                .andExpect(jsonPath("$.author").value("Elena Rostova"))
                .andExpect(jsonPath("$.publishedAt").value("2026-01-15T10:30:00Z"))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.updatedAt", notNullValue()))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long articleId = createdJson.get("id").asLong();

        mockMvc.perform(get("/api/v1/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(articleId))
                .andExpect(jsonPath("$[0].title").value("Modern Streaming Architecture"));

        mockMvc.perform(get("/api/v1/articles/{id}", articleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(articleId))
                .andExpect(jsonPath("$.author").value("Elena Rostova"));

        Map<String, Object> updatePayload = Map.of(
                "title", "Modern Streaming Architecture (Updated)",
                "content", "Updated content with low-latency HLS details.",
                "author", "Marcus Vance",
                "publishedAt", "2026-01-20T14:00:00Z"
        );

        mockMvc.perform(put("/api/v1/articles/{id}", articleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(articleId))
                .andExpect(jsonPath("$.title").value("Modern Streaming Architecture (Updated)"))
                .andExpect(jsonPath("$.content").value("Updated content with low-latency HLS details."))
                .andExpect(jsonPath("$.author").value("Marcus Vance"))
                .andExpect(jsonPath("$.publishedAt").value("2026-01-20T14:00:00Z"));

        mockMvc.perform(delete("/api/v1/articles/{id}", articleId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/articles/{id}", articleId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message", notNullValue()))
                .andExpect(jsonPath("$.path").value("/api/v1/articles/" + articleId))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }

    @Test
    void validationErrorsReturn400WithFieldErrors() throws Exception {
        String invalidPayload = """
                {
                  "title": "   ",
                  "content": "",
                  "author": " ",
                  "publishedAt": null
                }
                """;

        mockMvc.perform(post("/api/v1/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.path").value("/api/v1/articles"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(4)))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        containsInAnyOrder("title", "content", "author", "publishedAt")));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"title\": \"Broken JSON\" "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Malformed JSON request"))
                .andExpect(jsonPath("$.path").value("/api/v1/articles"))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }

    @Test
    void missingArticleReturns404OnGetPutAndDelete() throws Exception {
        long missingId = 999999L;
        String expectedPath = "/api/v1/articles/" + missingId;

        mockMvc.perform(get("/api/v1/articles/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Article not found: " + missingId))
                .andExpect(jsonPath("$.path").value(expectedPath))
                .andExpect(jsonPath("$.fieldErrors", empty()));

        Map<String, Object> validUpdate = Map.of(
                "title", "Updated Title",
                "content", "Updated Content",
                "author", "Author",
                "publishedAt", "2026-01-16T12:00:00Z"
        );

        mockMvc.perform(put("/api/v1/articles/{id}", missingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUpdate)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Article not found: " + missingId))
                .andExpect(jsonPath("$.path").value(expectedPath))
                .andExpect(jsonPath("$.fieldErrors", empty()));

        mockMvc.perform(delete("/api/v1/articles/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Article not found: " + missingId))
                .andExpect(jsonPath("$.path").value(expectedPath))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }
}
