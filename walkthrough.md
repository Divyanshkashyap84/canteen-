# Security Summary

**Reviewed Files**: 271 workspace files (48 web modules, 6 serverless API files, 9 Android data modules, SQL migrations, and manifests)  
**Issues Resolved**: 10 fixed in code · 2 tracked external launch blockers (`Needs Follow-Up`)

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Webhook Signature Verification | `website/api/payments/webhook.js` | 48 | HMAC check re-serialized parsed JSON instead of verifying the raw incoming payload. | High | Fixed | Switched HMAC verification to use `req.rawBody` / raw string body before falling back. |
| Order State Regression | `website/api/payments/webhook.js` | 167 | Late or replayed webhooks could reset a preparing, ready, collected, or cancelled order back to confirmed. | High | Fixed | Added `resolveOrderStatusAfterPaymentWebhook()` state-machine guard and flagged late payments on cancelled orders for manual review. |
| Refund Over-Issuance | `website/api/payments/webhook.js` | 115 | Webhook lacked cumulative refund cap enforcement against captured payment. | High | Fixed | Added `canProcessRefund()` check ensuring total refunded paise never exceeds captured paise. |
| Duplicate Order Safety | `website/api/orders/checkout.js` | 68 | Transient idempotency lookup errors fell through to create a fresh order. | High | Fixed | Fail closed with HTTP `503 NETWORK_ERROR` so retries safely protect against duplicates. |
| Concurrent Slot Reservation | `website/api/orders/checkout.js` | 233 | Finite pickup slot reservation ran after creating customer/order rows, risking orphan records under peak load. | High | Fixed | Moved atomic `reserve_pickup_slot_atomic` check ahead of customer and order creation. |
| Variant Integrity | `website/api/orders/checkout.js` | 178 | Unrecognized non-`Regular` variant labels silently fell back to zero price delta. | Medium | Fixed | Rejected unknown variants strictly with HTTP `400`. |
| Cancelled Tracking Milestones | `website/api/orders/track.js` | 76 | Cancelled or refunded orders could display accepted/preparing/ready steps. | Medium | Fixed | Added `isTerminalCancelled` guard on tracking milestone booleans. |
| PIN Hash Validation | `website/api/_lib/supabaseServer.js` | 116 | Corrupted stored salt/hash strings could throw inside `scryptSync`. | Medium | Fixed | Added strict hex checks and `try/catch` returning `false`. |
| Accounting Credit Reversal | `website/src/erp/erpStore.ts` | 238 | Pending-settlement credit notes omitted the `1020` credit reversal line and used timestamp-only IDs. | Medium | Fixed | Added the balancing credit line and sequence-scoped IDs. |
| Android OS Backup Exposure | `app/src/main/AndroidManifest.xml` | 17 | Internal staff/ERP app allowed OS backups with empty exclusion rules. | Medium | Fixed | Set `android:allowBackup="false"` and excluded shared prefs, databases, and files. |
| Local Preview Password | `app/src/main/java/com/example/data/LocalCanteenStore.kt` | 1348 | `DEFAULT_DEV_PASSWORD = "admin123"` exists for local evaluation mode. | High | Needs Follow-Up | Replace with individual Supabase Auth staff accounts before distributing any release APK. |
| Live Database Enforcement | `backend/migrations/003_security_isolation_conflicts.sql` | 1 | Multi-tenant RLS, immutable audit trigger, and atomic RPCs are authored but not executed on live Supabase. | High | Needs Follow-Up | Run migrations `001`–`003` and `seed_84_menu.sql` in staging Supabase and test with synthetic accounts. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Secrets & Keys | `website/api/_lib/supabaseServer.js` | Service keys and webhook secrets come exclusively from server `process.env`; never prefixed with `VITE_`. |
| Unsafe DOM / Code Patterns | `website/src/`, `website/api/` | Zero `dangerouslySetInnerHTML`, `innerHTML`, `eval()`, `new Function`, or `Math.random` usage found. |
| Rate Limiting & Safe Logs | `website/api/_lib/errorAndRateLimit.js` | Per-IP sliding-window limits with `Retry-After` and automatic log redaction for tokens, emails, phones, and UTRs. |
| Dependencies | `website/package-lock.json` | Production dependency audit reports **0 vulnerabilities** (204 locked packages in SBOM). |
| Role Separation | `app/src/main/java/com/example/data/StaffRbac.kt` | 8 staff roles + guest customer enforced cleanly with 15 distinct permission scopes. |

## PoC Verification

### Late Webhook Regression Against Collected or Cancelled Order

#### Summary
| Field | Value |
|---|---|
| Issue Type | Order State Machine Regression |
| Impact | High |
| Affected File | `website/api/payments/webhook.js:167` |
| Test Scenario | Signed UPI `SUCCESS` webhook arrives late for an order already marked `COLLECTED` or `CANCELLED`. |

#### How It Was Fixed
Added `resolveOrderStatusAfterPaymentWebhook()` from `website/api/_lib/stateMachines.js` before patching `orders`, keeping active/terminal statuses intact and flagging cancelled-order captures as `DISPUTED` / `LATE_WEBHOOK_FLAGGED`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Signed webhook enters `webhook.js` after raw-body HMAC verification | Signature validated |
| 2 | `resolveOrderStatusAfterPaymentWebhook(order.order_status)` executes | Returns existing status (`COLLECTED` or `CANCELLED`); sets `needsManualReview: true` for cancelled orders |
| 3 | Ledger and order PATCH preserve terminal state without regression | **Handled Safely** |

#### Conclusion
**Fix Verified** - Verified by `node website/scripts/runDeepAuditSuite.mjs` (`STATE_MACHINE`), proving late webhooks never regress `PREPARING`, `READY`, `COLLECTED`, or `CANCELLED` orders.

### Over-Refund Attempt via Payment Webhook

#### Summary
| Field | Value |
|---|---|
| Issue Type | Cumulative Refund Exceeding Captured Payment |
| Impact | High |
| Affected File | `website/api/payments/webhook.js:115` |
| Test Scenario | Captured order of `10000` paise (`₹100`), already refunded `4000` paise (`₹40`), receives a refund webhook for `6001` paise. |

#### How It Was Fixed
Fetched existing `payment_ledger` entries for the order and enforced `canProcessRefund()` (`alreadyRefundedPaise + requestedRefundPaise <= capturedPaise`) before inserting any refund entry.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Webhook identifies `REFUNDED` or `REFUND_PENDING` event | Reads existing captured and refunded totals |
| 2 | Calls `canProcessRefund({ capturedPaise: 10000, alreadyRefundedPaise: 4000, requestedRefundPaise: 6001 })` | Returns `false` |
| 3 | Handler responds HTTP `409` without inserting ledger entry | **Handled Safely** |

#### Conclusion
**Fix Verified** - Verified across 300 seeded partial-refund fuzz sequences in `runDeepAuditSuite.mjs`; cumulative refunds never exceed captured payment.
