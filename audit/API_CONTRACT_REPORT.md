# Smart Canteen — API Contract & Role Permission Report

## Serverless Endpoints (`website/api/`)
| Endpoint | Methods | Auth | Rate Limit | Failure Behavior |
|---|---|---|---|---|
| `/api/health` | `GET` | Public read-only | 60/min/IP | Returns `503 not_configured` when Supabase env is unset; never fakes healthy DB. |
| `/api/menu` | `GET` | Public read-only | 120/min/IP | Returns `503` if unset; `remaining_slots` & `is_fully_booked` included. |
| `/api/orders` | `GET`, `POST` | Staff only (`401`) | — | Public listing permanently blocked. |
| `/api/orders/checkout` | `POST` | Public guest + `X-Idempotency-Key` | 25/min/IP | Enforces UPI-only (`400`), rejects unknown variants (`400`), verifies `expectedTotalPaise` (`409 PRICE_CHANGED`), reserves slot atomically **before** inserting customer/order, fails closed (`503`) if idempotency lookup fails. |
| `/api/orders/track` | `GET` | Token + private key or 4-digit PIN | 40/min/IP | Returns 5-stage milestones only (no PII); cancelled/refunded orders never show accepted/preparing/ready. |
| `/api/payments/webhook` | `POST` | HMAC-SHA256 `X-Webhook-Signature` | 120/min/IP | Verifies raw payload with `timingSafeEqual`, rejects non-UPI, deduplicates `gateway_txn_id`, checks exact `total_paise`, prevents state regression on late webhooks, caps refunds to captured payment. |

## Role Permission Matrix (9 Roles × 15 Permissions)
Synced between `app/src/main/java/com/example/data/StaffRbac.kt` and `website/api/_lib/stateMachines.js`. Verified by `runDeepAuditSuite.mjs`:
- **GUEST_CUSTOMER:** `0/15` staff permissions (public menu, chat, checkout, private tracking only).
- **KITCHEN_STAFF:** `KITCHEN_KDS`, `COLLECTION_COUNTER`.
- **COLLECTION_STAFF:** `ORDERS`, `COLLECTION_COUNTER`, `KITCHEN_KDS`.
- **HEAD_CHEF:** `DASHBOARD`, `KITCHEN_KDS`, `INVENTORY`, `MENU_AND_SLOTS`, `ANALYTICS`.
- **CASHIER:** `DASHBOARD`, `ORDERS`, `POS_BILLING`, `PAYMENT_LEDGER`, `COLLECTION_COUNTER`.
- **ACCOUNTANT:** `DASHBOARD`, `ACCOUNTING_FINANCE`, `GST_COMPLIANCE`, `PAYMENT_LEDGER`, `REPORTS_AND_AUDITS`, `ANALYTICS`.
- **MANAGER:** 12 operational permissions (no GST compliance, accounting, or institution admin override).
- **INSTITUTION_ADMIN:** Governance, audits, finance, GST, payment ledger, analytics, staff management.
- **CANTEEN_OWNER:** All 15 permissions.

> **Important Note:** Backend admin CRUD endpoints for Android APK mutations must enforce this exact matrix via Supabase Auth JWT claims once provisioned (`Blocked` until cloud project is connected).
