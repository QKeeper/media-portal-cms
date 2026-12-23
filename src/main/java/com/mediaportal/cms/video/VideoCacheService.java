package com.mediaportal.cms.video;

import com.mediaportal.cms.common.CacheNames;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import com.mediaportal.cms.video.dto.VideoResponse;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoCacheService {

    private final VideoRepository videoRepository;

    public VideoCacheService(VideoRepository videoRepository) {
        this.videoRepository = videoRepository;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.VIDEOS, key = "#id")
    public VideoResponse getById(Long id) {
        Video video = videoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found: " + id));
        return toResponse(video);
    }

    static VideoResponse toResponse(Video video) {
        return new VideoResponse(
                video.getId(),
                video.getTitle(),
                video.getUrl(),
                video.getDurationSeconds(),
                video.getCreatedAt(),
                video.getUpdatedAt()
        );
    }
}
