CREATE TABLE events (
    id                  uuid         primary key,
    organizer_id        uuid         not null,
    title               varchar(150) not null,
    slug                varchar(180) not null,
    description         text,
    category            varchar(30)  not null,
    venue_name          varchar(150) not null,
    address_line        varchar(255),
    city                varchar(100) not null,
    country_code        char(2)      not null default 'GE',
    starts_at           timestamptz  not null,
    ends_at             timestamptz  not null,
    timezone            varchar(64)  not null default 'Asia/Tbilisi',
    status              varchar(20)  not null default 'DRAFT',
    published_at        timestamptz,
    cancelled_at        timestamptz,
    cancellation_reason varchar(500),
    version             bigint       not null default 0,
    created_at          timestamptz  not null default now(),
    updated_at          timestamptz  not null default now(),

    constraint uq_events_slug     unique (slug),
    constraint ck_events_time     check  (ends_at > starts_at),
    constraint ck_events_status   check  (status in ('DRAFT', 'PUBLISHED', 'CANCELLED')),
    constraint ck_events_category check  (category in
        ('CONCERT', 'CONFERENCE', 'SPORTS', 'THEATRE', 'WORKSHOP', 'FESTIVAL', 'OTHER')),
    constraint ck_events_published check (status = 'DRAFT' or published_at is not null),
    constraint ck_events_cancelled check (status <> 'CANCELLED' or cancelled_at is not null)
);

create index ix_events_status_starts_at on events (status, starts_at);
create index ix_events_organizer_id     on events (organizer_id, created_at desc);
create index ix_events_city_lower       on events (lower(city));

CREATE TABLE ticket_types (
    id             uuid         primary key,
    event_id       uuid         not null references events (id) on delete cascade,
    name           varchar(80)  not null,
    description    varchar(500),
    price_minor    bigint       not null,
    currency       char(3)      not null default 'GEL',
    capacity       integer      not null,
    max_per_order  integer      not null default 10,
    sales_start_at timestamptz,
    sales_end_at   timestamptz,
    sort_order     integer      not null default 0,
    created_at     timestamptz  not null default now(),
    updated_at     timestamptz  not null default now(),

    constraint ck_ticket_types_price     check (price_minor >= 0),
    constraint ck_ticket_types_capacity  check (capacity > 0),
    constraint ck_ticket_types_max_order check (max_per_order between 1 and 50),
    constraint ck_ticket_types_sales     check (sales_end_at is null or sales_start_at is null
                                                or sales_end_at > sales_start_at)
);

create index ix_ticket_types_event_id on ticket_types (event_id, sort_order);
create unique index uq_ticket_types_event_name on ticket_types (event_id, lower(name));