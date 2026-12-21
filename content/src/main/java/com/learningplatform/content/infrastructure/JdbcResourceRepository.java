package com.learningplatform.content.infrastructure;

import com.learningplatform.content.api.AcademicMaterialId;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.Classification;
import com.learningplatform.content.api.ContentOrigin;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.ContentSource;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.DocumentFormat;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.LessonId;
import com.learningplatform.content.api.LessonMedia;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.PremiumGuideId;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.ResourceState;
import com.learningplatform.content.domain.guide.PremiumGuide;
import com.learningplatform.content.domain.lesson.Lesson;
import com.learningplatform.content.domain.material.AcademicMaterial;
import com.learningplatform.content.domain.paper.QuestionPaper;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

import static java.util.stream.Collectors.joining;

/**
 * All four resource types in PostgreSQL, table {@code content.resource}, keyed by type and id like
 * {@link ResourceRef}. Only metadata and storage keys are kept, never the files (SRS 9.3).
 */
public final class JdbcResourceRepository implements ResourceRepository {

    private static final List<String> COLUMNS = List.of(
            "type", "id", "created_by", "created_at",
            "title", "description", "education_level_id", "subject_id", "topic_id", "origin", "attribution",
            "access_level", "price_amount", "price_currency", "status", "distribution_rights_confirmed", "featured",
            "updated_at", "published_at",
            "video_key", "duration_nanos", "transcript_key",
            "material_type",
            "examination_type", "exam_year",
            "file_key", "file_format", "file_size_bytes",
            "question_paper_id", "preview_key", "preview_format", "preview_size_bytes");

    private static final String UPSERT = "insert into content.resource (" + String.join(", ", COLUMNS) + ")"
            + " values (" + COLUMNS.stream().map(column -> ":" + column).collect(joining(", ")) + ")"
            + " on conflict (type, id) do update set "
            + COLUMNS.stream().filter(column -> !column.equals("type") && !column.equals("id"))
                    .map(column -> column + " = excluded." + column).collect(joining(", "));

    private static final RowMapper<Resource> RESOURCE = JdbcResourceRepository::read;

    private final JdbcClient jdbc;

