package com.learningplatform.entitlements.application.port;

import com.learningplatform.entitlements.domain.LessonPass;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

/** Lesson passes (A-52), one per purchase that paid for one (FR-070). */
public interface LessonPassRepository {

    void save(LessonPass pass);

    Optional<LessonPass> findBySource(String sourceReference);

    List<LessonPass> findByUser(UserId user);

    /** A-50: removes the student's passes when their account is erased. */
    void forget(UserId user);
}
