-- =============================================================================
-- SU Smart Canteen — Multi-Tenant Isolation, Complete Audit Schema &
-- Atomic Concurrency Protections (Migration 003)
-- Apply AFTER:
--   1. backend/schema.sql
--   2. backend/erp_schema_extension.sql
--   3. backend/migrations/001_production_readiness.sql
--   4. backend/migrations/002_rbac_upi_slots_ledger.sql
-- Safe to re-run (idempotent DDL).
-- =============================================================================

-- ---------- 1. Multi-Tenant Institution & Canteen Isolation ----------
CREATE TABLE IF NOT EXISTS institutions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT UNIQUE NOT NULL,
    name TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS canteens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id) ON DELETE RESTRICT,
    code TEXT UNIQUE NOT NULL,
    name TEXT NOT NULL,
    opening_hours TEXT NOT NULL DEFAULT '08:00 AM – 05:00 PM',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- 2. Normalized RBAC Tables ----------
CREATE TABLE IF NOT EXISTS roles (
    code TEXT PRIMARY KEY,
    display_name TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS permissions (
    code TEXT PRIMARY KEY,
    description TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS staff_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID REFERENCES institutions(id),
    canteen_id UUID REFERENCES canteens(id),
    auth_user_id UUID UNIQUE, -- Links to Supabase Auth auth.users(id)
    username TEXT UNIQUE NOT NULL,
    full_name TEXT NOT NULL,
    shift_label TEXT NOT NULL DEFAULT 'General Shift',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS staff_role_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    staff_id UUID NOT NULL REFERENCES staff_profiles(id) ON DELETE CASCADE,
    role_code TEXT NOT NULL REFERENCES roles(code) ON DELETE RESTRICT,
    institution_id UUID REFERENCES institutions(id),
    canteen_id UUID REFERENCES canteens(id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (staff_id, role_code)
);

-- ---------- 3. Recipes, Ingredients, Allergens, Food Assets & Inventory Movements ----------
CREATE TABLE IF NOT EXISTS ingredients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    canteen_id UUID REFERENCES canteens(id),
    name TEXT NOT NULL,
    unit TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS recipes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    menu_item_id UUID NOT NULL REFERENCES menu_items(id) ON DELETE CASCADE,
    version INT NOT NULL DEFAULT 1,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS recipe_ingredients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipe_id UUID NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
    ingredient_id UUID NOT NULL REFERENCES ingredients(id) ON DELETE RESTRICT,
    qty_per_unit NUMERIC(12, 4) NOT NULL CHECK (qty_per_unit > 0),
    UNIQUE (recipe_id, ingredient_id)
);

CREATE TABLE IF NOT EXISTS allergens (
    code TEXT PRIMARY KEY,
    label TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS food_assets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    menu_item_id UUID NOT NULL REFERENCES menu_items(id) ON DELETE CASCADE,
    asset_type TEXT NOT NULL CHECK (asset_type IN ('THUMBNAIL', 'HERO', 'ANIMATION_CONFIG', 'GLB_MODEL')),
    storage_path TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'APPROVED')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS inventory_movements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ingredient_id UUID NOT NULL REFERENCES inventory_ingredients(id) ON DELETE RESTRICT,
    order_id UUID REFERENCES orders(id),
    movement_type TEXT NOT NULL CHECK (movement_type IN ('PURCHASE', 'RESERVE', 'CONSUME', 'RELEASE', 'WASTAGE', 'ADJUST')),
    qty_delta NUMERIC(12, 4) NOT NULL,
    reason TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- 4. Scheduling, Reservations, Sessions & Status History ----------
CREATE TABLE IF NOT EXISTS break_schedules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID REFERENCES institutions(id),
    canteen_id UUID REFERENCES canteens(id),
    name TEXT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    is_holiday BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS slot_reservations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slot_id UUID NOT NULL REFERENCES pickup_slots(id) ON DELETE CASCADE,
    guest_session_id TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'CONSUMED', 'EXPIRED', 'RELEASED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS guest_sessions (
    id TEXT PRIMARY KEY,
    canteen_id UUID REFERENCES canteens(id),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS order_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    from_status TEXT,
    to_status TEXT NOT NULL,
    actor_label TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- 5. Payment Attempts, Verified Events, Collection Tokens & Monitoring ----------
CREATE TABLE IF NOT EXISTS payment_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    idempotency_key TEXT UNIQUE NOT NULL,
    amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
    payment_method TEXT NOT NULL DEFAULT 'UPI' CHECK (payment_method = 'UPI'),
    status TEXT NOT NULL DEFAULT 'INITIATED' CHECK (status IN ('INITIATED', 'PENDING', 'VERIFIED', 'FAILED', 'EXPIRED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS payment_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    gateway_event_id TEXT UNIQUE NOT NULL,
    order_id UUID REFERENCES orders(id),
    event_type TEXT NOT NULL,
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    payload JSONB NOT NULL DEFAULT '{}'::JSONB,
    received_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS collection_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID UNIQUE NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    token_code TEXT UNIQUE NOT NULL,
    used_at TIMESTAMPTZ,
    collected_by_staff_id UUID REFERENCES admin_users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS invoice_counters (
    scope_key TEXT PRIMARY KEY,
    last_number BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS error_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    error_code TEXT NOT NULL,
    service TEXT NOT NULL,
    summary TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    canteen_id UUID REFERENCES canteens(id),
    recipient_role TEXT,
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- 6. Optimistic Concurrency & Tenant Columns on Core Tables ----------
ALTER TABLE menu_categories ADD COLUMN IF NOT EXISTS institution_id UUID REFERENCES institutions(id);
ALTER TABLE menu_items ADD COLUMN IF NOT EXISTS institution_id UUID REFERENCES institutions(id);
ALTER TABLE pickup_slots ADD COLUMN IF NOT EXISTS institution_id UUID REFERENCES institutions(id);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS institution_id UUID REFERENCES institutions(id);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS canteen_id UUID REFERENCES canteens(id);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 1;
ALTER TABLE pos_invoices ADD COLUMN IF NOT EXISTS institution_id UUID REFERENCES institutions(id);
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS idempotency_key TEXT UNIQUE;

-- ---------- 7. Append-Only Protection Trigger on audit_logs ----------
CREATE OR REPLACE FUNCTION prevent_audit_log_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs is append-only; % is prohibited.', TG_OP;
END;
$$ LANGUAGE plpgsql;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_trigger WHERE tgname = 'trg_audit_logs_immutable'
    ) THEN
        CREATE TRIGGER trg_audit_logs_immutable
            BEFORE UPDATE OR DELETE ON audit_logs
            FOR EACH ROW EXECUTE FUNCTION prevent_audit_log_mutation();
    END IF;
END $$;

-- ---------- 8. Atomic Concurrency Functions (Row-Locked) ----------
CREATE OR REPLACE FUNCTION reserve_pickup_slot_atomic(
    p_slot_id UUID,
    p_guest_session_id TEXT,
    p_ttl_seconds INT DEFAULT 300
) RETURNS BOOLEAN AS $$
DECLARE
    v_slot pickup_slots%ROWTYPE;
BEGIN
    SELECT * INTO v_slot FROM pickup_slots WHERE id = p_slot_id FOR UPDATE;
    IF NOT FOUND OR v_slot.slot_status <> 'OPEN' THEN
        RETURN FALSE;
    END IF;
    IF v_slot.max_orders_per_slot IS NOT NULL AND v_slot.max_orders_per_slot > 0 THEN
        IF v_slot.current_booked_count >= v_slot.max_orders_per_slot THEN
            RETURN FALSE;
        END IF;
    END IF;
    UPDATE pickup_slots
    SET current_booked_count = current_booked_count + 1,
        slot_status = CASE
            WHEN auto_close_when_full AND max_orders_per_slot IS NOT NULL AND max_orders_per_slot > 0 AND current_booked_count + 1 >= max_orders_per_slot
                THEN 'CLOSED'::slot_status_enum
            ELSE slot_status
        END,
        updated_at = NOW()
    WHERE id = p_slot_id;

    INSERT INTO slot_reservations (slot_id, guest_session_id, expires_at, status)
    VALUES (p_slot_id, p_guest_session_id, NOW() + make_interval(secs => p_ttl_seconds), 'ACTIVE');

    RETURN TRUE;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION consume_collection_token_once(
    p_token_code TEXT,
    p_staff_id UUID
) RETURNS TEXT AS $$
DECLARE
    v_tok collection_tokens%ROWTYPE;
BEGIN
    SELECT * INTO v_tok FROM collection_tokens WHERE token_code = p_token_code FOR UPDATE;
    IF NOT FOUND THEN
        RETURN 'NOT_FOUND';
    END IF;
    IF v_tok.used_at IS NOT NULL THEN
        RETURN 'TOKEN_ALREADY_USED';
    END IF;
    UPDATE collection_tokens
    SET used_at = NOW(), collected_by_staff_id = p_staff_id
    WHERE id = v_tok.id;

    UPDATE orders
    SET order_status = 'COLLECTED',
        collected_at = NOW(),
        collected_by_admin_id = p_staff_id,
        version = version + 1,
        updated_at = NOW()
    WHERE id = v_tok.order_id;

    RETURN 'COLLECTED';
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION next_invoice_number(
    p_scope_key TEXT,
    p_prefix TEXT
) RETURNS TEXT AS $$
DECLARE
    v_num BIGINT;
BEGIN
    INSERT INTO invoice_counters (scope_key, last_number)
    VALUES (p_scope_key, 1)
    ON CONFLICT (scope_key)
    DO UPDATE SET last_number = invoice_counters.last_number + 1
    RETURNING last_number INTO v_num;

    RETURN p_prefix || LPAD(v_num::TEXT, 5, '0');
END;
$$ LANGUAGE plpgsql;

-- ---------- 9. Enforce Zero-Trust RLS on ALL New Tables ----------
ALTER TABLE institutions ENABLE ROW LEVEL SECURITY;
ALTER TABLE canteens ENABLE ROW LEVEL SECURITY;
ALTER TABLE roles ENABLE ROW LEVEL SECURITY;
ALTER TABLE permissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE staff_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE staff_role_assignments ENABLE ROW LEVEL SECURITY;
ALTER TABLE ingredients ENABLE ROW LEVEL SECURITY;
ALTER TABLE recipes ENABLE ROW LEVEL SECURITY;
ALTER TABLE recipe_ingredients ENABLE ROW LEVEL SECURITY;
ALTER TABLE allergens ENABLE ROW LEVEL SECURITY;
ALTER TABLE food_assets ENABLE ROW LEVEL SECURITY;
ALTER TABLE inventory_movements ENABLE ROW LEVEL SECURITY;
ALTER TABLE break_schedules ENABLE ROW LEVEL SECURITY;
ALTER TABLE slot_reservations ENABLE ROW LEVEL SECURITY;
ALTER TABLE guest_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE order_status_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE payment_attempts ENABLE ROW LEVEL SECURITY;
ALTER TABLE payment_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE collection_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_counters ENABLE ROW LEVEL SECURITY;
ALTER TABLE error_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE notifications ENABLE ROW LEVEL SECURITY;

-- Seed all 8 standard roles idempotently
INSERT INTO roles (code, display_name, description) VALUES
    ('INSTITUTION_ADMIN', 'Institution Admin', 'Institution management, audits and reports'),
    ('CANTEEN_OWNER', 'Canteen Owner', 'Complete canteen management'),
    ('MANAGER', 'Manager', 'Staff, menu, inventory and operations'),
    ('HEAD_CHEF', 'Head Chef', 'Kitchen management and preparation'),
    ('KITCHEN_STAFF', 'Kitchen Staff', 'Assigned food preparation'),
    ('CASHIER', 'Cashier', 'Payment verification and billing'),
    ('ACCOUNTANT', 'Accountant', 'GST, expenses and financial reports'),
    ('COLLECTION_STAFF', 'Collection Staff', 'Token verification and food handover')
ON CONFLICT (code) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description;
