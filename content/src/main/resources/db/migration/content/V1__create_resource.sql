-- All four resource types (SRS 6.2 to 6.5) in one table, because they share the publication workflow
-- (SRS 6.10) and the catalogue. Columns that belong to one type are null for the others.
-- Files are never stored here, only their storage keys (SRS 9.3).
create table content.resource (
    type                          text        not null, -- ResourceType
    id                            uuid        not null,
    created_by                    uuid        not null,
    created_at                    timestamptz not null,
    -- details (SRS 14.2); level, subject and topic are curriculum's ids, so there are no keys to its tables
    title                         text        not null,
    description                   text        not null,
    education_level_id            uuid        not null,
    subject_id                    uuid        not null,
    topic_id                      uuid,
    origin                        text        not null, -- ContentOrigin (SRS 16.1)
    attribution                   text        not null,
    -- access, price and workflow
    access_level                  text        not null, -- AccessLevel
    price_amount                  numeric,
    price_currency                text,
    status                        text        not null, -- PublicationStatus
    distribution_rights_confirmed boolean     not null,
    featured                      boolean     not null,
    updated_at                    timestamptz not null,
    published_at                  timestamptz,
    -- lessons (SRS 6.2)
    video_key                     text,
    duration_nanos                bigint,               -- nanoseconds, so no part of the duration is lost
    transcript_key                text,
    -- academic materials (SRS 6.3)
    material_type                 text,
    -- question papers (SRS 6.4)
    examination_type              text,
    exam_year                     integer,
    -- the document of a material, paper or guide
    file_key                      text,
    file_format                   text,                 -- DocumentFormat
    file_size_bytes               bigint,
    -- premium guides (SRS 6.5)
    question_paper_id             uuid,
    preview_key                   text,
    preview_format                text,
    preview_size_bytes            bigint,
    primary key (type, id),
    constraint price_has_currency check ((price_amount is null) = (price_currency is null))
);
