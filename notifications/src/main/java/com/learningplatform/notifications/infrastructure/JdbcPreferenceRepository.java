package com.learningplatform.notifications.infrastructure;

import com.learningplatform.notifications.application.port.PreferenceRepository;
import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Notification preferences in PostgreSQL, table {@code notifications.preferences}: one row per user (A-33, A-34). */
public final class JdbcPreferenceRepository implements PreferenceRepository {

    private static final RowMapper<NotificationPreferences> PREFERENCES = (row, number) -> {
        NotificationPreferences preferences = new NotificationPreferences(new UserId(row.getObject("user_id", UUID.class)));
        preferences.setNewContentAlerts(row.getBoolean("new_content_alerts"));
        return preferences;
    };

    private final JdbcClient jdbc;

    public JdbcPreferenceRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(NotificationPreferences preferences) {
        jdbc.sql("""
                        insert into notifications.preferences (user_id, new_content_alerts) values (:user, :newContentAlerts)
                        on conflict (user_id) do update set new_content_alerts = excluded.new_content_alerts""")
                .param("user", preferences.user().value())
                .param("newContentAlerts", preferences.newContentAlerts())
                .update();
    }

    @Override
    public Optional<NotificationPreferences> find(UserId user) {
        return jdbc.sql("select * from notifications.preferences where user_id = :user")
                .param("user", user.value()).query(PREFERENCES).optional();
    }

    @Override
    public List<NotificationPreferences> findAll() {
        return jdbc.sql("select * from notifications.preferences").query(PREFERENCES).list();
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from notifications.preferences where user_id = :user").param("user", user.value()).update();
    }
}
