package com.learningplatform.content.application;

import com.learningplatform.content.api.DocumentFormat;
import com.learningplatform.content.api.PreparedUpload;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.api.UploadKind;
import com.learningplatform.content.application.port.FileStorage;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Role;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Files through signed links (SRS 9.3): creators and administrators get a link to upload a file (SRS 14.2 step 30),
 * and a resource that may be opened gets a link to read it (the access check is ContentAccessService's).
 */
public final class FileStorageService {

    /** A-37: time to send a large video on a slow connection. */
    static final Duration UPLOAD_TIME = Duration.ofHours(1);
    /** A-37: a player or viewer keeps reading the file while a long lesson plays. */
    static final Duration VIEWING_TIME = Duration.ofHours(3);
    /** A-37: a download starts at once. */
    static final Duration DOWNLOAD_TIME = Duration.ofMinutes(15);

    private record Format(String folder, String extension, Optional<DocumentFormat> document) {
    }

    /** FR-022, FR-023 (A-14), A-37: the formats each kind of file may have, by content type. */
    private static final Map<UploadKind, Map<String, Format>> FORMATS = Map.of(
            UploadKind.VIDEO, Map.of("video/mp4", new Format("videos", "mp4", Optional.empty())),
            UploadKind.DOCUMENT, Map.of(
                    "application/pdf", new Format("documents", "pdf", Optional.of(DocumentFormat.PDF)),
                    "image/png", new Format("documents", "png", Optional.of(DocumentFormat.PNG)),
                    "image/jpeg", new Format("documents", "jpg", Optional.of(DocumentFormat.JPEG))),
            UploadKind.TRANSCRIPT, Map.of("text/vtt", new Format("transcripts", "vtt", Optional.empty())));

    private final FileStorage storage;
    private final Clock clock;

    public FileStorageService(FileStorage storage, Clock clock) {
        this.storage = storage;
        this.clock = clock;
    }

    /** SRS 4.2, 4.3, 14.2: a new place for the file, with a link to send it there. */
    public PreparedUpload prepareUpload(Actor actor, UploadKind kind, String contentType) {
        actor.requireAnyOf(Role.CONTENT_CREATOR, Role.ADMINISTRATOR);
        Format format = FORMATS.get(kind).get(normalised(contentType));
        if (format == null) {
            throw new IllegalArgumentException("A " + kind.name().toLowerCase(Locale.ROOT) + " must be one of "
                    + String.join(", ", FORMATS.get(kind).keySet().stream().sorted().toList()) + ", not " + contentType);
        }
        StorageReference location = new StorageReference(format.folder() + "/" + UUID.randomUUID() + "." + format.extension());
        URI link = storage.uploadLink(location, UPLOAD_TIME);
        return new PreparedUpload(location, link, clock.instant().plus(UPLOAD_TIME), format.document());
    }

    /** FR-013, FR-024, FR-034, FR-043: to watch or read a file the actor may open. */
    public URI viewingLink(StorageReference location) {
        return storage.downloadLink(location, VIEWING_TIME);
    }

    /** FR-025, FR-035: to download a file the actor may download. */
    public URI downloadLink(StorageReference location) {
        return storage.downloadLink(location, DOWNLOAD_TIME);
    }

    /** "Application/PDF; charset=binary" is "application/pdf". */
    private static String normalised(String contentType) {
        return contentType == null ? "" : contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
    }
}
