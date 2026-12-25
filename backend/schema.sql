-- =============================================================================
-- SU Smart Canteen — Centralized PostgreSQL / Supabase Migration Schema (V1.0)
-- REFERENCE ARTIFACT: Run inside your Supabase PostgreSQL project.
-- Single Source of Truth shared by the Vercel customer website and Android Admin APK.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ---------- Enums ----------
CREATE TYPE customer_type_enum AS ENUM ('STUDENT', 'FACULTY_STAFF', 'VISITOR');

CREATE TYPE slot_status_enum AS ENUM (
    'OPEN',
    'MANUALLY_PAUSED',
    'CLOSED',
    'EXPIRED',
    'HOLIDAY',
    'TEMPORARILY_UNAVAILABLE'
);

CREATE TYPE order_status_enum AS ENUM (
    'PAYMENT_PENDING',
    'PAYMENT_UNDER_REVIEW',
    'PAYMENT_VERIFIED',
    'CONFIRMED',
    'SCHEDULED',
    'PREPARING',
    'PARTIALLY_PREPARED',
    'READY',
    'COLLECTED',
    'DELAYED',
    'CANCELLED',
    'REFUND_PENDING',
    'REFUNDED',
    'RESCHEDULE_REQUIRED'
);

CREATE TYPE payment_state_enum AS ENUM ('SUSPICIOUS', 'UNVERIFIED', 'CONFIRMED');
CREATE TYPE staff_role_enum AS ENUM ('OWNER', 'MANAGER', 'KITCHEN_STAFF', 'PICKUP_STAFF');

-- ---------- Staff / RBAC ----------
CREATE TABLE admin_users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username TEXT UNIQUE NOT NULL,
    password_hash TEXT NOT NULL, -- Argon2id or bcrypt hash (never plaintext)
    role staff_role_enum NOT NULL DEFAULT 'KITCHEN_STAFF',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    failed_attempts INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- Canteen Settings (Unlimited pre-orders enabled by default) ----------
CREATE TABLE canteen_settings (
    id INT PRIMARY KEY CHECK (id = 1),
    canteen_name TEXT NOT NULL DEFAULT 'Smart Canteen',
    upi_vpa TEXT NOT NULL,
    canteen_open BOOLEAN NOT NULL DEFAULT TRUE,
    real_payments_enabled BOOLEAN NOT NULL DEFAULT FALSE, -- Keep FALSE until university approval
    opening_hours TEXT NOT NULL DEFAULT '08:00 AM – 05:00 PM',
    slot_duration_minutes INT NOT NULL DEFAULT 15,
    morning_advance_ordering_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    configured_stations INT NOT NULL DEFAULT 2,
    active_staff_count INT NOT NULL DEFAULT 3,
    prep_throughput_per_hour INT NOT NULL DEFAULT 0, -- 0 = ESTIMATE_UNAVAILABLE
    announcement TEXT NOT NULL DEFAULT '',
    public_website_url TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- Menu Catalog (Live updates without website redeployment) ----------
CREATE TABLE menu_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT UNIQUE NOT NULL,
    display_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE menu_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID REFERENCES menu_categories(id) ON DELETE SET NULL,
    name TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    price_paise BIGINT NOT NULL CHECK (price_paise > 0),
    prep_minutes INT NOT NULL DEFAULT 10,
    image_storage_path TEXT,
    jain_available BOOLEAN NOT NULL DEFAULT FALSE,
    bestseller BOOLEAN NOT NULL DEFAULT FALSE,
    available BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE menu_variants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    menu_item_id UUID NOT NULL REFERENCES menu_items(id) ON DELETE CASCADE,
    label TEXT NOT NULL,
    price_delta_paise BIGINT NOT NULL DEFAULT 0,
    available BOOLEAN NOT NULL DEFAULT TRUE
);

-- ---------- Pickup Slots (NO artificial 100-order cap) ----------
CREATE TABLE pickup_slots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    department TEXT NOT NULL,
    label TEXT NOT NULL,
    window_text TEXT NOT NULL,
    slot_status slot_status_enum NOT NULL DEFAULT 'OPEN',
    lead_time_minutes INT NOT NULL DEFAULT 10,
    is_advance_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- Guest Customer Snapshots (No Google Login / No Passwords) ----------
CREATE TABLE customers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_type customer_type_enum NOT NULL,
    full_name TEXT NOT NULL,
    mobile_number TEXT,
    email TEXT,
    enrollment_no TEXT,
    student_id_no TEXT,
    course TEXT,
    semester TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- Persistent Server-Side Checkout Sessions ----------
