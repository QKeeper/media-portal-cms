package com.mediaportal.cms.video;

import com.mediaportal.cms.analytics.PopularityTracker;
import com.mediaportal.cms.common.CacheNames;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import com.mediaportal.cms.video.dto.VideoCreateRequest;
import com.mediaportal.cms.video.dto.VideoResponse;
import com.mediaportal.cms.video.dto.VideoUpdateRequest;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class VideoService {

    private final VideoRepository videoRepository;
    private final VideoCacheService videoCacheService;
    private final PopularityTracker popularityTracker;

    public VideoService(
            VideoRepository videoRepository,
            VideoCacheService videoCacheService,
            PopularityTracker popularityTracker
    ) {
        this.videoRepository = videoRepository;
        this.videoCacheService = videoCacheService;
        this.popularityTracker = popularityTracker;
    }

    @Transactional
    public VideoResponse create(VideoCreateRequest request) {
        Video video = new Video(request.title(), request.url(), request.durationSeconds());
        Video saved = videoRepository.save(video);
        return VideoCacheService.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<VideoResponse> getAll() {
        return videoRepository.findAllByOrderByIdDesc().stream()
                .map(VideoCacheService::toResponse)
                .toList();
    }

    public VideoResponse getById(Long id) {
        VideoResponse response = videoCacheService.getById(id);
        popularityTracker.recordView(ContentType.VIDEO, id);
        return response;
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.VIDEOS, key = "#id")
    public VideoResponse update(Long id, VideoUpdateRequest request) {
        Video video = videoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found: " + id));
        video.setTitle(request.title());
        video.setUrl(request.url());
        video.setDurationSeconds(request.durationSeconds());
        Video saved = videoRepository.saveAndFlush(video);
        return VideoCacheService.toResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.VIDEOS, key = "#id")
    public void delete(Long id) {
        Video video = videoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found: " + id));
        videoRepository.delete(video);
        popularityTracker.removeContent(ContentType.VIDEO, id);
    }
}
