package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.PasswordResetTokenRepository;
import com.learningplatform.accounts.domain.PasswordResetToken;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Password reset codes in PostgreSQL, table {@code accounts.password_reset_token} (FR-003, A-10). */
public final class JdbcPasswordResetTokenRepository implements PasswordResetTokenRepository {

    private static final RowMapper<PasswordResetToken> TOKEN = (row, number) -> PasswordResetToken.restore(
            row.getString("code"),
            new UserId(row.getObject("user_id", UUID.class)),
            row.getObject("expires_at", OffsetDateTime.class).toInstant(),
            Optional.ofNullable(row.getObject("used_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));

    private final JdbcClient jdbc;

    public JdbcPasswordResetTokenRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(PasswordResetToken token) {
        jdbc.sql("""
                        insert into accounts.password_reset_token (code, user_id, expires_at, used_at)
                        values (:code, :user, :expiresAt, :usedAt)
                        on conflict (code) do update set
                            user_id = excluded.user_id, expires_at = excluded.expires_at, used_at = excluded.used_at""")
                .param("code", token.code())
                .param("user", token.user().value())
                .param("expiresAt", OffsetDateTime.ofInstant(token.expiresAt(), ZoneOffset.UTC))
                .param("usedAt", token.usedAt().map(used -> OffsetDateTime.ofInstant(used, ZoneOffset.UTC)).orElse(null))
                .update();
    }

    @Override
    public Optional<PasswordResetToken> findByCode(String code) {
        return jdbc.sql("select * from accounts.password_reset_token where code = :code")
                .param("code", code).query(TOKEN).optional();
    }

    @Override
    public int countExpiringAfter(UserId user, Instant moment) {
        return jdbc.sql("select count(*) from accounts.password_reset_token where user_id = :user and expires_at > :moment")
                .param("user", user.value())
                .param("moment", OffsetDateTime.ofInstant(moment, ZoneOffset.UTC))
                .query(Integer.class).single();
    }
}
