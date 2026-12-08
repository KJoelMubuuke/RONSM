package com.learningplatform.content.domain.material;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.util.Objects;
import java.util.UUID;

public record AcademicMaterialId(UUID value) {

    public AcademicMaterialId {
        Objects.requireNonNull(value, "AcademicMaterialId value must not be null");
    }

    public static AcademicMaterialId generate() {
        return new AcademicMaterialId(UUID.randomUUID());
    }

    public ResourceRef toRef() {
        return new ResourceRef(ResourceType.ACADEMIC_MATERIAL, value);
    }
}
