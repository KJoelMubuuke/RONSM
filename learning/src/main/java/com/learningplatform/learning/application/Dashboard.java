package com.learningplatform.learning.application;

import com.learningplatform.content.api.ResourceSummary;

import java.util.List;

/** FR-062: "a simple dashboard showing recent lessons, saved materials and purchased guides" (SRS 6.7). */
public record Dashboard(List<RecentItem> recent, List<ResourceSummary> saved, List<ResourceSummary> purchased) {

    public Dashboard {
        recent = List.copyOf(recent);
        saved = List.copyOf(saved);
        purchased = List.copyOf(purchased);
    }
}
