package com.learningplatform.learning.application;

import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.learning.application.port.AccessLog;
import com.learningplatform.learning.domain.AccessRecord;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class UsageReportService {

    private final AccessLog accessLog;
    private final ContentCatalog catalog;

    public UsageReportService(AccessLog accessLog, ContentCatalog catalog) {
        this.accessLog = Objects.requireNonNull(accessLog);
        this.catalog = Objects.requireNonNull(catalog);
    }

    public UsageReport usageReport(Actor actor, Instant from, Instant to) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("A report period cannot end (%s) before it starts (%s)".formatted(to, from));
        }
        Map<ResourceRef, Integer> opens = new LinkedHashMap<>();
        Map<ResourceRef, Set<UserId>> students = new LinkedHashMap<>();
        for (AccessRecord record : accessLog.findBetween(from, to)) {
            opens.merge(record.resource(), 1, Integer::sum);
            students.computeIfAbsent(record.resource(), ignored -> new HashSet<>()).add(record.student());
        }
        List<UsageLine> lines = new ArrayList<>();
        opens.forEach((resource, count) -> lines.add(new UsageLine(resource,
                catalog.find(resource).map(ResourceSummary::title).orElse("(removed)"), count, students.get(resource).size())));
        lines.sort(Comparator.comparingInt(UsageLine::opens).reversed().thenComparing(UsageLine::title));
        return new UsageReport(from, to, lines);
    }
}
