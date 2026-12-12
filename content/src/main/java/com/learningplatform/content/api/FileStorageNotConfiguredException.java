package com.learningplatform.content.api;

/** The platform has no file storage yet: its address and keys are not set (see the Dockerfile). */
public class FileStorageNotConfiguredException extends RuntimeException {

    public FileStorageNotConfiguredException() {
        super("File storage is not set up yet: set PLATFORM_STORAGE_ENDPOINT, PLATFORM_STORAGE_BUCKET, "
                + "PLATFORM_STORAGE_ACCESS_KEY and PLATFORM_STORAGE_SECRET_KEY");
    }
}
