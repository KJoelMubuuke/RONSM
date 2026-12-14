package com.learningplatform.restapi.learning;

import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.ProfileView;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.learning.application.DashboardService;
import com.learningplatform.restapi.content.ContentJson;
import com.learningplatform.restapi.http.Fields;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

/** The student's dashboard (FR-062, SRS 6.7, 8.1): what the home screen shows of their own learning, in one request. */
@RestController
@Transactional
@RequestMapping("/api/learning")
class DashboardController {

    private final DashboardService dashboard;
    private final ContentQueryService catalog;
    private final ProfileService profiles;

    DashboardController(DashboardService dashboard, ContentQueryService catalog, ProfileService profiles) {
        this.dashboard = dashboard;
        this.catalog = catalog;
        this.profiles = profiles;
    }

    @GetMapping("/dashboard")
    LearningJson.Dashboard dashboard(Actor actor) {
        return LearningJson.Dashboard.of(dashboard.dashboard(actor), catalog);
    }

    /**
     * FR-058, SRS 8.1: published resources at the user's class and in their preferred subjects, newest first, of one
     * kind if {@code type} is given; as many as {@code limit}, ten unless asked, as {@code /api/content/recent}. A
     * user who chose no class gets none.
     */
    @GetMapping("/recommended")
    List<ContentJson.Resource> recommended(Actor actor, @RequestParam(required = false) String type,
                                           @RequestParam(defaultValue = "10") int limit) {
        int count = Fields.positive(limit, "limit");
        Optional<ResourceType> kind = Optional.ofNullable(type).map(value -> Fields.oneOf(ResourceType.class, value, "type"));
        ProfileView profile = profiles.profileOf(actor);
        if (profile.educationLevel().isEmpty()) {
            return List.of();
        }
        EducationLevelId level = profile.educationLevel().get();
        List<ResourceSummary> found = kind
                .map(only -> catalog.recommendedFor(level, profile.preferredSubjects(), only, count))
                .orElseGet(() -> catalog.recommendedFor(level, profile.preferredSubjects(), count));
        return found.stream().map(ContentJson.Resource::from).toList();
    }
}
