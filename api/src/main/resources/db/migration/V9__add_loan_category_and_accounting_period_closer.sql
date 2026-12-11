-- V9: Add loan category, commission rate, short/long term principal tracking, and accounting period closer settings

-- 1. Add loan category and commission (saving interest tax) rate to loan types
ALTER TABLE IF EXISTS loan_types ADD COLUMN IF NOT EXISTS loan_category VARCHAR(50) DEFAULT 'NORMAL';
ALTER TABLE IF EXISTS loan_types ADD COLUMN IF NOT EXISTS saving_interest_tax NUMERIC(10, 4) DEFAULT 0.0000;
ALTER TABLE IF EXISTS loan_type ADD COLUMN IF NOT EXISTS loan_category VARCHAR(50) DEFAULT 'NORMAL';
ALTER TABLE IF EXISTS loan_type ADD COLUMN IF NOT EXISTS saving_interest_tax NUMERIC(10, 4) DEFAULT 0.0000;

-- 2. Add loan category, commission rate, and short/long term principal breakdown to loans
ALTER TABLE IF EXISTS loans ADD COLUMN IF NOT EXISTS loan_category VARCHAR(50) DEFAULT 'NORMAL';
ALTER TABLE IF EXISTS loans ADD COLUMN IF NOT EXISTS commission_rate NUMERIC(10, 4) DEFAULT 0.0000;
ALTER TABLE IF EXISTS loans ADD COLUMN IF NOT EXISTS short_term_amount NUMERIC(19, 4) DEFAULT 0.0000;
ALTER TABLE IF EXISTS loans ADD COLUMN IF NOT EXISTS long_term_amount NUMERIC(19, 4) DEFAULT 0.0000;

ALTER TABLE IF EXISTS loan ADD COLUMN IF NOT EXISTS loan_category VARCHAR(50) DEFAULT 'NORMAL';
ALTER TABLE IF EXISTS loan ADD COLUMN IF NOT EXISTS commission_rate NUMERIC(10, 4) DEFAULT 0.0000;
ALTER TABLE IF EXISTS loan ADD COLUMN IF NOT EXISTS short_term_amount NUMERIC(19, 4) DEFAULT 0.0000;
ALTER TABLE IF EXISTS loan ADD COLUMN IF NOT EXISTS long_term_amount NUMERIC(19, 4) DEFAULT 0.0000;

-- 3. Seed default accounting period closer settings (Month: 7 [July], Day: 8 [8th])
INSERT INTO settings (id, key, value, description)
VALUES 
    (gen_random_uuid(), 'loan_accounting_period_closer_month', '7', 'Accounting period fiscal closer month (1 to 12). Used to split loan principal receivables into short-term (<= closer date in current year) and long-term (> closer date).'),
    (gen_random_uuid(), 'loan_accounting_period_closer_day', '8', 'Accounting period fiscal closer day of month (1 to 31). Default is 8 (July 8, coinciding with Ethiopian fiscal year closer).')
ON CONFLICT (key) DO NOTHING;
