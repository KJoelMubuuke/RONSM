package com.learningplatform.content.api;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.ResourceType;

import java.time.Year;
import java.util.Locale;
import java.util.Optional;

/**
 * One search for browsing, filtering and keyword search (FR-010, FR-011, FR-021, FR-031 to FR-033,
 * FR-040, FR-053 to FR-056). Start from {@link #everything()} and narrow it:
 * {@code ContentQuery.everything().ofType(QUESTION_PAPER).inSubject(maths).inYear(Year.of(2023))}.
 */
public record ContentQuery(Optional<ResourceType> type, Optional<EducationLevelId> educationLevel,
                           Optional<SubjectId> subject, Optional<TopicId> topic, Optional<Year> year,
                           Optional<ExaminationType> examinationType, Optional<String> keyword) {

    public static ContentQuery everything() {
        return new ContentQuery(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    public ContentQuery ofType(ResourceType value) {
        return new ContentQuery(Optional.of(value), educationLevel, subject, topic, year, examinationType, keyword);
    }

    public ContentQuery atLevel(EducationLevelId value) {
        return new ContentQuery(type, Optional.of(value), subject, topic, year, examinationType, keyword);
    }

    public ContentQuery inSubject(SubjectId value) {
        return new ContentQuery(type, educationLevel, Optional.of(value), topic, year, examinationType, keyword);
    }

    public ContentQuery onTopic(TopicId value) {
        return new ContentQuery(type, educationLevel, subject, Optional.of(value), year, examinationType, keyword);
    }

    public ContentQuery inYear(Year value) {
        return new ContentQuery(type, educationLevel, subject, topic, Optional.of(value), examinationType, keyword);
    }

    public ContentQuery ofExaminationType(ExaminationType value) {
        return new ContentQuery(type, educationLevel, subject, topic, year, Optional.of(value), keyword);
    }

    /** Case-insensitive match on title or description. */
    public ContentQuery matching(String value) {
        return new ContentQuery(type, educationLevel, subject, topic, year, examinationType,
                Optional.of(value.strip().toLowerCase(Locale.ROOT)));
    }

    public boolean matches(ResourceSummary resource) {
        return type.map(wanted -> wanted == resource.ref().type()).orElse(true)
                && educationLevel.map(wanted -> wanted.equals(resource.educationLevel())).orElse(true)
                && subject.map(wanted -> wanted.equals(resource.subject())).orElse(true)
                && topic.map(wanted -> resource.topic().map(wanted::equals).orElse(false)).orElse(true)
                && year.map(wanted -> resource.year().map(wanted::equals).orElse(false)).orElse(true)
                && examinationType.map(wanted -> resource.examinationType().map(wanted::equals).orElse(false)).orElse(true)
                && keyword.map(word -> (resource.title() + " " + resource.description()).toLowerCase(Locale.ROOT).contains(word))
                        .orElse(true);
    }
}
