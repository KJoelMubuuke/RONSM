package com.learningplatform.learning.application;

import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.ResourceRef;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** FR-062 and SRS 6.7: "a simple dashboard showing recent lessons, saved materials and purchased guides". */
class DashboardServiceTest {

    private final LearningFixture fx = new LearningFixture();

    private static List<ResourceRef> refs(List<ResourceSummary> summaries) {
        return summaries.stream().map(ResourceSummary::ref).toList();
    }

    @Test
    void theDashboardShowsRecentSavedAndPurchasedResources() {
        fx.opens(fx.student, fx.ohmsLaw);
        fx.library.save(fx.student, fx.formulaSheet);
        fx.owns(fx.student, fx.guide);

        Dashboard dashboard = fx.dashboard.dashboard(fx.student);

        assertEquals(List.of(fx.ohmsLaw), dashboard.recent().stream().map(RecentItem::resource).toList());
        assertEquals(List.of(fx.formulaSheet), refs(dashboard.saved()));
        assertEquals(List.of(fx.guide), refs(dashboard.purchased()));
    }

    @Test
    void theDashboardShowsAtMostFiveRecentResources() { // A-30
        for (int i = 0; i < 7; i++) {
            fx.opens(fx.student, fx.catalog.lesson("Lesson " + i, java.time.Duration.ofMinutes(10)));
        }

        assertEquals(DashboardService.RECENT_ITEMS, fx.dashboard.dashboard(fx.student).recent().size());
    }

    @Test
    void aNewStudentHasAnEmptyDashboard() {
        Dashboard dashboard = fx.dashboard.dashboard(fx.student);

        assertEquals(List.of(), dashboard.recent());
        assertEquals(List.of(), dashboard.saved());
        assertEquals(List.of(), dashboard.purchased());
    }

    @Test
    void theDashboardIsForStudents() {
        assertThrows(AccessDeniedException.class, () -> fx.dashboard.dashboard(fx.admin));
    }
}
