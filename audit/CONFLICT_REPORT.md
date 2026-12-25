# Conflict Detection & Resolution Report

| Conflict Scenario | Design / Code Protection | Where Enforced | Verification Status |
|---|---|---|---|
| Two customers select last pickup slot | Row-locked `reserve_pickup_slot_atomic()` using `SELECT ... FOR UPDATE` + auto-closure | `backend/migrations/003_security_isolation_conflicts.sql` | SQL ready (live Postgres concurrency test pending) |
| Two customers order last available dish | Transactional `inventory_movements` ledger + `menu_item_ingredients` | `backend/migrations/001` & `003` | Schema ready (RPC wiring pending live DB) |
| Customer taps Pay twice | `X-Idempotency-Key` header + `idempotency_keys` & `payment_attempts.idempotency_key UNIQUE` | `canteenApi.ts`, `checkout.js`, `003` | CSPRNG key & API guard verified |
| Gateway sends duplicate webhook | Unique `payment_ledger.gateway_txn_id` & `payment_events.gateway_event_id` | `webhook.js`, `002`, `003` | Handler logic verified (live replay test pending) |
| Payment succeeds, internet drops | Recoverable private tracking link `/track?token=...&key=...` | `checkout.js`, `track.js`, `App.tsx`, `TrackOrderPage.tsx` | Verified |
| Price changes during checkout | Server recalculates from DB; returns `409 PRICE_CHANGED` if `expectedTotalPaise` differs | `checkout.js` | Implemented |
| Dish disabled during checkout | Server validates `dbItem.available` & returns `409` | `checkout.js` | Implemented |
| Dish disabled during preparation | Immutable `order_items.*_snapshot` columns preserve accepted orders | `backend/schema.sql`, `checkout.js` | Schema verified |
| Two chefs update same order | Optimistic `orders.version` column added | `003_security_isolation_conflicts.sql` | Schema ready |
| Token presented twice | `consume_collection_token_once()` (`FOR UPDATE` + `used_at IS NOT NULL`) | `003_security_isolation_conflicts.sql` | SQL ready |
| Refund requested twice | Unique `refunds.idempotency_key` | `003_security_isolation_conflicts.sql` | Schema ready |
| Duplicate invoice numbers | `next_invoice_number()` row-atomic counter (`invoice_counters`) | `003_security_isolation_conflicts.sql` | SQL ready |
| Android vs website mismatch | Shared Supabase PostgreSQL single source of truth; Local Mode banner when unconfigured | `CentralSyncEngine.kt`, `/api/health` | Verified |
| Pickup reservation expires mid-pay | `slot_reservations` table tracks `ACTIVE/CONSUMED/EXPIRED/RELEASED` | `003_security_isolation_conflicts.sql` | Schema ready |
| Staff disabled during session | `staff_profiles.active` flag + server-side RBAC revalidation | `003_security_isolation_conflicts.sql` | Schema ready |
| Animation failure / low-end device | `<MotionConfig reducedMotion="user">` + photo fallback (`fallbackPhoto`) | `website/src/studio/` | Verified |
