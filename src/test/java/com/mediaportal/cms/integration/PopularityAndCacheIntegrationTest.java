package com.mediaportal.cms.integration;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PopularityAndCacheIntegrationTest extends AbstractIntegrationTest {

    @Test
    void articleGetPopulatesRedisCacheAndCacheHitStillIncrementsPopularity() throws Exception {
        long articleId = createArticle("Cached Article Title", "Alice");
        String cacheKey = "articles::" + articleId;

        assertThat(stringRedisTemplate.hasKey(cacheKey)).isFalse();

        // Первый GET заполняет кеш Redis и записывает просмотр #1
        mockMvc.perform(get("/api/v1/articles/{id}", articleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cached Article Title"));

        assertThat(stringRedisTemplate.hasKey(cacheKey)).isTrue();

        // Меняем запись напрямую в БД, чтобы доказать чтение второго GET из кеша Redis
        jdbcTemplate.update("UPDATE articles SET title = ? WHERE id = ?", "DB Modified Title", articleId);

        // Второй GET берёт данные из кеша Redis (старый заголовок), но при этом увеличивает просмотры до 2
        mockMvc.perform(get("/api/v1/articles/{id}", articleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cached Article Title"));

        mockMvc.perform(get("/api/v1/popular").param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].contentType").value("ARTICLE"))
                .andExpect(jsonPath("$[0].contentId").value(articleId))
                .andExpect(jsonPath("$[0].views").value(2));
    }

    @Test
    void articleUpdateAndDeleteEvictRedisCache() throws Exception {
        long articleId = createArticle("Initial Cache Title", "Bob");
        String cacheKey = "articles::" + articleId;

        // Заполнение кеша
        mockMvc.perform(get("/api/v1/articles/{id}", articleId))
                .andExpect(status().isOk());
        assertThat(stringRedisTemplate.hasKey(cacheKey)).isTrue();

        // Обновление инвалидирует кеш
        Map<String, Object> updatePayload = Map.of(
                "title", "Updated Cache Title",
                "content", "Updated body",
                "author", "Bob",
                "publishedAt", "2026-01-16T12:00:00Z"
        );
        mockMvc.perform(put("/api/v1/articles/{id}", articleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Cache Title"));

        assertThat(stringRedisTemplate.hasKey(cacheKey)).isFalse();

        // Повторное заполнение кеша и проверка обновлённого значения
        mockMvc.perform(get("/api/v1/articles/{id}", articleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Cache Title"));
        assertThat(stringRedisTemplate.hasKey(cacheKey)).isTrue();

        // Удаление инвалидирует кеш
        mockMvc.perform(delete("/api/v1/articles/{id}", articleId))
                .andExpect(status().isNoContent());

        assertThat(stringRedisTemplate.hasKey(cacheKey)).isFalse();
    }

    @Test
    void podcastEpisodeMutationsEvictPodcastCache() throws Exception {
        long podcastId = createPodcast("Cached Podcast");
        String cacheKey = "podcasts::" + podcastId;

        // Заполнение кеша подкаста
        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk());
        assertThat(stringRedisTemplate.hasKey(cacheKey)).isTrue();

        // Добавление эпизода инвалидирует podcasts::{podcastId}
        Map<String, Object> addEpisode = Map.of(
                "episodeNumber", 1,
                "title", "Ep 1",
                "audioUrl", "https://cdn.mediaportal.example/ep1.mp3",
                "durationSeconds", 1200
        );
        MvcResult addResult = mockMvc.perform(post("/api/v1/podcasts/{id}/episodes", podcastId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addEpisode)))
                .andExpect(status().isCreated())
                .andReturn();
        long episodeId = objectMapper.readTree(addResult.getResponse().getContentAsString()).get("id").asLong();

        assertThat(stringRedisTemplate.hasKey(cacheKey)).isFalse();

        // Повторное заполнение кеша подкаста
        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes", hasSize(1)));
        assertThat(stringRedisTemplate.hasKey(cacheKey)).isTrue();

        // Обновление эпизода инвалидирует podcasts::{podcastId}
        Map<String, Object> updateEpisode = Map.of(
                "episodeNumber", 1,
                "title", "Ep 1 Updated",
                "audioUrl", "https://cdn.mediaportal.example/ep1-v2.mp3",
                "durationSeconds", 1300
        );
        mockMvc.perform(put("/api/v1/podcasts/{id}/episodes/{epId}", podcastId, episodeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateEpisode)))
                .andExpect(status().isOk());

        assertThat(stringRedisTemplate.hasKey(cacheKey)).isFalse();

        // Повторное заполнение кеша подкаста
        mockMvc.perform(get("/api/v1/podcasts/{id}", podcastId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes[0].title").value("Ep 1 Updated"));
        assertThat(stringRedisTemplate.hasKey(cacheKey)).isTrue();

        // Удаление эпизода инвалидирует podcasts::{podcastId}
        mockMvc.perform(delete("/api/v1/podcasts/{id}/episodes/{epId}", podcastId, episodeId))
                .andExpect(status().isNoContent());

        assertThat(stringRedisTemplate.hasKey(cacheKey)).isFalse();
    }

    @Test
    void popularityRankingOrdersAcrossTypesFiltersByTypeExcludesDeletedAndValidatesLimit() throws Exception {
        long articleTopId = createArticle("Top Article", "Author A");
        long articleSecondId = createArticle("Second Article", "Author B");
        long videoTopId = createVideo("Viral Video");
        long podcastMidId = createPodcast("Tech Talk");

        // Фиксируем просмотры: Video=5, Top Article=4, Podcast=3, Second Article=2
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/v1/videos/{id}", videoTopId)).andExpect(status().isOk());
        }
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(get("/api/v1/articles/{id}", articleTopId)).andExpect(status().isOk());
        }
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/api/v1/podcasts/{id}", podcastMidId)).andExpect(status().isOk());
        }
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/v1/articles/{id}", articleSecondId)).andExpect(status().isOk());
        }

        // Общий рейтинг по всем типам контента
        mockMvc.perform(get("/api/v1/popular").param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].contentType").value("VIDEO"))
                .andExpect(jsonPath("$[0].contentId").value(videoTopId))
                .andExpect(jsonPath("$[0].title").value("Viral Video"))
                .andExpect(jsonPath("$[0].views").value(5))
                .andExpect(jsonPath("$[1].contentType").value("ARTICLE"))
                .andExpect(jsonPath("$[1].contentId").value(articleTopId))
                .andExpect(jsonPath("$[1].title").value("Top Article"))
                .andExpect(jsonPath("$[1].views").value(4))
                .andExpect(jsonPath("$[2].contentType").value("PODCAST"))
                .andExpect(jsonPath("$[2].contentId").value(podcastMidId))
                .andExpect(jsonPath("$[2].title").value("Tech Talk"))
                .andExpect(jsonPath("$[2].views").value(3))
                .andExpect(jsonPath("$[3].contentType").value("ARTICLE"))
                .andExpect(jsonPath("$[3].contentId").value(articleSecondId))
                .andExpect(jsonPath("$[3].title").value("Second Article"))
                .andExpect(jsonPath("$[3].views").value(2));

        // Фильтрация по type=ARTICLE
        mockMvc.perform(get("/api/v1/popular")
                        .param("type", "ARTICLE")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].contentId").value(articleTopId))
                .andExpect(jsonPath("$[0].views").value(4))
                .andExpect(jsonPath("$[1].contentId").value(articleSecondId))
                .andExpect(jsonPath("$[1].views").value(2));

        // Удаляем лидирующее видео и проверяем, что оно исчезло из рейтинга популярности
        mockMvc.perform(delete("/api/v1/videos/{id}", videoTopId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/popular").param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].contentType").value("ARTICLE"))
                .andExpect(jsonPath("$[0].contentId").value(articleTopId))
                .andExpect(jsonPath("$[0].views").value(4));

        // Некорректный limit=0 возвращает 400 Bad Request
        mockMvc.perform(get("/api/v1/popular").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/api/v1/popular"))
                .andExpect(jsonPath("$.fieldErrors", not(empty())));
    }

    @Test
    void openApiDocsEndpointListsAllCoreEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/articles")))
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/videos")))
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/podcasts")))
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/popular")));
    }

    private long createArticle(String title, String author) throws Exception {
        Map<String, Object> payload = Map.of(
                "title", title,
                "content", "Sample article body for " + title,
                "author", author,
                "publishedAt", "2026-01-15T10:30:00Z"
        );
        MvcResult result = mockMvc.perform(post("/api/v1/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createVideo(String title) throws Exception {
        Map<String, Object> payload = Map.of(
                "title", title,
                "url", "https://cdn.mediaportal.example/videos/" + title.toLowerCase().replace(" ", "-") + ".mp4",
                "durationSeconds", 900
        );
        MvcResult result = mockMvc.perform(post("/api/v1/videos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createPodcast(String title) throws Exception {
        Map<String, Object> payload = Map.of(
                "title", title,
                "episodes", List.of()
        );
        MvcResult result = mockMvc.perform(post("/api/v1/podcasts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
