package com.learningplatform.content.domain;

/**
 * Supported document formats: PDF (FR-022, Must have) and images (FR-023, Should have).
 * Assumption A-14: PNG and JPEG are the "approved" image formats until the SRS says otherwise.
 */
public enum DocumentFormat {
    PDF,
    PNG,
    JPEG
}
