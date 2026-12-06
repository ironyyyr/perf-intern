insert into customer (customer_uuid, last_name, first_name, middle_name, birth_date, passport_series, passport_number)
values
    ('11111111-1111-1111-1111-111111111111', 'Иванов', 'Иван', 'Иванович', '1990-01-15', '4001', '123456'),
    ('22222222-2222-2222-2222-222222222222', 'Петрова', 'Анна', 'Сергеевна', '1988-08-21', '4002', '654321'),
    ('33333333-3333-3333-3333-333333333333', 'Сидоров', 'Павел', 'Алексеевич', '1995-03-12', '4003', '998877')
on conflict do nothing;

insert into preapp (preapproved_offer_uuid, customer_uuid, credit_amount, payment_amount, credit_term, is_accepted)
values
    ('aaaaaaa1-aaaa-aaaa-aaaa-aaaaaaaaaaa1', '11111111-1111-1111-1111-111111111111', 250000.00, 20833.33, 12, false),
    ('aaaaaaa2-aaaa-aaaa-aaaa-aaaaaaaaaaa2', '11111111-1111-1111-1111-111111111111', 600000.00, 25000.00, 24, false),
    ('bbbbbbb1-bbbb-bbbb-bbbb-bbbbbbbbbbb1', '22222222-2222-2222-2222-222222222222', 300000.00, 12500.00, 24, false),
    ('ccccccc1-cccc-cccc-cccc-ccccccccccc1', '33333333-3333-3333-3333-333333333333', 150000.00, 12500.00, 12, true)
on conflict do nothing;

insert into application (
    application_uuid,
    customer_uuid,
    product,
    requested_amount,
    requested_term,
    status,
    preapproved_offer_uuid,
    external_credits_count,
    decision_reason,
    created_at,
    updated_at
)
values
    ('f1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111', 'Consumer Loan', 200000.00, 12, 'APPROVED', null, 2, 'Initial seed approved application', now() - interval '30 days', now() - interval '30 days'),
    ('f2222222-2222-2222-2222-222222222222', '22222222-2222-2222-2222-222222222222', 'Auto Loan', 800000.00, 36, 'REJECTED', null, 7, 'Initial seed rejected application', now() - interval '20 days', now() - interval '20 days')
on conflict do nothing;

insert into loanstatus (
    internal_credit_uuid,
    application_uuid,
    customer_uuid,
    product,
    credit_start_date,
    credit_end_date,
    payment_amount,
    credit_amount,
    is_approved
)
values
    ('d1111111-1111-1111-1111-111111111111', 'f1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111', 'Consumer Loan', current_date - 30, current_date + 335, 16666.67, 200000.00, true),
    ('d2222222-2222-2222-2222-222222222222', 'f2222222-2222-2222-2222-222222222222', '22222222-2222-2222-2222-222222222222', 'Auto Loan', current_date - 20, current_date + 1060, 22222.22, 800000.00, false)
on conflict do nothing;
