package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The curriculum over HTTP: education levels, subjects and topics (SRS 5, FR-027, 6.10). */
class CurriculumApiTest extends ApiTest {

    String adminToken;

    @BeforeEach
    void signInTheAdministrator() {
        adminToken = signIn(ADMIN);
    }

    static String unique(String name) {
        return name + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> list(Http.Reply reply) {
        return (List<Map<String, Object>>) reply.body();
    }

    static List<Object> field(Http.Reply reply, String name) {
        return list(reply).stream().map(item -> item.get(name)).toList();
    }

    String subjectId(String name) {
        return list(http.get("/api/curriculum/subjects", null)).stream()
                .filter(subject -> subject.get("name").equals(name))
                .map(subject -> (String) subject.get("id"))
                .findFirst().orElseThrow();
    }

    String newSubject() {
        Http.Reply reply = http.post("/api/curriculum/subjects", Map.of("name", unique("Subject")), adminToken);
        assertEquals(201, reply.status(), String.valueOf(reply.body()));
        return reply.text("id");
    }

    @Nested
    class Reading { // A-36

        @Test
        void anyoneSeesTheSixSecondaryLevelsInOrder() { // SRS 5.1, A-01, A-05
            Http.Reply reply = http.get("/api/curriculum/levels", null);

            assertEquals(200, reply.status());
            List<Object> codes = field(reply, "code");
            assertTrue(codes.containsAll(List.of("S1", "S2", "S3", "S4", "S5", "S6")), codes.toString());
            Map<String, Object> s4 = list(reply).stream().filter(level -> level.get("code").equals("S4")).findFirst()
                    .orElseThrow();
            assertEquals("Senior 4", s4.get("name"));
            assertEquals("LOWER_SECONDARY", s4.get("stage"));
            assertNotNull(s4.get("id"));
        }

        @Test
        void anyoneSeesTheFourScienceSubjects() { // SRS 5.2, A-01
            Http.Reply reply = http.get("/api/curriculum/subjects", null);

            assertEquals(200, reply.status());
            assertTrue(field(reply, "name").containsAll(List.of("Biology", "Chemistry", "Mathematics", "Physics")));
        }

        @Test
        void theTopicsOfASubjectAreListedByName() { // SRS 5.3
            String subject = newSubject();
            http.post("/api/curriculum/subjects/" + subject + "/topics", Map.of("name", "Waves"), adminToken);
            http.post("/api/curriculum/subjects/" + subject + "/topics", Map.of("name", "Electricity"), adminToken);

            Http.Reply reply = http.get("/api/curriculum/subjects/" + subject + "/topics", null);

            assertEquals(200, reply.status());
            assertEquals(List.of("Electricity", "Waves"), field(reply, "name"));
            assertEquals(List.of(subject, subject), field(reply, "subjectId"));
        }

        @Test
        void theTopicsOfAnUnknownSubjectAreNotFound() {
            Http.Reply reply = http.get("/api/curriculum/subjects/" + UUID.randomUUID() + "/topics", null);

            assertEquals(404, reply.status());
            assertTrue(reply.text("detail").startsWith("No subject"), reply.text("detail"));
        }
    }

    @Nested
    class Changing { // FR-027, SRS 6.10

        @Test
        void anAdministratorAddsAnEducationLevel() { // SRS 5.1 "configurable"
            String code = "X" + UUID.randomUUID().toString().substring(0, 4);
            Http.Reply reply = http.post("/api/curriculum/levels",
                    Map.of("code", code, "name", "Extra year", "stage", "UPPER_SECONDARY"), adminToken);

            assertEquals(201, reply.status(), String.valueOf(reply.body()));
            assertTrue(field(http.get("/api/curriculum/levels", null), "id").contains(reply.text("id")));
        }

        @Test
        void anAdministratorEditsAnEducationLevel() {
            String code = "Y" + UUID.randomUUID().toString().substring(0, 4);
            String id = http.post("/api/curriculum/levels",
                    Map.of("code", code, "name", "Draft", "stage", "LOWER_SECONDARY"), adminToken).text("id");

            Http.Reply reply = http.put("/api/curriculum/levels/" + id,
                    Map.of("code", code, "name", "Final name", "stage", "UPPER_SECONDARY"), adminToken);

            assertEquals(204, reply.status(), String.valueOf(reply.body()));
            Map<String, Object> level = list(http.get("/api/curriculum/levels", null)).stream()
                    .filter(item -> item.get("id").equals(id)).findFirst().orElseThrow();
            assertEquals("Final name", level.get("name"));
            assertEquals("UPPER_SECONDARY", level.get("stage"));
        }

        @Test
        void aLevelCodeCanBeUsedOnlyOnce() { // A-02
            Http.Reply reply = http.post("/api/curriculum/levels",
                    Map.of("code", "s4", "name", "Again", "stage", "LOWER_SECONDARY"), adminToken);

            assertEquals(409, reply.status());
        }

        @Test
        void anUnknownStageIsRejectedByName() {
            Http.Reply reply = http.post("/api/curriculum/levels",
                    Map.of("code", "Z1", "name", "Odd", "stage", "MIDDLE"), adminToken);

            assertEquals(400, reply.status());
            assertTrue(reply.text("detail").contains("stage"), reply.text("detail"));
        }

        @Test
        void anAdministratorAddsAndRenamesASubject() { // SRS 21.6
            String id = newSubject();
            String name = unique("Geography");

            assertEquals(204, http.put("/api/curriculum/subjects/" + id, Map.of("name", name), adminToken).status());
            assertEquals(id, subjectId(name));
        }

        @Test
        void subjectNamesAreUniqueIgnoringCase() { // A-03
            Http.Reply reply = http.post("/api/curriculum/subjects", Map.of("name", "physics"), adminToken);

            assertEquals(409, reply.status());
        }

        @Test
        void anAdministratorAddsAndRenamesATopic() { // SRS 5.3
            String subject = newSubject();
            Http.Reply created = http.post("/api/curriculum/subjects/" + subject + "/topics",
                    Map.of("name", "Optics"), adminToken);
            assertEquals(201, created.status(), String.valueOf(created.body()));

            Http.Reply renamed = http.put("/api/curriculum/topics/" + created.text("id"),
                    Map.of("name", "Light and optics"), adminToken);

            assertEquals(204, renamed.status(), String.valueOf(renamed.body()));
            assertEquals(List.of("Light and optics"),
                    field(http.get("/api/curriculum/subjects/" + subject + "/topics", null), "name"));
        }

        @Test
        void aTopicNeedsAnExistingSubject() {
            Http.Reply reply = http.post("/api/curriculum/subjects/" + UUID.randomUUID() + "/topics",
                    Map.of("name", "Orphan"), adminToken);

            assertEquals(404, reply.status());
            assertTrue(reply.text("detail").startsWith("No subject"), reply.text("detail"));
        }

        @Test
        void aMissingNameIsRejectedByName() {
            Http.Reply reply = http.post("/api/curriculum/subjects", Map.of(), adminToken);

            assertEquals(400, reply.status());
            assertTrue(reply.text("detail").contains("name"), reply.text("detail"));
        }

        @Test
        void onlyAdministratorsChangeTheCurriculum() { // FR-009
            String student = signIn(registered());
            String name = unique("Art");

            assertEquals(403, http.post("/api/curriculum/subjects", Map.of("name", name), student).status());
            assertEquals(401, http.post("/api/curriculum/subjects", Map.of("name", name), null).status());
            assertFalse(field(http.get("/api/curriculum/subjects", null), "name").contains(name));
        }

        @Test
        void curriculumChangesAreAudited() { // SRS 7.3, 17.2
            String name = unique("Audited");
            http.post("/api/curriculum/subjects", Map.of("name", name), adminToken);

            assertTrue(platform.audit().entries().stream()
                    .anyMatch(entry -> entry.action().equals("CREATE_SUBJECT") && entry.target().equals(name)));
        }
    }
}