    public JdbcResourceRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Resource resource) {
        Map<String, Object> row = new HashMap<>();
        COLUMNS.forEach(column -> row.put(column, null)); // what a type does not use stays null
        ResourceDetails details = resource.details();
        row.put("type", resource.ref().type().name());
        row.put("id", resource.ref().id());
        row.put("created_by", resource.createdBy().value());
        row.put("created_at", utc(resource.createdAt()));
        row.put("title", details.title());
        row.put("description", details.description());
        row.put("education_level_id", details.classification().educationLevel().value());
        row.put("subject_id", details.classification().subject().value());
        row.put("topic_id", details.classification().topic().map(TopicId::value).orElse(null));
        row.put("origin", details.source().origin().name());
        row.put("attribution", details.source().attribution());
        row.put("access_level", resource.accessLevel().name());
        row.put("price_amount", resource.price().map(Money::amount).orElse(null));
        row.put("price_currency", resource.price().map(price -> price.currency().getCurrencyCode()).orElse(null));
        row.put("status", resource.status().name());
        row.put("distribution_rights_confirmed", resource.distributionRightsConfirmed());
        row.put("featured", resource.featured());
        row.put("updated_at", utc(resource.updatedAt()));
        row.put("published_at", resource.publishedAt().map(JdbcResourceRepository::utc).orElse(null));

        switch (resource) {
            case Lesson lesson -> {
                row.put("video_key", lesson.media().video().key());
                row.put("duration_nanos", lesson.media().duration().toNanos());
                row.put("transcript_key", lesson.media().transcript().map(StorageReference::key).orElse(null));
            }
            case AcademicMaterial material -> {
                row.put("material_type", material.materialType().name());
                putDocument(row, "file", material.file());
            }
            case QuestionPaper paper -> {
                row.put("examination_type", paper.examinationType().name());
                row.put("exam_year", paper.year().map(Year::getValue).orElse(null));
                putDocument(row, "file", paper.file());
            }
            case PremiumGuide guide -> {
                row.put("question_paper_id", guide.questionPaper().map(QuestionPaperId::value).orElse(null));
                putDocument(row, "file", guide.file());
                guide.preview().ifPresent(preview -> putDocument(row, "preview", preview));
            }
            default -> throw new IllegalArgumentException("No table columns for " + resource.getClass().getName());
        }

        jdbc.sql(UPSERT).params(row).update();
    }

    @Override
    public Optional<Resource> find(ResourceRef ref) {
        return jdbc.sql("select * from content.resource where type = :type and id = :id")
                .param("type", ref.type().name())
                .param("id", ref.id())
                .query(RESOURCE).optional();
    }

    @Override
    public List<Resource> findAll() {
        return jdbc.sql("select * from content.resource").query(RESOURCE).list();
    }

    @Override
    public List<Resource> findPublished(ContentQuery query, long skip, int limit) {
        Map<String, Object> values = new HashMap<>(Map.of("skip", skip, "limit", limit));
        String where = published(query, values);
        return jdbc.sql("select * from content.resource where " + where
                        + " order by published_at desc nulls last, id limit :limit offset :skip")
                .params(values).query(RESOURCE).list();
    }

    @Override
    public long countPublished(ContentQuery query) {
        Map<String, Object> values = new HashMap<>();
        String where = published(query, values);
        return jdbc.sql("select count(*) from content.resource where " + where).params(values).query(Long.class).single();
    }

    @Override
    public List<Year> yearsOfPublishedPapers() {
        return jdbc.sql("select distinct exam_year from content.resource where status = 'PUBLISHED'"
                        + " and type = 'QUESTION_PAPER' and exam_year is not null order by exam_year desc")
                .query(Integer.class).list().stream().map(Year::of).toList();
    }

    /**
     * The conditions of a query, as {@link ContentQuery#matches} means them. Every value is a bound parameter, put in
     * {@code values}; the text holds only fixed column names. The status is written out so its indexes are used (V3).
     */
    private static String published(ContentQuery query, Map<String, Object> values) {
        List<String> conditions = new ArrayList<>(List.of("status = 'PUBLISHED'"));
        BiConsumer<String, Object> equal = (column, value) -> {
            conditions.add(column + " = :" + column);
            values.put(column, value);
        };
        BiConsumer<String, List<UUID>> anyOf = (column, ids) -> {
            conditions.add(ids.isEmpty() ? "false" : column + " in (:" + column + ")");
            values.put(column, ids);
        };
        query.type().ifPresent(type -> equal.accept("type", type.name()));
        query.educationLevel().ifPresent(level -> equal.accept("education_level_id", level.value()));
        query.subjects().ifPresent(subjects -> anyOf.accept("subject_id", subjects.stream().map(SubjectId::value).toList()));
        query.topic().ifPresent(topic -> equal.accept("topic_id", topic.value()));
        query.year().ifPresent(year -> equal.accept("exam_year", year.getValue()));
        query.examinationType().ifPresent(type -> equal.accept("examination_type", type.name()));
        query.accessLevel().ifPresent(access -> equal.accept("access_level", access.name()));
        query.materialType().ifPresent(type -> equal.accept("material_type", type.name()));
        query.papers().ifPresent(papers -> anyOf.accept("question_paper_id", papers.stream().map(QuestionPaperId::value).toList()));
        if (query.featured()) {
            conditions.add("featured");
        }
        query.keyword().ifPresent(word -> {
            conditions.add("position(:keyword in lower(title || ' ' || description)) > 0");
            values.put("keyword", word);
        });
        return String.join(" and ", conditions);
    }

    private static Resource read(ResultSet row, int number) throws SQLException {
        UUID id = row.getObject("id", UUID.class);
        ResourceDetails details = new ResourceDetails(
                row.getString("title"),
                row.getString("description"),
                new Classification(
                        new EducationLevelId(row.getObject("education_level_id", UUID.class)),
                        new SubjectId(row.getObject("subject_id", UUID.class)),
                        Optional.ofNullable(row.getObject("topic_id", UUID.class)).map(TopicId::new)),
                new ContentSource(ContentOrigin.valueOf(row.getString("origin")), row.getString("attribution")));
        AccessLevel accessLevel = AccessLevel.valueOf(row.getString("access_level"));
        UserId createdBy = new UserId(row.getObject("created_by", UUID.class));
        Instant createdAt = instant(row, "created_at");
        BigDecimal priceAmount = row.getBigDecimal("price_amount");
        ResourceState state = new ResourceState(
                priceAmount == null
                        ? Optional.empty()
                        : Optional.of(new Money(priceAmount, Currency.getInstance(row.getString("price_currency")))),
                PublicationStatus.valueOf(row.getString("status")),
                row.getBoolean("distribution_rights_confirmed"),
                row.getBoolean("featured"),
                instant(row, "updated_at"),
                Optional.ofNullable(row.getObject("published_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));

        return switch (ResourceType.valueOf(row.getString("type"))) {
            case LESSON -> Lesson.restore(new LessonId(id), details, accessLevel,
                    new LessonMedia(
                            new StorageReference(row.getString("video_key")),
                            Duration.ofNanos(row.getLong("duration_nanos")),
                            Optional.ofNullable(row.getString("transcript_key")).map(StorageReference::new)),
                    createdBy, createdAt, state);
            case ACADEMIC_MATERIAL -> AcademicMaterial.restore(new AcademicMaterialId(id), details, accessLevel,
                    MaterialType.valueOf(row.getString("material_type")), document(row, "file"), createdBy, createdAt, state);
            case QUESTION_PAPER -> QuestionPaper.restore(new QuestionPaperId(id), details,
                    ExaminationType.valueOf(row.getString("examination_type")),
                    Optional.ofNullable(row.getObject("exam_year", Integer.class)).map(Year::of).orElse(null),
                    document(row, "file"), createdBy, createdAt, state);
            case PREMIUM_GUIDE -> PremiumGuide.restore(new PremiumGuideId(id), details,
                    Optional.ofNullable(row.getObject("question_paper_id", UUID.class)).map(QuestionPaperId::new).orElse(null),
                    document(row, "file"),
                    row.getString("preview_key") == null ? null : document(row, "preview"),
                    createdBy, createdAt, state);
        };
    }

    private static void putDocument(Map<String, Object> row, String prefix, DocumentFile document) {
        row.put(prefix + "_key", document.location().key());
        row.put(prefix + "_format", document.format().name());
        row.put(prefix + "_size_bytes", document.sizeBytes());
    }

    private static DocumentFile document(ResultSet row, String prefix) throws SQLException {
        return new DocumentFile(
                new StorageReference(row.getString(prefix + "_key")),
                DocumentFormat.valueOf(row.getString(prefix + "_format")),
                row.getLong(prefix + "_size_bytes"));
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getObject(column, OffsetDateTime.class).toInstant();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
