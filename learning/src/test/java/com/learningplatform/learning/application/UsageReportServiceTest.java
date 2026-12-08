package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.AccessDeniedException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 4.3, 14.1: administrators view content usage reports. */
class UsageReportServiceTest {

    private final LearningFixture fx = new LearningFixture();

    @Test
    void theReportCountsOpensAndDistinctStudentsPerResourceInThePeriod() {
        fx.opens(fx.student, fx.ohmsLaw);                       // before the period
        Instant from = fx.clock.instant().plusSeconds(1);
        fx.opens(fx.student, fx.ohmsLaw);
        fx.opens(fx.student, fx.ohmsLaw);
        fx.opens(fx.otherStudent, fx.ohmsLaw);
        fx.opens(fx.student, fx.paper);
        Instant to = fx.clock.instant().plusSeconds(1);
        fx.clock.advance(Duration.ofDays(1));
        fx.opens(fx.otherStudent, fx.paper);                    // after the period

        UsageReport report = fx.usage.usageReport(fx.admin, from, to);

        assertEquals(List.of(new UsageLine(fx.ohmsLaw, "Ohm's law", 3, 2),
                        new UsageLine(fx.paper, "UNEB Physics 2023", 1, 1)),
                report.lines());
    }

    @Test
    void onlyAdministratorsSeeUsageReports() {
        Instant now = fx.clock.instant();

        assertThrows(AccessDeniedException.class, () -> fx.usage.usageReport(fx.creator, now, now));
    }

    @Test
    void aReportPeriodMustNotEndBeforeItStarts() {
        Instant now = fx.clock.instant();

        assertThrows(IllegalArgumentException.class, () -> fx.usage.usageReport(fx.admin, now, now.minusSeconds(1)));
    }
}
