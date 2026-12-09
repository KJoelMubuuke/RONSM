package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.ResourceDetails;

/** Input for uploading notes, summaries, formula sheets or diagrams (SRS 6.3, 14.2). */
public record NewAcademicMaterial(ResourceDetails details, AccessLevel accessLevel, MaterialType materialType,
                                  DocumentFile file) {
}
