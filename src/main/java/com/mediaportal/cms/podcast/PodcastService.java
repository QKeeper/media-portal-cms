package com.mediaportal.cms.podcast;

import com.mediaportal.cms.analytics.PopularityTracker;
import com.mediaportal.cms.common.CacheNames;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.common.exception.DuplicateResourceException;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import com.mediaportal.cms.podcast.dto.PodcastCreateRequest;
import com.mediaportal.cms.podcast.dto.PodcastEpisodeRequest;
import com.mediaportal.cms.podcast.dto.PodcastEpisodeResponse;
import com.mediaportal.cms.podcast.dto.PodcastResponse;
import com.mediaportal.cms.podcast.dto.PodcastUpdateRequest;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class PodcastService {

    private final PodcastRepository podcastRepository;
    private final PodcastEpisodeRepository podcastEpisodeRepository;
    private final PodcastCacheService podcastCacheService;
    private final PopularityTracker popularityTracker;

    public PodcastService(
            PodcastRepository podcastRepository,
            PodcastEpisodeRepository podcastEpisodeRepository,
            PodcastCacheService podcastCacheService,
            PopularityTracker popularityTracker
    ) {
        this.podcastRepository = podcastRepository;
        this.podcastEpisodeRepository = podcastEpisodeRepository;
        this.podcastCacheService = podcastCacheService;
        this.popularityTracker = popularityTracker;
    }

    @Transactional
    public PodcastResponse create(PodcastCreateRequest request) {
        if (request.episodes() != null) {
            validateUniqueEpisodeNumbers(request.episodes());
        }

        Podcast podcast = new Podcast(request.title());
        if (request.episodes() != null) {
            for (PodcastEpisodeRequest episodeRequest : request.episodes()) {
                podcast.addEpisode(toEpisodeEntity(episodeRequest));
            }
        }

        Podcast saved = podcastRepository.save(podcast);
        return PodcastCacheService.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PodcastResponse> getAll() {
        return podcastRepository.findAllByOrderByIdDesc().stream()
                .map(PodcastCacheService::toResponse)
                .toList();
    }

    public PodcastResponse getById(Long id) {
        PodcastResponse response = podcastCacheService.getById(id);
        popularityTracker.recordView(ContentType.PODCAST, id);
        return response;
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PODCASTS, key = "#id")
    public PodcastResponse update(Long id, PodcastUpdateRequest request) {
        validateUniqueEpisodeNumbers(request.episodes());

        Podcast podcast = podcastRepository.findWithEpisodesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Podcast not found: " + id));

        podcast.setTitle(request.title());
        podcast.clearEpisodes();
        podcastRepository.flush();

        if (request.episodes() != null) {
            for (PodcastEpisodeRequest episodeRequest : request.episodes()) {
                podcast.addEpisode(toEpisodeEntity(episodeRequest));
            }
        }

        podcast.touchUpdatedAt();
        Podcast saved = podcastRepository.saveAndFlush(podcast);
        return PodcastCacheService.toResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PODCASTS, key = "#id")
    public void delete(Long id) {
        Podcast podcast = podcastRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Podcast not found: " + id));
        podcastRepository.delete(podcast);
        popularityTracker.removeContent(ContentType.PODCAST, id);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PODCASTS, key = "#podcastId")
    public PodcastEpisodeResponse addEpisode(Long podcastId, PodcastEpisodeRequest request) {
        Podcast podcast = podcastRepository.findById(podcastId)
                .orElseThrow(() -> new ResourceNotFoundException("Podcast not found: " + podcastId));

        if (podcastEpisodeRepository.existsByPodcastIdAndEpisodeNumber(podcastId, request.episodeNumber())) {
            throw new DuplicateResourceException("Duplicate episode number: " + request.episodeNumber());
        }

        PodcastEpisode episode = toEpisodeEntity(request);
        episode.setPodcast(podcast);
        PodcastEpisode saved = podcastEpisodeRepository.save(episode);
        return PodcastCacheService.toEpisodeResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PODCASTS, key = "#podcastId")
    public PodcastEpisodeResponse updateEpisode(Long podcastId, Long episodeId, PodcastEpisodeRequest request) {
        PodcastEpisode episode = podcastEpisodeRepository.findByIdAndPodcastId(episodeId, podcastId)
                .orElseThrow(() -> new ResourceNotFoundException("Podcast episode not found: " + episodeId));

        if (podcastEpisodeRepository.existsByPodcastIdAndEpisodeNumberAndIdNot(
                podcastId, request.episodeNumber(), episodeId
        )) {
            throw new DuplicateResourceException("Duplicate episode number: " + request.episodeNumber());
        }

        episode.setEpisodeNumber(request.episodeNumber());
        episode.setTitle(request.title());
        episode.setAudioUrl(request.audioUrl());
        episode.setDurationSeconds(request.durationSeconds());

        PodcastEpisode saved = podcastEpisodeRepository.saveAndFlush(episode);
        return PodcastCacheService.toEpisodeResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PODCASTS, key = "#podcastId")
    public void deleteEpisode(Long podcastId, Long episodeId) {
        PodcastEpisode episode = podcastEpisodeRepository.findByIdAndPodcastId(episodeId, podcastId)
                .orElseThrow(() -> new ResourceNotFoundException("Podcast episode not found: " + episodeId));
        podcastEpisodeRepository.delete(episode);
    }

    private void validateUniqueEpisodeNumbers(List<PodcastEpisodeRequest> episodes) {
        if (episodes == null || episodes.isEmpty()) {
            return;
        }
        Set<Integer> seen = new HashSet<>();
        for (PodcastEpisodeRequest episode : episodes) {
            if (!seen.add(episode.episodeNumber())) {
                throw new DuplicateResourceException("Duplicate episode number: " + episode.episodeNumber());
            }
        }
    }

    private PodcastEpisode toEpisodeEntity(PodcastEpisodeRequest request) {
        return new PodcastEpisode(
                request.episodeNumber(),
                request.title(),
                request.audioUrl(),
                request.durationSeconds()
        );
    }
}
