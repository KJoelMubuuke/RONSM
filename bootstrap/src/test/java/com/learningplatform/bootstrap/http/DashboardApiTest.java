package com.learningplatform.bootstrap.http;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Actor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The student's dashboard over HTTP (FR-062, SRS 6.7): "recent lessons, saved materials and purchased guides", in
 * one request, and what the home screen recommends (FR-058, SRS 8.1). Every test signs in a new student, so the
 * dashboard holds only what the test did.
 */
class DashboardApiTest extends ContentApiTest {

    static final String DASHBOARD = "/api/learning/dashboard";
    static final String RECOMMENDED = "/api/learning/recommended";

    void open(String kind, String id) {
        assertEquals(200, http.post("/api/content/" + kind + "/" + id + "/open", null, studentToken).status());
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> part(Http.Reply dashboard, String name) {
        assertEquals(200, dashboard.status(), String.valueOf(dashboard.body()));
        return (List<Map<String, Object>>) dashboard.json().get(name);
    }

    @SuppressWarnings("unchecked")
    static List<String> recentIds(Http.Reply dashboard) {
        return part(dashboard, "recent").stream()
                .map(line -> ((Map<String, Object>) line.get("resource")).get("id").toString())
                .toList();
    }

    static List<String> ids(List<Map<String, Object>> resources) {
        return resources.stream().map(resource -> resource.get("id").toString()).toList();
    }

    @Test
    void theDashboardShowsWhatTheStudentOpenedSavedAndBought() {
        String lesson = published(lesson(unique("Kinematics"), "FREE"), "lessons");
        String paper = published(paper(unique("UCE Physics 2020")), "question-papers");
        open("lessons", lesson);
        assertEquals(204, http.put("/api/learning/saved/question-papers/" + paper, null, studentToken).status());

        Http.Reply dashboard = http.get(DASHBOARD, studentToken);

        assertEquals(List.of(lesson), recentIds(dashboard));
        assertEquals(false, part(dashboard, "recent").getFirst().get("completed"));
        assertEquals(List.of(paper), ids(part(dashboard, "saved")));
        assertEquals(List.of(), ids(part(dashboard, "purchased")));
    }

    @Test
    void theDashboardShowsTheFiveMostRecentlyOpened() { // A-30
        List<String> opened = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String lesson = published(lesson(unique("Lesson " + i), "FREE"), "lessons");
            open("lessons", lesson);
            opened.addFirst(lesson);
        }

        assertEquals(opened.subList(0, 5), recentIds(http.get(DASHBOARD, studentToken)));
    }

    /** A subject of this test's own, with a topic, so recommendations hold only what the test published in it. */
    String newSubject() {
        Actor admin = platform.authentication().authenticate(adminToken);
        SubjectId subject = platform.curriculum().createSubject(admin, unique("Subject"));
        subjectId = subject.value().toString();
        topicId = platform.curriculum().createTopic(admin, subject, unique("Topic")).value().toString();
        return subjectId;
    }

    void chooses(String level, String... subjects) {
        assertEquals(204, http.put("/api/me/education-level", Map.of("educationLevelId", level), studentToken).status());
        assertEquals(204, http.put("/api/me/preferred-subjects", Map.of("subjectIds", List.of(subjects)),
                studentToken).status());
    }

    @Test
    void recommendationsFollowTheStudentsClassAndSubjectsNewestFirst() { // FR-058
        String chosen = newSubject();
        String lesson = published(lesson(unique("Chosen lesson"), "FREE"), "lessons");
        String paper = published(paper(unique("Chosen paper")), "question-papers");
        String level = levelId;
        levelId = platform.curriculum().educationLevels().get(1).id().value().toString();
        published(paper(unique("Another class")), "question-papers");
        levelId = level;
        newSubject();
        published(paper(unique("Another subject")), "question-papers");

        chooses(level, chosen);

        assertEquals(List.of(paper, lesson), ids(http.get(RECOMMENDED, studentToken)));
    }

    @Test
    void recommendationsCanBeOfOneKindAndFewer() { // FR-058, SRS 8.1
        String chosen = newSubject();
        published(paper(unique("Older paper")), "question-papers");
        String newer = published(paper(unique("Newer paper")), "question-papers");
        published(lesson(unique("Newest lesson"), "FREE"), "lessons");
        chooses(levelId, chosen);

        assertEquals(List.of(newer), ids(http.get(RECOMMENDED + "?type=QUESTION_PAPER&limit=1", studentToken)));
    }

    @Test
    void aStudentWhoChoseNoClassOrSubjectsGetsNoRecommendations() { // FR-058
        assertEquals(List.of(), ids(http.get(RECOMMENDED, studentToken)));
    }

    @Test
    void recommendationsNeedASessionAndSensibleChoices() {
        assertEquals(401, http.get(RECOMMENDED, null).status());
        assertEquals(400, http.get(RECOMMENDED + "?limit=0", studentToken).status());
        assertEquals(400, http.get(RECOMMENDED + "?type=VIDEO", studentToken).status());
    }

    @Test
    void theDashboardIsAStudentsOwn() {
        assertEquals(401, http.get(DASHBOARD, null).status());
        assertEquals(403, http.get(DASHBOARD, adminToken).status());
    }
}
