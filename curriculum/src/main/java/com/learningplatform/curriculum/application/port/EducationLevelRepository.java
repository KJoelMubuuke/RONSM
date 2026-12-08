package com.learningplatform.curriculum.application.port;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.domain.EducationLevel;

import java.util.List;
import java.util.Optional;

/** Port: the application layer says what storage it needs; infrastructure decides how (in memory today, PostgreSQL later). */
public interface EducationLevelRepository {

    void save(EducationLevel level);

    Optional<EducationLevel> findById(EducationLevelId id);

    List<EducationLevel> findAll();
}
