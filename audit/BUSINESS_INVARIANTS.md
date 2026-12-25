# Smart Canteen — Business Invariants Verification

All 12 mandatory invariants are implemented in `website/api/_lib/stateMachines.js`, `website/api/orders/checkout.js`, `website/api/payments/webhook.js`, `website/src/erp/erpStore.ts`, and `backend/migrations/003_security_isolation_conflicts.sql`.

| # | Invariant | Enforcement Layer | Verification Status |
|---|---|---|---|
| 1 | Available stock cannot become negative | `reserveStockSafe()` + `CHECK` constraints | Passed (unit tested) |
| 2 | Accepted orders cannot exceed pickup capacity | `reserve_pickup_slot_atomic` RPC called **before** order insert + `canReserveSlot()` | Passed (unit + 1,000-customer simulation); Live DB RPC: Not Tested |
| 3 | Client cannot mark an order paid | Server-only `merchant_confirmed = false` at checkout; signed HMAC webhook only | Passed (unit tested) |
| 4 | Repeated request cannot create duplicate orders | `X-Idempotency-Key` fail-closed lookup (returns 503 if store check fails) | Passed (code + unit verified); Live DB race: Not Tested |
| 5 | Total refunds cannot exceed captured payment | `canProcessRefund()` cumulative check in `webhook.js` | Passed (300 seeded fuzz sequences) |
| 6 | Invoice numbers stay unique within series | `next_invoice_number` DB RPC + sequence-scoped IDs in `erpStore.ts` | Passed (client store); Live DB RPC: Not Tested |
| 7 | Posted journal entries must balance | `isJournalBalanced()` + fixed pending-settlement reversal in `issueCreditNote()` | Passed (unit tested) |
| 8 | Each order can only be collected once | `canCollectOrder()` + `consume_collection_token_once` DB RPC | Passed (unit tested); Live DB RPC: Not Tested |
| 9 | Accepted order prices stay historically consistent | Immutable `order_items` snapshots + `PRICE_CHANGED` guard | Passed (code verified) |
| 10 | Tax calculations follow approved configuration | Integer-paise `computeGstBreakdown()` verified across 500 seeded cases | Passed (differential test); CA sign-off: Requires Human Verification |
| 11 | Staff cannot access another institution's private records | Migration `003` tenant columns + RLS enabled | Blocked (live Supabase migration not yet executed) |
| 12 | Ordinary staff cannot modify historical audit records | `trg_audit_logs_immutable` trigger in migration `003` | Blocked (live Supabase migration not yet executed) |
