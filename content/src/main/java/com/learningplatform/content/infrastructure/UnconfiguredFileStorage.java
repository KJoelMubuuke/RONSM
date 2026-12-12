package com.learningplatform.content.infrastructure;

import com.learningplatform.content.api.FileStorageNotConfiguredException;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.application.port.FileStorage;

import java.net.URI;
import java.time.Duration;

/** Used while no storage is configured: everything else works, and uploading or opening a file says why it cannot. */
public final class UnconfiguredFileStorage implements FileStorage {

    @Override
    public URI uploadLink(StorageReference location, Duration validFor) {
        throw new FileStorageNotConfiguredException();
    }

    @Override
    public URI downloadLink(StorageReference location, Duration validFor) {
        throw new FileStorageNotConfiguredException();
    }
}
