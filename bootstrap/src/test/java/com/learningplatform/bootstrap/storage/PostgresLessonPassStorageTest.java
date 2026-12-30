package com.learningplatform.bootstrap.storage;

import com.learningplatform.entitlements.domain.LessonPass;
import com.learningplatform.entitlements.infrastructure.JdbcLessonPassRepository;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Lesson passes in PostgreSQL (A-52): a paid pass, and its refund, survive a restart (SRS 7.3). */
class PostgresLessonPassStorageTest {

    private static final Instant STARTS = Instant.parse("2027-01-04T09:00:00Z");
    private static final Instant ENDS = STARTS.plus(Duration.ofDays(7));

    private final JdbcLessonPassRepository passes = new JdbcLessonPassRepository(TestDatabase.jdbc());
    private final UserId student = UserId.generate();

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    @Test
    void aSavedPassComesBackWithEveryField() {
        LessonPass pass = new LessonPass(student, "purchase-1", STARTS, ENDS);

        passes.save(pass);

        assertThat(passes.findBySource("purchase-1")).get().usingRecursiveComparison().isEqualTo(pass);
    }

    @Test
    void aRefundIsKept() {
        LessonPass pass = new LessonPass(student, "purchase-1", STARTS, ENDS);
        passes.save(pass);

        pass.revoke(STARTS.plusSeconds(3600));
        passes.save(pass);

        assertThat(passes.findBySource("purchase-1")).get().usingRecursiveComparison().isEqualTo(pass);
        assertThat(passes.findByUser(student)).hasSize(1);
    }

    @Test
    void passesAreFoundByStudentAndForgottenWithThem() {
        LessonPass first = new LessonPass(student, "purchase-1", STARTS, ENDS);
        LessonPass second = new LessonPass(student, "purchase-2", ENDS, ENDS.plus(Duration.ofDays(1)));
        LessonPass someoneElses = new LessonPass(UserId.generate(), "purchase-3", STARTS, ENDS);
        passes.save(first);
        passes.save(second);
        passes.save(someoneElses);

        assertThat(passes.findByUser(student)).usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrder(first, second);

        passes.forget(student);
        assertThat(passes.findByUser(student)).isEmpty();
        assertThat(passes.findBySource("purchase-3")).isPresent();
    }
}
