package com.learningplatform.learning.infrastructure;

import com.learningplatform.learning.application.port.AccessLog;
import com.learningplatform.learning.domain.AccessRecord;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** The access log in PostgreSQL, table {@code learning.access_record}; records come back in the order added (FR-059). */
public final class JdbcAccessLog implements AccessLog {

    private static final RowMapper<AccessRecord> RECORD = (row, number) -> new AccessRecord(
            new UserId(row.getObject("student_id", UUID.class)),
            new ResourceRef(ResourceType.valueOf(row.getString("resource_type")), row.getObject("resource_id", UUID.class)),
            row.getObject("at", OffsetDateTime.class).toInstant());

    private final JdbcClient jdbc;

    public JdbcAccessLog(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void append(AccessRecord record) {
        jdbc.sql("""
                        insert into learning.access_record (student_id, resource_type, resource_id, at)
                        values (:student, :resourceType, :resourceId, :at)""")
                .param("student", record.student().value())
                .param("resourceType", record.resource().type().name())
                .param("resourceId", record.resource().id())
                .param("at", utc(record.at()))
                .update();
    }

    @Override
    public List<AccessRecord> findByStudent(UserId student) {
        return jdbc.sql("select * from learning.access_record where student_id = :student order by position")
                .param("student", student.value()).query(RECORD).list();
    }

    @Override
    public List<AccessRecord> findBetween(Instant from, Instant to) {
        return jdbc.sql("select * from learning.access_record where at >= :from and at < :to order by position")
                .param("from", utc(from))
                .param("to", utc(to))
                .query(RECORD).list();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from learning.access_record where student_id = :user").param("user", user.value()).update();
    }
}
