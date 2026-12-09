-- The audit trail of administrative actions (SRS 7.3, 17.2). Rows are only ever added.
create table platform.audit_entry (
    position    bigint generated always as identity primary key, -- keeps the order entries were written in
    actor       uuid        not null,
    action      text        not null,
    target      text        not null,
    occurred_at timestamptz not null
);
