-- A-52: a purchase buys one resource or one lesson pass, never both.
alter table commerce.purchase
    alter column resource_type drop not null,
    alter column resource_id drop not null,
    add column lesson_pass text; -- LessonPassPlan

alter table commerce.purchase add constraint purchase_buys_one_thing check (
    (resource_type is not null and resource_id is not null and lesson_pass is null)
    or (resource_type is null and resource_id is null and lesson_pass is not null));

-- The price an administrator set for each pass; a missing row means its standard price.
create table commerce.lesson_pass_price (
    plan           text primary key, -- LessonPassPlan
    price_amount   numeric not null check (price_amount > 0),
    price_currency text    not null
);
