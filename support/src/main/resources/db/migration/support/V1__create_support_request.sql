-- Problem reports and feedback, handled by an administrator (SRS 4.3, FR-052, FR-071).
-- User and resource ids belong to other modules, so there are no keys to their tables.
create table support.support_request (
    id                    uuid primary key,
    requester_id          uuid        not null,
    category              text        not null, -- SupportCategory (A-32)
    message               text        not null,
    related_resource_type text,                 -- ResourceType; required for a guide error
    related_resource_id   uuid,
    submitted_at          timestamptz not null,
    resolved_by           uuid,
    resolution_note       text,
    resolved_at           timestamptz,
    constraint resource_is_whole check ((related_resource_type is null) = (related_resource_id is null)),
    constraint resolution_is_whole check (
        (resolved_by is null) = (resolution_note is null) and (resolved_by is null) = (resolved_at is null))
);

create index support_request_by_requester on support.support_request (requester_id);
