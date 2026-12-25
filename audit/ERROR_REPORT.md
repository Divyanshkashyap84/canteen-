# Error Management Report

## Centralized Error Catalog (`website/api/_lib/errorAndRateLimit.js`)

All 12 customer-facing error codes are implemented with safe, non-technical messages:

| Code | HTTP Status | Customer-Facing Message |
|---|---|---|
| `MENU_UNAVAILABLE` | 409 | This item is currently unavailable. |
| `PRICE_CHANGED` | 409 | The price has changed. Review your cart. |
| `SLOT_FULL` | 409 | Please select another pickup time. |
| `PAYMENT_PENDING` | 202 | Your payment is being verified. |
| `PAYMENT_FAILED` | 402 | Payment was unsuccessful. Please try again. |
| `ORDER_DUPLICATE` | 200 | Your existing order has been recovered. |
| `SESSION_EXPIRED` | 401 | Your checkout session has expired. |
| `TOKEN_ALREADY_USED` | 409 | This order has already been collected. |
| `NETWORK_ERROR` | 503 | Connection interrupted. Please reconnect. |
| `SERVER_ERROR` | 500 | Something went wrong. Please try again. |
| `ACCESS_DENIED` | 403 | You do not have permission for this action. |
| `REFUND_PENDING` | 202 | Your refund is being processed. |

Additional operational codes: `NOT_CONFIGURED (503)`, `BAD_REQUEST (400)`, `RATE_LIMITED (429)`, `NOT_FOUND (404)`.

## Log Redaction & Safe Diagnostics
- `redactForLog()` masks passwords, secrets, tokens, authorization headers, webhook signatures, UTRs, email addresses, and 10-digit Indian phone numbers before writing server logs.
- No SQL queries, stack traces, internal file paths, or credentials are returned to clients.
- `error_logs` table is defined in migration `003` with RLS enabled for future centralized monitoring ingestion.
