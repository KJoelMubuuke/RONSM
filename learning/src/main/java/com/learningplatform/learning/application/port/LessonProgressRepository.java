package com.learningplatform.learning.application.port;

import com.learningplatform.learning.domain.LessonProgress;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.util.Optional;

public interface LessonProgressRepository {

    void save(LessonProgress progress);

    Optional<LessonProgress> find(UserId student, ResourceRef lesson);
}
