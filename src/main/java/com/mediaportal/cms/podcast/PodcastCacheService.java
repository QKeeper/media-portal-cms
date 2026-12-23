package com.mediaportal.cms.podcast;

import com.mediaportal.cms.common.CacheNames;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import com.mediaportal.cms.podcast.dto.PodcastEpisodeResponse;
import com.mediaportal.cms.podcast.dto.PodcastResponse;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class PodcastCacheService {

    private final PodcastRepository podcastRepository;

    public PodcastCacheService(PodcastRepository podcastRepository) {
        this.podcastRepository = podcastRepository;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.PODCASTS, key = "#id")
    public PodcastResponse getById(Long id) {
        Podcast podcast = podcastRepository.findWithEpisodesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Podcast not found: " + id));
        return toResponse(podcast);
    }

    static PodcastResponse toResponse(Podcast podcast) {
        List<PodcastEpisodeResponse> episodes = podcast.getEpisodes().stream()
                .sorted(Comparator.comparing(
                        PodcastEpisode::getEpisodeNumber,
                        Comparator.nullsLast(Comparator.naturalOrder())
                ))
                .map(PodcastCacheService::toEpisodeResponse)
                .toList();

        return new PodcastResponse(
                podcast.getId(),
                podcast.getTitle(),
                episodes,
                podcast.getCreatedAt(),
                podcast.getUpdatedAt()
        );
    }

    static PodcastEpisodeResponse toEpisodeResponse(PodcastEpisode episode) {
        return new PodcastEpisodeResponse(
                episode.getId(),
                episode.getEpisodeNumber(),
                episode.getTitle(),
                episode.getAudioUrl(),
                episode.getDurationSeconds(),
                episode.getCreatedAt(),
                episode.getUpdatedAt()
        );
    }
}
