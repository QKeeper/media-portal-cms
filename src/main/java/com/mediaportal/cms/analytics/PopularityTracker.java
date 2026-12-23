package com.mediaportal.cms.analytics;

import com.mediaportal.cms.common.ContentType;

public interface PopularityTracker {

    void recordView(ContentType contentType, Long contentId);

    void removeContent(ContentType contentType, Long contentId);
}
