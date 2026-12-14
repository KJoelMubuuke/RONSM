package com.learningplatform.restapi.learning;

import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.learning.application.ProgressService;
import com.learningplatform.restapi.content.ResourcePaths;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

import static com.learningplatform.restapi.http.Fields.required;

/**
 * What a student opened and how far they got (SRS 6.7). Opening a resource through Content records it
 * (ResourceAccessed, FR-059); these endpoints read it back, keep where a lesson resumes
 * (FR-014) and mark lessons completed (FR-061).
 */
@RestController
@Transactional
@RequestMapping("/api/learning")
class ProgressController {

    private final ProgressService progress;
    private final ContentQueryService catalog;

    ProgressController(ProgressService progress, ContentQueryService catalog) {
        this.progress = progress;
        this.catalog = catalog;
    }

    /** FR-059, FR-060: every resource the student opened, each once at its latest opening, newest first. */
    @GetMapping("/history")
    List<LearningJson.Recent> history(Actor actor) {
        return progress.recentlyAccessed(actor, Integer.MAX_VALUE).stream()
                .flatMap(item -> LearningJson.Recent.of(item, catalog).stream())
                .toList();
    }

    /** FR-014, FR-061. */
    @GetMapping("/lessons/{id}/progress")
    LearningJson.Progress progress(Actor actor, @PathVariable String id) {
        ResourceRef lesson = lesson(id);
        catalog.find(lesson).orElseThrow(() -> new NotFoundException("No lesson " + id));
        return progress.lessonProgress(actor, lesson).map(LearningJson.Progress::of)
                .orElseGet(() -> LearningJson.Progress.none(lesson));
    }

    /** FR-014: only for a lesson the student opened (A-28), and not past its end. */
    @PutMapping("/lessons/{id}/position")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void savePosition(Actor actor, @PathVariable String id, @RequestBody LearningJson.Position body) {
        progress.savePosition(actor, lesson(id),
                Duration.ofSeconds(required(body.positionSeconds(), "positionSeconds")));
    }

    /** FR-061: once completed, a lesson stays completed from its first completion (A-31). */
    @PostMapping("/lessons/{id}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void complete(Actor actor, @PathVariable String id) {
        progress.markCompleted(actor, lesson(id));
    }

    private static ResourceRef lesson(String id) {
        return ResourcePaths.ref("lessons", id);
    }
}
