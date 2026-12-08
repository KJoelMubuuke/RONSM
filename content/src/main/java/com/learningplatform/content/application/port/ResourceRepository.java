package com.learningplatform.content.application.port;

import com.learningplatform.content.domain.Resource;
import com.learningplatform.sharedkernel.ResourceRef;

import java.util.List;
import java.util.Optional;

/** One store for all four resource types, because they share the workflow and the catalogue. */
public interface ResourceRepository {

    void save(Resource resource);

    Optional<Resource> find(ResourceRef ref);

    List<Resource> findAll();
}
