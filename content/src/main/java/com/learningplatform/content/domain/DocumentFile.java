package com.learningplatform.content.domain;

import java.util.Objects;

/** An uploaded document. The size is kept so the app can show it before downloading (SRS 13.3). */
public record DocumentFile(StorageReference location, DocumentFormat format, long sizeBytes) {

    public DocumentFile {
        Objects.requireNonNull(location, "Document location must not be null");
        Objects.requireNonNull(format, "Document format must not be null (supported: PDF, PNG, JPEG)");
        if (sizeBytes <= 0) {
            throw new IllegalArgumentException("Document size must be positive");
        }
    }
}
