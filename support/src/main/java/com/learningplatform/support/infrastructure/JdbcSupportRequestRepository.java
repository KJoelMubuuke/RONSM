package com.learningplatform.support.infrastructure;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.application.port.SupportRequestRepository;
import com.learningplatform.support.domain.Resolution;
import com.learningplatform.support.api.SupportCategory;
import com.learningplatform.support.domain.SupportRequest;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Support requests in PostgreSQL, table {@code support.support_request} (FR-052, FR-071). */
public final class JdbcSupportRequestRepository implements SupportRequestRepository {

    private static final RowMapper<SupportRequest> REQUEST = (row, number) -> {
        String resourceType = row.getString("related_resource_type");
        UUID resolvedBy = row.getObject("resolved_by", UUID.class);
        return SupportRequest.restore(
                new SupportRequestId(row.getObject("id", UUID.class)),
                new UserId(row.getObject("requester_id", UUID.class)),
                SupportCategory.valueOf(row.getString("category")),
                row.getString("message"),
                resourceType == null
                        ? null
                        : new ResourceRef(ResourceType.valueOf(resourceType), row.getObject("related_resource_id", UUID.class)),
                row.getObject("submitted_at", OffsetDateTime.class).toInstant(),
                resolvedBy == null
                        ? Optional.empty()
                        : Optional.of(new Resolution(new UserId(resolvedBy), row.getString("resolution_note"),
                                row.getObject("resolved_at", OffsetDateTime.class).toInstant())));
    };

    private final JdbcClient jdbc;

    public JdbcSupportRequestRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(SupportRequest request) {
        Optional<Resolution> resolution = request.resolution();
        jdbc.sql("""
                        insert into support.support_request (id, requester_id, category, message, related_resource_type,
                                                             related_resource_id, submitted_at, resolved_by,
                                                             resolution_note, resolved_at)
                        values (:id, :requester, :category, :message, :resourceType, :resourceId, :submittedAt,
                                :resolvedBy, :note, :resolvedAt)
                        on conflict (id) do update set
                            requester_id = excluded.requester_id, category = excluded.category,
                            message = excluded.message, related_resource_type = excluded.related_resource_type,
                            related_resource_id = excluded.related_resource_id, submitted_at = excluded.submitted_at,
                            resolved_by = excluded.resolved_by, resolution_note = excluded.resolution_note,
                            resolved_at = excluded.resolved_at""")
                .param("id", request.id().value())
                .param("requester", request.requester().value())
                .param("category", request.category().name())
                .param("message", request.message())
                .param("resourceType", request.relatedResource().map(resource -> resource.type().name()).orElse(null))
                .param("resourceId", request.relatedResource().map(ResourceRef::id).orElse(null))
                .param("submittedAt", OffsetDateTime.ofInstant(request.submittedAt(), ZoneOffset.UTC))
                .param("resolvedBy", resolution.map(done -> done.resolvedBy().value()).orElse(null))
                .param("note", resolution.map(Resolution::note).orElse(null))
                .param("resolvedAt", resolution.map(done -> OffsetDateTime.ofInstant(done.resolvedAt(), ZoneOffset.UTC)).orElse(null))
                .update();
    }

    @Override
    public Optional<SupportRequest> findById(SupportRequestId id) {
        return jdbc.sql("select * from support.support_request where id = :id").param("id", id.value()).query(REQUEST).optional();
    }

    @Override
    public List<SupportRequest> findByRequester(UserId requester) {
        return jdbc.sql("select * from support.support_request where requester_id = :requester")
                .param("requester", requester.value()).query(REQUEST).list();
    }

    @Override
    public List<SupportRequest> findAll() {
        return jdbc.sql("select * from support.support_request").query(REQUEST).list();
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from support.support_request where requester_id = :user").param("user", user.value()).update();
    }
}
