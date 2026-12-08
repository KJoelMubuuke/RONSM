package com.learningplatform.content.api;

import com.learningplatform.sharedkernel.ResourceRef;

import java.util.List;
import java.util.Optional;

/**
 * What other modules may ask the Content module. Commerce reads price and status before selling;
 * Learning and Support check that a resource exists and is published.
 */
public interface ContentCatalog {

    /** Any resource, whatever its status. Callers check {@link ResourceSummary#isPublished()} when it matters. */
    Optional<ResourceSummary> find(ResourceRef ref);

    /** Published resources only, newest first. */
    List<ResourceSummary> search(ContentQuery query);
}
