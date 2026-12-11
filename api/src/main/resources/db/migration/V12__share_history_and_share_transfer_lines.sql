-- V12: Share history + per-line share transfer breakdown + ftp on share purchases

-- share_purchases / share_transfers were previously created only by Hibernate
-- (ddl-auto=update) and are NOT in any earlier migration. Full CREATE IF NOT
-- EXISTS below so this migration is safe both on the live DB and fresh installs.

CREATE TABLE IF NOT EXISTS share_purchases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    member_id UUID NOT NULL,
    units DOUBLE PRECISION NOT NULL,
    total_amount DOUBLE PRECISION NOT NULL,
    purchase_date BIGINT NOT NULL,
    bank_id UUID,
    transaction_reference VARCHAR(255),
    service_fee DOUBLE PRECISION,
    remark TEXT,
    transfer_id UUID,
    created_at BIGINT NOT NULL,
    status VARCHAR(20),
    approved_by UUID,
    approved_at BIGINT,
    requested_by UUID,
    rejected_by UUID,
    rejected_at BIGINT,
    ftp VARCHAR(255)
);

-- Existing Hibernate-created table may already have the column; this is a no-op safety.
ALTER TABLE share_purchases ADD COLUMN IF NOT EXISTS ftp VARCHAR(255);

CREATE TABLE IF NOT EXISTS share_transfers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_member_id UUID NOT NULL,
    destination_member_id UUID NOT NULL,
    units DOUBLE PRECISION NOT NULL,
    total_amount DOUBLE PRECISION NOT NULL,
    transfer_date BIGINT NOT NULL,
    ftp VARCHAR(255) NOT NULL,
    remark TEXT,
    created_at BIGINT NOT NULL
);

-- Lifecycle of each share purchase: one open row per active holding, closed on
-- transfer/exit. target_id links back to the originating share_purchases row.
CREATE TABLE IF NOT EXISTS share_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    target_id UUID NOT NULL,
    member_id UUID NOT NULL,
    units DOUBLE PRECISION NOT NULL,
    total_amount DOUBLE PRECISION NOT NULL,
    start_date BIGINT NOT NULL,
    end_date BIGINT,
    ftp VARCHAR(255)
);

-- Per-holding breakdown of a share transfer. transfer_id -> share_transfers.id,
-- purchase_id -> the specific source share_purchases row being transferred from.
CREATE TABLE IF NOT EXISTS share_transfer_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_id UUID NOT NULL,
    purchase_id UUID NOT NULL,
    units DOUBLE PRECISION NOT NULL,
    total_amount DOUBLE PRECISION NOT NULL,
    remark VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_share_history_member ON share_history(member_id);
CREATE INDEX IF NOT EXISTS idx_share_history_target ON share_history(target_id);
CREATE INDEX IF NOT EXISTS idx_share_transfer_lines_transfer ON share_transfer_lines(transfer_id);
CREATE INDEX IF NOT EXISTS idx_share_purchases_ftp ON share_purchases(ftp);