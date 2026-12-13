package com.learningplatform.content.application.port;

import com.learningplatform.content.api.StorageReference;

import java.net.URI;
import java.time.Duration;

/**
 * Where videos and documents live (SRS 9.3: never in the database). The store hands out short-lived signed links,
 * so files go between the browser and the store directly, not through the API server.
 */
public interface FileStorage {

    /** Where the browser sends a new file with an HTTP PUT. */
    URI uploadLink(StorageReference location, Duration validFor);

    /** Where the file is read with an HTTP GET. */
    URI downloadLink(StorageReference location, Duration validFor);
}
