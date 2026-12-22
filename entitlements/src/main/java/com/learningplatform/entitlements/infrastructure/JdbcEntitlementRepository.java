package com.learningplatform.entitlements.infrastructure;

import com.learningplatform.entitlements.application.port.EntitlementRepository;
import com.learningplatform.entitlements.domain.Entitlement;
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
import java.util.Optional;
import java.util.UUID;

/** Entitlements in PostgreSQL, table {@code entitlements.entitlement}, keyed by the granting purchase (FR-070). */
public final class JdbcEntitlementRepository implements EntitlementRepository {

    private static final RowMapper<Entitlement> ENTITLEMENT = (row, number) -> Entitlement.restore(
            new UserId(row.getObject("user_id", UUID.class)),
            new ResourceRef(ResourceType.valueOf(row.getString("resource_type")), row.getObject("resource_id", UUID.class)),
            row.getString("source_reference"),
            row.getObject("granted_at", OffsetDateTime.class).toInstant(),
            Optional.ofNullable(row.getObject("revoked_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));

    private final JdbcClient jdbc;

    public JdbcEntitlementRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Entitlement entitlement) {
        jdbc.sql("""
                        insert into entitlements.entitlement (source_reference, user_id, resource_type, resource_id, granted_at, revoked_at)
                        values (:source, :user, :resourceType, :resourceId, :grantedAt, :revokedAt)
                        on conflict (source_reference) do update set
                            user_id = excluded.user_id, resource_type = excluded.resource_type, resource_id = excluded.resource_id,
                            granted_at = excluded.granted_at, revoked_at = excluded.revoked_at""")
                .param("source", entitlement.sourceReference())
                .param("user", entitlement.user().value())
                .param("resourceType", entitlement.resource().type().name())
                .param("resourceId", entitlement.resource().id())
                .param("grantedAt", utc(entitlement.grantedAt()))
                .param("revokedAt", entitlement.revokedAt().map(JdbcEntitlementRepository::utc).orElse(null))
                .update();
    }

    @Override
    public Optional<Entitlement> findBySource(String sourceReference) {
        return jdbc.sql("select * from entitlements.entitlement where source_reference = :source")
                .param("source", sourceReference).query(ENTITLEMENT).optional();
    }

    @Override
    public List<Entitlement> findByUser(UserId user) {
        return jdbc.sql("select * from entitlements.entitlement where user_id = :user")
                .param("user", user.value()).query(ENTITLEMENT).list();
    }

    @Override
    public List<Entitlement> findByResource(ResourceRef resource) {
        return jdbc.sql("select * from entitlements.entitlement where resource_type = :type and resource_id = :id")
                .param("type", resource.type().name())
                .param("id", resource.id())
                .query(ENTITLEMENT).list();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from entitlements.entitlement where user_id = :user").param("user", user.value()).update();
    }
}
