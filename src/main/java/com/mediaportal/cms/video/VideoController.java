package com.mediaportal.cms.video;

import com.mediaportal.cms.video.dto.VideoCreateRequest;
import com.mediaportal.cms.video.dto.VideoResponse;
import com.mediaportal.cms.video.dto.VideoUpdateRequest;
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
@RequestMapping("/api/v1/videos")
@Tag(name = "Videos")
public class VideoController {

    private final VideoService videoService;

    public VideoController(VideoService videoService) {
        this.videoService = videoService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a video")
    public VideoResponse create(@Valid @RequestBody VideoCreateRequest request) {
        return videoService.create(request);
    }

    @GetMapping
    @Operation(summary = "List all videos")
    public List<VideoResponse> getAll() {
        return videoService.getAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get video by ID")
    public VideoResponse getById(@PathVariable Long id) {
        return videoService.getById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a video")
    public VideoResponse update(@PathVariable Long id, @Valid @RequestBody VideoUpdateRequest request) {
        return videoService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a video")
    public void delete(@PathVariable Long id) {
        videoService.delete(id);
    }
}
