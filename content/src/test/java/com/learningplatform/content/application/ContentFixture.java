package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.Classification;
import com.learningplatform.content.api.ContentOrigin;
import com.learningplatform.content.api.ContentSource;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.DocumentFormat;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.LessonMedia;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.infrastructure.InMemoryResourceRepository;
import com.learningplatform.content.infrastructure.InMemoryReviewPolicy;
import com.learningplatform.curriculum.api.CurriculumCatalog;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.entitlements.api.EntitlementQueries;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Wires the content module with its real in-memory repository, plus simple stand-ins for the
 * other modules it talks to (Curriculum and Entitlements), so tests stay inside this module.
 */
final class ContentFixture {

    final MutableClock clock = new MutableClock(Instant.parse("2026-04-01T08:00:00Z"));
    final InMemoryResourceRepository resources = new InMemoryResourceRepository();
    final List<DomainEvent> events = new ArrayList<>();
    final List<AuditEntry> audit = new ArrayList<>();
    private final Set<String> grants = new HashSet<>();
    private final Set<UserId> passHolders = new HashSet<>();

    final EducationLevelId s4 = EducationLevelId.generate();
    final EducationLevelId s6 = EducationLevelId.generate();
    final SubjectId physics = SubjectId.generate();
    final SubjectId mathematics = SubjectId.generate();
    final TopicId electricity = TopicId.generate();
    final TopicId probability = TopicId.generate();
    private final Map<TopicId, SubjectId> topics = Map.of(electricity, physics, probability, mathematics);

    final Actor admin = new Actor(UserId.generate(), Role.ADMINISTRATOR);
    final Actor creator = new Actor(UserId.generate(), Role.CONTENT_CREATOR);
    final Actor otherCreator = new Actor(UserId.generate(), Role.CONTENT_CREATOR);
    final Actor student = new Actor(UserId.generate(), Role.STUDENT);

    final CurriculumCatalog curriculum = new CurriculumCatalog() {
        @Override
        public boolean educationLevelExists(EducationLevelId id) {
            return id.equals(s4) || id.equals(s6);
        }

        @Override
        public boolean subjectExists(SubjectId id) {
            return id.equals(physics) || id.equals(mathematics);
        }

        @Override
        public boolean topicBelongsToSubject(TopicId topic, SubjectId subject) {
            return subject.equals(topics.get(topic));
        }
    };

    final EntitlementQueries entitlements = new EntitlementQueries() {
        @Override
        public boolean hasAccess(UserId user, ResourceRef resource) {
            return grants.contains(user.value() + "|" + resource);
        }

        @Override
        public boolean canOpen(UserId user, ResourceRef resource) {
            return hasAccess(user, resource) || resource.type() == ResourceType.LESSON && passHolders.contains(user);
        }

        @Override
        public Optional<Instant> lessonPassEnds(UserId user) {
            return Optional.empty();
        }

        @Override
        public List<ResourceRef> resourcesOf(UserId user) {
            return List.of();
        }

        @Override
        public List<UserId> holdersOf(ResourceRef resource) {
            return List.of();
        }
    };

    final ContentAuthoringService authoring = new ContentAuthoringService(resources, curriculum, audit::add, clock);
    final PublicationService publication = new PublicationService(resources, new InMemoryReviewPolicy(), events::add, audit::add, clock);
    final ContentAccessService access = new ContentAccessService(resources, entitlements, events::add, clock);
    final ContentQueryService queries = new ContentQueryService(resources);

    void entitle(Actor actor, ResourceRef resource) {
        grants.add(actor.userId().value() + "|" + resource);
    }

    /** A-52: the student holds a running lesson pass. */
    void givePass(Actor actor) {
        passHolders.add(actor.userId());
    }

    // ---- building blocks ----

    ResourceDetails details(String title, EducationLevelId level, SubjectId subject, TopicId topic) {
        Classification classification = topic == null ? Classification.of(level, subject) : Classification.of(level, subject, topic);
        return new ResourceDetails(title, "About " + title, classification,
                new ContentSource(ContentOrigin.OFFICIAL_EXAMINATION, "UNEB"));
    }

    ResourceDetails physicsLessonDetails(String title) {
        return details(title, s4, physics, electricity);
    }

    static LessonMedia video(int minutes) {
        return new LessonMedia(new StorageReference("videos/" + UUID.randomUUID()), Duration.ofMinutes(minutes), Optional.empty());
    }

    static DocumentFile pdf() {
        return new DocumentFile(new StorageReference("documents/" + UUID.randomUUID()), DocumentFormat.PDF, 120_000);
    }

    ResourceRef draftLesson(String title, AccessLevel accessLevel) {
        return authoring.createLesson(creator, new NewLesson(physicsLessonDetails(title), accessLevel, video(15))).toRef();
    }

    /** Walks a draft through review to publication, one minute later than the previous one. */
    ResourceRef publish(ResourceRef ref) {
        clock.advance(Duration.ofMinutes(1));
        publication.submitForReview(admin, ref);
        publication.approve(admin, ref);
        publication.confirmDistributionRights(admin, ref);
        publication.publish(admin, ref);
        return ref;
    }

    ResourceRef publishedFreeLesson(String title) {
        return publish(draftLesson(title, AccessLevel.FREE));
    }

    /** FR-017: a published lesson with a WebVTT transcript (A-37). */
    ResourceRef publishedLessonWithTranscript(String title, AccessLevel accessLevel) {
        LessonMedia media = new LessonMedia(new StorageReference("videos/" + UUID.randomUUID()), Duration.ofMinutes(15),
                Optional.of(new StorageReference("transcripts/" + UUID.randomUUID() + ".vtt")));
        return publish(authoring.createLesson(creator, new NewLesson(physicsLessonDetails(title), accessLevel, media)).toRef());
    }

    /** A-52: a premium lesson has no price of its own; a lesson pass opens it. */
    ResourceRef publishedPremiumLesson(String title) {
        return publish(draftLesson(title, AccessLevel.PREMIUM));
    }

    ResourceRef draftMaterial(String title, AccessLevel accessLevel) {
        return authoring.uploadAcademicMaterial(creator,
                new NewAcademicMaterial(details(title, s4, physics, electricity), accessLevel, MaterialType.NOTES, pdf())).toRef();
    }

    ResourceRef publishedMaterial(String title, MaterialType type, AccessLevel accessLevel) {
        ResourceRef ref = authoring.uploadAcademicMaterial(creator,
                new NewAcademicMaterial(details(title, s4, physics, electricity), accessLevel, type, pdf())).toRef();
        return publish(ref);
    }

    QuestionPaperId publishedPaper(String title, EducationLevelId level, SubjectId subject, Year year) {
        QuestionPaperId id = authoring.uploadQuestionPaper(admin,
                new NewQuestionPaper(details(title, level, subject, null), ExaminationType.PAST_PAPER, year, pdf()));
        publish(id.toRef());
        return id;
    }

    ResourceRef publishedGuide(String title, QuestionPaperId paper, Money price) {
        ResourceRef ref = authoring.createPremiumGuide(creator,
                new NewPremiumGuide(details(title, s6, mathematics, null), paper, pdf(), pdf())).toRef();
        publication.setPrice(admin, ref, price);
        return publish(ref);
    }
}
