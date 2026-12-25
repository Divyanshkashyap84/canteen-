-- =============================================================================
-- SU Smart Canteen — Production Readiness Migration (001)
-- Apply AFTER:
--   1. backend/schema.sql
--   2. backend/erp_schema_extension.sql
-- Safe to re-run (idempotent DDL using IF NOT EXISTS / DO blocks).
-- =============================================================================

-- ---------- 1. Stable Natural Keys for Idempotent Catalog & Slot Sync ----------
ALTER TABLE menu_items
    ADD COLUMN IF NOT EXISTS sku TEXT;

ALTER TABLE menu_variants
    ADD COLUMN IF NOT EXISTS variant_key TEXT;

ALTER TABLE pickup_slots
    ADD COLUMN IF NOT EXISTS slot_code TEXT;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'menu_items_sku_key'
    ) THEN
        ALTER TABLE menu_items ADD CONSTRAINT menu_items_sku_key UNIQUE (sku);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'menu_variants_variant_key_key'
    ) THEN
        ALTER TABLE menu_variants ADD CONSTRAINT menu_variants_variant_key_key UNIQUE (variant_key);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'pickup_slots_slot_code_key'
    ) THEN
        ALTER TABLE pickup_slots ADD CONSTRAINT pickup_slots_slot_code_key UNIQUE (slot_code);
    END IF;
END $$;

-- ---------- 2. Optional Verified Student Profiles (Guest Ordering Still Default) ----------
CREATE TABLE IF NOT EXISTS students (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    enrollment_no TEXT UNIQUE NOT NULL,
    full_name TEXT NOT NULL,
    department TEXT NOT NULL DEFAULT 'All Departments',
    course TEXT,
    semester TEXT,
    mobile_number TEXT,
    email TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- 3. Recipe / Ingredient Costing Links ----------
CREATE TABLE IF NOT EXISTS menu_item_ingredients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    menu_item_id UUID NOT NULL REFERENCES menu_items(id) ON DELETE CASCADE,
    ingredient_id UUID NOT NULL REFERENCES inventory_ingredients(id) ON DELETE RESTRICT,
    qty_per_unit NUMERIC(12, 4) NOT NULL CHECK (qty_per_unit > 0),
    UNIQUE (menu_item_id, ingredient_id)
);

-- ---------- 4. Normalized Payments Ledger ----------
CREATE TABLE IF NOT EXISTS payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    payment_mode TEXT NOT NULL CHECK (payment_mode IN ('UPI', 'CASH', 'SPLIT')),
    amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
    utr_ref TEXT,
    payment_state payment_state_enum NOT NULL DEFAULT 'UNVERIFIED',
    merchant_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    verified_by_admin_id UUID REFERENCES admin_users(id),
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- 5. GST Return Working Papers ----------
CREATE TABLE IF NOT EXISTS gst_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    return_type TEXT NOT NULL CHECK (return_type IN ('GSTR1', 'GSTR3B', 'CMP08')),
    period_label TEXT NOT NULL, -- e.g. '2026-12'
    taxable_value_paise BIGINT NOT NULL DEFAULT 0,
    cgst_paise BIGINT NOT NULL DEFAULT 0,
    sgst_paise BIGINT NOT NULL DEFAULT 0,
    igst_paise BIGINT NOT NULL DEFAULT 0,
    itc_claimed_paise BIGINT NOT NULL DEFAULT 0,
    net_payable_paise BIGINT NOT NULL DEFAULT 0,
    status TEXT NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'CA_REVIEW', 'FILED')),
    generated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (return_type, period_label)
);

-- ---------- 6. Public-Safe Read View (Excludes UPI Secrets & Internal Notes) ----------
CREATE OR REPLACE VIEW public_canteen_status AS
SELECT
    canteen_name,
    canteen_open,
    real_payments_enabled,
    opening_hours,
    slot_duration_minutes,
    morning_advance_ordering_enabled,
    announcement,
    updated_at
FROM canteen_settings
WHERE id = 1;

-- ---------- 7. Indexes for Peak Break-Time Traffic ----------
CREATE INDEX IF NOT EXISTS idx_menu_items_category ON menu_items(category_id);
CREATE INDEX IF NOT EXISTS idx_menu_items_available ON menu_items(available);
CREATE INDEX IF NOT EXISTS idx_orders_slot_status ON orders(slot_id, order_status);
CREATE INDEX IF NOT EXISTS idx_orders_created_at ON orders(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_order_items_order_id ON order_items(order_id);
CREATE INDEX IF NOT EXISTS idx_payments_order_id ON payments(order_id);
CREATE INDEX IF NOT EXISTS idx_payments_utr ON payments(utr_ref);
CREATE INDEX IF NOT EXISTS idx_audit_logs_created_at ON audit_logs(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_pos_invoices_date ON pos_invoices(invoice_date);
CREATE INDEX IF NOT EXISTS idx_journal_vouchers_date ON journal_vouchers(voucher_date);

-- ---------- 8. Enforce RLS on EVERY Table (Zero-Trust Complete Coverage) ----------
ALTER TABLE canteen_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE customers ENABLE ROW LEVEL SECURITY;
ALTER TABLE checkout_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE refunds ENABLE ROW LEVEL SECURITY;
ALTER TABLE inventory_ingredients ENABLE ROW LEVEL SECURITY;
ALTER TABLE expenses ENABLE ROW LEVEL SECURITY;
ALTER TABLE idempotency_keys ENABLE ROW LEVEL SECURITY;
ALTER TABLE students ENABLE ROW LEVEL SECURITY;
ALTER TABLE menu_item_ingredients ENABLE ROW LEVEL SECURITY;
ALTER TABLE payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE gst_records ENABLE ROW LEVEL SECURITY;

-- Note:
-- Public anon key can ONLY SELECT active categories, menu items, variants, and pickup slots
-- (policies already created in backend/schema.sql).
-- ALL writes and ALL sensitive reads (orders, customers, students, payments, evidence,
-- ERP invoices, journals, GST records, audit logs, admin_users) are strictly blocked for
-- anon/public clients and must pass through authenticated server-side API routes using
-- SUPABASE_SERVICE_ROLE_KEY or Supabase Auth role-checked policies.

-- Optional staff read access for authenticated Supabase Auth users with JWT claim app_role
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'orders' AND policyname = 'staff_read_orders'
    ) THEN
        CREATE POLICY staff_read_orders ON orders
            FOR SELECT TO authenticated
            USING ((auth.jwt() -> 'app_metadata' ->> 'role') IN ('OWNER', 'MANAGER', 'KITCHEN_STAFF', 'PICKUP_STAFF'));
    END IF;
END $$;

-- ---------- 9. Safe Realtime Publication Registration ----------
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'menu_items'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE menu_items;
        END IF;
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'menu_variants'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE menu_variants;
        END IF;
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'pickup_slots'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE pickup_slots;
        END IF;
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'orders'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE orders;
        END IF;
    END IF;
END $$;
