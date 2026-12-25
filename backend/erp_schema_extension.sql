-- =====================================================================
-- SU Smart Canteen OS — ERP, POS Billing, GST & Double-Entry Accounting
-- PostgreSQL Schema Extension (Apply after backend/schema.sql)
-- Monetary values strictly stored in integer paise (BIGINT).
-- =====================================================================

CREATE TYPE gst_reg_type_enum AS ENUM ('REGULAR', 'COMPOSITION', 'UNREGISTERED');
CREATE TYPE tax_mode_enum AS ENUM ('INCLUSIVE', 'EXCLUSIVE');
CREATE TYPE supply_scope_enum AS ENUM ('INTRA_STATE', 'INTER_STATE');
CREATE TYPE account_type_enum AS ENUM ('ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE');
CREATE TYPE voucher_type_enum AS ENUM ('SALES', 'CREDIT_NOTE', 'PAYMENT', 'RECEIPT', 'JOURNAL', 'CONTRA', 'PURCHASE');

CREATE TABLE gst_config (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    outlet_name TEXT NOT NULL,
    legal_name TEXT NOT NULL,
    gstin TEXT NOT NULL,
    registration_type gst_reg_type_enum NOT NULL DEFAULT 'REGULAR',
    state_code TEXT NOT NULL DEFAULT '24',
    default_rate_pct INT NOT NULL DEFAULT 5 CHECK (default_rate_pct IN (0, 5, 12, 18)),
    composition_rate_pct INT NOT NULL DEFAULT 5 CHECK (composition_rate_pct IN (1, 5)),
    tax_mode tax_mode_enum NOT NULL DEFAULT 'INCLUSIVE',
    default_hsn_sac TEXT NOT NULL DEFAULT '996331',
    invoice_prefix TEXT NOT NULL DEFAULT 'SC/26-27/',
    financial_year TEXT NOT NULL DEFAULT '2026-27',
    ca_approved BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE hsn_sac_master (
    code TEXT PRIMARY KEY,
    description TEXT NOT NULL,
    category TEXT NOT NULL,
    rate_pct INT NOT NULL CHECK (rate_pct IN (0, 5, 12, 18)),
    supply_type TEXT NOT NULL CHECK (supply_type IN ('HSN', 'SAC'))
);

-- ---------- Double-Entry Chart of Accounts & Journal Vouchers ----------
CREATE TABLE gl_accounts (
    code TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    account_type account_type_enum NOT NULL,
    account_group TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE journal_vouchers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    voucher_no TEXT UNIQUE NOT NULL,
    voucher_type voucher_type_enum NOT NULL,
    voucher_date DATE NOT NULL DEFAULT CURRENT_DATE,
    narration TEXT NOT NULL,
    reference_id TEXT,
    created_by_admin_id UUID REFERENCES admin_users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE journal_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    voucher_id UUID NOT NULL REFERENCES journal_vouchers(id) ON DELETE CASCADE,
    account_code TEXT NOT NULL REFERENCES gl_accounts(code),
    debit_paise BIGINT NOT NULL DEFAULT 0 CHECK (debit_paise >= 0),
    credit_paise BIGINT NOT NULL DEFAULT 0 CHECK (credit_paise >= 0),
    note TEXT,
    CHECK ((debit_paise > 0 AND credit_paise = 0) OR (credit_paise > 0 AND debit_paise = 0))
);

-- ---------- Sequential POS & Online Tax Invoices ----------
CREATE TABLE pos_invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_no TEXT UNIQUE NOT NULL,
    order_id UUID REFERENCES orders(id),
    invoice_date DATE NOT NULL DEFAULT CURRENT_DATE,
    customer_name TEXT NOT NULL,
    customer_type TEXT NOT NULL,
    channel TEXT NOT NULL CHECK (channel IN ('POS_COUNTER', 'ONLINE_ORDER')),
    supply_scope supply_scope_enum NOT NULL DEFAULT 'INTRA_STATE',
    tax_mode tax_mode_enum NOT NULL DEFAULT 'INCLUSIVE',
    registration_type gst_reg_type_enum NOT NULL DEFAULT 'REGULAR',
    discount_paise BIGINT NOT NULL DEFAULT 0 CHECK (discount_paise >= 0),
    taxable_total_paise BIGINT NOT NULL CHECK (taxable_total_paise >= 0),
    cgst_total_paise BIGINT NOT NULL DEFAULT 0,
    sgst_total_paise BIGINT NOT NULL DEFAULT 0,
    igst_total_paise BIGINT NOT NULL DEFAULT 0,
    grand_total_paise BIGINT NOT NULL CHECK (grand_total_paise >= 0),
    payment_mode TEXT NOT NULL CHECK (payment_mode IN ('UPI', 'CASH', 'SPLIT', 'PENDING')),
    upi_paid_paise BIGINT NOT NULL DEFAULT 0,
    cash_paid_paise BIGINT NOT NULL DEFAULT 0,
    utr_ref TEXT,
    reprint_count INT NOT NULL DEFAULT 0,
    status TEXT NOT NULL DEFAULT 'ISSUED' CHECK (status IN ('ISSUED', 'CREDIT_NOTED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE pos_invoice_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_id UUID NOT NULL REFERENCES pos_invoices(id) ON DELETE CASCADE,
    menu_item_id UUID REFERENCES menu_items(id) ON DELETE SET NULL,
    dish_name_snapshot TEXT NOT NULL,
    hsn_sac TEXT NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    unit_price_paise BIGINT NOT NULL CHECK (unit_price_paise >= 0),
    gst_rate_pct INT NOT NULL,
    taxable_paise BIGINT NOT NULL,
    cgst_paise BIGINT NOT NULL DEFAULT 0,
    sgst_paise BIGINT NOT NULL DEFAULT 0,
    igst_paise BIGINT NOT NULL DEFAULT 0,
    line_total_paise BIGINT NOT NULL
);

-- ---------- Suppliers, Purchases, Dish Costing, Wastage & Reconciliation ----------
CREATE TABLE suppliers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    gstin TEXT NOT NULL DEFAULT 'UNREGISTERED',
    contact TEXT,
    category TEXT NOT NULL,
    balance_payable_paise BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE purchase_bills (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bill_no TEXT NOT NULL,
    bill_date DATE NOT NULL DEFAULT CURRENT_DATE,
    supplier_id UUID NOT NULL REFERENCES suppliers(id),
    category TEXT NOT NULL,
    taxable_paise BIGINT NOT NULL,
    gst_rate_pct INT NOT NULL,
    cgst_paise BIGINT NOT NULL DEFAULT 0,
    sgst_paise BIGINT NOT NULL DEFAULT 0,
    total_paise BIGINT NOT NULL,
    itc_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    payment_mode TEXT NOT NULL CHECK (payment_mode IN ('CASH', 'BANK', 'CREDIT')),
    description TEXT
);

CREATE TABLE wastage_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    material_id UUID NOT NULL REFERENCES inventory_ingredients(id),
    qty NUMERIC(12, 2) NOT NULL CHECK (qty > 0),
    cost_paise BIGINT NOT NULL CHECK (cost_paise >= 0),
    reason TEXT NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE bank_settlements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    settlement_date DATE NOT NULL,
    gateway TEXT NOT NULL,
    online_sales_paise BIGINT NOT NULL,
    gateway_fee_paise BIGINT NOT NULL DEFAULT 0,
    expected_settlement_paise BIGINT NOT NULL,
    actual_bank_settlement_paise BIGINT NOT NULL,
    utr_ref TEXT UNIQUE NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('MATCHED', 'SHORTAGE', 'EXCESS', 'PENDING'))
);

