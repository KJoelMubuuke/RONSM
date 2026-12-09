package com.learningplatform.curriculum.infrastructure;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.application.port.EducationLevelRepository;
import com.learningplatform.curriculum.domain.EducationLevel;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Education levels in PostgreSQL, table {@code curriculum.education_level}. */
public final class JdbcEducationLevelRepository implements EducationLevelRepository {

    private static final RowMapper<EducationLevel> LEVEL = (row, number) -> new EducationLevel(
            new EducationLevelId(row.getObject("id", UUID.class)),
            row.getString("code"),
            row.getString("name"),
            SecondaryStage.valueOf(row.getString("stage")));

    private final JdbcClient jdbc;

    public JdbcEducationLevelRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(EducationLevel level) {
        jdbc.sql("""
                        insert into curriculum.education_level (id, code, name, stage) values (:id, :code, :name, :stage)
                        on conflict (id) do update set code = excluded.code, name = excluded.name, stage = excluded.stage""")
                .param("id", level.id().value())
                .param("code", level.code())
                .param("name", level.name())
                .param("stage", level.stage().name())
                .update();
    }

    @Override
    public Optional<EducationLevel> findById(EducationLevelId id) {
        return jdbc.sql("select * from curriculum.education_level where id = :id")
                .param("id", id.value()).query(LEVEL).optional();
    }

    @Override
    public List<EducationLevel> findAll() {
        return jdbc.sql("select * from curriculum.education_level").query(LEVEL).list();
    }
}