CREATE TABLE checkout_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slot_id UUID NOT NULL REFERENCES pickup_slots(id),
    customer_id UUID REFERENCES customers(id),
    expected_total_paise BIGINT NOT NULL CHECK (expected_total_paise > 0),
    expires_at TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL DEFAULT 'ACTIVE', -- ACTIVE | COMPLETED | EXPIRED | CANCELLED
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- Authoritative Orders & Immutable Price Snapshots ----------
CREATE TABLE orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    token_code TEXT UNIQUE NOT NULL,
    pickup_pin_hash TEXT NOT NULL,
    tracking_token_hash TEXT UNIQUE NOT NULL,
    customer_id UUID NOT NULL REFERENCES customers(id),
    slot_id UUID NOT NULL REFERENCES pickup_slots(id),
    department TEXT NOT NULL,
    order_status order_status_enum NOT NULL DEFAULT 'PAYMENT_PENDING',
    payment_state payment_state_enum NOT NULL DEFAULT 'UNVERIFIED',
    merchant_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    subtotal_paise BIGINT NOT NULL CHECK (subtotal_paise > 0),
    total_paise BIGINT NOT NULL CHECK (total_paise > 0),
    is_advance_order BOOLEAN NOT NULL DEFAULT TRUE,
    prepared_item_count INT NOT NULL DEFAULT 0,
    collected_at TIMESTAMPTZ,
    collected_by_admin_id UUID REFERENCES admin_users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    menu_item_id UUID REFERENCES menu_items(id) ON DELETE SET NULL,
    -- Immutable price snapshot at checkout (unaffected by later menu price changes)
    dish_name_snapshot TEXT NOT NULL,
    variant_label_snapshot TEXT NOT NULL DEFAULT 'Regular',
    customizations_snapshot TEXT NOT NULL DEFAULT '',
    unit_price_paise_snapshot BIGINT NOT NULL CHECK (unit_price_paise_snapshot > 0),
    quantity INT NOT NULL CHECK (quantity > 0)
);

-- ---------- 7-Layer Payment Evidence (Screenshots in PRIVATE Storage Bucket) ----------
CREATE TABLE payment_evidence (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    private_storage_path TEXT NOT NULL, -- Never a public URL
    image_sha256 TEXT NOT NULL,
    perceptual_dhash TEXT,
    submitted_utr TEXT,
    extracted_amount_paise BIGINT,
    consistency_score INT CHECK (consistency_score BETWEEN 0 AND 100),
    report_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    evidence_state TEXT NOT NULL DEFAULT 'RECEIVED',
    superseded_by UUID REFERENCES payment_evidence(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_evidence_sha256 ON payment_evidence(image_sha256);
CREATE INDEX idx_evidence_utr ON payment_evidence(submitted_utr);

-- ---------- Independent Layer-7 Merchant Settlement (Mandatory Kitchen Gate) ----------
CREATE TABLE payment_reconciliation (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID UNIQUE NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    merchant_reference_id TEXT UNIQUE NOT NULL,
    verified_amount_paise BIGINT NOT NULL CHECK (verified_amount_paise > 0),
    verification_source TEXT NOT NULL, -- 'MERCHANT_WEBHOOK' | 'MANUAL_BANK_RECONCILIATION'
    verified_by_admin_id UUID REFERENCES admin_users(id),
    verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- Refunds, Inventory, Expenses & Append-Only Audit Log ----------
CREATE TABLE refunds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    reason TEXT NOT NULL,
    refund_state TEXT NOT NULL DEFAULT 'REQUESTED',
    refund_reference TEXT,
    updated_by_admin_id UUID REFERENCES admin_users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE inventory_ingredients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    unit TEXT NOT NULL,
    current_stock NUMERIC(12, 2) NOT NULL DEFAULT 0,
    low_stock_threshold NUMERIC(12, 2) NOT NULL DEFAULT 0,
    supplier TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE expenses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category TEXT NOT NULL,
    description TEXT NOT NULL,
    amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
    recorded_by_admin_id UUID REFERENCES admin_users(id),
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_admin_id UUID REFERENCES admin_users(id),
    actor_label TEXT NOT NULL,
    entity_type TEXT NOT NULL, -- 'ORDER' | 'PAYMENT' | 'MENU' | 'SLOT' | 'SETTINGS' | 'PICKUP'
    entity_id TEXT NOT NULL,
    action TEXT NOT NULL,
    summary TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE idempotency_keys (
    key TEXT PRIMARY KEY,
    response_code INT NOT NULL,
    response_body JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ---------- Row Level Security (Zero-Trust Baseline) ----------
ALTER TABLE menu_categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE menu_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE menu_variants ENABLE ROW LEVEL SECURITY;
ALTER TABLE pickup_slots ENABLE ROW LEVEL SECURITY;
ALTER TABLE orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE order_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE payment_evidence ENABLE ROW LEVEL SECURITY;
ALTER TABLE payment_reconciliation ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE admin_users ENABLE ROW LEVEL SECURITY;

-- Public read-only access for menu and pickup slots (no login required for browsing)
CREATE POLICY public_read_categories ON menu_categories FOR SELECT USING (active = TRUE);
CREATE POLICY public_read_items ON menu_items FOR SELECT USING (TRUE);
CREATE POLICY public_read_variants ON menu_variants FOR SELECT USING (TRUE);
CREATE POLICY public_read_slots ON pickup_slots FOR SELECT USING (TRUE);

-- All order, payment, evidence, audit, and admin access MUST go through
-- authenticated server-side backend routes using least-privilege service credentials.
-- Never expose SUPABASE_SERVICE_ROLE_KEY in the Vercel frontend or Android APK.

-- ---------- Realtime Publication (Enable live sync to authorized subscribers) ----------
ALTER PUBLICATION supabase_realtime ADD TABLE menu_items, menu_variants, pickup_slots, orders;
