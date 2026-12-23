package com.mediaportal.cms.podcast;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PodcastEpisodeRepository extends JpaRepository<PodcastEpisode, Long> {

    Optional<PodcastEpisode> findByIdAndPodcastId(Long id, Long podcastId);

    boolean existsByPodcastIdAndEpisodeNumber(Long podcastId, Integer episodeNumber);

    boolean existsByPodcastIdAndEpisodeNumberAndIdNot(Long podcastId, Integer episodeNumber, Long id);
}
