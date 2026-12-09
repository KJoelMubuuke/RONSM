package com.learningplatform.curriculum.infrastructure;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.curriculum.application.port.TopicRepository;
import com.learningplatform.curriculum.domain.Topic;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Topics in PostgreSQL, table {@code curriculum.topic}. */
public final class JdbcTopicRepository implements TopicRepository {

    private static final RowMapper<Topic> TOPIC = (row, number) -> new Topic(
            new TopicId(row.getObject("id", UUID.class)),
            new SubjectId(row.getObject("subject_id", UUID.class)),
            row.getString("name"));

    private final JdbcClient jdbc;

    public JdbcTopicRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Topic topic) {
        jdbc.sql("""
                        insert into curriculum.topic (id, subject_id, name) values (:id, :subjectId, :name)
                        on conflict (id) do update set name = excluded.name""")
                .param("id", topic.id().value())
                .param("subjectId", topic.subjectId().value())
                .param("name", topic.name())
                .update();
    }

    @Override
    public Optional<Topic> findById(TopicId id) {
        return jdbc.sql("select * from curriculum.topic where id = :id").param("id", id.value()).query(TOPIC).optional();
    }

    @Override
    public List<Topic> findBySubject(SubjectId subjectId) {
        return jdbc.sql("select * from curriculum.topic where subject_id = :subjectId")
                .param("subjectId", subjectId.value()).query(TOPIC).list();
    }
}
