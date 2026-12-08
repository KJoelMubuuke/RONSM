package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.ResourceRef;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressServiceTest {

    private final LearningFixture fx = new LearningFixture();
    private final ProgressService progress = fx.progress;

    private List<ResourceRef> recent(int limit) {
        return progress.recentlyAccessed(fx.student, limit).stream().map(RecentItem::resource).toList();
    }

    @Nested
    class History { // FR-059, FR-060

        @Test
        void openingAResourceRecordsIt() {
            fx.opens(fx.student, fx.ohmsLaw);

            RecentItem item = progress.recentlyAccessed(fx.student, 10).getFirst();
            assertEquals(fx.ohmsLaw, item.resource());
            assertEquals("Ohm's law", item.title());
            assertEquals(fx.clock.instant(), item.lastAccessedAt());
        }

        @Test
        void recentResourcesAreNewestFirstAndListedOnce() {
            fx.opens(fx.student, fx.ohmsLaw);
            fx.opens(fx.student, fx.paper);
            fx.opens(fx.student, fx.ohmsLaw);

            assertEquals(List.of(fx.ohmsLaw, fx.paper), recent(10));
        }

        @Test
        void theListIsLimited() {
            fx.opens(fx.student, fx.ohmsLaw);
            fx.opens(fx.student, fx.circuits);
            fx.opens(fx.student, fx.paper);

            assertEquals(List.of(fx.paper, fx.circuits), recent(2));
        }

        @Test
        void studentsSeeOnlyTheirOwnHistory() {
            fx.opens(fx.otherStudent, fx.ohmsLaw);

            assertEquals(List.of(), recent(10));
        }

        @Test
        void historyBelongsToStudents() { // FR-059 "a registered student"
            assertThrows(AccessDeniedException.class, () -> progress.recentlyAccessed(fx.creator, 10));
        }
    }
}
