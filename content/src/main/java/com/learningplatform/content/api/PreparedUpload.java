package com.learningplatform.content.api;

import java.net.URI;
import java.time.Instant;
import java.util.Optional;

/**
 * Where to send a new file, and until when (SRS 14.2 step 30). The browser sends the file there with an HTTP PUT,
 * then gives {@code location} (and, for a document, {@code format}) when it creates the resource.
 */
public record PreparedUpload(StorageReference location, URI uploadUrl, Instant expiresAt, Optional<DocumentFormat> format) {
}
