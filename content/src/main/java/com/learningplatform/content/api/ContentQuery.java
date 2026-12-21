package com.learningplatform.content.api;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.ResourceType;

import java.time.Year;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * One search for browsing, filtering and keyword search (FR-010, FR-011, FR-020, FR-021, FR-028,
 * FR-031 to FR-033, FR-039, FR-040, FR-053 to FR-057). Start from {@link #everything()} and narrow it:
 * {@code ContentQuery.everything().ofType(QUESTION_PAPER).inSubject(maths).inYear(Year.of(2023))}.
 *
 * @param subjects any of these subjects; an empty set matches nothing
 * @param papers   guides that solve any of these question papers; an empty set matches nothing
 * @param featured only featured resources when true, every resource when false
 */
public record ContentQuery(Optional<ResourceType> type, Optional<EducationLevelId> educationLevel,
                           Optional<Set<SubjectId>> subjects, Optional<TopicId> topic, Optional<Year> year,
                           Optional<ExaminationType> examinationType, Optional<AccessLevel> accessLevel,
                           Optional<MaterialType> materialType, Optional<Set<QuestionPaperId>> papers,
                           boolean featured, Optional<String> keyword) {

    public ContentQuery {
        subjects = subjects.map(Set::copyOf);
        papers = papers.map(Set::copyOf);
    }

    public static ContentQuery everything() {
        return new ContentQuery(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), false, Optional.empty());
    }

    public ContentQuery ofType(ResourceType value) {
        return new ContentQuery(Optional.of(value), educationLevel, subjects, topic, year, examinationType, accessLevel,
                materialType, papers, featured, keyword);
    }

    public ContentQuery atLevel(EducationLevelId value) {
        return new ContentQuery(type, Optional.of(value), subjects, topic, year, examinationType, accessLevel,
                materialType, papers, featured, keyword);
    }

    public ContentQuery inSubject(SubjectId value) {
        return inAnyOf(Set.of(value));
    }

    public ContentQuery inAnyOf(Set<SubjectId> values) {
        return new ContentQuery(type, educationLevel, Optional.of(values), topic, year, examinationType, accessLevel,
                materialType, papers, featured, keyword);
    }

    public ContentQuery onTopic(TopicId value) {
        return new ContentQuery(type, educationLevel, subjects, Optional.of(value), year, examinationType, accessLevel,
                materialType, papers, featured, keyword);
    }

    public ContentQuery inYear(Year value) {
        return new ContentQuery(type, educationLevel, subjects, topic, Optional.of(value), examinationType, accessLevel,
                materialType, papers, featured, keyword);
    }

    public ContentQuery ofExaminationType(ExaminationType value) {
        return new ContentQuery(type, educationLevel, subjects, topic, year, Optional.of(value), accessLevel,
                materialType, papers, featured, keyword);
    }

    /** FR-020: free or premium. */
    public ContentQuery withAccess(AccessLevel value) {
        return new ContentQuery(type, educationLevel, subjects, topic, year, examinationType, Optional.of(value),
                materialType, papers, featured, keyword);
    }

    /** FR-028. */
    public ContentQuery ofMaterialType(MaterialType value) {
        return new ContentQuery(type, educationLevel, subjects, topic, year, examinationType, accessLevel,
                Optional.of(value), papers, featured, keyword);
    }

    /** FR-039: the guides that solve any of these papers. */
    public ContentQuery solving(Set<QuestionPaperId> values) {
        return new ContentQuery(type, educationLevel, subjects, topic, year, examinationType, accessLevel,
                materialType, Optional.of(values), featured, keyword);
    }

    /** FR-057. */
    public ContentQuery onlyFeatured() {
        return new ContentQuery(type, educationLevel, subjects, topic, year, examinationType, accessLevel,
                materialType, papers, true, keyword);
    }

    /** Case-insensitive match on title or description. */
    public ContentQuery matching(String value) {
        return new ContentQuery(type, educationLevel, subjects, topic, year, examinationType, accessLevel,
                materialType, papers, featured, Optional.of(value.strip().toLowerCase(Locale.ROOT)));
    }

    public boolean matches(ResourceSummary resource) {
        return type.map(wanted -> wanted == resource.ref().type()).orElse(true)
                && educationLevel.map(wanted -> wanted.equals(resource.educationLevel())).orElse(true)
                && subjects.map(wanted -> wanted.contains(resource.subject())).orElse(true)
                && matches(topic, resource.topic())
                && matches(year, resource.year())
                && matches(examinationType, resource.examinationType())
                && accessLevel.map(wanted -> wanted == resource.accessLevel()).orElse(true)
                && matches(materialType, resource.materialType())
                && papers.map(wanted -> resource.questionPaper().map(paper -> wanted.contains(new QuestionPaperId(paper.id())))
                        .orElse(false)).orElse(true)
                && (!featured || resource.featured())
                && keyword.map(word -> (resource.title() + " " + resource.description()).toLowerCase(Locale.ROOT).contains(word))
                        .orElse(true);
    }

    /** What is not asked for always matches; what is asked for must be there and equal. */
    private static <T> boolean matches(Optional<T> wanted, Optional<T> actual) {
        return wanted.isEmpty() || wanted.equals(actual);
    }
}
