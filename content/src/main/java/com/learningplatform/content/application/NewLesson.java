package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.domain.ResourceDetails;
import com.learningplatform.content.domain.lesson.LessonMedia;

/** Input for uploading a lesson (FR-018, SRS 14.2). Commands carry the domain's own value objects. */
public record NewLesson(ResourceDetails details, AccessLevel accessLevel, LessonMedia media) {
}
