-- Wrong passwords of the last few minutes, by contact, whether or not it has an account (SRS 7.3, A-47).
create table accounts.failed_sign_in (
    contact text        not null, -- normalised like user_account.contact
    at      timestamptz not null
);

create index failed_sign_in_by_contact on accounts.failed_sign_in (contact, at);
create index failed_sign_in_by_time on accounts.failed_sign_in (at);
