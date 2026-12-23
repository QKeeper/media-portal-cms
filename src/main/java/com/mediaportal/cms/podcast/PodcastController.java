package com.mediaportal.cms.podcast;

import com.mediaportal.cms.podcast.dto.PodcastCreateRequest;
import com.mediaportal.cms.podcast.dto.PodcastEpisodeRequest;
import com.mediaportal.cms.podcast.dto.PodcastEpisodeResponse;
import com.mediaportal.cms.podcast.dto.PodcastResponse;
import com.mediaportal.cms.podcast.dto.PodcastUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/podcasts")
@Tag(name = "Podcasts")
public class PodcastController {

    private final PodcastService podcastService;

    public PodcastController(PodcastService podcastService) {
        this.podcastService = podcastService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new podcast")
    public PodcastResponse create(@Valid @RequestBody PodcastCreateRequest request) {
        return podcastService.create(request);
    }

    @GetMapping
    @Operation(summary = "Get all podcasts")
    public List<PodcastResponse> getAll() {
        return podcastService.getAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get podcast by ID")
    public PodcastResponse getById(@PathVariable Long id) {
        return podcastService.getById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing podcast")
    public PodcastResponse update(@PathVariable Long id, @Valid @RequestBody PodcastUpdateRequest request) {
        return podcastService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a podcast")
    public void delete(@PathVariable Long id) {
        podcastService.delete(id);
    }

    @PostMapping("/{podcastId}/episodes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an episode to a podcast")
    public PodcastEpisodeResponse addEpisode(
            @PathVariable Long podcastId,
            @Valid @RequestBody PodcastEpisodeRequest request
    ) {
        return podcastService.addEpisode(podcastId, request);
    }

    @PutMapping("/{podcastId}/episodes/{episodeId}")
    @Operation(summary = "Update a podcast episode")
    public PodcastEpisodeResponse updateEpisode(
            @PathVariable Long podcastId,
            @PathVariable Long episodeId,
            @Valid @RequestBody PodcastEpisodeRequest request
    ) {
        return podcastService.updateEpisode(podcastId, episodeId, request);
    }

    @DeleteMapping("/{podcastId}/episodes/{episodeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a podcast episode")
    public void deleteEpisode(@PathVariable Long podcastId, @PathVariable Long episodeId) {
        podcastService.deleteEpisode(podcastId, episodeId);
    }
}
