package com.mediaportal.cms.article;

import com.mediaportal.cms.analytics.PopularityTracker;
import com.mediaportal.cms.article.dto.ArticleCreateRequest;
import com.mediaportal.cms.article.dto.ArticleResponse;
import com.mediaportal.cms.article.dto.ArticleUpdateRequest;
import com.mediaportal.cms.common.CacheNames;
import com.mediaportal.cms.common.ContentType;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ArticleService {

    private final ArticleRepository articleRepository;
    private final ArticleCacheService articleCacheService;
    private final PopularityTracker popularityTracker;

    public ArticleService(
            ArticleRepository articleRepository,
            ArticleCacheService articleCacheService,
            PopularityTracker popularityTracker
    ) {
        this.articleRepository = articleRepository;
        this.articleCacheService = articleCacheService;
        this.popularityTracker = popularityTracker;
    }

    @Transactional
    public ArticleResponse create(ArticleCreateRequest request) {
        Article article = new Article(
                request.title(),
                request.content(),
                request.author(),
                request.publishedAt()
        );
        Article saved = articleRepository.save(article);
        return ArticleCacheService.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ArticleResponse> getAll() {
        return articleRepository.findAllByOrderByPublishedAtDescIdDesc()
                .stream()
                .map(ArticleCacheService::toResponse)
                .toList();
    }

    public ArticleResponse getById(Long id) {
        ArticleResponse response = articleCacheService.getById(id);
        popularityTracker.recordView(ContentType.ARTICLE, id);
        return response;
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.ARTICLES, key = "#id")
    public ArticleResponse update(Long id, ArticleUpdateRequest request) {
        Article article = findEntityOrThrow(id);
        article.setTitle(request.title());
        article.setContent(request.content());
        article.setAuthor(request.author());
        article.setPublishedAt(request.publishedAt());
        Article saved = articleRepository.saveAndFlush(article);
        return ArticleCacheService.toResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.ARTICLES, key = "#id")
    public void delete(Long id) {
        Article article = findEntityOrThrow(id);
        articleRepository.delete(article);
        popularityTracker.removeContent(ContentType.ARTICLE, id);
    }

    private Article findEntityOrThrow(Long id) {
        return articleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found: " + id));
    }
}
