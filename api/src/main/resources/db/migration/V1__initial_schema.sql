-- V1: Initial SACCO Database Schema

CREATE TABLE IF NOT EXISTS regions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT
);

CREATE TABLE IF NOT EXISTS subcities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    state_id UUID REFERENCES regions(id) ON DELETE SET NULL,
    description TEXT
);

CREATE TABLE IF NOT EXISTS educations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT
);

CREATE TABLE IF NOT EXISTS branches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT
);

CREATE TABLE IF NOT EXISTS account_classifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    account_type INTEGER
);

CREATE TABLE IF NOT EXISTS accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    account_number VARCHAR(100),
    account_type INTEGER,
    account_category INTEGER,
    date BIGINT,
    is_active BOOLEAN DEFAULT TRUE,
    is_parent BOOLEAN DEFAULT FALSE,
    classification_id UUID REFERENCES account_classifications(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_number VARCHAR(100),
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(50),
    birth_date BIGINT,
    is_male BOOLEAN,
    member_type INTEGER,
    membership_status INTEGER,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    registration_date BIGINT,
    mother_name VARCHAR(255),
    telephone VARCHAR(50),
    home_phone_number VARCHAR(50),
    address TEXT,
    membership_date BIGINT,
    reg_date BIGINT,
    state_id UUID REFERENCES regions(id) ON DELETE SET NULL,
    subcity UUID REFERENCES subcities(id) ON DELETE SET NULL,
    woreda VARCHAR(100),
    house_no VARCHAR(100),
    kebele VARCHAR(100),
    job_field VARCHAR(255),
    work_address TEXT,
    fayda_id_no VARCHAR(100),
    id_no VARCHAR(100),
    education_id UUID REFERENCES educations(id) ON DELETE SET NULL,
    is_company BOOLEAN DEFAULT FALSE,
    is_employee BOOLEAN DEFAULT FALSE,
    is_member BOOLEAN DEFAULT TRUE,
    parent_id UUID,
    family_size INTEGER,
    age INTEGER,
    nationality VARCHAR(100),
    immediate_contact_full_name VARCHAR(255),
    immediate_contact_firstname VARCHAR(100),
    immediate_contact_middlename VARCHAR(100),
    immediate_contact_lastname VARCHAR(100),
    immediate_contact_phone VARCHAR(50),
    immediate_contact_subcity VARCHAR(100),
    immediate_contact_region VARCHAR(100),
    immediate_contact_email VARCHAR(255),
    immediate_contact_house_no VARCHAR(100),
    immediate_contact_woreda VARCHAR(100),
    status INTEGER DEFAULT 1,
    reason TEXT,
    monthly_income INTEGER,
    saving_book_no VARCHAR(100),
    membership_type INTEGER,
    marital_status INTEGER,
    login_id VARCHAR(100),
    referral UUID
);

CREATE TABLE IF NOT EXISTS member_beneficiaries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    member_id UUID NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    name VARCHAR(255),
    relation_type INTEGER,
    birth_date BIGINT,
    remark TEXT,
    unique_relation VARCHAR(100),
    house_no VARCHAR(100),
    state_id UUID,
    woreda VARCHAR(100),
    subcity UUID,
    kebele VARCHAR(100),
    telephone VARCHAR(50),
    is_male BOOLEAN
);

CREATE TABLE IF NOT EXISTS member_referrals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    member_id UUID NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    first_name VARCHAR(100),
    middle_name VARCHAR(100),
    last_name VARCHAR(100),
    mother_name VARCHAR(100),
    family_size INTEGER,
    job_field VARCHAR(100),
    marital_status INTEGER,
    work_address TEXT,
    fayda_id_no VARCHAR(100),
    birth_date BIGINT,
    age INTEGER,
    is_male BOOLEAN,
    telephone VARCHAR(50),
    email VARCHAR(255),
    state_id UUID,
    subcity UUID,
    woreda VARCHAR(100),
    house_no VARCHAR(100),
    immediate_contact_full_name VARCHAR(255),
    immediate_contact_phone VARCHAR(50)
);

