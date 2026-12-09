-- Registered users and their profiles (SRS 4, 6.1, "UserProfiles" in SRS 10.1).
create table accounts.user_account (
    id                    uuid primary key,
    contact               text        not null unique, -- lower-case email or E.164 phone (FR-001, A-08, A-13)
    password_hash         text        not null,
    role                  text        not null,        -- Role
    registered_at         timestamptz not null,
    status                text        not null,        -- AccountStatus
    display_name          text,                        -- FR-004
    education_level_id    uuid,                        -- FR-005; curriculum's id, no cross-schema key
    deletion_requested_at timestamptz,                 -- FR-008, A-11
    constraint deletion_time_iff_requested
        check ((status = 'DELETION_REQUESTED') = (deletion_requested_at is not null))
);

-- FR-006. Subject ids belong to curriculum, so there is no key to its table.
create table accounts.preferred_subject (
    user_id    uuid not null references accounts.user_account (id) on delete cascade,
    subject_id uuid not null,
    primary key (user_id, subject_id)
);

-- Signed-in sessions (FR-002, FR-007, SRS 7.3).
create table accounts.session (
    token      text primary key,
    user_id    uuid        not null references accounts.user_account (id),
    issued_at  timestamptz not null,
    expires_at timestamptz not null,
    revoked_at timestamptz
);

create index session_by_user on accounts.session (user_id);

-- Single-use password reset codes (FR-003, A-10).
create table accounts.password_reset_token (
    code       text primary key,
    user_id    uuid        not null references accounts.user_account (id),
    expires_at timestamptz not null,
    used_at    timestamptz
);
