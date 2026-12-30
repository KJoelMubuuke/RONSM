-- Lesson passes (A-52): every premium lesson may be opened from starts_at until ends_at.
-- One row per paying purchase, so one payment never adds two passes (FR-070).
create table entitlements.lesson_pass (
    source_reference text primary key,
    user_id          uuid        not null,
    starts_at        timestamptz not null,
    ends_at          timestamptz not null,
    revoked_at       timestamptz,          -- set by a refund (FR-072)
    check (ends_at > starts_at)
);

create index lesson_pass_by_user on entitlements.lesson_pass (user_id);
