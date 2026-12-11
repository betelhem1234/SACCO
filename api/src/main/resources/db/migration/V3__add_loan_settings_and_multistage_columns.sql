-- V3: Multi-Stage Loan Workflow and Fee Configuration Columns

ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS doc_verified_by UUID REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS doc_verified_at BIGINT;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS doc_verification_note TEXT;

ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS audited_by UUID REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS audited_at BIGINT;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS audit_note TEXT;

ALTER TABLE loans ADD COLUMN IF NOT EXISTS service_fee NUMERIC(19, 4) DEFAULT 0;
ALTER TABLE loans ADD COLUMN IF NOT EXISTS insurance_fee NUMERIC(19, 4) DEFAULT 0;
ALTER TABLE loans ADD COLUMN IF NOT EXISTS net_disbursed_amount NUMERIC(19, 4);
ALTER TABLE loans ADD COLUMN IF NOT EXISTS fee_deduction_mode VARCHAR(50) DEFAULT 'DEDUCT_FROM_PRINCIPAL';

-- Seed default loan settings if not present
INSERT INTO settings (id, key, value, description)
VALUES 
    (gen_random_uuid(), 'loan_require_doc_verification', 'false', 'Require document and collateral verification before approval'),
    (gen_random_uuid(), 'loan_require_auditor_review', 'false', 'Require auditor or credit committee review before approval'),
    (gen_random_uuid(), 'loan_service_fee_type', 'PERCENTAGE', 'Loan service fee type: PERCENTAGE or FLAT'),
    (gen_random_uuid(), 'loan_service_fee_rate', '1.0', 'Loan service fee percentage rate or fixed ETB amount'),
    (gen_random_uuid(), 'loan_service_fee_account_id', '', 'Ledger account for service fee revenue'),
    (gen_random_uuid(), 'loan_insurance_fee_type', 'PERCENTAGE', 'Loan insurance fee type: PERCENTAGE or FLAT'),
    (gen_random_uuid(), 'loan_insurance_fee_rate', '1.0', 'Loan insurance fee percentage rate or fixed ETB amount'),
    (gen_random_uuid(), 'loan_insurance_fee_account_id', '', 'Ledger account for loan insurance fund'),
    (gen_random_uuid(), 'loan_fee_deduction_mode', 'DEDUCT_FROM_PRINCIPAL', 'Fee collection mode: DEDUCT_FROM_PRINCIPAL or UPFRONT_CASH')
ON CONFLICT (key) DO NOTHING;
