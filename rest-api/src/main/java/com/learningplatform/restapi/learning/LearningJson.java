package com.learningplatform.restapi.learning;

import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.learning.application.RecentItem;
import com.learningplatform.restapi.content.ContentJson;

import java.time.Duration;
import java.util.Optional;

/** Learning as JSON. Times are ISO-8601 UTC text and viewing positions are whole seconds. */
final class LearningJson {

    private LearningJson() {
    }

    /**
     * One line of the viewing history (FR-059, FR-060): the resource in the catalogue's shape, when it was last
     * opened, where a lesson resumes (FR-014; null until a position is saved) and whether it is completed (FR-061).
     */
    public record Recent(ContentJson.Resource resource, String lastAccessedAt, Long resumeAtSeconds, boolean completed) {

        /** Empty if the resource has left the catalogue since it was opened. */
        static Optional<Recent> of(RecentItem item, ContentQueryService catalog) {
            return catalog.find(item.resource()).map(summary -> new Recent(ContentJson.Resource.from(summary),
                    item.lastAccessedAt().toString(), item.resumeAt().map(Duration::toSeconds).orElse(null),
                    item.completed()));
        }
    }
}
