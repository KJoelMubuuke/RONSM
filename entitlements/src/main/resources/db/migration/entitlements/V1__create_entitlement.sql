-- Who may open which premium resource (SRS 10.3), kept across restarts (SRS 7.3).
-- One row per granting purchase, so a purchase can never grant twice (FR-070).
create table entitlements.entitlement (
    source_reference text primary key,
    user_id          uuid        not null,
    resource_type    text        not null, -- ResourceType
    resource_id      uuid        not null,
    granted_at       timestamptz not null,
    revoked_at       timestamptz          -- set by a refund (FR-072)
);

create index entitlement_by_user on entitlements.entitlement (user_id);
create index entitlement_by_resource on entitlements.entitlement (resource_type, resource_id);
