-- User and resource ids belong to other modules, so there are no keys to their tables.

-- Inbox entries, also pushed to the device (SRS 6.9, "Notification records" in SRS 10.1).
create table notifications.notification (
    id            uuid primary key,
    recipient_id  uuid        not null,
    category      text        not null, -- NotificationCategory
    title         text        not null,
    body          text        not null,
    about_type    text,                 -- ResourceType, when the notification is about a resource
    about_id      uuid,
    created_at    timestamptz not null,
    read_at       timestamptz,
    constraint about_is_whole check ((about_type is null) = (about_id is null))
);

create index notification_by_recipient on notifications.notification (recipient_id);

-- What each user agreed to receive (A-33); one row per registered user (A-34).
create table notifications.preferences (
    user_id            uuid primary key,
    new_content_alerts boolean not null
);
