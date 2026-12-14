package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Opening, downloading and previewing through the API: the server-side premium check (FR-013, FR-025, FR-035, FR-043, FR-048). */
class ContentAccessApiTest extends ContentApiTest {


    @Test
    void aStudentOpensAFreeLessonByItsVideo() { // FR-013, SRS 9.3
        Map<String, Object> body = lesson(unique("Ohm's law"), "FREE");
        String id = published(body, "lessons");

        Http.Reply reply = http.post("/api/content/lessons/" + id + "/open", null, studentToken);

        assertEquals(200, reply.status());
        assertEquals(body.get("videoKey"), reply.text("storageKey"));
        assertEquals(false, reply.json().get("downloadAllowed"));
    }

    @Test
    void freeQuestionPapersDownloadButLessonsDoNot() { // FR-035, SRS 13.1, 13.2
        String paper = published(paper(unique("Physics Paper 2")), "question-papers");
        String lesson = published(lesson(unique("Streamed only"), "FREE"), "lessons");

        Http.Reply download = http.post("/api/content/question-papers/" + paper + "/download", null, studentToken);
        assertEquals(200, download.status());
        assertEquals(true, download.json().get("downloadAllowed"));
        assertEquals(403, http.post("/api/content/lessons/" + lesson + "/download", null, studentToken).status());
    }

    @Test
    void aGuidesFreePreviewNeedsNoPurchase() { // FR-043, SRS 11.1
        Map<String, Object> preview = file("PDF");
        String guide = publishedGuide(null, preview);

        Http.Reply reply = http.get("/api/content/premium-guides/" + guide + "/preview", studentToken);

        assertEquals(200, reply.status());
        assertEquals(preview.get("storageKey"), reply.text("storageKey"));
    }

    @Test
    void aGuideWithoutAPreviewHasNone() {
        String guide = publishedGuide(null, null);

        assertEquals(404, http.get("/api/content/premium-guides/" + guide + "/preview", studentToken).status());
    }

    private Map<String, Object> captionedLesson(String title) {
        Map<String, Object> body = new HashMap<>(lesson(unique(title), "FREE"));
        body.put("transcriptKey", "transcripts/" + UUID.randomUUID() + ".vtt");
        return body;
    }

    @Test
    void aLessonsTranscriptHasASignedLink() { // FR-017, A-37
        Map<String, Object> body = captionedLesson("Captioned lesson");
        String id = published(body, "lessons");

        Http.Reply reply = http.get("/api/content/lessons/" + id + "/transcript", studentToken);

        assertEquals(200, reply.status(), String.valueOf(reply.body()));
        assertEquals(body.get("transcriptKey"), reply.text("storageKey"));
        assertTrue(reply.text("url").startsWith(STORAGE + body.get("transcriptKey") + "?"), reply.text("url"));
    }

    @Test
    void aLessonWithoutATranscriptHasNone() { // FR-017
        String id = published(lesson(unique("No captions"), "FREE"), "lessons");

        assertEquals(404, http.get("/api/content/lessons/" + id + "/transcript", studentToken).status());
    }

    @Test
    void aResourceSaysItsFileSizeAndWhetherALessonHasATranscript() { // SRS 13.3, FR-017
        String paper = published(paper(unique("Sized paper")), "question-papers");
        String lesson = published(captionedLesson("Captioned lesson"), "lessons");

        assertEquals(120_000, ((Number) http.get("/api/content/question-papers/" + paper, studentToken).json().get("sizeBytes")).intValue());
        assertEquals(true, http.get("/api/content/lessons/" + lesson, studentToken).json().get("transcriptAvailable"));
    }

    @Test
    void openingGivesASignedLinkToWatchOrRead() { // FR-013, SRS 9.3, A-37
        Map<String, Object> body = lesson(unique("Signed lesson"), "FREE");
        String id = published(body, "lessons");

        String url = http.post("/api/content/lessons/" + id + "/open", null, studentToken).text("url");

        assertTrue(url.startsWith(STORAGE + body.get("videoKey") + "?"), url);
        assertTrue(url.contains("X-Amz-Expires=10800&") && url.contains("X-Amz-Signature="), url);
    }

    @Test
    void aDownloadLinkIsShortLived() { // FR-035, A-37
        String paper = published(paper(unique("Signed paper")), "question-papers");

        String url = http.post("/api/content/question-papers/" + paper + "/download", null, studentToken).text("url");

        assertTrue(url.startsWith(STORAGE) && url.contains("X-Amz-Expires=900&"), url);
    }

    @Test
    void aPreviewHasASignedLinkToo() { // FR-043
        Map<String, Object> preview = file("PDF");
        String guide = publishedGuide(null, preview);

        String url = http.get("/api/content/premium-guides/" + guide + "/preview", studentToken).text("url");

        assertTrue(url.startsWith(STORAGE + preview.get("storageKey") + "?"), url);
    }

    @Test
    void creatorsGetASignedLinkToUploadAFile() { // SRS 14.2 step 30, FR-022, A-37
        Http.Reply upload = http.post("/api/content/uploads", Map.of("kind", "DOCUMENT", "contentType", "application/pdf"), creatorToken);

        assertEquals(200, upload.status(), String.valueOf(upload.body()));
        assertTrue(upload.text("storageKey").matches("documents/[0-9a-f-]{36}\\.pdf"), upload.text("storageKey"));
        assertTrue(upload.text("uploadUrl").startsWith(STORAGE + upload.text("storageKey") + "?X-Amz-Algorithm="), upload.text("uploadUrl"));
        assertEquals("PDF", upload.text("format"));
        assertNotNull(upload.text("expiresAt"));
    }

    @Test
    void studentsDoNotUploadAndOtherFormatsAreRefused() { // SRS 4.1, 14.2
        assertEquals(403, http.post("/api/content/uploads", Map.of("kind", "VIDEO", "contentType", "video/mp4"), studentToken).status());
        assertEquals(400, http.post("/api/content/uploads", Map.of("kind", "VIDEO", "contentType", "application/zip"), creatorToken).status());
        assertEquals(400, http.post("/api/content/uploads", Map.of("contentType", "video/mp4"), creatorToken).status());
    }
}
