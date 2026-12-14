package com.learningplatform.content.api;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.Optional;

/**
 * Read-only view of any resource: what lists, cards and detail screens display (FR-012, FR-036, FR-042,
 * SRS 8.2-8.4) and what other modules need (Commerce reads price and status).
 * Type-specific fields are empty for the types they do not apply to.
 */
public record ResourceSummary(
        ResourceRef ref,
        String title,
        String description,
        PublicationStatus status,
        EducationLevelId educationLevel,
        SubjectId subject,
        Optional<TopicId> topic,
        AccessLevel accessLevel,
        Optional<Money> price,
        String source,
        Optional<Instant> publishedAt,
        Instant updatedAt,
        boolean featured,
        boolean downloadable,
        Optional<Duration> duration,
        Optional<MaterialType> materialType,
        Optional<ExaminationType> examinationType,
        Optional<Year> year,
        Optional<ResourceRef> questionPaper,
        boolean previewAvailable,
        Optional<Long> sizeBytes,
        boolean transcriptAvailable) {

    public boolean isPublished() {
        return status == PublicationStatus.PUBLISHED;
    }
}
