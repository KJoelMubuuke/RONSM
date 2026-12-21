package com.learningplatform.restapi.content;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.ResourceType;

import java.time.Year;
import java.util.List;
import java.util.stream.Collectors;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.oneOf;

/**
 * The query parameters that narrow a catalogue. Every one is optional: {@code type} (LESSON, ACADEMIC_MATERIAL,
 * QUESTION_PAPER, PREMIUM_GUIDE), {@code educationLevelId}, {@code subjectId}, {@code topicId}, {@code year},
 * {@code examinationType}, {@code accessLevel} (FREE, PREMIUM), {@code materialType}, {@code questionPaperId} (the
 * guides that solve it; may be repeated) and {@code keyword} (in the title or description, case ignored).
 */
record CatalogueFilters(String type, String educationLevelId, String subjectId, String topicId, Integer year,
                        String examinationType, String accessLevel, String materialType, List<String> questionPaperId,
                        String keyword) {

    ContentQuery toQuery() {
        ContentQuery query = ContentQuery.everything();
        if (type != null) {
            query = query.ofType(oneOf(ResourceType.class, type, "type"));
        }
        if (educationLevelId != null) {
            query = query.atLevel(new EducationLevelId(id(educationLevelId, "educationLevelId")));
        }
        if (subjectId != null) {
            query = query.inSubject(new SubjectId(id(subjectId, "subjectId")));
        }
        if (topicId != null) {
            query = query.onTopic(new TopicId(id(topicId, "topicId")));
        }
        if (year != null) {
            query = query.inYear(Year.of(year));
        }
        if (examinationType != null) {
            query = query.ofExaminationType(oneOf(ExaminationType.class, examinationType, "examinationType"));
        }
        if (accessLevel != null) {
            query = query.withAccess(oneOf(AccessLevel.class, accessLevel, "accessLevel"));
        }
        if (materialType != null) {
            query = query.ofMaterialType(oneOf(MaterialType.class, materialType, "materialType"));
        }
        if (questionPaperId != null) {
            query = query.solving(questionPaperId.stream()
                    .map(paper -> new QuestionPaperId(id(paper, "questionPaperId"))).collect(Collectors.toSet()));
        }
        if (keyword != null && !keyword.isBlank()) {
            query = query.matching(keyword);
        }
        return query;
    }
}
