# Smart Canteen — State Machine Specification

Authoritative implementation: `website/api/_lib/stateMachines.js`.

## Order Lifecycle
- `PAYMENT_PENDING` → `PAYMENT_UNDER_REVIEW`, `PAYMENT_VERIFIED`, `CONFIRMED`, `CANCELLED`
- `PAYMENT_UNDER_REVIEW` → `PAYMENT_VERIFIED`, `CONFIRMED`, `CANCELLED`, `REFUND_PENDING`
- `PAYMENT_VERIFIED` → `CONFIRMED`, `SCHEDULED`, `PREPARING`, `CANCELLED`, `REFUND_PENDING`
- `CONFIRMED` / `SCHEDULED` → `PREPARING`, `PARTIALLY_PREPARED`, `DELAYED`, `CANCELLED`, `REFUND_PENDING`, `RESCHEDULE_REQUIRED`
- `PREPARING` / `PARTIALLY_PREPARED` → `READY`, `DELAYED`, `CANCELLED`, `REFUND_PENDING`
- `READY` → `COLLECTED`, `REFUND_PENDING`
- `COLLECTED` → *(terminal — zero outgoing transitions)*
- `CANCELLED` → `REFUND_PENDING`, `REFUNDED`
- `REFUND_PENDING` → `REFUNDED`
- `REFUNDED` → *(terminal — zero outgoing transitions)*

## Payment Lifecycle
- `UNVERIFIED` → `CONFIRMED`, `FAILED`, `SUSPICIOUS`, `DISPUTED`
- `SUSPICIOUS` / `DISPUTED` → `CONFIRMED`, `FAILED`, *(or `REFUND_PENDING` from `DISPUTED`)*
- `FAILED` → `UNVERIFIED`, `CONFIRMED`
- `CONFIRMED` → `REFUND_PENDING`, `REFUNDED`
- `REFUND_PENDING` → `REFUNDED`
- `REFUNDED` → *(terminal)*

## Late Webhook Handling
- Orders in `PAYMENT_PENDING`, `PAYMENT_UNDER_REVIEW`, or `PAYMENT_VERIFIED` advance to `CONFIRMED`.
- Orders already in `PREPARING`, `READY`, or `COLLECTED` keep their current status (never regressed).
- Orders already in `CANCELLED`, `REFUND_PENDING`, or `REFUNDED` keep their terminal/refund status and record `DISPUTED` + `LATE_WEBHOOK_FLAGGED` for manual refund review.
