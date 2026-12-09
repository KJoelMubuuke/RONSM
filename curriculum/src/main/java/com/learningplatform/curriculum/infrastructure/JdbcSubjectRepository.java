package com.learningplatform.curriculum.infrastructure;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.application.port.SubjectRepository;
import com.learningplatform.curriculum.domain.Subject;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Subjects in PostgreSQL, table {@code curriculum.subject}. */
public final class JdbcSubjectRepository implements SubjectRepository {

    private static final RowMapper<Subject> SUBJECT = (row, number) ->
            new Subject(new SubjectId(row.getObject("id", UUID.class)), row.getString("name"));

    private final JdbcClient jdbc;

    public JdbcSubjectRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Subject subject) {
        jdbc.sql("""
                        insert into curriculum.subject (id, name) values (:id, :name)
                        on conflict (id) do update set name = excluded.name""")
                .param("id", subject.id().value())
                .param("name", subject.name())
                .update();
    }

    @Override
    public Optional<Subject> findById(SubjectId id) {
        return jdbc.sql("select * from curriculum.subject where id = :id").param("id", id.value()).query(SUBJECT).optional();
    }

    @Override
    public List<Subject> findAll() {
        return jdbc.sql("select * from curriculum.subject").query(SUBJECT).list();
    }
}
