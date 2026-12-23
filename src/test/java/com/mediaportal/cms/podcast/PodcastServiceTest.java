package com.mediaportal.cms.podcast;

import com.mediaportal.cms.analytics.PopularityTracker;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.common.exception.DuplicateResourceException;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import com.mediaportal.cms.podcast.dto.PodcastCreateRequest;
import com.mediaportal.cms.podcast.dto.PodcastEpisodeRequest;
import com.mediaportal.cms.podcast.dto.PodcastEpisodeResponse;
import com.mediaportal.cms.podcast.dto.PodcastResponse;
import com.mediaportal.cms.podcast.dto.PodcastUpdateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PodcastServiceTest {

    @Mock
    private PodcastRepository podcastRepository;

    @Mock
    private PodcastEpisodeRepository podcastEpisodeRepository;

    @Mock
    private PodcastCacheService podcastCacheService;

    @Mock
    private PopularityTracker popularityTracker;

    private PodcastService podcastService;

    @BeforeEach
    void setUp() {
        podcastService = new PodcastService(
                podcastRepository,
                podcastEpisodeRepository,
                podcastCacheService,
                popularityTracker
        );
    }

    @Test
    void create_withEpisodes_savesAndReturnsEpisodesSortedAscending() {
        PodcastEpisodeRequest ep2 = new PodcastEpisodeRequest(2, "Second", "https://cdn.example.com/2.mp3", 1200);
        PodcastEpisodeRequest ep1 = new PodcastEpisodeRequest(1, "First", "https://cdn.example.com/1.mp3", 900);
        PodcastCreateRequest request = new PodcastCreateRequest("Tech Talk", List.of(ep2, ep1));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        when(podcastRepository.save(any(Podcast.class))).thenAnswer(invocation -> {
            Podcast saved = invocation.getArgument(0);
            saved.setId(1L);
            saved.setCreatedAt(now);
            saved.setUpdatedAt(now);
            long epId = 10L;
            for (PodcastEpisode episode : saved.getEpisodes()) {
                episode.setId(epId++);
                episode.setCreatedAt(now);
                episode.setUpdatedAt(now);
            }
            return saved;
        });

        PodcastResponse response = podcastService.create(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.title()).isEqualTo("Tech Talk");
        assertThat(response.episodes()).hasSize(2);
        assertThat(response.episodes()).extracting(PodcastEpisodeResponse::episodeNumber).containsExactly(1, 2);
        assertThat(response.episodes()).extracting(PodcastEpisodeResponse::title).containsExactly("First", "Second");

        ArgumentCaptor<Podcast> captor = ArgumentCaptor.forClass(Podcast.class);
        verify(podcastRepository).save(captor.capture());
        assertThat(captor.getValue().getEpisodes()).allSatisfy(ep -> assertThat(ep.getPodcast()).isSameAs(captor.getValue()));
    }

    @Test
    void create_withNullEpisodes_savesWithEmptyEpisodeList() {
        PodcastCreateRequest request = new PodcastCreateRequest("Solo Podcast", null);
        when(podcastRepository.save(any(Podcast.class))).thenAnswer(invocation -> {
            Podcast saved = invocation.getArgument(0);
            saved.setId(2L);
            return saved;
        });

        PodcastResponse response = podcastService.create(request);

        assertThat(response.id()).isEqualTo(2L);
        assertThat(response.title()).isEqualTo("Solo Podcast");
        assertThat(response.episodes()).isEmpty();
    }

    @Test
    void create_withDuplicateEpisodeNumber_throwsDuplicateResourceException() {
        PodcastEpisodeRequest ep1 = new PodcastEpisodeRequest(1, "First", "https://cdn.example.com/1.mp3", 600);
        PodcastEpisodeRequest dup = new PodcastEpisodeRequest(1, "Duplicate", "https://cdn.example.com/dup.mp3", 700);
        PodcastCreateRequest request = new PodcastCreateRequest("Tech Talk", List.of(ep1, dup));

        assertThatThrownBy(() -> podcastService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Duplicate episode number: 1");

        verifyNoInteractions(podcastRepository);
    }

    @Test
    void getAll_returnsMappedPodcasts() {
        Podcast p2 = createPodcastEntity(2L, "Newer Podcast");
        p2.addEpisode(createEpisodeEntity(20L, 2, "Ep 2"));
        p2.addEpisode(createEpisodeEntity(21L, 1, "Ep 1"));

        Podcast p1 = createPodcastEntity(1L, "Older Podcast");

        when(podcastRepository.findAllByOrderByIdDesc()).thenReturn(List.of(p2, p1));

        List<PodcastResponse> responses = podcastService.getAll();

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).id()).isEqualTo(2L);
        assertThat(responses.get(0).episodes()).extracting(PodcastEpisodeResponse::episodeNumber).containsExactly(1, 2);
        assertThat(responses.get(1).id()).isEqualTo(1L);
        assertThat(responses.get(1).episodes()).isEmpty();
    }

    @Test
    void getById_whenFound_returnsPodcastResponse() {
        Podcast podcast = createPodcastEntity(1L, "Deep Dive");
        podcast.addEpisode(createEpisodeEntity(12L, 3, "Ep 3"));
        podcast.addEpisode(createEpisodeEntity(11L, 1, "Ep 1"));
        PodcastResponse cached = PodcastCacheService.toResponse(podcast);

        when(podcastCacheService.getById(1L)).thenReturn(cached);

        PodcastResponse response = podcastService.getById(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.title()).isEqualTo("Deep Dive");
        assertThat(response.episodes()).extracting(PodcastEpisodeResponse::episodeNumber).containsExactly(1, 3);
        verify(podcastCacheService).getById(1L);
        verify(popularityTracker).recordView(ContentType.PODCAST, 1L);
    }

    @Test
    void getById_whenNotFound_throwsResourceNotFoundException() {
        when(podcastCacheService.getById(99L)).thenThrow(new ResourceNotFoundException("Podcast not found: 99"));

        assertThatThrownBy(() -> podcastService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Podcast not found: 99");

        verify(popularityTracker, never()).recordView(any(), any());
    }

    @Test
    void update_whenFound_clearsFlushesAndReplacesEpisodes() {
        Podcast existing = createPodcastEntity(1L, "Old Title");
        OffsetDateTime previousUpdatedAt = existing.getUpdatedAt();
        PodcastEpisode oldEpisode = createEpisodeEntity(10L, 1, "Old Ep 1");
        existing.addEpisode(oldEpisode);

        PodcastEpisodeRequest newEp2 = new PodcastEpisodeRequest(2, "New Ep 2", "https://cdn.example.com/n2.mp3", 800);
        PodcastEpisodeRequest newEp1 = new PodcastEpisodeRequest(1, "New Ep 1", "https://cdn.example.com/n1.mp3", 500);
        PodcastUpdateRequest request = new PodcastUpdateRequest("Updated Title", List.of(newEp2, newEp1));

        when(podcastRepository.findWithEpisodesById(1L)).thenReturn(Optional.of(existing));
        when(podcastRepository.saveAndFlush(existing)).thenReturn(existing);

        PodcastResponse response = podcastService.update(1L, request);

        assertThat(response.title()).isEqualTo("Updated Title");
        assertThat(response.updatedAt()).isAfter(previousUpdatedAt);
        assertThat(response.episodes()).hasSize(2);
        assertThat(response.episodes()).extracting(PodcastEpisodeResponse::episodeNumber).containsExactly(1, 2);
        assertThat(response.episodes()).extracting(PodcastEpisodeResponse::title).containsExactly("New Ep 1", "New Ep 2");
        assertThat(oldEpisode.getPodcast()).isNull();

        InOrder inOrder = inOrder(podcastRepository);
        inOrder.verify(podcastRepository).findWithEpisodesById(1L);
        inOrder.verify(podcastRepository).flush();
        inOrder.verify(podcastRepository).saveAndFlush(existing);
    }

    @Test
    void update_withDuplicateEpisodeNumbers_throwsDuplicateResourceException() {
        PodcastEpisodeRequest ep1 = new PodcastEpisodeRequest(2, "Ep A", "https://cdn.example.com/a.mp3", 300);
        PodcastEpisodeRequest ep2 = new PodcastEpisodeRequest(2, "Ep B", "https://cdn.example.com/b.mp3", 400);
        PodcastUpdateRequest request = new PodcastUpdateRequest("Updated Title", List.of(ep1, ep2));

        assertThatThrownBy(() -> podcastService.update(1L, request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Duplicate episode number: 2");

        verifyNoInteractions(podcastRepository);
    }

    @Test
    void update_whenNotFound_throwsResourceNotFoundException() {
        PodcastUpdateRequest request = new PodcastUpdateRequest("Updated Title", List.of());
        when(podcastRepository.findWithEpisodesById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> podcastService.update(99L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Podcast not found: 99");

        verify(podcastRepository, never()).flush();
        verify(podcastRepository, never()).saveAndFlush(any());
    }

    @Test
    void delete_whenFound_deletesPodcastAndRemovesPopularity() {
        Podcast podcast = createPodcastEntity(5L, "To Delete");
        when(podcastRepository.findById(5L)).thenReturn(Optional.of(podcast));

        podcastService.delete(5L);

        verify(podcastRepository).delete(podcast);
        verify(popularityTracker).removeContent(ContentType.PODCAST, 5L);
    }

    @Test
    void delete_whenNotFound_throwsResourceNotFoundException() {
        when(podcastRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> podcastService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Podcast not found: 99");

        verify(podcastRepository, never()).delete(any());
        verifyNoInteractions(popularityTracker);
    }

    @Test
    void addEpisode_whenValid_savesAndReturnsResponse() {
        Podcast podcast = createPodcastEntity(1L, "Tech Talk");
        PodcastEpisodeRequest request = new PodcastEpisodeRequest(3, "Ep 3", "https://cdn.example.com/3.mp3", 1500);

        when(podcastRepository.findById(1L)).thenReturn(Optional.of(podcast));
        when(podcastEpisodeRepository.existsByPodcastIdAndEpisodeNumber(1L, 3)).thenReturn(false);
        when(podcastEpisodeRepository.save(any(PodcastEpisode.class))).thenAnswer(invocation -> {
            PodcastEpisode ep = invocation.getArgument(0);
            ep.setId(30L);
            return ep;
        });

        PodcastEpisodeResponse response = podcastService.addEpisode(1L, request);

        assertThat(response.id()).isEqualTo(30L);
        assertThat(response.episodeNumber()).isEqualTo(3);
        assertThat(response.title()).isEqualTo("Ep 3");
        assertThat(response.audioUrl()).isEqualTo("https://cdn.example.com/3.mp3");
        assertThat(response.durationSeconds()).isEqualTo(1500);

        ArgumentCaptor<PodcastEpisode> captor = ArgumentCaptor.forClass(PodcastEpisode.class);
        verify(podcastEpisodeRepository).save(captor.capture());
        assertThat(captor.getValue().getPodcast()).isSameAs(podcast);
    }

    @Test
    void addEpisode_whenDuplicateEpisodeNumber_throwsDuplicateResourceException() {
        Podcast podcast = createPodcastEntity(1L, "Tech Talk");
        PodcastEpisodeRequest request = new PodcastEpisodeRequest(1, "Ep 1", "https://cdn.example.com/1.mp3", 600);

        when(podcastRepository.findById(1L)).thenReturn(Optional.of(podcast));
        when(podcastEpisodeRepository.existsByPodcastIdAndEpisodeNumber(1L, 1)).thenReturn(true);

        assertThatThrownBy(() -> podcastService.addEpisode(1L, request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Duplicate episode number: 1");

        verify(podcastEpisodeRepository, never()).save(any());
    }

    @Test
    void addEpisode_whenPodcastNotFound_throwsResourceNotFoundException() {
        PodcastEpisodeRequest request = new PodcastEpisodeRequest(1, "Ep 1", "https://cdn.example.com/1.mp3", 600);
        when(podcastRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> podcastService.addEpisode(99L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Podcast not found: 99");

        verifyNoInteractions(podcastEpisodeRepository);
    }

    @Test
    void updateEpisode_whenValid_updatesFieldsAndReturnsResponse() {
        PodcastEpisode existing = createEpisodeEntity(10L, 1, "Old Title");
        PodcastEpisodeRequest request = new PodcastEpisodeRequest(2, "New Title", "https://cdn.example.com/new.mp3", 1800);

        when(podcastEpisodeRepository.findByIdAndPodcastId(10L, 1L)).thenReturn(Optional.of(existing));
        when(podcastEpisodeRepository.existsByPodcastIdAndEpisodeNumberAndIdNot(1L, 2, 10L)).thenReturn(false);
        when(podcastEpisodeRepository.saveAndFlush(existing)).thenReturn(existing);

        PodcastEpisodeResponse response = podcastService.updateEpisode(1L, 10L, request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.episodeNumber()).isEqualTo(2);
        assertThat(response.title()).isEqualTo("New Title");
        assertThat(response.audioUrl()).isEqualTo("https://cdn.example.com/new.mp3");
        assertThat(response.durationSeconds()).isEqualTo(1800);
        verify(podcastEpisodeRepository).saveAndFlush(existing);
    }

    @Test
    void updateEpisode_whenDuplicateEpisodeNumber_throwsDuplicateResourceException() {
        PodcastEpisode existing = createEpisodeEntity(10L, 1, "Old Title");
        PodcastEpisodeRequest request = new PodcastEpisodeRequest(2, "New Title", "https://cdn.example.com/new.mp3", 1800);

        when(podcastEpisodeRepository.findByIdAndPodcastId(10L, 1L)).thenReturn(Optional.of(existing));
        when(podcastEpisodeRepository.existsByPodcastIdAndEpisodeNumberAndIdNot(1L, 2, 10L)).thenReturn(true);

        assertThatThrownBy(() -> podcastService.updateEpisode(1L, 10L, request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Duplicate episode number: 2");

        verify(podcastEpisodeRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateEpisode_whenNotFound_throwsResourceNotFoundException() {
        PodcastEpisodeRequest request = new PodcastEpisodeRequest(2, "New Title", "https://cdn.example.com/new.mp3", 1800);
        when(podcastEpisodeRepository.findByIdAndPodcastId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> podcastService.updateEpisode(1L, 99L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Podcast episode not found: 99");

        verify(podcastEpisodeRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteEpisode_whenFound_deletesEpisode() {
        PodcastEpisode existing = createEpisodeEntity(10L, 1, "Ep 1");
        when(podcastEpisodeRepository.findByIdAndPodcastId(10L, 1L)).thenReturn(Optional.of(existing));

        podcastService.deleteEpisode(1L, 10L);

        verify(podcastEpisodeRepository).delete(existing);
    }

    @Test
    void deleteEpisode_whenNotFound_throwsResourceNotFoundException() {
        when(podcastEpisodeRepository.findByIdAndPodcastId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> podcastService.deleteEpisode(1L, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Podcast episode not found: 99");

        verify(podcastEpisodeRepository, never()).delete(any());
    }

    private Podcast createPodcastEntity(Long id, String title) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        Podcast podcast = new Podcast(title);
        podcast.setId(id);
        podcast.setCreatedAt(now);
        podcast.setUpdatedAt(now);
        return podcast;
    }

    private PodcastEpisode createEpisodeEntity(Long id, Integer episodeNumber, String title) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        PodcastEpisode episode = new PodcastEpisode(episodeNumber, title, "https://cdn.example.com/" + episodeNumber + ".mp3", 600);
        episode.setId(id);
        episode.setCreatedAt(now);
        episode.setUpdatedAt(now);
        return episode;
    }
}
