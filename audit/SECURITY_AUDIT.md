# Security Audit Report — SU Smart Canteen

**Scope:** Customer website (`website/`), Vercel Serverless API (`website/api/`), Supabase PostgreSQL migrations (`backend/`), and Android Staff App (`app/`).  
**Status:** Development-environment audit complete. External production services (Supabase, Vercel, payment gateway, FCM) are not yet provisioned in this workspace.

---

## Verified Findings

| ID | Severity | Area | File | Root Cause & Evidence | Remediation | Status | Remaining Risk |
|---|---|---|---|---|---|---|---|
| SEC-01 | High | Default dev credential | `app/src/main/java/com/example/data/LocalCanteenStore.kt:1348` | `DEFAULT_DEV_PASSWORD = "admin123"` exists as a local evaluation initializer (hashed with salted SHA-256 on first boot; rate-limited to 5 attempts). | Retained temporarily so local preview & existing unit tests remain usable; clearly flagged inside Login and Settings screens. | **Needs Follow-Up** | Must be replaced by individual Supabase Auth accounts before distributing any release APK to staff. |
| SEC-02 | High | Missing API rate limiting | `website/api/*.js` | Serverless endpoints lacked request throttling. | Added `checkRateLimit()` in `website/api/_lib/errorAndRateLimit.js` returning HTTP `429` + `Retry-After` across `health`, `menu`, `checkout`, `track`, and `webhook`. | **Fixed** | In-memory limiter is per-warm-instance; add Vercel Firewall / Redis limiter for multi-region scale. |
| SEC-03 | High | Payment screenshot upload validation | `website/src/pages/PaymentPage.tsx:120` | Input accepted `image/*` with no size or magic-byte verification. | Enforced `PNG`/`JPEG`/`WebP` allowlist, 5 MB max size, and 12-byte magic-header check prior to preview/upload. | **Fixed** | Server-side antivirus/re-encoding still required when wiring signed uploads to private `payment-evidence` bucket. |
| SEC-04 | Medium | Weak random fallback | `website/src/services/canteenApi.ts:119` | `Math.random()` fallback existed when `crypto.randomUUID` was unavailable. | Replaced with `crypto.getRandomValues` CSPRNG. | **Fixed** | None. |
| SEC-05 | Medium | Raw error strings in API responses | `website/api/health.js`, `menu.js`, `checkout.js`, `track.js`, `webhook.js` | Upstream Supabase error messages could leak schema details. | Added centralized `sendError()` + `redactForLog()` stripping secrets, tokens, emails, phones, and UTRs. | **Fixed** | Connect `error_logs` persistence once Supabase is live. |
| SEC-06 | Medium | Missing immutable audit trigger | `backend/schema.sql` | `audit_logs` lacked DB-level `UPDATE`/`DELETE` prevention. | Added `trg_audit_logs_immutable` trigger in `backend/migrations/003_security_isolation_conflicts.sql`. | **Fixed (SQL ready)** | Not yet applied to live Supabase instance. |
| SEC-07 | High | Multi-tenant isolation & live staff auth | `backend/` & `app/` | Single-device Local Mode uses one shared hash for role preview; `institution_id`/`canteen_id` isolation is not yet live. | Added `institutions`, `canteens`, `staff_profiles`, `staff_role_assignments`, and tenant columns with RLS in migration `003`. | **Needs Follow-Up** | Apply migration `003` and wire per-user Supabase Auth JWT claims (`app_metadata.role`, `institution_id`). |

---

## Safeguards Confirmed Present
- Zero hardcoded production API keys, service role keys, or webhook secrets in source code.
- `SUPABASE_SERVICE_ROLE_KEY` and `PAYMENT_WEBHOOK_SECRET` stay strictly inside server-side `process.env`.
- `POST /api/payments/webhook` validates HMAC-SHA256 signature with `crypto.timingSafeEqual` and rejects forged requests (`401`).
- `GET /api/orders` rejects unauthenticated order listing (`401`).
- Per-order random-salted `scrypt` hashing protects pickup PINs; SHA-256 hashed keys protect private reopenable tracking links.
- `website/vercel.json` sets `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`, and `Cache-Control: no-store` on `/api/*`.
- Row Level Security is enabled on every schema table across `schema.sql`, `erp_schema_extension.sql`, and migrations `001`–`003`.
