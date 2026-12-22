package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ResourceAccessed;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.learning.application.port.AccessLog;
import com.learningplatform.learning.application.port.LessonProgressRepository;
import com.learningplatform.learning.domain.AccessRecord;
import com.learningplatform.learning.domain.LessonProgress;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Viewing history and lesson progress (SRS 6.7: FR-014, FR-059, FR-060, FR-061). */
public final class ProgressService {

    private final AccessLog accessLog;
    private final LessonProgressRepository lessonProgress;
    private final ContentCatalog catalog;
    private final Clock clock;

    public ProgressService(AccessLog accessLog, LessonProgressRepository lessonProgress, ContentCatalog catalog, Clock clock) {
        this.accessLog = Objects.requireNonNull(accessLog);
        this.lessonProgress = Objects.requireNonNull(lessonProgress);
        this.catalog = Objects.requireNonNull(catalog);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Event handler: Content let a student open a resource (FR-059). Wired to the event bus in bootstrap. */
    public void recordAccess(ResourceAccessed event) {
        accessLog.append(new AccessRecord(event.user(), event.resource(), event.occurredAt()));
    }

    /** FR-060: each resource once, at its latest access, newest first. */
    public List<RecentItem> recentlyAccessed(Actor actor, int limit) {
        actor.requireAnyOf(Role.STUDENT);
        Map<ResourceRef, Instant> latest = new LinkedHashMap<>();
        for (AccessRecord record : accessLog.findByStudent(actor.userId())) {
            latest.merge(record.resource(), record.at(), (a, b) -> a.isAfter(b) ? a : b);
        }
        List<Map.Entry<ResourceRef, Instant>> newestFirst = new ArrayList<>(latest.entrySet());
        newestFirst.sort(Map.Entry.<ResourceRef, Instant>comparingByValue(Comparator.reverseOrder()));

        List<RecentItem> items = new ArrayList<>();
        for (Map.Entry<ResourceRef, Instant> entry : newestFirst) {
            if (items.size() == limit) {
                break;
            }
            Optional<ResourceSummary> summary = catalog.find(entry.getKey());
            if (summary.isEmpty()) {
                continue; // removed from the catalogue entirely
            }
            Optional<LessonProgress> progress = lessonProgress.find(actor.userId(), entry.getKey());
            items.add(new RecentItem(entry.getKey(), summary.get().title(), entry.getValue(),
                    progress.map(LessonProgress::position),
                    progress.map(LessonProgress::isCompleted).orElse(false)));
        }
        return items;
    }

    /** FR-014: remember where the student stopped. */
    public void savePosition(Actor actor, ResourceRef lesson, Duration position) {
        LessonProgress progress = progressFor(actor, lesson);
        Duration length = catalog.find(lesson).flatMap(ResourceSummary::duration).orElseThrow();
        if (position.compareTo(length) > 0) {
            throw new IllegalArgumentException("Position %s is past the end of the lesson (%s)".formatted(position, length));
        }
        progress.recordPosition(position, clock.instant());
        lessonProgress.save(progress);
    }

    /** FR-061. */
    public void markCompleted(Actor actor, ResourceRef lesson) {
        LessonProgress progress = progressFor(actor, lesson);
        progress.markCompleted(clock.instant());
        lessonProgress.save(progress);
    }

    public Optional<LessonProgressView> lessonProgress(Actor actor, ResourceRef lesson) {
        actor.requireAnyOf(Role.STUDENT);
        return lessonProgress.find(actor.userId(), lesson).map(LessonProgressView::of);
    }

    /** Existing progress, or new progress for a lesson the student has opened (A-28). */
    private LessonProgress progressFor(Actor actor, ResourceRef lesson) {
        actor.requireAnyOf(Role.STUDENT);
        if (lesson.type() != ResourceType.LESSON) {
            throw new IllegalArgumentException("Progress is kept for lessons only, not " + lesson);
        }
        catalog.find(lesson).orElseThrow(() -> new NotFoundException("No lesson " + lesson));
        boolean opened = accessLog.findByStudent(actor.userId()).stream().anyMatch(record -> record.resource().equals(lesson));
        if (!opened) {
            throw new IllegalStateException("Open the lesson before saving progress: " + lesson);
        }
        return lessonProgress.find(actor.userId(), lesson)
                .orElseGet(() -> new LessonProgress(actor.userId(), lesson, clock.instant()));
    }

    /** A-50: the account was erased, so what the student opened and how far they got go too. */
    public void forget(UserId user) {
        accessLog.forget(user);
        lessonProgress.forget(user);
    }
}
