package com.learningplatform.curriculum.application.port;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.curriculum.domain.Topic;

import java.util.List;
import java.util.Optional;

public interface TopicRepository {

    void save(Topic topic);

    Optional<Topic> findById(TopicId id);

    List<Topic> findBySubject(SubjectId subjectId);
}
