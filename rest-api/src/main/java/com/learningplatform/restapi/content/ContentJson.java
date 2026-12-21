package com.learningplatform.restapi.content;

import com.learningplatform.content.api.Classification;
import com.learningplatform.content.api.ContentOrigin;
import com.learningplatform.content.api.ContentSource;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.DocumentFormat;
import com.learningplatform.content.api.ManagedResource;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.Currency;
import java.util.List;
import java.util.Optional;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.oneOf;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * Content as JSON. Ids are UUID text, times are ISO-8601 UTC text, and money is {@code {amount, currency}}.
 * A field that does not apply to a kind of resource, or a choice not made yet, is null.
 */
public final class ContentJson {

    private ContentJson() {
    }

    /** One resource, as lists, cards and detail screens show it (FR-012, FR-036, FR-042, SRS 8.2-8.4). */
    public record Resource(String type, String id, String title, String description, String status,
                           String educationLevelId, String subjectId, String topicId, String accessLevel,
                           Price price, String source, String publishedAt, String updatedAt, boolean featured,
                           boolean downloadable, Long durationSeconds, String materialType, String examinationType,
                           Integer year, String questionPaperId, boolean previewAvailable,
                           Long sizeBytes, boolean transcriptAvailable) {

        public static Resource from(ResourceSummary summary) {
            return new Resource(
                    summary.ref().type().name(),
                    summary.ref().id().toString(),
                    summary.title(),
                    summary.description(),
                    summary.status().name(),
                    summary.educationLevel().value().toString(),
                    summary.subject().value().toString(),
                    summary.topic().map(topic -> topic.value().toString()).orElse(null),
                    summary.accessLevel().name(),
                    summary.price().map(Price::from).orElse(null),
                    summary.source(),
                    summary.publishedAt().map(Instant::toString).orElse(null),
                    summary.updatedAt().toString(),
                    summary.featured(),
                    summary.downloadable(),
                    summary.duration().map(Duration::toSeconds).orElse(null),
                    summary.materialType().map(Enum::name).orElse(null),
                    summary.examinationType().map(Enum::name).orElse(null),
                    summary.year().map(Year::getValue).orElse(null),
                    summary.questionPaper().map(paper -> paper.id().toString()).orElse(null),
                    summary.previewAvailable(),
                    summary.sizeBytes().orElse(null),
                    summary.transcriptAvailable());
        }
    }

    /** One page of a catalogue: its resources, how many match on all pages, and which page this is (A-48). */
    public record Page(List<Resource> items, long total, int page, int size) {
    }

    /**
     * A resource as an administrator manages it (SRS 6.10, 16.1): the resource in any status, its origin (ORIGINAL,
     * TEACHER_CREATED, OFFICIAL_EXAMINATION, THIRD_PARTY or LICENSED) and whether its distribution rights are confirmed.
     */
    public record Managed(Resource resource, String origin, boolean rightsConfirmed) {

        static Managed from(ManagedResource managed) {
            return new Managed(Resource.from(managed.summary()), managed.origin().name(), managed.distributionRightsConfirmed());
        }
    }

    /** FR-042, FR-049: for example {@code {"amount": 5000, "currency": "UGX"}}. */
    public record Price(BigDecimal amount, String currency) {

        static Price from(Money money) {
            return new Price(money.amount(), money.currency().getCurrencyCode());
        }

        Money toMoney(String field) {
            String code = required(currency, field + ".currency");
            Currency known;
            try {
                known = Currency.getInstance(code);
            } catch (IllegalArgumentException unknown) {
                throw new IllegalArgumentException("Field '" + field + ".currency' is not a currency code: " + code);
            }
            return new Money(required(amount, field + ".amount"), known);
        }
    }

    /**
     * What every upload describes (SRS 14.2 steps 28, 29, 32): title, description, where it sits in the curriculum
     * (the topic is optional) and its source (SRS 16.1).
     */
    public record Details(String title, String description, String educationLevelId, String subjectId,
                          String topicId, String origin, String attribution) {

        ResourceDetails toDetails(String field) {
            String prefix = field.isEmpty() ? "" : field + ".";
            Classification classification = new Classification(
                    new EducationLevelId(id(educationLevelId, prefix + "educationLevelId")),
                    new SubjectId(id(subjectId, prefix + "subjectId")),
                    Optional.ofNullable(topicId).map(topic -> new TopicId(id(topic, prefix + "topicId"))));
            ContentSource source = new ContentSource(oneOf(ContentOrigin.class, origin, prefix + "origin"),
                    required(attribution, prefix + "attribution"));
            return new ResourceDetails(required(title, prefix + "title"), description, classification, source);
        }
    }

    /**
     * A file already in storage (SRS 9.3: files are never kept in the database): its storage key, format (PDF, PNG
     * or JPEG, FR-022, FR-023) and size, which the app shows before a download (SRS 13.3).
     */
    public record File(String storageKey, String format, Long sizeBytes) {

        DocumentFile toFile(String field) {
            return new DocumentFile(new StorageReference(required(storageKey, field + ".storageKey")),
                    oneOf(DocumentFormat.class, format, field + ".format"), required(sizeBytes, field + ".sizeBytes"));
        }
    }

    /**
     * Permission to open a resource: where its video or file is, and {@code url}, a short-lived signed link to it
     * in file storage (SRS 9.3, A-37).
     */
    public record Delivery(String type, String id, String storageKey, boolean downloadAllowed, String url) {
    }

    /** FR-043: where a premium guide's free sample is, with a short-lived signed link to it (A-37). */
    public record Preview(String storageKey, String url) {
    }
}
