# SU Smart Canteen — Vercel + Supabase Production Deployment Guide

> **Pre-Deployment Status Disclosure:** This repository is prepared for Vercel + Supabase deployment, but **no external cloud accounts (GitHub, Vercel, Supabase, OCR worker, FCM, or merchant payment webhooks) are connected inside this workspace**. Follow the steps below to complete live deployment.

---

## 1. Architecture Summary

| Layer | Location | Stack |
|---|---|---|
| **Customer Website + ERP Web Portal** | `website/` | React 18, TypeScript, Vite 6, Tailwind 3.4, Zustand, TanStack Query, `@supabase/supabase-js`, GSAP, Framer Motion |
| **Serverless Backend API** | `website/api/` | Vercel Node Serverless Functions (`/api/health`, `/api/menu`, `/api/orders/checkout`, `/api/orders/track`, `/api/orders`, `/api/payments/webhook`) |
| **Central Database** | `backend/` | Supabase PostgreSQL + Realtime + Row Level Security (RLS) + Storage |
| **Staff / Owner Admin App** | `app/` | Native Android (Kotlin + Jetpack Compose + Material 3) with `Dashboard | Orders | POS | Kitchen | More` |

---

## 2. Supabase Database Setup (Run in Exact Order)

1. Create separate Supabase projects for **staging** and **production**.
2. Open **SQL Editor** and run these files in order:
   1. `backend/schema.sql`
   2. `backend/erp_schema_extension.sql`
   3. `backend/migrations/001_production_readiness.sql`
   4. `backend/migrations/002_rbac_upi_slots_ledger.sql` (8 staff roles, configurable break caps, UPI-only `payment_ledger`, `staff_activity_logs`)
   5. `backend/migrations/003_security_isolation_conflicts.sql` (multi-tenant isolation, `orders.version`, immutable `audit_logs` trigger, atomic slot/token/invoice RPCs)
   6. `backend/seed_84_menu.sql` (idempotent: **14 categories, 77 dishes, 84 priced options, 7 pickup slots, 6 HSN/SAC codes, 19 GL accounts**)
   - *Alternative CLI import (after steps 1–3):*
     ```bash
     SUPABASE_URL=https://<project>.supabase.co \
     SUPABASE_SERVICE_ROLE_KEY=<service-role-key> \
     node website/scripts/migrateToSupabase.mjs
     ```
     Use `--dry-run` first to verify record counts offline without credentials.
3. Create Storage buckets:
   - `dish-images` — **public read**, admin-only upload
   - `payment-evidence` — **private** (signed URLs only; never public)
4. Verify **Authentication → Providers** and keep `canteen_settings.real_payments_enabled = FALSE` until university and merchant approvals are complete.
5. Verify **Database → Replication** includes `menu_items`, `menu_variants`, `pickup_slots`, and `orders`.

---

## 3. Export to GitHub

1. Push this repository to a **private** GitHub repository (never commit `.env`, `local.properties`, or keystores).
2. Confirm `website/.env.example` contains placeholders only and root `.env.example` keys remain commented out for Android Secrets Gradle Plugin compatibility.

---

## 4. Deploy Website + API on Vercel

1. In Vercel, click **Add New → Project** and import your GitHub repo.
2. Configure Build Settings:
   - **Root Directory:** `website`
   - **Framework Preset:** `Vite`
   - **Install Command:** `npm install`
   - **Build Command:** `npm run build`
   - **Output Directory:** `dist`
3. Add **Environment Variables** in **Vercel Project → Settings → Environment Variables**:

   **Client-Safe (exposed to browser; protected by Supabase RLS):**
   - `VITE_SUPABASE_URL` — `https://<project>.supabase.co`
   - `VITE_SUPABASE_ANON_KEY` — Supabase anon/public key
   - `VITE_API_BASE_URL` — your deployed HTTPS Vercel URL (e.g. `https://su-smart-canteen.vercel.app`)
   - `VITE_REAL_PAYMENTS_ENABLED` — keep `false` until approved

   **Server-Only (NEVER prefix with `VITE_` and NEVER put in Android APK):**
   - `SUPABASE_URL` — `https://<project>.supabase.co`
   - `SUPABASE_SERVICE_ROLE_KEY` — Supabase service role key
   - `DATABASE_URL` — Postgres pooled connection string (optional for future workers)
   - `GEMINI_API_KEY` — only if adding server-side Gemini processing
   - `ADMIN_JWT_SECRET` — strong random secret for future staff JWT auth
   - `PAYMENT_WEBHOOK_SECRET` — HMAC-SHA256 secret for `/api/payments/webhook` UPI verification
   - `MERCHANT_UPI_VPA` — authorized merchant UPI ID for dynamic `upi://pay` links
   - `ALLOWED_ORIGINS` — comma-separated HTTPS origins (e.g. `https://su-smart-canteen.vercel.app`)
   - `REAL_PAYMENTS_ENABLED` — keep `false` until approved

4. Deploy, then verify:
   - `GET https://<your-domain>/api/health` returns HTTP `200` with `"dbConnected": true`
   - `GET https://<your-domain>/api/menu` returns all 77 dishes and 7 pickup slots
   - Opening `/menu`, `/studio`, `/chat`, `/erp` works cleanly on hard refresh (`vercel.json` excludes `/api/*` from the SPA rewrite).

---

## 5. Connect the Android Admin App

1. Open the Android Admin APK and sign in (change the default password before distributing to staff!).
2. Go to **More → Staff, Website & Sync**.
3. Enter:
   - **Production API Base URL:** `https://<your-domain>` (never localhost or service keys)
   - **Public Customer Website URL:** `https://<your-domain>`
4. Tap **Save URLs**, then tap **Check Health**.
5. Confirm diagnostics show:
   - **API:** online
   - **Database:** connected
   - **Auth:** supabase_ready
   - **Last Sync:** updated timestamp
   - Status switches from **Local Mode · No Production API** to **Connected · Live Backend**.

---

## 6. Post-Deployment Verification Checklist

- [ ] `GET /api/health` returns HTTP `200` (`mode: "connected"`, `dbConnected: true`).
- [ ] All 14 categories, 77 dishes, and 84 priced options appear from Supabase.
- [ ] Guest checkout enforces UPI-only (rejects COD/wallet), sends `X-Idempotency-Key`, checks slot capacity, and recalculates total strictly from database prices.
- [ ] `POST /api/payments/webhook` validates HMAC-SHA256 signature, prevents duplicate `gateway_txn_id`, and confirms exact order totals before marking paid.
- [ ] Private tracking link (`/track?token=SC-XXXXXX&key=...`) opens the 5-step tracker without customer login; PIN fallback works too.
- [ ] All 8 individual staff roles are configured with RBAC permissions in Supabase Auth (no shared password in production).
- [ ] Menu price edits update customer menu without redeploying while old orders keep immutable price snapshots.
- [ ] Screenshot uploads go to private `payment-evidence` bucket; unconfirmed payments remain `UNVERIFIED`.
- [ ] Android APK shows **Offline · Stale Data** in airplane mode and hides student PII on lock-screen notifications.
- [ ] Printable QR poster in **More → Website, QR & Sync** encodes the final verified HTTPS URL.
- [ ] Replace evaluation GSTIN (`24AAAAA0000A1Z5`) with CA-approved details before live GST invoicing.
