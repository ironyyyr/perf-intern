create extension if not exists "pgcrypto";

create table if not exists customer (
    customer_uuid uuid primary key,
    last_name varchar(100) not null,
    first_name varchar(100) not null,
    middle_name varchar(100) not null,
    birth_date date not null,
    passport_series varchar(20) not null,
    passport_number varchar(20) not null
);

create table if not exists preapp (
    preapproved_offer_uuid uuid primary key,
    customer_uuid uuid not null references customer(customer_uuid),
    credit_amount numeric(15, 2) not null,
    payment_amount numeric(15, 2) not null,
    credit_term integer not null,
    is_accepted boolean not null default false
);

create table if not exists application (
    application_uuid uuid primary key,
    customer_uuid uuid not null references customer(customer_uuid),
    product varchar(100) not null,
    requested_amount numeric(15, 2) not null,
    requested_term integer not null,
    status varchar(30) not null,
    preapproved_offer_uuid uuid null references preapp(preapproved_offer_uuid),
    external_credits_count integer null,
    decision_reason varchar(500) null,
    created_at timestamp not null,
    updated_at timestamp not null
);

create table if not exists credithistory (
    external_credit_uuid uuid primary key,
    customer_uuid uuid not null references customer(customer_uuid),
    application_uuid uuid not null references application(application_uuid),
    credit_open_date date not null,
    credit_close_date date null,
    is_active boolean not null,
    credit_amount numeric(15, 2) not null,
    payment_amount numeric(15, 2) not null
);

create table if not exists loanstatus (
    internal_credit_uuid uuid primary key,
    application_uuid uuid not null references application(application_uuid),
    customer_uuid uuid not null references customer(customer_uuid),
    product varchar(100) not null,
    credit_start_date date not null,
    credit_end_date date not null,
    payment_amount numeric(15, 2) not null,
    credit_amount numeric(15, 2) not null,
    is_approved boolean not null
);

create index if not exists idx_loanstatus_customer on loanstatus(customer_uuid);
create index if not exists idx_loanstatus_filters on loanstatus(product, credit_start_date, credit_end_date, is_approved);
create index if not exists idx_preapp_customer on preapp(customer_uuid, is_accepted);
create index if not exists idx_application_customer on application(customer_uuid, status);
