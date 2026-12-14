-- Settings an administrator may change (A-42). One row per setting; a missing row means its default.
create table content.setting (
    name    text    primary key,
    enabled boolean not null
);
