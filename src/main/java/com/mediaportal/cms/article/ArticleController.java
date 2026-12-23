package com.mediaportal.cms.article;

import com.mediaportal.cms.article.dto.ArticleCreateRequest;
import com.mediaportal.cms.article.dto.ArticleResponse;
import com.mediaportal.cms.article.dto.ArticleUpdateRequest;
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
@RequestMapping("/api/v1/articles")
@Tag(name = "Articles")
public class ArticleController {

    private final ArticleService articleService;

    public ArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new article")
    public ArticleResponse create(@Valid @RequestBody ArticleCreateRequest request) {
        return articleService.create(request);
    }

    @GetMapping
    @Operation(summary = "List all articles ordered by publication date descending")
    public List<ArticleResponse> getAll() {
        return articleService.getAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an article by ID")
    public ArticleResponse getById(@PathVariable Long id) {
        return articleService.getById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing article")
    public ArticleResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ArticleUpdateRequest request
    ) {
        return articleService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an article by ID")
    public void delete(@PathVariable Long id) {
        articleService.delete(id);
    }
}
