package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.FailedSignInRepository;
import com.learningplatform.accounts.domain.ContactIdentifier;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

/** Wrong passwords in PostgreSQL, table {@code accounts.failed_sign_in}, so every server counts the same ones (A-47). */
public final class JdbcFailedSignInRepository implements FailedSignInRepository {

    private final JdbcClient jdbc;

    public JdbcFailedSignInRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void add(ContactIdentifier contact, Instant at) {
        jdbc.sql("insert into accounts.failed_sign_in (contact, at) values (:contact, :at)")
                .param("contact", contact.value()).param("at", utc(at)).update();
    }

    @Override
    public List<Instant> after(ContactIdentifier contact, Instant moment) {
        return jdbc.sql("select at from accounts.failed_sign_in where contact = :contact and at > :moment order by at")
                .param("contact", contact.value()).param("moment", utc(moment))
                .query((row, number) -> row.getObject("at", OffsetDateTime.class).toInstant()).list();
    }

    @Override
    public void forget(ContactIdentifier contact) {
        jdbc.sql("delete from accounts.failed_sign_in where contact = :contact").param("contact", contact.value()).update();
    }

    @Override
    public void forgetUntil(Instant moment) {
        jdbc.sql("delete from accounts.failed_sign_in where at <= :moment").param("moment", utc(moment)).update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
