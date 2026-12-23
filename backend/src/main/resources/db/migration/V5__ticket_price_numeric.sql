alter table ticket_types rename column price_minor to price_amount;
alter table ticket_types
alter column price_amount type numeric(12, 2) using (price_amount / 100.0);