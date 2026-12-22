package com.learningplatform.learning.application.port;

import com.learningplatform.learning.domain.AccessRecord;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.List;

/** Append-only record of who opened what, and when. */
public interface AccessLog {

    void append(AccessRecord record);

    List<AccessRecord> findByStudent(UserId student);

    /** Records with {@code from <= at < to}. */
    List<AccessRecord> findBetween(Instant from, Instant to);

    /** A-50: removes the student's history of opened resources when their account is erased. */
    void forget(UserId user);
}
