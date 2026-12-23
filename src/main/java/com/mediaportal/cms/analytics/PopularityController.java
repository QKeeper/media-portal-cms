package com.mediaportal.cms.analytics;

import com.mediaportal.cms.analytics.dto.PopularContentItemResponse;
import com.mediaportal.cms.common.ContentType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/popular")
@Validated
@Tag(name = "Popularity Analytics")
public class PopularityController {

    private final PopularityService popularityService;

    public PopularityController(PopularityService popularityService) {
        this.popularityService = popularityService;
    }

    @GetMapping
    @Operation(summary = "Get most popular content in the last hour")
    public List<PopularContentItemResponse> getTopPopular(
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit,
            @RequestParam(required = false) ContentType type
    ) {
        return popularityService.getTopPopular(limit, type);
    }
}
