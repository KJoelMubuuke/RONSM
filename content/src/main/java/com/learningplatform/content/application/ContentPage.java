package com.learningplatform.content.application;

import com.learningplatform.content.api.ResourceSummary;

import java.util.List;

/** One page of a catalogue, and how many resources there are on all its pages (NFR-002, A-48). */
public record ContentPage(List<ResourceSummary> items, long total) {

    /** The most resources one page may hold. */
    public static final int MAX_SIZE = 100;

    public ContentPage {
        items = List.copyOf(items);
    }
}
