-- V6: Add requested_amount to loans and approved_amount to loan_requests

ALTER TABLE loans ADD COLUMN IF NOT EXISTS requested_amount NUMERIC(19, 4);
ALTER TABLE loans ADD COLUMN IF NOT EXISTS service_fee_source VARCHAR(50);
ALTER TABLE loans ADD COLUMN IF NOT EXISTS insurance_fee_source VARCHAR(50);
ALTER TABLE loans ADD COLUMN IF NOT EXISTS service_fee_reference_no VARCHAR(100);
ALTER TABLE loans ADD COLUMN IF NOT EXISTS insurance_fee_reference_no VARCHAR(100);

ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS approved_amount NUMERIC(19, 4);

-- Backfill requested_amount from loan_requests
UPDATE loans l
SET requested_amount = lr.requested_amount
FROM loan_requests lr
WHERE l.loan_request_id = lr.id AND l.requested_amount IS NULL;

-- Fallback for any without request link
UPDATE loans SET requested_amount = approved_amount WHERE requested_amount IS NULL;
