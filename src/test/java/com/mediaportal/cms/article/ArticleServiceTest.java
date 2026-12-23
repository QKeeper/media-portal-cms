package com.mediaportal.cms.article;

import com.mediaportal.cms.analytics.PopularityTracker;
import com.mediaportal.cms.article.dto.ArticleCreateRequest;
import com.mediaportal.cms.article.dto.ArticleResponse;
import com.mediaportal.cms.article.dto.ArticleUpdateRequest;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

    @Mock
    private ArticleRepository articleRepository;

    @Mock
    private ArticleCacheService articleCacheService;

    @Mock
    private PopularityTracker popularityTracker;

    @InjectMocks
    private ArticleService articleService;

    @Test
    void createShouldSaveAndReturnArticleResponse() {
        OffsetDateTime publishedAt = OffsetDateTime.of(2026, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC);
        OffsetDateTime now = OffsetDateTime.of(2026, 1, 15, 11, 0, 0, 0, ZoneOffset.UTC);
        ArticleCreateRequest request = new ArticleCreateRequest(
                "Modern Media Streaming Architectures",
                "An overview of adaptive bitrate streaming.",
                "Elena Rostova",
                publishedAt
        );

        when(articleRepository.save(any(Article.class))).thenAnswer(invocation -> {
            Article saved = invocation.getArgument(0);
            saved.setId(1L);
            saved.setCreatedAt(now);
            saved.setUpdatedAt(now);
            return saved;
        });

        ArticleResponse response = articleService.create(request);

        ArgumentCaptor<Article> captor = ArgumentCaptor.forClass(Article.class);
        verify(articleRepository).save(captor.capture());
        Article persisted = captor.getValue();
        assertEquals(request.title(), persisted.getTitle());
        assertEquals(request.content(), persisted.getContent());
        assertEquals(request.author(), persisted.getAuthor());
        assertEquals(request.publishedAt(), persisted.getPublishedAt());

        assertEquals(1L, response.id());
        assertEquals(request.title(), response.title());
        assertEquals(request.content(), response.content());
        assertEquals(request.author(), response.author());
        assertEquals(publishedAt, response.publishedAt());
        assertEquals(now, response.createdAt());
        assertEquals(now, response.updatedAt());
    }

    @Test
    void getAllShouldReturnOrderedArticleResponses() {
        OffsetDateTime newerPublishedAt = OffsetDateTime.of(2026, 1, 16, 10, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime olderPublishedAt = OffsetDateTime.of(2026, 1, 15, 10, 0, 0, 0, ZoneOffset.UTC);

        Article newer = createArticle(2L, "Newer", "New content", "Author B", newerPublishedAt);
        Article older = createArticle(1L, "Older", "Old content", "Author A", olderPublishedAt);
        when(articleRepository.findAllByOrderByPublishedAtDescIdDesc()).thenReturn(List.of(newer, older));

        List<ArticleResponse> responses = articleService.getAll();

        verify(articleRepository).findAllByOrderByPublishedAtDescIdDesc();
        assertEquals(2, responses.size());
        assertEquals(2L, responses.get(0).id());
        assertEquals("Newer", responses.get(0).title());
        assertEquals(1L, responses.get(1).id());
        assertEquals("Older", responses.get(1).title());
    }

    @Test
    void getByIdShouldReturnArticleResponseWhenFound() {
        OffsetDateTime publishedAt = OffsetDateTime.of(2026, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC);
        ArticleResponse cached = new ArticleResponse(
                10L, "Title", "Content", "Author", publishedAt, publishedAt, publishedAt
        );
        when(articleCacheService.getById(10L)).thenReturn(cached);

        ArticleResponse response = articleService.getById(10L);

        assertEquals(10L, response.id());
        assertEquals("Title", response.title());
        assertEquals("Content", response.content());
        assertEquals("Author", response.author());
        assertEquals(publishedAt, response.publishedAt());
        assertEquals(publishedAt, response.createdAt());
        assertEquals(publishedAt, response.updatedAt());
        verify(articleCacheService).getById(10L);
        verify(popularityTracker).recordView(ContentType.ARTICLE, 10L);
    }

    @Test
    void getByIdShouldThrowResourceNotFoundExceptionWhenMissing() {
        when(articleCacheService.getById(99L)).thenThrow(new ResourceNotFoundException("Article not found: 99"));

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> articleService.getById(99L)
        );

        assertEquals("Article not found: 99", exception.getMessage());
        verify(popularityTracker, never()).recordView(any(), any());
    }

    @Test
    void updateShouldModifySaveAndReturnArticleResponse() {
        OffsetDateTime originalPublishedAt = OffsetDateTime.of(2026, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC);
        OffsetDateTime updatedPublishedAt = OffsetDateTime.of(2026, 1, 16, 12, 0, 0, 0, ZoneOffset.UTC);
        Article existing = createArticle(5L, "Old Title", "Old Content", "Old Author", originalPublishedAt);
        ArticleUpdateRequest request = new ArticleUpdateRequest(
                "Updated Title",
                "Updated Content",
                "Updated Author",
                updatedPublishedAt
        );

        when(articleRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(articleRepository.saveAndFlush(existing)).thenReturn(existing);

        ArticleResponse response = articleService.update(5L, request);

        verify(articleRepository).saveAndFlush(existing);
        assertEquals(5L, response.id());
        assertEquals("Updated Title", response.title());
        assertEquals("Updated Content", response.content());
        assertEquals("Updated Author", response.author());
        assertEquals(updatedPublishedAt, response.publishedAt());
    }

    @Test
    void updateShouldThrowResourceNotFoundExceptionWhenMissing() {
        ArticleUpdateRequest request = new ArticleUpdateRequest(
                "Updated Title",
                "Updated Content",
                "Updated Author",
                OffsetDateTime.of(2026, 1, 16, 12, 0, 0, 0, ZoneOffset.UTC)
        );
        when(articleRepository.findById(404L)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> articleService.update(404L, request)
        );

        assertEquals("Article not found: 404", exception.getMessage());
        verify(articleRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteShouldRemoveArticleAndPopularityEntryWhenFound() {
        OffsetDateTime publishedAt = OffsetDateTime.of(2026, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC);
        Article existing = createArticle(7L, "Title", "Content", "Author", publishedAt);
        when(articleRepository.findById(7L)).thenReturn(Optional.of(existing));

        articleService.delete(7L);

        verify(articleRepository).delete(existing);
        verify(popularityTracker).removeContent(ContentType.ARTICLE, 7L);
    }

    @Test
    void deleteShouldThrowResourceNotFoundExceptionWhenMissing() {
        when(articleRepository.findById(404L)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> articleService.delete(404L)
        );

        assertEquals("Article not found: 404", exception.getMessage());
        verify(articleRepository, never()).delete(any());
        verify(popularityTracker, never()).removeContent(any(), any());
    }

    private Article createArticle(Long id, String title, String content, String author, OffsetDateTime publishedAt) {
        Article article = new Article(title, content, author, publishedAt);
        article.setId(id);
        article.setCreatedAt(publishedAt);
        article.setUpdatedAt(publishedAt);
        return article;
    }
}
