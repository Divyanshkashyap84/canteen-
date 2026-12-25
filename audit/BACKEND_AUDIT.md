# Backend Audit Report — SU Smart Canteen

## Architecture Evaluated
- **Frontend & ERP Portal:** `website/` (React 18, TypeScript 5.7, Vite 6.4, Tailwind 3.4, Zustand 5, TanStack Query 5, `@supabase/supabase-js` 2.49)
- **Serverless API Layer:** `website/api/` (Vercel Node ES modules, zero extra runtime deps)
  - `GET /api/health` — truthful connectivity check (`200` connected, `503` unconfigured/degraded)
  - `GET /api/menu` — live menu, variants, categories, and slot capacity
  - `POST /api/orders/checkout` — guest checkout, UPI-only, idempotent, server-side price recalculation, `PRICE_CHANGED` conflict guard
  - `GET /api/orders/track` — private key or 4-digit PIN lookup returning 5-stage milestones
  - `POST /api/payments/webhook` — HMAC-SHA256 verified UPI-only settlement handler
  - `/api/orders` — blocks unauthenticated order listing (`401`)
- **Database Migrations:** `backend/schema.sql`, `backend/erp_schema_extension.sql`, `backend/migrations/001_production_readiness.sql`, `002_rbac_upi_slots_ledger.sql`, `003_security_isolation_conflicts.sql`

## Verified Backend Findings
1. **Fixed:** Added `expectedTotalPaise` check in `POST /api/orders/checkout` returning `409 PRICE_CHANGED` if menu prices shifted during checkout.
2. **Fixed:** Replaced raw database error forwarding with centralized `sendError()` codes and `redactForLog()`.
3. **Fixed:** Added per-IP sliding-window rate limiting across all serverless endpoints.
4. **Fixed:** Added `backend/migrations/003_security_isolation_conflicts.sql` introducing atomic PostgreSQL RPC functions (`reserve_pickup_slot_atomic`, `consume_collection_token_once`, `next_invoice_number`) and append-only `audit_logs` trigger.
5. **Needs Follow-Up:** Protected admin write endpoints (staff CRUD, menu CRUD, slot updates, order transitions, refund approval) for the Android app must be implemented once Supabase Auth JWT verification is provisioned in Vercel.
6. **Needs Follow-Up:** External AI/OCR forensic worker (Python FastAPI / PaddleOCR) and FCM push notification sender are not hosted in this container.
