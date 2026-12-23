package com.mediaportal.cms.video;

import com.mediaportal.cms.analytics.PopularityTracker;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import com.mediaportal.cms.video.dto.VideoCreateRequest;
import com.mediaportal.cms.video.dto.VideoResponse;
import com.mediaportal.cms.video.dto.VideoUpdateRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VideoServiceTest {

    @Mock
    private VideoRepository videoRepository;

    @Mock
    private VideoCacheService videoCacheService;

    @Mock
    private PopularityTracker popularityTracker;

    @InjectMocks
    private VideoService videoService;

    @Test
    void create_savesAndReturnsVideoResponse() {
        VideoCreateRequest request = new VideoCreateRequest(
                "Launch Keynote",
                "https://cdn.mediaportal.example/videos/keynote.mp4",
                3600
        );
        OffsetDateTime now = OffsetDateTime.of(2026, 2, 1, 12, 0, 0, 0, ZoneOffset.UTC);
        Video saved = createVideo(1L, request.title(), request.url(), request.durationSeconds(), now, now);

        when(videoRepository.save(any(Video.class))).thenReturn(saved);

        VideoResponse response = videoService.create(request);

        ArgumentCaptor<Video> captor = ArgumentCaptor.forClass(Video.class);
        verify(videoRepository).save(captor.capture());
        assertThat(captor.getValue().getTitle()).isEqualTo("Launch Keynote");
        assertThat(captor.getValue().getUrl()).isEqualTo("https://cdn.mediaportal.example/videos/keynote.mp4");
        assertThat(captor.getValue().getDurationSeconds()).isEqualTo(3600);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.title()).isEqualTo("Launch Keynote");
        assertThat(response.url()).isEqualTo("https://cdn.mediaportal.example/videos/keynote.mp4");
        assertThat(response.durationSeconds()).isEqualTo(3600);
        assertThat(response.createdAt()).isEqualTo(now);
        assertThat(response.updatedAt()).isEqualTo(now);
        verifyNoInteractions(popularityTracker);
    }

    @Test
    void getAll_returnsAllVideosOrderedByIdDesc() {
        OffsetDateTime t1 = OffsetDateTime.of(2026, 2, 1, 10, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime t2 = OffsetDateTime.of(2026, 2, 2, 10, 0, 0, 0, ZoneOffset.UTC);
        Video newer = createVideo(2L, "Second Video", "https://example.com/v2.mp4", 420, t2, t2);
        Video older = createVideo(1L, "First Video", "https://example.com/v1.mp4", 180, t1, t1);

        when(videoRepository.findAllByOrderByIdDesc()).thenReturn(List.of(newer, older));

        List<VideoResponse> responses = videoService.getAll();

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).id()).isEqualTo(2L);
        assertThat(responses.get(0).title()).isEqualTo("Second Video");
        assertThat(responses.get(1).id()).isEqualTo(1L);
        assertThat(responses.get(1).title()).isEqualTo("First Video");
    }

    @Test
    void getById_whenFound_returnsVideoResponse() {
        OffsetDateTime now = OffsetDateTime.of(2026, 2, 3, 9, 30, 0, 0, ZoneOffset.UTC);
        VideoResponse cached = new VideoResponse(10L, "Deep Dive", "https://example.com/deep.mp4", 900, now, now);

        when(videoCacheService.getById(10L)).thenReturn(cached);

        VideoResponse response = videoService.getById(10L);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Deep Dive");
        assertThat(response.url()).isEqualTo("https://example.com/deep.mp4");
        assertThat(response.durationSeconds()).isEqualTo(900);
        assertThat(response.createdAt()).isEqualTo(now);
        assertThat(response.updatedAt()).isEqualTo(now);
        verify(videoCacheService).getById(10L);
        verify(popularityTracker).recordView(ContentType.VIDEO, 10L);
    }

    @Test
    void getById_whenNotFound_throwsResourceNotFoundException() {
        when(videoCacheService.getById(99L)).thenThrow(new ResourceNotFoundException("Video not found: 99"));

        assertThatThrownBy(() -> videoService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Video not found: 99");

        verify(popularityTracker, never()).recordView(any(), any());
    }

    @Test
    void update_whenFound_updatesFieldsAndReturnsVideoResponse() {
        OffsetDateTime created = OffsetDateTime.of(2026, 2, 1, 8, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime updated = OffsetDateTime.of(2026, 2, 4, 15, 0, 0, 0, ZoneOffset.UTC);
        Video existing = createVideo(5L, "Old Title", "https://example.com/old.mp4", 300, created, created);
        VideoUpdateRequest request = new VideoUpdateRequest(
                "New Title",
                "https://example.com/new.mp4",
                600
        );

        when(videoRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(videoRepository.saveAndFlush(existing)).thenAnswer(invocation -> {
            Video v = invocation.getArgument(0);
            v.setUpdatedAt(updated);
            return v;
        });

        VideoResponse response = videoService.update(5L, request);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.title()).isEqualTo("New Title");
        assertThat(response.url()).isEqualTo("https://example.com/new.mp4");
        assertThat(response.durationSeconds()).isEqualTo(600);
        assertThat(response.createdAt()).isEqualTo(created);
        assertThat(response.updatedAt()).isEqualTo(updated);
        verify(videoRepository).saveAndFlush(existing);
    }

    @Test
    void update_whenNotFound_throwsResourceNotFoundException() {
        VideoUpdateRequest request = new VideoUpdateRequest(
                "New Title",
                "https://example.com/new.mp4",
                600
        );
        when(videoRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> videoService.update(404L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Video not found: 404");

        verify(videoRepository, never()).saveAndFlush(any());
    }

    @Test
    void delete_whenFound_deletesVideoAndRemovesFromPopularity() {
        OffsetDateTime now = OffsetDateTime.of(2026, 2, 5, 11, 0, 0, 0, ZoneOffset.UTC);
        Video existing = createVideo(7L, "To Delete", "https://example.com/del.mp4", 120, now, now);

        when(videoRepository.findById(7L)).thenReturn(Optional.of(existing));

        videoService.delete(7L);

        verify(videoRepository).delete(existing);
        verify(popularityTracker).removeContent(ContentType.VIDEO, 7L);
    }

    @Test
    void delete_whenNotFound_throwsResourceNotFoundException() {
        when(videoRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> videoService.delete(77L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Video not found: 77");

        verify(videoRepository, never()).delete(any());
        verifyNoInteractions(popularityTracker);
    }

    private Video createVideo(
            Long id,
            String title,
            String url,
            Integer durationSeconds,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        Video video = new Video(title, url, durationSeconds);
        video.setId(id);
        video.setCreatedAt(createdAt);
        video.setUpdatedAt(updatedAt);
        return video;
    }
}
