package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Browsing, filtering and discovery through the API (SRS 6.6, 8, FR-031 to FR-033, FR-039, FR-057, A-35). */
class ContentCatalogueApiTest extends ContentApiTest {


    @Test
    void papersAreFilteredByLevelSubjectYearAndType() { // FR-031 to FR-033, SRS 8.3
        String name = unique("Chemistry Paper");
        String paper = published(paper(name), "question-papers");
        String base = "/api/content?type=QUESTION_PAPER&keyword=" + name + "&educationLevelId=" + levelId
                + "&subjectId=" + subjectId + "&examinationType=PAST_PAPER";

        assertEquals(List.of(paper), ids(http.get(base + "&year=2023", studentToken)));
        assertEquals(List.of(), ids(http.get(base + "&year=2019", studentToken)));
        assertEquals(List.of(), ids(http.get("/api/content?type=LESSON&keyword=" + name, studentToken)));
    }

    @Test
    void theGuidesForAPaperAreListedWithThePaper() { // FR-039
        String paper = published(paper(unique("Maths Paper 1")), "question-papers");
        String guide = publishedGuide(paper, null);

        assertEquals(List.of(guide), ids(http.get("/api/content/question-papers/" + paper + "/guides", studentToken)));
    }

    @Test
    void featuredAndRecentlyAddedWorkIsListed() { // FR-057
        String id = published(lesson(unique("Featured lesson"), "FREE"), "lessons");

        assertEquals(204, http.put("/api/content/lessons/" + id + "/featured", Map.of("featured", true), adminToken).status());

        assertTrue(ids(http.get("/api/content/featured", studentToken)).contains(id));
        assertTrue(ids(http.get("/api/content/recent?limit=50", studentToken)).contains(id));
    }

    @Test
    void theCatalogueIsGivenPageByPage() { // NFR-002, A-48
        String name = unique("Paged lesson");
        String first = published(lesson(name + " one", "FREE"), "lessons");
        String second = published(lesson(name + " two", "FREE"), "lessons");
        String third = published(lesson(name + " three", "FREE"), "lessons");
        String path = "/api/content/page?type=LESSON&accessLevel=FREE&size=2&keyword=" + name.replace(" ", "%20");

        Http.Reply pageOne = http.get(path, studentToken);
        Http.Reply pageTwo = http.get(path + "&page=2", studentToken);

        assertEquals(200, pageOne.status());
        assertEquals(List.of(third, second), idsOf(pageOne));
        assertEquals(List.of(first), idsOf(pageTwo));
        assertEquals(3, ((Number) pageOne.json().get("total")).intValue());
        assertEquals(400, http.get(path + "&page=0", studentToken).status());
        assertEquals(400, http.get("/api/content/page?size=101", studentToken).status());
        assertEquals(400, http.get("/api/content/page?accessLevel=CHEAP", studentToken).status());
        assertEquals(401, http.get("/api/content/page", null).status());
    }

    @SuppressWarnings("unchecked")
    private static List<String> idsOf(Http.Reply page) {
        return ((List<Map<String, Object>>) page.json().get("items")).stream().map(item -> (String) item.get("id")).toList();
    }

    @Test
    void theGuidesOfSeveralPapersAndThePapersYearsAreGiven() { // FR-033, FR-039
        String one = published(paper(unique("Paper one")), "question-papers");
        String two = published(paper(unique("Paper two")), "question-papers");
        String guideOne = publishedGuide(one, null);
        String guideTwo = publishedGuide(two, null);

        assertEquals(List.of(guideTwo, guideOne),
                ids(http.get("/api/content?type=PREMIUM_GUIDE&questionPaperId=" + one + "&questionPaperId=" + two, studentToken)));
        Http.Reply years = http.get("/api/content/question-papers/years", studentToken);
        assertEquals(200, years.status());
        assertFalse(((List<?>) years.body()).isEmpty());
    }

    @Test
    void aLimitBelowOneIsABadRequest() {
        assertEquals(400, http.get("/api/content/recent?limit=0", studentToken).status());
    }

    @Test
    void contentIsForSignedInUsers() { // assumption A-35
        assertEquals(401, http.get("/api/content", null).status());
    }

    @Test
    void anUnknownKindOfResourceIsNotFoundAndAMalformedIdIsABadRequest() {
        assertEquals(404, http.get("/api/content/videos/" + UUID.randomUUID(), studentToken).status());
        assertEquals(400, http.get("/api/content/lessons/not-an-id", studentToken).status());
    }
}
