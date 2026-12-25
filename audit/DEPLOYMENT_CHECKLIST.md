# Production Deployment & Security Checklist (0/25 Tracking)

## Authentication & Authorization
- [ ] Replace local `DEFAULT_DEV_PASSWORD` (`admin123`) with Supabase Auth individual staff accounts
- [ ] Verify all 8 staff roles & owner-approved RBAC permissions
- [ ] Test `institution_id` / `canteen_id` isolation across tenants
- [ ] Review session expiry, refresh & disabled-staff revocation
- [x] Database RLS DDL enabled across all tables in `backend/` *(needs execution in live Supabase)*

## Payment & Accounting
- [ ] Configure `PAYMENT_WEBHOOK_SECRET` and verify live signed gateway webhooks
- [ ] Test duplicate payment / webhook replay protection against live Postgres
- [ ] Test payment reconciliation & failed-payment recovery flow
- [ ] Replace placeholder GSTIN (`24AAAAA0000A1Z5`) and obtain CA sign-off
- [ ] Test refund & sequential invoice consistency (`next_invoice_number`)

## Database & Conflicts
- [x] Constraints, unique keys, and atomic RPC DDL authored in migrations `001`–`003` *(needs live run)*
- [ ] Load-test simultaneous checkout orders against staging Postgres
- [ ] Test transactional inventory reservations & auto-disable when stock hits 0
- [ ] Test `reserve_pickup_slot_atomic` on the last available slot
- [ ] Verify automated Supabase backup & point-in-time restoration

## Frontend & Dependencies
- [x] `npm --prefix website audit --omit=dev` → **0 vulnerabilities**
- [x] `tsc -b` strict TypeScript checks passed
- [x] `vite build` production build passed
- [x] GSAP + Motion scoped with `<MotionConfig reducedMotion="user">` & photo fallbacks
- [ ] Benchmark mobile performance & lazy-load `/erp` + `/studio` bundles

## Production Security
- [x] Security headers configured in `website/vercel.json` (`no-store` on `/api/*`, `DENY`, `nosniff`, `Permissions-Policy`)
- [x] API rate limiting added in `website/api/_lib/errorAndRateLimit.js` *(back with Redis/Firewall for multi-region prod)*
- [x] Zero hardcoded production secrets in repo; `.env.example` clearly separates client vs server-only vars
- [x] Centralized error catalog & PII/secret log redaction verified
- [x] Immutable `audit_logs` trigger DDL added in migration `003` *(needs live run)*
