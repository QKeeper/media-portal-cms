package com.mediaportal.cms.analytics;

import com.mediaportal.cms.analytics.dto.PopularContentItemResponse;
import com.mediaportal.cms.article.Article;
import com.mediaportal.cms.article.ArticleRepository;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.podcast.Podcast;
import com.mediaportal.cms.podcast.PodcastRepository;
import com.mediaportal.cms.video.Video;
import com.mediaportal.cms.video.VideoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisZSetCommands;
import org.springframework.data.redis.core.DefaultTypedTuple;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PopularityServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-05-01T12:30:00Z");

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ZSetOperations<String, String> zSetOperations;

    @Mock
    private ArticleRepository articleRepository;

    @Mock
    private VideoRepository videoRepository;

    @Mock
    private PodcastRepository podcastRepository;

    private PopularityService popularityService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        popularityService = new PopularityService(
                redisTemplate,
                articleRepository,
                videoRepository,
                podcastRepository,
                fixedClock
        );
    }

    @Test
    void recordView_incrementsScoreAndSetsTtl() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);

        popularityService.recordView(ContentType.ARTICLE, 42L);

        String expectedKey = "popularity:views:minute:202605011230";
        verify(zSetOperations).incrementScore(expectedKey, "ARTICLE:42", 1.0);
        verify(redisTemplate).expire(expectedKey, Duration.ofMinutes(70));
    }

    @Test
    void removeContent_removesFromAllSixtyBuckets() {
        RedisConnection connection = mock(RedisConnection.class);
        RedisZSetCommands zSetCommands = mock(RedisZSetCommands.class);
        when(connection.zSetCommands()).thenReturn(zSetCommands);
        when(redisTemplate.executePipelined(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            callback.doInRedis(connection);
            return List.of();
        });

        popularityService.removeContent(ContentType.VIDEO, 7L);

        verify(redisTemplate).executePipelined(any(RedisCallback.class));
        ArgumentCaptor<byte[]> keyCaptor = ArgumentCaptor.forClass(byte[].class);
        byte[] expectedMember = "VIDEO:7".getBytes(StandardCharsets.UTF_8);
        verify(zSetCommands, times(60)).zRem(keyCaptor.capture(), eq(expectedMember));

        List<String> removedKeys = keyCaptor.getAllValues().stream()
                .map(bytes -> new String(bytes, StandardCharsets.UTF_8))
                .toList();
        assertEquals(60, removedKeys.size());
        assertEquals("popularity:views:minute:202605011131", removedKeys.get(0));
        assertEquals("popularity:views:minute:202605011230", removedKeys.get(59));
    }

    @Test
    void getTopPopular_ordersLimitsAndSkipsDeletedEntities() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        Set<ZSetOperations.TypedTuple<String>> tuples = new LinkedHashSet<>();
        tuples.add(new DefaultTypedTuple<>("ARTICLE:1", 50.0));
        tuples.add(new DefaultTypedTuple<>("VIDEO:2", 80.0));
        tuples.add(new DefaultTypedTuple<>("PODCAST:3", 100.0)); // удалённый / отсутствующий контент
        tuples.add(new DefaultTypedTuple<>("ARTICLE:4", 10.0));

        when(zSetOperations.reverseRangeWithScores(anyString(), eq(0L), eq(-1L))).thenReturn(tuples);

        Article article1 = mock(Article.class);
        when(article1.getId()).thenReturn(1L);
        when(article1.getTitle()).thenReturn("Top Article");

        Article article4 = mock(Article.class);
        when(article4.getId()).thenReturn(4L);
        when(article4.getTitle()).thenReturn("Smaller Article");

        Video video2 = mock(Video.class);
        when(video2.getId()).thenReturn(2L);
        when(video2.getTitle()).thenReturn("Top Video");

        when(articleRepository.findAllById(any())).thenReturn(List.of(article1, article4));
        when(videoRepository.findAllById(any())).thenReturn(List.of(video2));
        when(podcastRepository.findAllById(any())).thenReturn(List.of());

        List<PopularContentItemResponse> result = popularityService.getTopPopular(2, null);

        assertEquals(2, result.size());
        assertEquals(new PopularContentItemResponse(ContentType.VIDEO, 2L, "Top Video", 80L), result.get(0));
        assertEquals(new PopularContentItemResponse(ContentType.ARTICLE, 1L, "Top Article", 50L), result.get(1));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> otherKeysCaptor = ArgumentCaptor.forClass(Collection.class);
        ArgumentCaptor<String> tempKeyCaptor = ArgumentCaptor.forClass(String.class);
        verify(zSetOperations).unionAndStore(
                eq("popularity:views:minute:202605011131"),
                otherKeysCaptor.capture(),
                tempKeyCaptor.capture()
        );
        assertEquals(59, otherKeysCaptor.getValue().size());
        assertTrue(tempKeyCaptor.getValue().startsWith("popularity:views:last-hour:tmp:"));
        verify(redisTemplate).delete(tempKeyCaptor.getValue());
    }

    @Test
    void getTopPopular_filtersByContentType() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        Set<ZSetOperations.TypedTuple<String>> tuples = new LinkedHashSet<>();
        tuples.add(new DefaultTypedTuple<>("VIDEO:2", 80.0));
        tuples.add(new DefaultTypedTuple<>("PODCAST:3", 60.0));

        when(zSetOperations.reverseRangeWithScores(anyString(), anyLong(), anyLong())).thenReturn(tuples);

        Podcast podcast3 = mock(Podcast.class);
        when(podcast3.getId()).thenReturn(3L);
        when(podcast3.getTitle()).thenReturn("Tech Podcast");
        when(podcastRepository.findAllById(any())).thenReturn(List.of(podcast3));

        List<PopularContentItemResponse> result = popularityService.getTopPopular(10, ContentType.PODCAST);

        assertEquals(1, result.size());
        assertEquals(new PopularContentItemResponse(ContentType.PODCAST, 3L, "Tech Podcast", 60L), result.get(0));
        verifyNoInteractions(articleRepository, videoRepository);
    }
}
