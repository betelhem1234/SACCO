-- V7: Add loan amortization calendar setting and schedule columns

-- Add ethiopian_due_date column to loan_schedule
ALTER TABLE loan_schedule ADD COLUMN IF NOT EXISTS ethiopian_due_date VARCHAR(50);

-- Add amortization_calendar column to loans
ALTER TABLE loans ADD COLUMN IF NOT EXISTS amortization_calendar VARCHAR(20) DEFAULT 'GREGORIAN';

-- Seed default setting for loan amortization calendar (ETHIOPIAN or GREGORIAN)
INSERT INTO settings (id, key, value, description)
VALUES 
    (gen_random_uuid(), 'loan_amortization_calendar', 'GREGORIAN', 'Loan amortization schedule calendar type: ETHIOPIAN or GREGORIAN')
ON CONFLICT (key) DO NOTHING;
