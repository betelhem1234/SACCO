-- V4: Add Loan Transfer Fee and Update Fee Settings

ALTER TABLE loans ADD COLUMN IF NOT EXISTS transfer_fee NUMERIC(19, 4) DEFAULT 0;

-- Seed loan transfer fee and interest settings
INSERT INTO settings (id, key, value, description)
VALUES 
    (gen_random_uuid(), 'loan_transfer_fee_type', 'PERCENTAGE', 'Loan transfer fee type: PERCENTAGE or FLAT'),
    (gen_random_uuid(), 'loan_transfer_fee_rate', '0.0', 'Loan transfer fee percentage rate or fixed ETB amount'),
    (gen_random_uuid(), 'loan_transfer_fee_account_id', '', 'Ledger account for loan transfer fee revenue'),
    (gen_random_uuid(), 'loan_interest_account_id', '', 'Global ledger account for loan interest revenue')
ON CONFLICT (key) DO NOTHING;

-- Update existing loan fee deduction mode default if set to old naming
UPDATE settings SET value = 'ON_DISBURSEMENT' WHERE key = 'loan_fee_deduction_mode' AND value = 'DEDUCT_FROM_PRINCIPAL';
