package com.mediaportal.cms.analytics.dto;

import com.mediaportal.cms.common.ContentType;

public record PopularContentItemResponse(
        ContentType contentType,
        Long contentId,
        String title,
        long views
) {
}
