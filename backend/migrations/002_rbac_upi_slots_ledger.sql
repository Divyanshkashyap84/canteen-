-- =============================================================================
-- SU Smart Canteen — Updated System Architecture Migration (002)
-- Apply AFTER: schema.sql, erp_schema_extension.sql, migrations/001_production_readiness.sql
-- Adds:
--   1. Eight individual staff roles (RBAC) + shift & activity tracking
--   2. Configurable smart break slot caps, auto-closure & holiday controls
--   3. UPI-only payment_ledger (duplicate prevention, refunds, settlements)
--   4. Private reopenable order tracking key support (zero customer login)
-- =============================================================================

-- ---------- 1. Expand Staff Roles to All 8 Required Roles ----------
ALTER TYPE staff_role_enum ADD VALUE IF NOT EXISTS 'INSTITUTION_ADMIN';
ALTER TYPE staff_role_enum ADD VALUE IF NOT EXISTS 'CANTEEN_OWNER';
ALTER TYPE staff_role_enum ADD VALUE IF NOT EXISTS 'HEAD_CHEF';
ALTER TYPE staff_role_enum ADD VALUE IF NOT EXISTS 'CASHIER';
ALTER TYPE staff_role_enum ADD VALUE IF NOT EXISTS 'ACCOUNTANT';
ALTER TYPE staff_role_enum ADD VALUE IF NOT EXISTS 'COLLECTION_STAFF';

ALTER TABLE admin_users
    ADD COLUMN IF NOT EXISTS full_name TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS email TEXT,
    ADD COLUMN IF NOT EXISTS phone TEXT,
    ADD COLUMN IF NOT EXISTS shift_label TEXT NOT NULL DEFAULT 'General Shift',
    ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMPTZ;

-- ---------- 2. Configurable Smart Break Slots & Capacity Controls ----------
ALTER TABLE pickup_slots
    ADD COLUMN IF NOT EXISTS max_orders_per_slot INT, -- NULL or 0 = unlimited; > 0 = enforced cap
    ADD COLUMN IF NOT EXISTS current_booked_count INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS auto_close_when_full BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS kitchen_capacity_hint INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS holiday_note TEXT;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'pickup_slots_cap_non_negative'
    ) THEN
        ALTER TABLE pickup_slots
            ADD CONSTRAINT pickup_slots_cap_non_negative
            CHECK (max_orders_per_slot IS NULL OR max_orders_per_slot >= 0);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'pickup_slots_booked_non_negative'
    ) THEN
        ALTER TABLE pickup_slots
            ADD CONSTRAINT pickup_slots_booked_non_negative
            CHECK (current_booked_count >= 0);
    END IF;
END $$;

CREATE OR REPLACE VIEW public_slot_availability AS
SELECT
    id,
    slot_code,
    department,
    label,
    window_text,
    slot_status,
    sort_order,
    is_advance_enabled,
    max_orders_per_slot,
    current_booked_count,
    CASE
        WHEN max_orders_per_slot IS NULL OR max_orders_per_slot = 0 THEN NULL
        ELSE GREATEST(max_orders_per_slot - current_booked_count, 0)
    END AS remaining_slots,
    CASE
        WHEN slot_status <> 'OPEN' THEN TRUE
        WHEN max_orders_per_slot IS NOT NULL AND max_orders_per_slot > 0 AND current_booked_count >= max_orders_per_slot THEN TRUE
        ELSE FALSE
    END AS is_fully_booked
FROM pickup_slots
ORDER BY sort_order ASC;

-- ---------- 3. UPI-Only Payment Ledger (Webhook Verified, Duplicate Proof) ----------
CREATE TABLE IF NOT EXISTS payment_ledger (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    gateway_name TEXT NOT NULL DEFAULT 'UPI_GATEWAY',
    gateway_txn_id TEXT UNIQUE,
    utr_ref TEXT UNIQUE,
    payment_method TEXT NOT NULL DEFAULT 'UPI' CHECK (payment_method = 'UPI'),
    entry_type TEXT NOT NULL CHECK (entry_type IN ('PAYMENT', 'SETTLEMENT', 'REFUND', 'REVERSAL')),
    amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
    status TEXT NOT NULL CHECK (status IN ('INITIATED', 'VERIFIED', 'FAILED', 'REFUNDED', 'DISPUTED')),
    verified_via_webhook BOOLEAN NOT NULL DEFAULT FALSE,
    settlement_date DATE,
    webhook_payload JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_payment_ledger_order ON payment_ledger(order_id);
CREATE INDEX IF NOT EXISTS idx_payment_ledger_status ON payment_ledger(status);
CREATE INDEX IF NOT EXISTS idx_payment_ledger_date ON payment_ledger(created_at DESC);

-- ---------- 4. Staff Activity & Shift Logs ----------
CREATE TABLE IF NOT EXISTS staff_activity_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    staff_user_id UUID REFERENCES admin_users(id) ON DELETE SET NULL,
    username TEXT NOT NULL,
    role_code TEXT NOT NULL,
    activity_type TEXT NOT NULL, -- 'LOGIN' | 'LOGOUT' | 'SHIFT_START' | 'SHIFT_END' | 'ORDER_ACTION' | 'PAYMENT_ACTION' | 'SLOT_ACTION'
    summary TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_staff_activity_created ON staff_activity_logs(created_at DESC);

-- ---------- 5. Enforce Complete RLS on New Tables ----------
ALTER TABLE payment_ledger ENABLE ROW LEVEL SECURITY;
ALTER TABLE staff_activity_logs ENABLE ROW LEVEL SECURITY;

-- Public anon key may never read or write payment_ledger or staff_activity_logs.
-- All updates occur strictly through authenticated server-side API routes / webhooks.
