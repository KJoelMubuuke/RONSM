package com.learningplatform.content.application;

import com.learningplatform.content.api.DocumentFormat;
import com.learningplatform.content.api.PreparedUpload;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.api.UploadKind;
import com.learningplatform.content.application.port.FileStorage;
import com.learningplatform.sharedkernel.AccessDeniedException;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Uploading and opening files through signed links (SRS 9.3, 14.2 steps 30 and 34, FR-022, FR-023). */
class FileStorageServiceTest {

    private final ContentFixture fx = new ContentFixture();
    private final List<String> asked = new ArrayList<>();
    private final FileStorage storage = new FileStorage() {
        @Override
        public URI uploadLink(StorageReference location, Duration validFor) {
            asked.add("PUT " + location.key() + " " + validFor);
            return URI.create("https://store.test/put/" + location.key());
        }

        @Override
        public URI downloadLink(StorageReference location, Duration validFor) {
            asked.add("GET " + location.key() + " " + validFor);
            return URI.create("https://store.test/get/" + location.key());
        }
    };
    private final FileStorageService files = new FileStorageService(storage, fx.clock);

    /** SRS 4.2, 4.3, 14.2 step 30: creators and administrators upload. */
    @Test
    void creatorsAndAdministratorsGetALinkToUploadADocument() {
        PreparedUpload upload = files.prepareUpload(fx.creator, UploadKind.DOCUMENT, "application/pdf");

        assertTrue(upload.location().key().matches("documents/[0-9a-f-]{36}\\.pdf"), upload.location().key());
        assertEquals(Optional.of(DocumentFormat.PDF), upload.format());
        assertEquals(URI.create("https://store.test/put/" + upload.location().key()), upload.uploadUrl());
        assertEquals(fx.clock.instant().plus(FileStorageService.UPLOAD_TIME), upload.expiresAt());
        assertEquals(List.of("PUT " + upload.location().key() + " PT1H"), asked);
        files.prepareUpload(fx.admin, UploadKind.DOCUMENT, "application/pdf");
    }

    @Test
    void studentsDoNotUpload() {
        assertThrows(AccessDeniedException.class, () -> files.prepareUpload(fx.student, UploadKind.DOCUMENT, "application/pdf"));
        assertEquals(List.of(), asked);
    }

    /** FR-022, FR-023 (A-14), A-37: PDF, PNG and JPEG documents, MP4 videos and WebVTT transcripts. */
    @Test
    void eachKindOfFileHasItsFormats() {
        assertEquals(Optional.of(DocumentFormat.PNG), files.prepareUpload(fx.creator, UploadKind.DOCUMENT, "image/png").format());
        assertEquals(Optional.of(DocumentFormat.JPEG), files.prepareUpload(fx.creator, UploadKind.DOCUMENT, "image/jpeg").format());
        assertEquals(Optional.of(DocumentFormat.PDF), files.prepareUpload(fx.creator, UploadKind.DOCUMENT, "Application/PDF; charset=binary").format());

        PreparedUpload video = files.prepareUpload(fx.creator, UploadKind.VIDEO, "video/mp4");
        PreparedUpload transcript = files.prepareUpload(fx.creator, UploadKind.TRANSCRIPT, "text/vtt");

        assertTrue(video.location().key().matches("videos/[0-9a-f-]{36}\\.mp4"), video.location().key());
        assertEquals(Optional.empty(), video.format());
        assertTrue(transcript.location().key().matches("transcripts/[0-9a-f-]{36}\\.vtt"), transcript.location().key());
    }

    /** SRS 14.2: "The system should validate ... supported file formats." */
    @Test
    void otherFormatsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> files.prepareUpload(fx.creator, UploadKind.VIDEO, "application/pdf"));
        assertThrows(IllegalArgumentException.class, () -> files.prepareUpload(fx.creator, UploadKind.DOCUMENT, "video/mp4"));
        assertThrows(IllegalArgumentException.class, () -> files.prepareUpload(fx.creator, UploadKind.DOCUMENT, "application/msword"));
        assertThrows(IllegalArgumentException.class, () -> files.prepareUpload(fx.creator, UploadKind.TRANSCRIPT, null));
        assertEquals(List.of(), asked);
    }

    /** A-37: a link to watch or read lasts a long lesson; a download link only until the download starts. */
    @Test
    void linksLastAsLongAsTheirUseNeeds() {
        StorageReference file = new StorageReference("videos/a.mp4");

        assertEquals(URI.create("https://store.test/get/videos/a.mp4"), files.viewingLink(file));
        files.downloadLink(file);

        assertEquals(List.of("GET videos/a.mp4 PT3H", "GET videos/a.mp4 PT15M"), asked);
    }
}
