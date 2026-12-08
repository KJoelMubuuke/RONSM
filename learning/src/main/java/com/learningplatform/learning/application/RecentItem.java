package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * One line of "recently accessed" (FR-060). For lessons it also says where to resume (FR-014) and whether
 * the lesson is completed (FR-061).
 */
public record RecentItem(ResourceRef resource, String title, Instant lastAccessedAt, Optional<Duration> resumeAt,
                         boolean completed) {
}
