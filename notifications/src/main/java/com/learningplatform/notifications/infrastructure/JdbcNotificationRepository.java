package com.learningplatform.notifications.infrastructure;

import com.learningplatform.notifications.application.port.NotificationRepository;
import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.api.NotificationId;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Notification records in PostgreSQL, table {@code notifications.notification} (SRS 6.9, 10.1). */
public final class JdbcNotificationRepository implements NotificationRepository {

    private static final RowMapper<Notification> NOTIFICATION = (row, number) -> {
        String aboutType = row.getString("about_type");
        return Notification.restore(
                new NotificationId(row.getObject("id", UUID.class)),
                new UserId(row.getObject("recipient_id", UUID.class)),
                NotificationCategory.valueOf(row.getString("category")),
                row.getString("title"),
                row.getString("body"),
                aboutType == null ? null : new ResourceRef(ResourceType.valueOf(aboutType), row.getObject("about_id", UUID.class)),
                row.getObject("created_at", OffsetDateTime.class).toInstant(),
                Optional.ofNullable(row.getObject("read_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));
    };

    private final JdbcClient jdbc;

    public JdbcNotificationRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Notification notification) {
        jdbc.sql("""
                        insert into notifications.notification (id, recipient_id, category, title, body, about_type,
                                                                about_id, created_at, read_at)
                        values (:id, :recipient, :category, :title, :body, :aboutType, :aboutId, :createdAt, :readAt)
                        on conflict (id) do update set
                            recipient_id = excluded.recipient_id, category = excluded.category, title = excluded.title,
                            body = excluded.body, about_type = excluded.about_type, about_id = excluded.about_id,
                            created_at = excluded.created_at, read_at = excluded.read_at""")
                .param("id", notification.id().value())
                .param("recipient", notification.recipient().value())
                .param("category", notification.category().name())
                .param("title", notification.title())
                .param("body", notification.body())
                .param("aboutType", notification.about().map(about -> about.type().name()).orElse(null))
                .param("aboutId", notification.about().map(ResourceRef::id).orElse(null))
                .param("createdAt", OffsetDateTime.ofInstant(notification.createdAt(), ZoneOffset.UTC))
                .param("readAt", notification.readAt().map(read -> OffsetDateTime.ofInstant(read, ZoneOffset.UTC)).orElse(null))
                .update();
    }

    @Override
    public Optional<Notification> findById(NotificationId id) {
        return jdbc.sql("select * from notifications.notification where id = :id")
                .param("id", id.value()).query(NOTIFICATION).optional();
    }

    @Override
    public List<Notification> findByRecipient(UserId recipient) {
        return jdbc.sql("select * from notifications.notification where recipient_id = :recipient")
                .param("recipient", recipient.value()).query(NOTIFICATION).list();
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from notifications.notification where recipient_id = :user").param("user", user.value()).update();
    }
}
