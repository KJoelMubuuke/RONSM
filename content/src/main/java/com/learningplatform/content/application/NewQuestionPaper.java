package com.learningplatform.content.application;

import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.ResourceDetails;

import java.time.Year;

/** Input for uploading a question paper (FR-037). {@code year} may be null where it does not apply. */
public record NewQuestionPaper(ResourceDetails details, ExaminationType examinationType, Year year, DocumentFile file) {
}
