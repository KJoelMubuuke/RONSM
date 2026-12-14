package com.learningplatform.restapi.learning;

import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.learning.application.ProgressService;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * What a student opened and how far they got (SRS 6.7). Opening a resource through Content records it
 * (ResourceAccessed, FR-059); these endpoints read it back.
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
}
