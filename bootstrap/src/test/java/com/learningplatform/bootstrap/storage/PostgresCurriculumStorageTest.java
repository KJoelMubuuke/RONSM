package com.learningplatform.bootstrap.storage;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.curriculum.domain.EducationLevel;
import com.learningplatform.curriculum.domain.Subject;
import com.learningplatform.curriculum.domain.Topic;
import com.learningplatform.curriculum.infrastructure.JdbcEducationLevelRepository;
import com.learningplatform.curriculum.infrastructure.JdbcSubjectRepository;
import com.learningplatform.curriculum.infrastructure.JdbcTopicRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Curriculum's tables in PostgreSQL: what is saved comes back the same (SRS 5, FR-027). */
class PostgresCurriculumStorageTest {

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    @Nested
    class EducationLevels {

        private final JdbcEducationLevelRepository levels = new JdbcEducationLevelRepository(TestDatabase.jdbc());

        @Test
        void aSavedLevelComesBackWithEveryField() {
            EducationLevel s4 = new EducationLevel(EducationLevelId.generate(), "S4", "Senior 4", SecondaryStage.LOWER_SECONDARY);

            levels.save(s4);

            assertThat(levels.findById(s4.id())).get().usingRecursiveComparison().isEqualTo(s4);
        }

        @Test
        void savingAgainKeepsTheEdit() {
            EducationLevel level = new EducationLevel(EducationLevelId.generate(), "S5", "Senior 5", SecondaryStage.UPPER_SECONDARY);
            levels.save(level);

            level.edit("S5", "Senior Five", SecondaryStage.UPPER_SECONDARY);
            levels.save(level);

            assertThat(levels.findById(level.id())).get().extracting(EducationLevel::name).isEqualTo("Senior Five");
            assertThat(levels.findAll()).hasSize(1);
        }

        @Test
        void anUnknownIdFindsNothing() {
            assertThat(levels.findById(EducationLevelId.generate())).isEmpty();
        }
    }

    @Nested
    class Subjects {

        private final JdbcSubjectRepository subjects = new JdbcSubjectRepository(TestDatabase.jdbc());

        @Test
        void savedSubjectsComeBack() {
            Subject physics = new Subject(SubjectId.generate(), "Physics");
            Subject biology = new Subject(SubjectId.generate(), "Biology");

            subjects.save(physics);
            subjects.save(biology);

            assertThat(subjects.findAll()).usingRecursiveFieldByFieldElementComparator()
                    .containsExactlyInAnyOrder(physics, biology);
        }

        @Test
        void aRenameIsKept() {
            Subject subject = new Subject(SubjectId.generate(), "Maths");
            subjects.save(subject);

            subject.rename("Mathematics");
            subjects.save(subject);

            assertThat(subjects.findById(subject.id())).get().extracting(Subject::name).isEqualTo("Mathematics");
        }
    }

    @Nested
    class Topics {

        private final JdbcSubjectRepository subjects = new JdbcSubjectRepository(TestDatabase.jdbc());
        private final JdbcTopicRepository topics = new JdbcTopicRepository(TestDatabase.jdbc());

        @Test
        void topicsAreFoundByTheirSubject() {
            Subject physics = new Subject(SubjectId.generate(), "Physics");
            Subject chemistry = new Subject(SubjectId.generate(), "Chemistry");
            subjects.save(physics);
            subjects.save(chemistry);
            Topic motion = new Topic(TopicId.generate(), physics.id(), "Motion");
            Topic waves = new Topic(TopicId.generate(), physics.id(), "Waves");
            topics.save(motion);
            topics.save(waves);
            topics.save(new Topic(TopicId.generate(), chemistry.id(), "Acids"));

            List<Topic> found = topics.findBySubject(physics.id());

            assertThat(found).usingRecursiveFieldByFieldElementComparator().containsExactlyInAnyOrder(motion, waves);
            assertThat(topics.findById(motion.id())).get().usingRecursiveComparison().isEqualTo(motion);
        }
    }
}