CREATE TABLE cashier_closings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    closing_date DATE NOT NULL,
    cashier_name TEXT NOT NULL,
    expected_cash_paise BIGINT NOT NULL,
    counted_cash_paise BIGINT NOT NULL,
    upi_total_paise BIGINT NOT NULL,
    invoice_count INT NOT NULL,
    variance_paise BIGINT NOT NULL,
    closed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Zero-Trust RLS Baseline (Restrict all ERP tables to authorized staff via backend service role)
ALTER TABLE gst_config ENABLE ROW LEVEL SECURITY;
ALTER TABLE hsn_sac_master ENABLE ROW LEVEL SECURITY;
ALTER TABLE gl_accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE journal_vouchers ENABLE ROW LEVEL SECURITY;
ALTER TABLE journal_lines ENABLE ROW LEVEL SECURITY;
ALTER TABLE pos_invoices ENABLE ROW LEVEL SECURITY;
ALTER TABLE pos_invoice_lines ENABLE ROW LEVEL SECURITY;
ALTER TABLE suppliers ENABLE ROW LEVEL SECURITY;
ALTER TABLE purchase_bills ENABLE ROW LEVEL SECURITY;
ALTER TABLE wastage_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE bank_settlements ENABLE ROW LEVEL SECURITY;
ALTER TABLE cashier_closings ENABLE ROW LEVEL SECURITY;
