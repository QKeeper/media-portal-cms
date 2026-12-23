package com.mediaportal.cms.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PodcastApiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullCrudLifecycleWithEpisodeReplacementReusingEpisodeNumber() throws Exception {
        Map<String, Object> createPayload = Map.of(
                "title", "Systems Engineering Weekly",
                "episodes", List.of(
                        Map.of(
                                "episodeNumber", 2,
                                "title", "Distributed Caching",
                                "audioUrl", "https://cdn.mediaportal.example/podcasts/ep2.mp3",
                                "durationSeconds", 2400
                        ),
                        Map.of(
                                "episodeNumber", 1,
                                "title", "Pilot Episode",
                                "audioUrl", "https://cdn.mediaportal.example/podcasts/ep1.mp3",
                                "durationSeconds", 1800
                        )
                )
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/podcasts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Systems Engineering Weekly"))
                .andExpect(jsonPath("$.episodes", hasSize(2)))
                .andExpect(jsonPath("$.episodes[0].episodeNumber").value(1))
                .andExpect(jsonPath("$.episodes[0].title").value("Pilot Episode"))
                .andExpect(jsonPath("$.episodes[1].episodeNumber").value(2))
                .andExpect(jsonPath("$.episodes[1].title").value("Distributed Caching"))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long podcastId = createdJson.get("id").asLong();

        mockMvc.perform(get("/api/v1/podcasts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(podcastId))
                .andExpect(jsonPath("$[0].episodes", hasSize(2)));

        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(podcastId))
                .andExpect(jsonPath("$.episodes", hasSize(2)))
                .andExpect(jsonPath("$.episodes[0].episodeNumber").value(1));

        // Заменяем эпизоды с повторным использованием episodeNumber=1, чтобы проверить отсутствие конфликта уникального ограничения после flush Hibernate
        Map<String, Object> updatePayload = Map.of(
                "title", "Systems Engineering Weekly (Season 2)",
                "episodes", List.of(
                        Map.of(
                                "episodeNumber", 1,
                                "title", "Pilot Episode Remastered",
                                "audioUrl", "https://cdn.mediaportal.example/podcasts/ep1-remastered.mp3",
                                "durationSeconds", 1950
                        ),
                        Map.of(
                                "episodeNumber", 3,
                                "title", "PostgreSQL Indexing Deep Dive",
                                "audioUrl", "https://cdn.mediaportal.example/podcasts/ep3.mp3",
                                "durationSeconds", 3100
                        )
                )
        );

        mockMvc.perform(put("/api/v1/podcasts/{id}", podcastId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(podcastId))
                .andExpect(jsonPath("$.title").value("Systems Engineering Weekly (Season 2)"))
                .andExpect(jsonPath("$.episodes", hasSize(2)))
                .andExpect(jsonPath("$.episodes[0].id").isNumber())
                .andExpect(jsonPath("$.episodes[0].episodeNumber").value(1))
                .andExpect(jsonPath("$.episodes[0].title").value("Pilot Episode Remastered"))
                .andExpect(jsonPath("$.episodes[1].id").isNumber())
                .andExpect(jsonPath("$.episodes[1].episodeNumber").value(3))
                .andExpect(jsonPath("$.episodes[1].title").value("PostgreSQL Indexing Deep Dive"));

        // Проверяем сохранённое состояние после коммита транзакции
        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes", hasSize(2)))
                .andExpect(jsonPath("$.episodes[0].id").isNumber())
                .andExpect(jsonPath("$.episodes[0].episodeNumber").value(1))
                .andExpect(jsonPath("$.episodes[0].title").value("Pilot Episode Remastered"))
                .andExpect(jsonPath("$.episodes[1].id").isNumber())
                .andExpect(jsonPath("$.episodes[1].episodeNumber").value(3));

        mockMvc.perform(delete("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/v1/podcasts/" + podcastId));
    }

    @Test
    void episodeSubEndpointsAddUpdateAndDelete() throws Exception {
        long podcastId = createPodcast("Backend Stories", List.of());

        Map<String, Object> addEpisodePayload = Map.of(
                "episodeNumber", 1,
                "title", "Episode One",
                "audioUrl", "https://cdn.mediaportal.example/audio/1.mp3",
                "durationSeconds", 1500
        );

        MvcResult addResult = mockMvc.perform(post("/api/v1/podcasts/{id}/episodes", podcastId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addEpisodePayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.episodeNumber").value(1))
                .andExpect(jsonPath("$.title").value("Episode One"))
                .andExpect(jsonPath("$.audioUrl").value("https://cdn.mediaportal.example/audio/1.mp3"))
                .andExpect(jsonPath("$.durationSeconds").value(1500))
                .andReturn();

        long episodeId = objectMapper.readTree(addResult.getResponse().getContentAsString()).get("id").asLong();

        Map<String, Object> updateEpisodePayload = Map.of(
                "episodeNumber", 2,
                "title", "Episode One Renamed",
                "audioUrl", "https://cdn.mediaportal.example/audio/1-v2.mp3",
                "durationSeconds", 1650
        );

        mockMvc.perform(put("/api/v1/podcasts/{id}/episodes/{epId}", podcastId, episodeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateEpisodePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(episodeId))
                .andExpect(jsonPath("$.episodeNumber").value(2))
                .andExpect(jsonPath("$.title").value("Episode One Renamed"))
                .andExpect(jsonPath("$.durationSeconds").value(1650));

        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes", hasSize(1)))
                .andExpect(jsonPath("$.episodes[0].id").value(episodeId))
                .andExpect(jsonPath("$.episodes[0].episodeNumber").value(2));

        mockMvc.perform(delete("/api/v1/podcasts/{id}/episodes/{epId}", podcastId, episodeId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes", empty()));
    }

    @Test
    void duplicateEpisodeNumbersReturn409Conflict() throws Exception {
        // 1. Дубликат episodeNumber при создании подкаста
        Map<String, Object> duplicateOnCreate = Map.of(
                "title", "Duplicate Create Podcast",
                "episodes", List.of(
                        Map.of(
                                "episodeNumber", 1,
                                "title", "Ep 1A",
                                "audioUrl", "https://cdn.mediaportal.example/a.mp3",
                                "durationSeconds", 600
                        ),
                        Map.of(
                                "episodeNumber", 1,
                                "title", "Ep 1B",
                                "audioUrl", "https://cdn.mediaportal.example/b.mp3",
                                "durationSeconds", 700
                        )
                )
        );

        mockMvc.perform(post("/api/v1/podcasts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateOnCreate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/api/v1/podcasts"))
                .andExpect(jsonPath("$.fieldErrors", empty()));

        // Создаём валидный подкаст с эпизодами 1 и 2
        long podcastId = createPodcast("Conflict Test Podcast", List.of(
                Map.of(
                        "episodeNumber", 1,
                        "title", "Ep 1",
                        "audioUrl", "https://cdn.mediaportal.example/1.mp3",
                        "durationSeconds", 600
                ),
                Map.of(
                        "episodeNumber", 2,
                        "title", "Ep 2",
                        "audioUrl", "https://cdn.mediaportal.example/2.mp3",
                        "durationSeconds", 700
                )
        ));

        // 2. Дубликат episodeNumber при обновлении подкаста
        Map<String, Object> duplicateOnUpdate = Map.of(
                "title", "Conflict Test Podcast Updated",
                "episodes", List.of(
                        Map.of(
                                "episodeNumber", 5,
                                "title", "Ep 5A",
                                "audioUrl", "https://cdn.mediaportal.example/5a.mp3",
                                "durationSeconds", 600
                        ),
                        Map.of(
                                "episodeNumber", 5,
                                "title", "Ep 5B",
                                "audioUrl", "https://cdn.mediaportal.example/5b.mp3",
                                "durationSeconds", 700
                        )
                )
        );

        mockMvc.perform(put("/api/v1/podcasts/{id}", podcastId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateOnUpdate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/api/v1/podcasts/" + podcastId));

        // 3. Дубликат episodeNumber при добавлении эпизода
        Map<String, Object> duplicateAddEpisode = Map.of(
                "episodeNumber", 1,
                "title", "Conflicting Ep 1",
                "audioUrl", "https://cdn.mediaportal.example/1-dup.mp3",
                "durationSeconds", 900
        );

        mockMvc.perform(post("/api/v1/podcasts/{id}/episodes", podcastId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateAddEpisode)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/api/v1/podcasts/" + podcastId + "/episodes"));

        // 4. Дубликат episodeNumber при обновлении эпизода (меняем номер 2-го эпизода на 1)
        MvcResult getResult = mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode podcastJson = objectMapper.readTree(getResult.getResponse().getContentAsString());
        long episode2Id = podcastJson.get("episodes").get(1).get("id").asLong();

        Map<String, Object> duplicateUpdateEpisode = Map.of(
                "episodeNumber", 1,
                "title", "Trying to steal Ep 1",
                "audioUrl", "https://cdn.mediaportal.example/2-steal.mp3",
                "durationSeconds", 800
        );

        mockMvc.perform(put("/api/v1/podcasts/{id}/episodes/{epId}", podcastId, episode2Id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateUpdateEpisode)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/api/v1/podcasts/" + podcastId + "/episodes/" + episode2Id));
    }

    @Test
    void validationErrorsAndNotFoundCases() throws Exception {
        Map<String, Object> invalidPodcast = Map.of(
                "title", " ",
                "episodes", List.of(
                        Map.of(
                                "episodeNumber", 0,
                                "title", "",
                                "audioUrl", "not-a-url",
                                "durationSeconds", -10
                        )
                )
        );

        mockMvc.perform(post("/api/v1/podcasts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidPodcast)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(5)));

        long missingPodcastId = 777777L;
        long missingEpisodeId = 666666L;

        mockMvc.perform(get("/api/v1/podcasts/{id}", missingPodcastId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/v1/podcasts/" + missingPodcastId));

        Map<String, Object> validEpisode = Map.of(
                "episodeNumber", 1,
                "title", "Episode",
                "audioUrl", "https://cdn.mediaportal.example/ep.mp3",
                "durationSeconds", 600
        );

        mockMvc.perform(post("/api/v1/podcasts/{id}/episodes", missingPodcastId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEpisode)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        long podcastId = createPodcast("Existing Podcast", List.of());

        mockMvc.perform(put("/api/v1/podcasts/{id}/episodes/{epId}", podcastId, missingEpisodeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEpisode)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/v1/podcasts/" + podcastId + "/episodes/" + missingEpisodeId));

        mockMvc.perform(delete("/api/v1/podcasts/{id}/episodes/{epId}", podcastId, missingEpisodeId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updatePodcastRefreshesUpdatedAtEvenWhenOnlyEpisodesChange() throws Exception {
        Map<String, Object> createPayload = Map.of(
                "title", "Same Title Podcast",
                "episodes", List.of(
                        Map.of(
                                "episodeNumber", 1,
                                "title", "Original Episode",
                                "audioUrl", "https://cdn.mediaportal.example/ep1.mp3",
                                "durationSeconds", 600
                        )
                )
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/podcasts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createPayload)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long podcastId = createdJson.get("id").asLong();
        OffsetDateTime createdUpdatedAt = OffsetDateTime.parse(createdJson.get("updatedAt").asText());

        Map<String, Object> updatePayload = Map.of(
                "title", "Same Title Podcast",
                "episodes", List.of(
                        Map.of(
                                "episodeNumber", 1,
                                "title", "Updated Episode Only",
                                "audioUrl", "https://cdn.mediaportal.example/ep1-v2.mp3",
                                "durationSeconds", 750
                        )
                )
        );

        MvcResult updateResult = mockMvc.perform(put("/api/v1/podcasts/{id}", podcastId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Same Title Podcast"))
                .andExpect(jsonPath("$.episodes[0].title").value("Updated Episode Only"))
                .andReturn();

        JsonNode updatedJson = objectMapper.readTree(updateResult.getResponse().getContentAsString());
        OffsetDateTime updatedUpdatedAt = OffsetDateTime.parse(updatedJson.get("updatedAt").asText());
        assertThat(updatedUpdatedAt).isAfter(createdUpdatedAt);
    }

    private long createPodcast(String title, List<Map<String, Object>> episodes) throws Exception {
        Map<String, Object> payload = Map.of(
                "title", title,
                "episodes", episodes
        );
        MvcResult result = mockMvc.perform(post("/api/v1/podcasts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
