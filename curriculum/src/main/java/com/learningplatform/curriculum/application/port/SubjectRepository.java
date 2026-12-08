package com.learningplatform.curriculum.application.port;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.domain.Subject;

import java.util.List;
import java.util.Optional;

public interface SubjectRepository {

    void save(Subject subject);

    Optional<Subject> findById(SubjectId id);

    List<Subject> findAll();
}
