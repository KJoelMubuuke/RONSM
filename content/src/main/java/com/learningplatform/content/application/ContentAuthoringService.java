package com.learningplatform.content.application;

import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Classification;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.ResourceDetails;
import com.learningplatform.content.domain.guide.PremiumGuide;
import com.learningplatform.content.domain.guide.PremiumGuideId;
import com.learningplatform.content.domain.lesson.Lesson;
import com.learningplatform.content.domain.lesson.LessonId;
import com.learningplatform.content.domain.material.AcademicMaterial;
import com.learningplatform.content.domain.material.AcademicMaterialId;
import com.learningplatform.content.domain.paper.QuestionPaper;
import com.learningplatform.content.domain.paper.QuestionPaperId;
import com.learningplatform.curriculum.api.CurriculumCatalog;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Clock;
import java.util.Objects;

/** Uploading and editing resources (FR-018, FR-027, FR-037, FR-051, SRS 14.2 content upload process). */
public final class ContentAuthoringService {

    private final ResourceRepository resources;
    private final CurriculumCatalog curriculum;
    private final AuditTrail audit;
    private final Clock clock;

    public ContentAuthoringService(ResourceRepository resources, CurriculumCatalog curriculum, AuditTrail audit, Clock clock) {
        this.resources = Objects.requireNonNull(resources);
        this.curriculum = Objects.requireNonNull(curriculum);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    public LessonId createLesson(Actor actor, NewLesson command) {
        ContentPermissions.requireAuthor(actor);
        requireValidClassification(command.details());
        Lesson lesson = new Lesson(LessonId.generate(), command.details(), command.accessLevel(), command.media(),
                actor.userId(), clock.instant());
        resources.save(lesson);
        return lesson.id();
    }

    public AcademicMaterialId uploadAcademicMaterial(Actor actor, NewAcademicMaterial command) {
        ContentPermissions.requireAuthor(actor);
        requireValidClassification(command.details());
        AcademicMaterial material = new AcademicMaterial(AcademicMaterialId.generate(), command.details(),
                command.accessLevel(), command.materialType(), command.file(), actor.userId(), clock.instant());
        resources.save(material);
        return material.id();
    }

    public QuestionPaperId uploadQuestionPaper(Actor actor, NewQuestionPaper command) {
        ContentPermissions.requireAuthor(actor);
        requireValidClassification(command.details());
        QuestionPaper paper = new QuestionPaper(QuestionPaperId.generate(), command.details(), command.examinationType(),
                command.year(), command.file(), actor.userId(), clock.instant());
        resources.save(paper);
        return paper.id();
    }

    /** FR-039: a guide may solve a question paper, which must exist. */
    public PremiumGuideId createPremiumGuide(Actor actor, NewPremiumGuide command) {
        ContentPermissions.requireAuthor(actor);
        requireValidClassification(command.details());
        if (command.questionPaper() != null) {
            resources.find(command.questionPaper().toRef())
                    .filter(QuestionPaper.class::isInstance)
                    .orElseThrow(() -> new NotFoundException("No question paper " + command.questionPaper().value()));
        }
        PremiumGuide guide = new PremiumGuide(PremiumGuideId.generate(), command.details(), command.questionPaper(),
                command.file(), command.preview(), actor.userId(), clock.instant());
        resources.save(guide);
        return guide.id();
    }

    /** Creators edit their own drafts; administrators correct anything not archived (FR-051, SRS 16.2). */
    public void updateDetails(Actor actor, ResourceRef ref, ResourceDetails details) {
        Resource resource = ContentPermissions.require(resources, ref);
        ContentPermissions.requireCanEdit(actor, resource);
        requireValidClassification(details);
        resource.updateDetails(details, clock.instant());
        resources.save(resource);
        if (actor.isAdministrator()) {
            audit.record(new AuditEntry(actor.userId(), "CORRECT", ref.toString(), clock.instant()));
        }
    }

    /** SRS 14.2 step 29: subject, level and topic must come from the curriculum, and the topic must fit the subject. */
    private void requireValidClassification(ResourceDetails details) {
        Classification classification = details.classification();
        if (!curriculum.educationLevelExists(classification.educationLevel())) {
            throw new NotFoundException("No education level " + classification.educationLevel().value());
        }
        if (!curriculum.subjectExists(classification.subject())) {
            throw new NotFoundException("No subject " + classification.subject().value());
        }
        classification.topic().ifPresent(topic -> {
            if (!curriculum.topicBelongsToSubject(topic, classification.subject())) {
                throw new IllegalArgumentException("Topic " + topic.value() + " is not part of the chosen subject");
            }
        });
    }
}
