package com.learningplatform.curriculum.application;

import com.learningplatform.curriculum.api.CurriculumCatalog;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.EducationLevelView;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.SubjectView;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.curriculum.api.TopicView;
import com.learningplatform.curriculum.application.port.EducationLevelRepository;
import com.learningplatform.curriculum.application.port.SubjectRepository;
import com.learningplatform.curriculum.application.port.TopicRepository;
import com.learningplatform.curriculum.domain.EducationLevel;
import com.learningplatform.curriculum.domain.Names;
import com.learningplatform.curriculum.domain.Subject;
import com.learningplatform.curriculum.domain.Topic;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Use cases for managing the curriculum (SRS 4.3, 5, 6.10). Only administrators change it;
 * anyone may read it. Also answers other modules' questions through {@link CurriculumCatalog}.
 */
public final class CurriculumService implements CurriculumCatalog {

    private final EducationLevelRepository levels;
    private final SubjectRepository subjects;
    private final TopicRepository topics;
    private final AuditTrail audit;
    private final Clock clock;

    public CurriculumService(EducationLevelRepository levels, SubjectRepository subjects, TopicRepository topics,
                             AuditTrail audit, Clock clock) {
        this.levels = Objects.requireNonNull(levels);
        this.subjects = Objects.requireNonNull(subjects);
        this.topics = Objects.requireNonNull(topics);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    // ---- Education levels (SRS 5.1, 6.10) ----

    public EducationLevelId addEducationLevel(Actor actor, String code, String name, SecondaryStage stage) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        EducationLevel level = new EducationLevel(EducationLevelId.generate(), code, name, stage);
        requireUniqueLevelCode(level.code(), null);
        levels.save(level);
        record(actor, "ADD_EDUCATION_LEVEL", level.code());
        return level.id();
    }

    public void editEducationLevel(Actor actor, EducationLevelId id, String code, String name, SecondaryStage stage) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        EducationLevel level = levels.findById(id)
                .orElseThrow(() -> new NotFoundException("No education level " + id.value()));
        requireUniqueLevelCode(Names.require(code, "Education level code"), id);
        level.edit(code, name, stage);
        levels.save(level);
        record(actor, "EDIT_EDUCATION_LEVEL", level.code());
    }

    public List<EducationLevelView> educationLevels() {
        return levels.findAll().stream()
                .map(level -> new EducationLevelView(level.id(), level.code(), level.name(), level.stage()))
                .sorted(Comparator.comparing(EducationLevelView::code))
                .toList();
    }

    // ---- Subjects (SRS 5.2, 6.10, 21.6) ----

    public SubjectId createSubject(Actor actor, String name) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        Subject subject = new Subject(SubjectId.generate(), name);
        requireUniqueSubjectName(subject.name(), null);
        subjects.save(subject);
        record(actor, "CREATE_SUBJECT", subject.name());
        return subject.id();
    }

    public void renameSubject(Actor actor, SubjectId id, String newName) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        Subject subject = subjects.findById(id).orElseThrow(() -> new NotFoundException("No subject " + id.value()));
        requireUniqueSubjectName(Names.require(newName, "Subject name"), id);
        subject.rename(newName);
        subjects.save(subject);
        record(actor, "RENAME_SUBJECT", subject.name());
    }

    public List<SubjectView> subjects() {
        return subjects.findAll().stream()
                .map(subject -> new SubjectView(subject.id(), subject.name()))
                .sorted(Comparator.comparing(SubjectView::name))
                .toList();
    }

    // ---- Topics (SRS 5.2, 10.2) ----

    public TopicId createTopic(Actor actor, SubjectId subjectId, String name) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        if (!subjectExists(subjectId)) {
            throw new NotFoundException("No subject " + subjectId.value());
        }
        Topic topic = new Topic(TopicId.generate(), subjectId, name);
        requireUniqueTopicName(subjectId, topic.name(), null);
        topics.save(topic);
        record(actor, "CREATE_TOPIC", topic.name());
        return topic.id();
    }

    public void renameTopic(Actor actor, TopicId id, String newName) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        Topic topic = topics.findById(id).orElseThrow(() -> new NotFoundException("No topic " + id.value()));
        requireUniqueTopicName(topic.subjectId(), Names.require(newName, "Topic name"), id);
        topic.rename(newName);
        topics.save(topic);
        record(actor, "RENAME_TOPIC", topic.name());
    }

    public List<TopicView> topicsOf(SubjectId subjectId) {
        return topics.findBySubject(subjectId).stream()
                .map(topic -> new TopicView(topic.id(), topic.subjectId(), topic.name()))
                .sorted(Comparator.comparing(TopicView::name))
                .toList();
    }

    // ---- CurriculumCatalog: questions other modules ask ----

    @Override
    public boolean educationLevelExists(EducationLevelId id) {
        return levels.findById(id).isPresent();
    }

    @Override
    public boolean subjectExists(SubjectId id) {
        return subjects.findById(id).isPresent();
    }

    @Override
    public boolean topicBelongsToSubject(TopicId topic, SubjectId subject) {
        return topics.findById(topic).map(found -> found.subjectId().equals(subject)).orElse(false);
    }

    // ---- uniqueness rules (assumptions A-02, A-03, A-04) ----

    private void requireUniqueLevelCode(String code, EducationLevelId except) {
        boolean taken = levels.findAll().stream()
                .anyMatch(other -> !other.id().equals(except) && Names.comparable(other.code()).equals(Names.comparable(code)));
        if (taken) {
            throw new ConflictException("Education level code already exists: " + code);
        }
    }

    private void requireUniqueSubjectName(String name, SubjectId except) {
        boolean taken = subjects.findAll().stream()
                .anyMatch(other -> !other.id().equals(except) && Names.comparable(other.name()).equals(Names.comparable(name)));
        if (taken) {
            throw new ConflictException("Subject already exists: " + name);
        }
    }

    private void requireUniqueTopicName(SubjectId subjectId, String name, TopicId except) {
        boolean taken = topics.findBySubject(subjectId).stream()
                .anyMatch(other -> !other.id().equals(except) && Names.comparable(other.name()).equals(Names.comparable(name)));
        if (taken) {
            throw new ConflictException("Topic already exists in this subject: " + name);
        }
    }

    private void record(Actor actor, String action, String target) {
        audit.record(new AuditEntry(actor.userId(), action, target, clock.instant()));
    }
}
