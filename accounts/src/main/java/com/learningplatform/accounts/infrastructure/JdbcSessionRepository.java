package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.SessionRepository;
import com.learningplatform.accounts.domain.Session;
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

/** Sessions in PostgreSQL, table {@code accounts.session} (SRS 7.3). */
public final class JdbcSessionRepository implements SessionRepository {

    private static final RowMapper<Session> SESSION = (row, number) -> Session.restore(
            row.getString("token"),
            new UserId(row.getObject("user_id", UUID.class)),
            row.getObject("issued_at", OffsetDateTime.class).toInstant(),
            row.getObject("expires_at", OffsetDateTime.class).toInstant(),
            Optional.ofNullable(row.getObject("revoked_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));

    private final JdbcClient jdbc;

    public JdbcSessionRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Session session) {
        jdbc.sql("""
                        insert into accounts.session (token, user_id, issued_at, expires_at, revoked_at)
                        values (:token, :user, :issuedAt, :expiresAt, :revokedAt)
                        on conflict (token) do update set
                            user_id = excluded.user_id, issued_at = excluded.issued_at,
                            expires_at = excluded.expires_at, revoked_at = excluded.revoked_at""")
                .param("token", session.token())
                .param("user", session.user().value())
                .param("issuedAt", utc(session.issuedAt()))
                .param("expiresAt", utc(session.expiresAt()))
                .param("revokedAt", session.revokedAt().map(JdbcSessionRepository::utc).orElse(null))
                .update();
    }

    @Override
    public Optional<Session> findByToken(String token) {
        return jdbc.sql("select * from accounts.session where token = :token").param("token", token).query(SESSION).optional();
    }

    @Override
    public List<Session> findByUser(UserId user) {
        return jdbc.sql("select * from accounts.session where user_id = :user").param("user", user.value()).query(SESSION).list();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
