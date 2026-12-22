package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.UserAccountRepository;
import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.PasswordHash;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Accounts in PostgreSQL: table {@code accounts.user_account}, with the preferred subjects (FR-006)
 * in {@code accounts.preferred_subject}. The contact column is unique, so one address is one account (A-13).
 */
public final class JdbcUserAccountRepository implements UserAccountRepository {

    private static final String SELECT = """
            select a.*, array(select p.subject_id from accounts.preferred_subject p where p.user_id = a.id) as preferred_subjects
            from accounts.user_account a""";

    private static final RowMapper<UserAccount> ACCOUNT = (row, number) -> UserAccount.restore(
            new UserId(row.getObject("id", UUID.class)),
            // Emails always contain '@' and phone numbers never do, so the stored text says which it is.
            ContactIdentifier.parse(row.getString("contact")),
            new PasswordHash(row.getString("password_hash")),
            Role.valueOf(row.getString("role")),
            row.getObject("registered_at", OffsetDateTime.class).toInstant(),
            AccountStatus.valueOf(row.getString("status")),
            Optional.ofNullable(row.getString("display_name")),
            Optional.ofNullable(row.getObject("education_level_id", UUID.class)).map(EducationLevelId::new),
            Arrays.stream((Object[]) row.getArray("preferred_subjects").getArray())
                    .map(id -> new SubjectId((UUID) id))
                    .collect(Collectors.toSet()),
            Optional.ofNullable(row.getObject("deletion_requested_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant),
            row.getObject("last_active_at", OffsetDateTime.class).toInstant(),
            Optional.ofNullable(row.getObject("inactivity_warned_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));

    private final JdbcClient jdbc;

    public JdbcUserAccountRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(UserAccount account) {
        jdbc.sql("""
                        insert into accounts.user_account (id, contact, password_hash, role, registered_at, status,
                                                           display_name, education_level_id, deletion_requested_at,
                                                           last_active_at, inactivity_warned_at)
                        values (:id, :contact, :passwordHash, :role, :registeredAt, :status,
                                :displayName, :educationLevel, :deletionRequestedAt, :lastActiveAt, :inactivityWarnedAt)
                        on conflict (id) do update set
                            contact = excluded.contact, password_hash = excluded.password_hash, role = excluded.role,
                            registered_at = excluded.registered_at, status = excluded.status,
                            display_name = excluded.display_name, education_level_id = excluded.education_level_id,
                            deletion_requested_at = excluded.deletion_requested_at,
                            last_active_at = excluded.last_active_at, inactivity_warned_at = excluded.inactivity_warned_at""")
                .param("id", account.id().value())
                .param("contact", account.contact().value())
                .param("passwordHash", account.passwordHash().value())
                .param("role", account.role().name())
                .param("registeredAt", utc(account.registeredAt()))
                .param("status", account.status().name())
                .param("displayName", account.displayName().orElse(null))
                .param("educationLevel", account.educationLevel().map(EducationLevelId::value).orElse(null))
                .param("deletionRequestedAt", account.deletionRequestedAt().map(JdbcUserAccountRepository::utc).orElse(null))
                .param("lastActiveAt", utc(account.lastActiveAt()))
                .param("inactivityWarnedAt", account.inactivityWarnedAt().map(JdbcUserAccountRepository::utc).orElse(null))
                .update();

        jdbc.sql("delete from accounts.preferred_subject where user_id = :id").param("id", account.id().value()).update();
        for (SubjectId subject : account.preferredSubjects()) {
            jdbc.sql("insert into accounts.preferred_subject (user_id, subject_id) values (:id, :subject)")
                    .param("id", account.id().value())
                    .param("subject", subject.value())
                    .update();
        }
    }

    @Override
    public Optional<UserAccount> findById(UserId id) {
        return jdbc.sql(SELECT + " where a.id = :id").param("id", id.value()).query(ACCOUNT).optional();
    }

    @Override
    public Optional<UserAccount> findByContact(ContactIdentifier contact) {
        return jdbc.sql(SELECT + " where a.contact = :contact").param("contact", contact.value()).query(ACCOUNT).optional();
    }

    @Override
    public List<UserAccount> findAll() {
        return jdbc.sql(SELECT).query(ACCOUNT).list();
    }

    @Override
    public List<UserAccount> findDeletionsRequestedBefore(Instant moment) {
        return jdbc.sql(SELECT + " where a.deletion_requested_at < :moment").param("moment", utc(moment)).query(ACCOUNT).list();
    }

    @Override
    public List<UserAccount> findStudentsLastActiveBefore(Instant moment) {
        return jdbc.sql(SELECT + " where a.role = 'STUDENT' and a.last_active_at < :moment")
                .param("moment", utc(moment)).query(ACCOUNT).list();
    }

    @Override
    public void delete(UserId id) {
        jdbc.sql("delete from accounts.user_account where id = :id").param("id", id.value()).update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
