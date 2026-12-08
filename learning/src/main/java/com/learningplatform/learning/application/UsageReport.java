package com.learningplatform.learning.application;

import java.time.Instant;
import java.util.List;

/** SRS 4.3, 6.10, 14.1 "content usage reports": opens in [from, to), most used first. */
public record UsageReport(Instant from, Instant to, List<UsageLine> lines) {

    public UsageReport {
        lines = List.copyOf(lines);
    }
}
