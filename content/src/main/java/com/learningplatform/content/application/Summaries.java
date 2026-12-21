package com.learningplatform.content.application;

import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.guide.PremiumGuide;
import com.learningplatform.content.domain.lesson.Lesson;
import com.learningplatform.content.domain.material.AcademicMaterial;
import com.learningplatform.content.domain.paper.QuestionPaper;

import java.util.Optional;

/** Turns a domain resource into the read-only summary handed outside the module. */
public final class Summaries {

    private Summaries() {
    }

    public static ResourceSummary of(Resource resource) {
        Lesson lesson = resource instanceof Lesson found ? found : null;
        AcademicMaterial material = resource instanceof AcademicMaterial found ? found : null;
        QuestionPaper paper = resource instanceof QuestionPaper found ? found : null;
        PremiumGuide guide = resource instanceof PremiumGuide found ? found : null;

        return new ResourceSummary(
                resource.ref(),
                resource.details().title(),
                resource.details().description(),
                resource.status(),
                resource.details().classification().educationLevel(),
                resource.details().classification().subject(),
                resource.details().classification().topic(),
                resource.accessLevel(),
                resource.price(),
                resource.details().source().attribution(),
                resource.publishedAt(),
                resource.updatedAt(),
                resource.featured(),
                resource.isDownloadable(),
                Optional.ofNullable(lesson).map(found -> found.media().duration()),
                Optional.ofNullable(material).map(AcademicMaterial::materialType),
                Optional.ofNullable(paper).map(QuestionPaper::examinationType),
                Optional.ofNullable(paper).flatMap(QuestionPaper::year),
                Optional.ofNullable(guide).flatMap(PremiumGuide::questionPaper).map(QuestionPaperId::toRef),
                guide != null && guide.previewLocation().isPresent(),
                documentSize(resource),
                lesson != null && lesson.media().transcript().isPresent());
    }

    /** SRS 13.3: the size of a material's, paper's or guide's file; a lesson is streamed and has none. */
    private static Optional<Long> documentSize(Resource resource) {
        return switch (resource) {
            case AcademicMaterial material -> Optional.of(material.file().sizeBytes());
            case QuestionPaper paper -> Optional.of(paper.file().sizeBytes());
            case PremiumGuide guide -> Optional.of(guide.file().sizeBytes());
            default -> Optional.empty();
        };
    }
}
