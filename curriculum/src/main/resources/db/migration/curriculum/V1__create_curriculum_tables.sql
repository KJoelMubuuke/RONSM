-- Education levels, subjects and topics (SRS 5).
create table curriculum.education_level (
    id    uuid primary key,
    code  text not null,
    name  text not null,
    stage text not null -- SecondaryStage
);

create table curriculum.subject (
    id   uuid primary key,
    name text not null
);

create table curriculum.topic (
    id         uuid primary key,
    subject_id uuid not null references curriculum.subject (id),
    name       text not null
);

create index topic_by_subject on curriculum.topic (subject_id);