CREATE TABLE IF NOT EXISTS saving_types (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    account_id UUID REFERENCES accounts(id) ON DELETE SET NULL,
    description TEXT,
    is_mandatory BOOLEAN DEFAULT FALSE,
    minimum_amount NUMERIC(19, 4)
);

CREATE TABLE IF NOT EXISTS savings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    member_id UUID NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    saving_amount NUMERIC(19, 4) NOT NULL,
    saving_date BIGINT NOT NULL,
    ftp VARCHAR(100),
    saving_type UUID REFERENCES saving_types(id) ON DELETE SET NULL,
    account_id UUID REFERENCES accounts(id) ON DELETE SET NULL,
    remark TEXT,
    withdrawal_id UUID,
    transfer_id UUID,
    created_at BIGINT,
    status VARCHAR(50),
    approved_by UUID,
    approved_at BIGINT,
    requested_by UUID
);

CREATE TABLE IF NOT EXISTS loan_types (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    required_months INTEGER,
    required_saving_percentage NUMERIC(10, 4),
    required_share_percentage NUMERIC(10, 4),
    male_interest_amount NUMERIC(10, 4),
    female_interest_amount NUMERIC(10, 4),
    required_maximum_amount NUMERIC(19, 4),
    maximum_repayment_months INTEGER,
    required_share_unit_count INTEGER,
    interest_collective_account UUID,
    late_interest_collective_account UUID,
    late_interest_payable_account UUID,
    long_term_principal_account UUID,
    short_term_principal_account UUID,
    penalty_collective_account UUID,
    transfer_fee_collective_account UUID,
    service_fee_collective_account UUID,
    insurance_fee_collective_account UUID,
    description TEXT,
    loan_code VARCHAR(100),
    loan_term VARCHAR(50),
    created_at BIGINT
);

CREATE TABLE IF NOT EXISTS loan_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    member_id UUID NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    loan_type_id UUID NOT NULL REFERENCES loan_types(id),
    requested_amount NUMERIC(19, 4) NOT NULL,
    requested_months INTEGER NOT NULL,
    purpose TEXT,
    status VARCHAR(50) DEFAULT 'PENDING',
    created_at BIGINT,
    approved_by UUID,
    approved_at BIGINT,
    requested_by UUID
);

CREATE TABLE IF NOT EXISTS loans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_request_id UUID REFERENCES loan_requests(id) ON DELETE SET NULL,
    member_id UUID NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    loan_type_id UUID NOT NULL REFERENCES loan_types(id),
    approved_amount NUMERIC(19, 4) NOT NULL,
    interest_rate NUMERIC(10, 4) NOT NULL,
    term_months INTEGER NOT NULL,
    is_disbursed BOOLEAN DEFAULT FALSE,
    disbursed_at BIGINT,
    status VARCHAR(50) DEFAULT 'APPROVED',
    created_at BIGINT
);

CREATE TABLE IF NOT EXISTS journal_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    entry_date BIGINT NOT NULL,
    description TEXT,
    reference_type VARCHAR(100),
    reference_id UUID,
    debit_amount NUMERIC(19, 4) DEFAULT 0,
    credit_amount NUMERIC(19, 4) DEFAULT 0,
    created_at BIGINT
);

CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    status VARCHAR(50) DEFAULT 'ACTIVE',
    failed_attempts INTEGER DEFAULT 0,
    locked_until BIGINT,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    created_at BIGINT
);

CREATE TABLE IF NOT EXISTS roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE IF NOT EXISTS permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE IF NOT EXISTS role_permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES permissions(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE IF NOT EXISTS settings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    key VARCHAR(255) NOT NULL UNIQUE,
    value TEXT,
    description TEXT
);
