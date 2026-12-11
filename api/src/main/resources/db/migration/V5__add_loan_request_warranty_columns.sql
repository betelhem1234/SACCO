-- V5: Add warranty and collateral columns to loan_requests

ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS warranties TEXT;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS warranty_amount NUMERIC(19, 4);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS warranty_type VARCHAR(50);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS warranty_description TEXT;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS warranty_details TEXT;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS guarantor_member_id UUID;
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS guarantor_name VARCHAR(255);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS guarantor_phone VARCHAR(100);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS property_title_no VARCHAR(150);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS property_location VARCHAR(255);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS vehicle_plate_no VARCHAR(100);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS employer_name VARCHAR(255);
ALTER TABLE loan_requests ADD COLUMN IF NOT EXISTS monthly_salary NUMERIC(19, 4);
