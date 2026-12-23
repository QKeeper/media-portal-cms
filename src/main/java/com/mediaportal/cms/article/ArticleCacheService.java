package com.mediaportal.cms.article;

import com.mediaportal.cms.article.dto.ArticleResponse;
import com.mediaportal.cms.common.CacheNames;
import com.mediaportal.cms.common.exception.ResourceNotFoundException;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ArticleCacheService {

    private final ArticleRepository articleRepository;

    public ArticleCacheService(ArticleRepository articleRepository) {
        this.articleRepository = articleRepository;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.ARTICLES, key = "#id")
    public ArticleResponse getById(Long id) {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found: " + id));
        return toResponse(article);
    }

    static ArticleResponse toResponse(Article article) {
        return new ArticleResponse(
                article.getId(),
                article.getTitle(),
                article.getContent(),
                article.getAuthor(),
                article.getPublishedAt(),
                article.getCreatedAt(),
                article.getUpdatedAt()
        );
    }
}
