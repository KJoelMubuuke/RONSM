package com.learningplatform.content.domain.material;

import com.learningplatform.content.api.AcademicMaterialId;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.ResourceState;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;

/** Notes, summaries, formula sheets, diagrams (SRS 6.3). Free or premium (FR-028). */
public final class AcademicMaterial extends Resource {

    private final AcademicMaterialId id;
    private final MaterialType materialType;
    private final DocumentFile file;

    public AcademicMaterial(AcademicMaterialId id, ResourceDetails details, AccessLevel accessLevel,
                            MaterialType materialType, DocumentFile file, UserId createdBy, Instant createdAt) {
        super(details, accessLevel, createdBy, createdAt);
        this.id = Objects.requireNonNull(id, "Material id must not be null");
        this.materialType = Objects.requireNonNull(materialType, "Material type must not be null");
        this.file = Objects.requireNonNull(file, "Material file must not be null");
    }

    /** Rebuilds a material read back from storage, at the point of the workflow it had reached (SRS 7.3). */
    public static AcademicMaterial restore(AcademicMaterialId id, ResourceDetails details, AccessLevel accessLevel,
                                           MaterialType materialType, DocumentFile file, UserId createdBy,
                                           Instant createdAt, ResourceState state) {
        AcademicMaterial material = new AcademicMaterial(id, details, accessLevel, materialType, file, createdBy, createdAt);
        material.restoreState(state);
        return material;
    }

    public AcademicMaterialId id() {
        return id;
    }

    public MaterialType materialType() {
        return materialType;
    }

    public DocumentFile file() {
        return file;
    }

    @Override
    public ResourceRef ref() {
        return id.toRef();
    }

    @Override
    public StorageReference contentLocation() {
        return file.location();
    }

    @Override
    public boolean isDownloadable() {
        return true; // FR-025
    }
}
