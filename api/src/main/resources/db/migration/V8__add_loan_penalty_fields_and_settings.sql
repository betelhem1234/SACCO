-- V8: Add loan penalty columns to loan_schedule and seed dynamic penalty configuration settings

-- 1. Add penalty columns to loan_schedule
ALTER TABLE loan_schedule ADD COLUMN IF NOT EXISTS penalty_amount NUMERIC(19, 4) DEFAULT 0;
ALTER TABLE loan_schedule ADD COLUMN IF NOT EXISTS interest_of_interest_amount NUMERIC(19, 4) DEFAULT 0;
ALTER TABLE loan_schedule ADD COLUMN IF NOT EXISTS paid_penalty_amount NUMERIC(19, 4) DEFAULT 0;

-- 2. Seed dynamic settings for loan delinquency and penalty calculation
INSERT INTO settings (id, key, value, description)
VALUES
    -- Universal / Method Selection
    (gen_random_uuid(), 'loan_penalty_calculation_method', 'DAILY_PRORATED', 'Penalty calculation method: NONE, COMPOUND_INTEREST_OF_INTEREST, DAILY_PRORATED, TIERED_BY_OVERDUE_MONTHS, TIERED_BY_DAYS_BRACKET'),
    (gen_random_uuid(), 'loan_penalty_grace_period_enabled', 'true', 'Whether a grace period applies before penalty calculation begins'),
    (gen_random_uuid(), 'loan_penalty_grace_period_days', '4', 'Number of grace days after due date before penalties accrue'),
    (gen_random_uuid(), 'loan_penalty_account_id', '', 'Ledger account for loan penalty fee revenue'),

    -- Method 1 & 2 rates
    (gen_random_uuid(), 'loan_penalty_rate', '5.0', 'Nominal loan penalty rate percentage (used in pro-rata and compound penalty calculation)'),
    (gen_random_uuid(), 'loan_interest_of_interest_rate', '2.0', 'Interest-on-interest rate percentage for overdue interest'),

    -- Method 3: Position-Based Tiered Cumulative Month Rates
    (gen_random_uuid(), 'loan_penalty_month_1_rate', '8.0', 'Penalty rate percentage for 1st overdue month'),
    (gen_random_uuid(), 'loan_penalty_month_2_rate', '7.0', 'Penalty rate percentage for 2nd overdue month'),
    (gen_random_uuid(), 'loan_penalty_month_3_rate', '6.0', 'Penalty rate percentage for 3rd overdue month'),
    (gen_random_uuid(), 'loan_penalty_month_4_rate', '5.0', 'Penalty rate percentage for 4th overdue month'),
    (gen_random_uuid(), 'loan_penalty_month_5_7_rate', '4.0', 'Penalty rate percentage for 5th to 7th overdue months'),
    (gen_random_uuid(), 'loan_penalty_month_8_11_rate', '3.0', 'Penalty rate percentage for 8th to 11th overdue months'),
    (gen_random_uuid(), 'loan_penalty_month_12_plus_rate', '2.0', 'Penalty rate percentage for 12th overdue month and beyond'),

    -- Method 4: Days-Overdue Aging Bracket Rates
    (gen_random_uuid(), 'loan_penalty_bracket_1_5_rate', '2.0', 'Penalty rate percentage for 1 to 5 days overdue'),
    (gen_random_uuid(), 'loan_penalty_bracket_6_15_rate', '5.0', 'Penalty rate percentage for 6 to 15 days overdue'),
    (gen_random_uuid(), 'loan_penalty_bracket_16_30_rate', '10.0', 'Penalty rate percentage for 16 to 30 days overdue'),
    (gen_random_uuid(), 'loan_penalty_bracket_31_60_rate', '15.0', 'Penalty rate percentage for 31 to 60 days overdue'),
    (gen_random_uuid(), 'loan_penalty_bracket_over_60_rate', '20.0', 'Penalty rate percentage for over 60 days overdue')
ON CONFLICT (key) DO NOTHING;
