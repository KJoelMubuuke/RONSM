-- A-52: premium lessons are opened with a lesson pass, so a lesson has no price of its own.
update content.resource set price_amount = null, price_currency = null where type = 'LESSON';

-- A-53: every guide costs UGX 2,000 until an administrator gives it another price (FR-049). An archived guide is
-- read-only (A-17) and keeps the price it was sold at.
update content.resource set price_amount = 2000, price_currency = 'UGX'
where type = 'PREMIUM_GUIDE' and status <> 'ARCHIVED';
