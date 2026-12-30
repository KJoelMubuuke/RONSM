package com.learningplatform.entitlements.infrastructure;

import com.learningplatform.entitlements.application.port.LessonPassRepository;
import com.learningplatform.entitlements.domain.LessonPass;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Lesson passes in PostgreSQL, table {@code entitlements.lesson_pass}, keyed by the purchase that paid (A-52). */
public final class JdbcLessonPassRepository implements LessonPassRepository {

    private static final RowMapper<LessonPass> PASS = (row, number) -> LessonPass.restore(
            new UserId(row.getObject("user_id", UUID.class)),
            row.getString("source_reference"),
            row.getObject("starts_at", OffsetDateTime.class).toInstant(),
            row.getObject("ends_at", OffsetDateTime.class).toInstant(),
            Optional.ofNullable(row.getObject("revoked_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));

    private final JdbcClient jdbc;

    public JdbcLessonPassRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(LessonPass pass) {
        jdbc.sql("""
                        insert into entitlements.lesson_pass (source_reference, user_id, starts_at, ends_at, revoked_at)
                        values (:source, :user, :startsAt, :endsAt, :revokedAt)
                        on conflict (source_reference) do update set
                            user_id = excluded.user_id, starts_at = excluded.starts_at, ends_at = excluded.ends_at,
                            revoked_at = excluded.revoked_at""")
                .param("source", pass.sourceReference())
                .param("user", pass.user().value())
                .param("startsAt", utc(pass.startsAt()))
                .param("endsAt", utc(pass.endsAt()))
                .param("revokedAt", pass.revokedAt().map(JdbcLessonPassRepository::utc).orElse(null))
                .update();
    }

    @Override
    public Optional<LessonPass> findBySource(String sourceReference) {
        return jdbc.sql("select * from entitlements.lesson_pass where source_reference = :source")
                .param("source", sourceReference).query(PASS).optional();
    }

    @Override
    public List<LessonPass> findByUser(UserId user) {
        return jdbc.sql("select * from entitlements.lesson_pass where user_id = :user")
                .param("user", user.value()).query(PASS).list();
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from entitlements.lesson_pass where user_id = :user").param("user", user.value()).update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
