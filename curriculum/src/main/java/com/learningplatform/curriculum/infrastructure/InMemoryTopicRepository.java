package com.learningplatform.curriculum.infrastructure;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.curriculum.application.port.TopicRepository;
import com.learningplatform.curriculum.domain.Topic;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryTopicRepository implements TopicRepository {

    private final Map<TopicId, Topic> store = new ConcurrentHashMap<>();

    @Override
    public void save(Topic topic) {
        store.put(topic.id(), topic);
    }

    @Override
    public Optional<Topic> findById(TopicId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Topic> findBySubject(SubjectId subjectId) {
        return store.values().stream().filter(topic -> topic.subjectId().equals(subjectId)).toList();
    }
}
