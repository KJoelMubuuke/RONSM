-- Resource ids belong to content and user ids to accounts, so there are no keys to their tables.

-- Who opened what, and when (FR-059). Append-only; position keeps the order records were added.
create table learning.access_record (
    position      bigint generated always as identity primary key,
    student_id    uuid        not null,
    resource_type text        not null, -- ResourceType
    resource_id   uuid        not null,
    at            timestamptz not null
);

create index access_record_by_student on learning.access_record (student_id);
create index access_record_by_time on learning.access_record (at);

-- Resources saved for later (FR-016, FR-026, FR-063). One per student and resource.
create table learning.bookmark (
    student_id    uuid        not null,
    resource_type text        not null,
    resource_id   uuid        not null,
    saved_at      timestamptz not null,
    primary key (student_id, resource_type, resource_id)
);

-- Where to resume a lesson (FR-014) and whether it is completed (FR-061). Lessons only.
create table learning.lesson_progress (
    student_id     uuid        not null,
    lesson_id      uuid        not null,
    position_nanos bigint      not null check (position_nanos >= 0), -- nanoseconds, so nothing is lost
    completed_at   timestamptz,
    updated_at     timestamptz not null,
    primary key (student_id, lesson_id)
);
