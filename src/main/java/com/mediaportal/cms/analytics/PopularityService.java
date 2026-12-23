package com.mediaportal.cms.analytics;

import com.mediaportal.cms.analytics.dto.PopularContentItemResponse;
import com.mediaportal.cms.article.Article;
import com.mediaportal.cms.article.ArticleRepository;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.podcast.Podcast;
import com.mediaportal.cms.podcast.PodcastRepository;
import com.mediaportal.cms.video.Video;
import com.mediaportal.cms.video.VideoRepository;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class PopularityService implements PopularityTracker {

    private static final String MINUTE_BUCKET_PREFIX = "popularity:views:minute:";
    private static final String TEMP_UNION_PREFIX = "popularity:views:last-hour:tmp:";
    private static final Duration BUCKET_TTL = Duration.ofMinutes(70);
    private static final int WINDOW_MINUTES = 60;
    private static final DateTimeFormatter BUCKET_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmm").withZone(ZoneOffset.UTC);

    private final StringRedisTemplate redisTemplate;
    private final ArticleRepository articleRepository;
    private final VideoRepository videoRepository;
    private final PodcastRepository podcastRepository;
    private final Clock clock;

    public PopularityService(
            StringRedisTemplate redisTemplate,
            ArticleRepository articleRepository,
            VideoRepository videoRepository,
            PodcastRepository podcastRepository,
            Clock clock
    ) {
        this.redisTemplate = redisTemplate;
        this.articleRepository = articleRepository;
        this.videoRepository = videoRepository;
        this.podcastRepository = podcastRepository;
        this.clock = clock;
    }

    @Override
    public void recordView(ContentType contentType, Long contentId) {
        String key = minuteBucketKey(clock.instant());
        String member = formatMember(contentType, contentId);
        redisTemplate.opsForZSet().incrementScore(key, member, 1.0);
        redisTemplate.expire(key, BUCKET_TTL);
    }

    @Override
    public void removeContent(ContentType contentType, Long contentId) {
        List<String> bucketKeys = lastHourBucketKeys(clock.instant());
        byte[] rawMember = formatMember(contentType, contentId).getBytes(StandardCharsets.UTF_8);
        redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            for (String key : bucketKeys) {
                connection.zSetCommands().zRem(key.getBytes(StandardCharsets.UTF_8), rawMember);
            }
            return null;
        });
    }

    public List<PopularContentItemResponse> getTopPopular(int limit, ContentType filterType) {
        if (limit <= 0) {
            return List.of();
        }

        List<String> bucketKeys = lastHourBucketKeys(clock.instant());
        String tempKey = TEMP_UNION_PREFIX + UUID.randomUUID();
        ZSetOperations<String, String> zSetOps = redisTemplate.opsForZSet();

        Set<ZSetOperations.TypedTuple<String>> tuples;
        try {
            zSetOps.unionAndStore(bucketKeys.get(0), bucketKeys.subList(1, bucketKeys.size()), tempKey);
            tuples = zSetOps.reverseRangeWithScores(tempKey, 0, -1);
        } finally {
            redisTemplate.delete(tempKey);
        }

        if (tuples == null || tuples.isEmpty()) {
            return List.of();
        }

        List<ScoredContent> candidates = new ArrayList<>();
        Map<ContentType, Set<Long>> idsByType = new EnumMap<>(ContentType.class);

        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            String member = tuple.getValue();
            Double score = tuple.getScore();
            if (member == null || score == null) {
                continue;
            }
            ParsedMember parsed = parseMember(member);
            if (parsed == null) {
                continue;
            }
            if (filterType != null && parsed.contentType() != filterType) {
                continue;
            }
            long views = Math.round(score);
            if (views <= 0) {
                continue;
            }
            candidates.add(new ScoredContent(parsed.contentType(), parsed.contentId(), views));
            idsByType.computeIfAbsent(parsed.contentType(), ignored -> new HashSet<>()).add(parsed.contentId());
        }

        if (candidates.isEmpty()) {
            return List.of();
        }

        Map<ContentType, Map<Long, String>> titlesByType = resolveTitles(idsByType);

        return candidates.stream()
                .map(candidate -> {
                    Map<Long, String> titles = titlesByType.getOrDefault(candidate.contentType(), Map.of());
                    String title = titles.get(candidate.contentId());
                    if (title == null) {
                        return null;
                    }
                    return new PopularContentItemResponse(
                            candidate.contentType(),
                            candidate.contentId(),
                            title,
                            candidate.views()
                    );
                })
                .filter(item -> item != null)
                .sorted(Comparator.comparingLong(PopularContentItemResponse::views).reversed())
                .limit(limit)
                .toList();
    }

    private Map<ContentType, Map<Long, String>> resolveTitles(Map<ContentType, Set<Long>> idsByType) {
        Map<ContentType, Map<Long, String>> result = new EnumMap<>(ContentType.class);

        Set<Long> articleIds = idsByType.get(ContentType.ARTICLE);
        if (articleIds != null && !articleIds.isEmpty()) {
            Map<Long, String> titles = new HashMap<>();
            for (Article article : articleRepository.findAllById(articleIds)) {
                titles.put(article.getId(), article.getTitle());
            }
            result.put(ContentType.ARTICLE, titles);
        }

        Set<Long> videoIds = idsByType.get(ContentType.VIDEO);
        if (videoIds != null && !videoIds.isEmpty()) {
            Map<Long, String> titles = new HashMap<>();
            for (Video video : videoRepository.findAllById(videoIds)) {
                titles.put(video.getId(), video.getTitle());
            }
            result.put(ContentType.VIDEO, titles);
        }

        Set<Long> podcastIds = idsByType.get(ContentType.PODCAST);
        if (podcastIds != null && !podcastIds.isEmpty()) {
            Map<Long, String> titles = new HashMap<>();
            for (Podcast podcast : podcastRepository.findAllById(podcastIds)) {
                titles.put(podcast.getId(), podcast.getTitle());
            }
            result.put(ContentType.PODCAST, titles);
        }

        return result;
    }

    private List<String> lastHourBucketKeys(Instant now) {
        List<String> keys = new ArrayList<>(WINDOW_MINUTES);
        for (int i = WINDOW_MINUTES - 1; i >= 0; i--) {
            keys.add(minuteBucketKey(now.minus(Duration.ofMinutes(i))));
        }
        return keys;
    }

    private String minuteBucketKey(Instant instant) {
        return MINUTE_BUCKET_PREFIX + BUCKET_FORMATTER.format(instant);
    }

    private String formatMember(ContentType contentType, Long contentId) {
        return contentType.name() + ":" + contentId;
    }

    private ParsedMember parseMember(String member) {
        int sep = member.indexOf(':');
        if (sep <= 0 || sep == member.length() - 1) {
            return null;
        }
        try {
            ContentType type = ContentType.valueOf(member.substring(0, sep));
            Long id = Long.parseLong(member.substring(sep + 1));
            return new ParsedMember(type, id);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private record ParsedMember(ContentType contentType, Long contentId) {
    }

    private record ScoredContent(ContentType contentType, Long contentId, long views) {
    }
}
