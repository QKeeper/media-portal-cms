package com.mediaportal.cms.podcast;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PodcastRepository extends JpaRepository<Podcast, Long> {

    @EntityGraph(attributePaths = "episodes")
    Optional<Podcast> findWithEpisodesById(Long id);

    @EntityGraph(attributePaths = "episodes")
    List<Podcast> findAllByOrderByIdDesc();
}
