package com.learningplatform.restapi.content;

import com.learningplatform.restapi.http.Fields;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.util.Map;

/**
 * Where each resource lives: {@code /api/content/{kind}/{id}}, with the kinds {@code lessons}, {@code materials},
 * {@code question-papers} and {@code premium-guides} (SRS 2.2). An unknown kind is 404 and a malformed id 400.
 */
public final class ResourcePaths {

    private static final Map<String, ResourceType> KINDS = Map.of(
            "lessons", ResourceType.LESSON,
            "materials", ResourceType.ACADEMIC_MATERIAL,
            "question-papers", ResourceType.QUESTION_PAPER,
            "premium-guides", ResourceType.PREMIUM_GUIDE);

    private ResourcePaths() {
    }

    public static ResourceRef ref(String kind, String id) {
        ResourceType type = KINDS.get(kind);
        if (type == null) {
            throw new NotFoundException("No kind of resource '" + kind
                    + "': use lessons, materials, question-papers or premium-guides");
        }
        return new ResourceRef(type, Fields.id(id, "id"));
    }

    public static String path(ResourceRef ref) {
        String kind = KINDS.entrySet().stream()
                .filter(entry -> entry.getValue() == ref.type())
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
        return "/api/content/" + kind + "/" + ref.id();
    }
}
