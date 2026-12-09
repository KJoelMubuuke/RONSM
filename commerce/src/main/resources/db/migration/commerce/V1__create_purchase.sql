-- Purchases, recorded separately from the access they grant (SRS 10.3, FR-050, FR-068).
create table commerce.purchase (
    id                    uuid primary key,
    buyer_id              uuid        not null,
    resource_type         text        not null, -- ResourceType; content's id, no cross-schema key
    resource_id           uuid        not null,
    price_amount          numeric     not null, -- copied from the catalogue when the purchase started
    price_currency        text        not null,
    payment_method        text        not null, -- PaymentMethod (FR-065)
    status                text        not null, -- PaymentStatus (SRS 12.3, A-21)
    transaction_reference text unique,          -- FR-070: one reference pays for one purchase only
    initiated_at          timestamptz not null,
    updated_at            timestamptz not null,
    completed_at          timestamptz
);

create index purchase_by_buyer on commerce.purchase (buyer_id);
