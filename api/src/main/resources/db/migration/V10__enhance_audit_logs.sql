-- V10: Create and enhance audit_logs table for comprehensive activity tracking

CREATE TABLE IF NOT EXISTS audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID,
    username VARCHAR(255),
    user_full_name VARCHAR(255),
    action VARCHAR(100) NOT NULL,
    module VARCHAR(100),
    entity_name VARCHAR(100),
    entity_id VARCHAR(255),
    description TEXT,
    old_values TEXT,
    new_values TEXT,
    ip_address VARCHAR(100),
    status VARCHAR(50) DEFAULT 'SUCCESS',
    timestamp TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Ensure all columns exist in case table was created previously by Hibernate
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS username VARCHAR(255);
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS user_full_name VARCHAR(255);
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS action VARCHAR(100);
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS module VARCHAR(100);
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS entity_name VARCHAR(100);
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS entity_id VARCHAR(255);
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS description TEXT;
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS old_values TEXT;
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS new_values TEXT;
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS ip_address VARCHAR(100);
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS status VARCHAR(50) DEFAULT 'SUCCESS';
ALTER TABLE IF EXISTS audit_logs ADD COLUMN IF NOT EXISTS timestamp TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP;

-- Performance indexes for querying and filtering
CREATE INDEX IF NOT EXISTS idx_audit_logs_timestamp ON audit_logs(timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_user_id ON audit_logs(user_id);
CREATE INDEX IF NOT EXISTS idx_audit_logs_action ON audit_logs(action);
CREATE INDEX IF NOT EXISTS idx_audit_logs_module ON audit_logs(module);
CREATE INDEX IF NOT EXISTS idx_audit_logs_entity_name ON audit_logs(entity_name);
