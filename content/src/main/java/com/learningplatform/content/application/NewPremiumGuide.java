package com.learningplatform.content.application;

import com.learningplatform.content.domain.DocumentFile;
import com.learningplatform.content.domain.ResourceDetails;
import com.learningplatform.content.domain.paper.QuestionPaperId;

/**
 * Input for creating a premium guide (SRS 6.5). {@code questionPaper} and {@code preview} may be null.
 * The price is set separately by an administrator (FR-049).
 */
public record NewPremiumGuide(ResourceDetails details, QuestionPaperId questionPaper, DocumentFile file,
                              DocumentFile preview) {
}
