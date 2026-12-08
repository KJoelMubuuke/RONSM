package com.learningplatform.content.domain;

import java.util.Objects;

/**
 * Where a video or file lives in object storage or the video service. SRS 9.3: files are never stored in
 * the database; the database keeps metadata and references. Infrastructure turns this key into a
 * short-lived download/stream URL once access has been checked.
 */
public record StorageReference(String key) {

    public StorageReference {
        Objects.requireNonNull(key, "Storage key must not be null");
        if (key.isBlank()) {
            throw new IllegalArgumentException("Storage key must not be blank");
        }
    }
}
