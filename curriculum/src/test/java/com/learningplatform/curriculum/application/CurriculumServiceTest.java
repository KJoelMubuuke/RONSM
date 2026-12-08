package com.learningplatform.curriculum.application;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.curriculum.api.TopicView;
import com.learningplatform.curriculum.infrastructure.InMemoryEducationLevelRepository;
import com.learningplatform.curriculum.infrastructure.InMemorySubjectRepository;
import com.learningplatform.curriculum.infrastructure.InMemoryTopicRepository;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CurriculumServiceTest {

    private static final Actor ADMIN = new Actor(UserId.generate(), Role.ADMINISTRATOR);

    private final List<AuditEntry> audit = new ArrayList<>();
    private final CurriculumService curriculum = new CurriculumService(
            new InMemoryEducationLevelRepository(),
            new InMemorySubjectRepository(),
            new InMemoryTopicRepository(),
            audit::add,
            Clock.fixed(Instant.parse("2026-01-10T08:00:00Z"), ZoneOffset.UTC));

    @Nested
    class Permissions {

        /** SRS 4.3, 6.10: managing subjects, topics and levels is an administrator task. */
        @ParameterizedTest
        @EnumSource(value = Role.class, names = {"STUDENT", "CONTENT_CREATOR"})
        void onlyAdministratorsMayChangeTheCurriculum(Role role) {
            Actor notAdmin = new Actor(UserId.generate(), role);

            assertThrows(AccessDeniedException.class, () -> curriculum.createSubject(notAdmin, "Physics"));
            assertThrows(AccessDeniedException.class,
                    () -> curriculum.addEducationLevel(notAdmin, "S1", "Senior One", SecondaryStage.LOWER_SECONDARY));
            assertTrue(curriculum.subjects().isEmpty());
        }

        /** SRS 7.3, 17.2: important administrative actions are recorded. */
        @Test
        void curriculumChangesAreAudited() {
            SubjectId physics = curriculum.createSubject(ADMIN, "Physics");
            curriculum.createTopic(ADMIN, physics, "Electricity");

            assertEquals(List.of("CREATE_SUBJECT", "CREATE_TOPIC"), audit.stream().map(AuditEntry::action).toList());
            assertEquals(ADMIN.userId(), audit.getFirst().actor());
        }
    }

    @Nested
    class Subjects {

        /** SRS 21.6: the subject list is not fixed to the initial four. */
        @Test
        void anAdministratorCanAddASubjectBeyondTheInitialFour() {
            SubjectId geography = curriculum.createSubject(ADMIN, "Geography");

            assertTrue(curriculum.subjectExists(geography));
            assertEquals("Geography", curriculum.subjects().getFirst().name());
        }

        /** Assumption A-03: duplicate subject names would make every filter ambiguous. */
        @Test
        void subjectNamesAreUniqueIgnoringCase() {
            curriculum.createSubject(ADMIN, "Physics");

            assertThrows(ConflictException.class, () -> curriculum.createSubject(ADMIN, " physics"));
            assertEquals(1, curriculum.subjects().size());
        }

        @Test
        void aSubjectCannotBeRenamedToAnotherSubjectsName() {
            curriculum.createSubject(ADMIN, "Chemistry");
            SubjectId bio = curriculum.createSubject(ADMIN, "Bio");

            assertThrows(ConflictException.class, () -> curriculum.renameSubject(ADMIN, bio, "chemistry"));
        }

        @Test
        void renamingASubjectToItsOwnNameIsAllowed() {
            SubjectId maths = curriculum.createSubject(ADMIN, "maths");

            curriculum.renameSubject(ADMIN, maths, "Maths");

            assertEquals("Maths", curriculum.subjects().getFirst().name());
        }
    }

    @Nested
    class Topics {

        /** SRS 10.2: one subject has many topics. */
        @Test
        void aTopicIsCreatedUnderAnExistingSubject() {
            SubjectId physics = curriculum.createSubject(ADMIN, "Physics");

            TopicId electricity = curriculum.createTopic(ADMIN, physics, "Electricity");

            assertTrue(curriculum.topicBelongsToSubject(electricity, physics));
            assertEquals(List.of("Electricity"), curriculum.topicsOf(physics).stream().map(TopicView::name).toList());
        }

        @Test
        void aTopicBelongsOnlyToItsOwnSubject() {
            SubjectId physics = curriculum.createSubject(ADMIN, "Physics");
            SubjectId chemistry = curriculum.createSubject(ADMIN, "Chemistry");

            TopicId electricity = curriculum.createTopic(ADMIN, physics, "Electricity");

            assertFalse(curriculum.topicBelongsToSubject(electricity, chemistry));
        }

        @Test
        void aTopicCannotBeCreatedForAnUnknownSubject() {
            assertThrows(NotFoundException.class, () -> curriculum.createTopic(ADMIN, SubjectId.generate(), "Optics"));
        }

        /** Assumption A-04: unique within a subject; the same name may exist under different subjects. */
        @Test
        void topicNamesAreUniqueWithinASubjectOnly() {
            SubjectId physics = curriculum.createSubject(ADMIN, "Physics");
            SubjectId chemistry = curriculum.createSubject(ADMIN, "Chemistry");
            curriculum.createTopic(ADMIN, physics, "Practical work");

            assertThrows(ConflictException.class, () -> curriculum.createTopic(ADMIN, physics, "practical work"));
            curriculum.createTopic(ADMIN, chemistry, "Practical work");
            assertEquals(1, curriculum.topicsOf(chemistry).size());
        }
    }

    @Nested
    class EducationLevels {

        /** SRS 5.1 / 17.4 #43: lower and upper secondary levels are both supported. */
        @Test
        void lowerAndUpperSecondaryLevelsCanBothBeAdded() {
            curriculum.addEducationLevel(ADMIN, "S4", "Senior Four", SecondaryStage.LOWER_SECONDARY);
            curriculum.addEducationLevel(ADMIN, "S5", "Senior Five", SecondaryStage.UPPER_SECONDARY);

            assertEquals(List.of(SecondaryStage.LOWER_SECONDARY, SecondaryStage.UPPER_SECONDARY),
                    curriculum.educationLevels().stream().map(level -> level.stage()).toList());
        }

        /** SRS 6.10: "add and edit education levels". */
        @Test
        void anEducationLevelCanBeEdited() {
            EducationLevelId level = curriculum.addEducationLevel(ADMIN, "S6", "Senior 6", SecondaryStage.UPPER_SECONDARY);

            curriculum.editEducationLevel(ADMIN, level, "S6", "Senior Six", SecondaryStage.UPPER_SECONDARY);

            assertEquals("Senior Six", curriculum.educationLevels().getFirst().name());
        }

        /** Assumption A-02: level codes identify a level in filters, so they must be unique. */
        @Test
        void educationLevelCodesAreUnique() {
            curriculum.addEducationLevel(ADMIN, "S1", "Senior One", SecondaryStage.LOWER_SECONDARY);

            assertThrows(ConflictException.class,
                    () -> curriculum.addEducationLevel(ADMIN, "s1", "Senior 1", SecondaryStage.LOWER_SECONDARY));
        }

        @Test
        void unknownLevelsDoNotExist() {
            assertFalse(curriculum.educationLevelExists(EducationLevelId.generate()));
        }
    }
}
