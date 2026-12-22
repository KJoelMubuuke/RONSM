package com.learningplatform.learning.infrastructure;

import com.learningplatform.learning.application.port.BookmarkRepository;
import com.learningplatform.learning.domain.Bookmark;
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

/** Bookmarks in PostgreSQL, table {@code learning.bookmark}: one per student and resource (FR-016, FR-026, FR-063). */
public final class JdbcBookmarkRepository implements BookmarkRepository {

    private static final RowMapper<Bookmark> BOOKMARK = (row, number) -> new Bookmark(
            new UserId(row.getObject("student_id", UUID.class)),
            new ResourceRef(ResourceType.valueOf(row.getString("resource_type")), row.getObject("resource_id", UUID.class)),
            row.getObject("saved_at", OffsetDateTime.class).toInstant());

    private static final String MATCHES =
            "student_id = :student and resource_type = :resourceType and resource_id = :resourceId";

    private final JdbcClient jdbc;

    public JdbcBookmarkRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Bookmark bookmark) {
        jdbc.sql("""
                        insert into learning.bookmark (student_id, resource_type, resource_id, saved_at)
                        values (:student, :resourceType, :resourceId, :savedAt)
                        on conflict (student_id, resource_type, resource_id) do update set saved_at = excluded.saved_at""")
                .param("student", bookmark.student().value())
                .param("resourceType", bookmark.resource().type().name())
                .param("resourceId", bookmark.resource().id())
                .param("savedAt", OffsetDateTime.ofInstant(bookmark.savedAt(), ZoneOffset.UTC))
                .update();
    }

    @Override
    public void delete(UserId student, ResourceRef resource) {
        jdbc.sql("delete from learning.bookmark where " + MATCHES)
                .param("student", student.value())
                .param("resourceType", resource.type().name())
                .param("resourceId", resource.id())
                .update();
    }

    @Override
    public Optional<Bookmark> find(UserId student, ResourceRef resource) {
        return jdbc.sql("select * from learning.bookmark where " + MATCHES)
                .param("student", student.value())
                .param("resourceType", resource.type().name())
                .param("resourceId", resource.id())
                .query(BOOKMARK).optional();
    }

    @Override
    public List<Bookmark> findByStudent(UserId student) {
        return jdbc.sql("select * from learning.bookmark where student_id = :student")
                .param("student", student.value()).query(BOOKMARK).list();
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from learning.bookmark where student_id = :user").param("user", user.value()).update();
    }
}
