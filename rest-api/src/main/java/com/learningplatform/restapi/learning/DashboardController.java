package com.learningplatform.restapi.learning;

import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.learning.application.DashboardService;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The student's dashboard (FR-062, SRS 6.7, 8.1): what the home screen shows of their own learning, in one request. */
@RestController
@Transactional
@RequestMapping("/api/learning")
class DashboardController {

    private final DashboardService dashboard;
    private final ContentQueryService catalog;

    DashboardController(DashboardService dashboard, ContentQueryService catalog) {
        this.dashboard = dashboard;
        this.catalog = catalog;
    }

    @GetMapping("/dashboard")
    LearningJson.Dashboard dashboard(Actor actor) {
        return LearningJson.Dashboard.of(dashboard.dashboard(actor), catalog);
    }
}
