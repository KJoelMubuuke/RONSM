package com.learningplatform.content.application.port;

import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Year;
import java.util.List;
import java.util.Optional;

/** One store for all four resource types, because they share the workflow and the catalogue. */
public interface ResourceRepository {

    void save(Resource resource);

    Optional<Resource> find(ResourceRef ref);

    List<Resource> findAll();

    /** The published resources the query asks for, newest first, always in the same order, so pages never overlap. */
    List<Resource> findPublished(ContentQuery query, long skip, int limit);

    long countPublished(ContentQuery query);

    /** FR-033: each year that has a published question paper, once, newest first. */
    List<Year> yearsOfPublishedPapers();
}
