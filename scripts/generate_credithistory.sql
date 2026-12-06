-- Generate demo data for credithistory table.
--
-- Usage options:
-- 1. Run as-is to generate 5 records per existing application.
-- 2. Change records_per_application in the params CTE below.
--
-- Notes:
-- - The script uses existing rows from the application table, so FK constraints stay valid.
-- - It does not delete old rows automatically.
-- - To regenerate cleanly, run:
--     delete from credithistory;

with params as (
    select 5::int as records_per_application
),
source_applications as (
    select
        application_uuid,
        customer_uuid
    from application
),
generated as (
    select
        gen_random_uuid() as external_credit_uuid,
        app.customer_uuid,
        app.application_uuid,
        current_date - ((120 + floor(random() * 2200))::int) as credit_open_date,
        (random() < 0.45) as is_active,
        round((50000 + random() * 1950000)::numeric, 2) as credit_amount,
        (6 + floor(random() * 42))::int as payment_term_months
    from source_applications app
    cross join params p
    cross join generate_series(1, p.records_per_application) as seq(record_no)
),
prepared as (
    select
        external_credit_uuid,
        customer_uuid,
        application_uuid,
        credit_open_date,
        case
            when is_active then null
            else credit_open_date + ((payment_term_months * 30) + (floor(random() * 90))::int)
        end as credit_close_date,
        is_active,
        credit_amount,
        round((credit_amount / payment_term_months)::numeric, 2) as payment_amount
    from generated
)
insert into credithistory (
    external_credit_uuid,
    customer_uuid,
    application_uuid,
    credit_open_date,
    credit_close_date,
    is_active,
    credit_amount,
    payment_amount
)
select
    external_credit_uuid,
    customer_uuid,
    application_uuid,
    credit_open_date,
    credit_close_date,
    is_active,
    credit_amount,
    payment_amount
from prepared
order by customer_uuid, application_uuid;
