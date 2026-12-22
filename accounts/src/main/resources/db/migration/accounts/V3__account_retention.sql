-- A-50: when each account was last used, and whether its owner was warned it will be deleted for lack of use.
alter table accounts.user_account add column last_active_at timestamptz;
update accounts.user_account set last_active_at = registered_at;
alter table accounts.user_account alter column last_active_at set not null;
alter table accounts.user_account add column inactivity_warned_at timestamptz;

create index student_by_last_use on accounts.user_account (last_active_at) where role = 'STUDENT';

-- A-11, A-50: erasing an account takes its sessions and reset codes with it.
alter table accounts.session drop constraint session_user_id_fkey,
    add constraint session_user_id_fkey foreign key (user_id) references accounts.user_account (id) on delete cascade;
alter table accounts.password_reset_token drop constraint password_reset_token_user_id_fkey,
    add constraint password_reset_token_user_id_fkey
        foreign key (user_id) references accounts.user_account (id) on delete cascade;
