# Smart Canteen — Disaster Recovery Plan & Operational Runbook

> **Status:** Proposed RTO/RPO targets and recovery procedures. **No live backup restoration test has been executed** because cloud Supabase/Vercel environments are not connected in this workspace.

## Proposed Targets
| Component | Target RTO | Target RPO | Recovery Strategy |
|---|---|---|---|
| Customer Website (Vercel) | 15 min | Stateless | Roll back to previous immutable Vercel deployment. |
| Serverless API (`/api/*`) | 15 min | Stateless | Revert deployment; verify `GET /api/health`. |
| Order Database (Supabase Postgres) | 30 min | 5 min | Enable PITR in Supabase Pro; restore to staging first to validate schema & counts. |
| Payment Records | 30 min | Reconstructable | Replay signed gateway ledger exports and reconcile against `payment_ledger`. |
| Kitchen Operations | 5 min | Recover accepted orders | Android app refreshes active queue from backend once reachable; shows `Offline · Stale Data` during outage. |
| Accounting / GST Data | 60 min | 5 min | Verify balanced vouchers (`total_debit == total_credit`) after restore before reopening billing. |

## Failure Recovery Summary
- **Database outage:** `/api/health` returns `503`; checkout stops safely with `NETWORK_ERROR` (cart remains in browser `localStorage`).
- **Gateway outage:** Disable payment initiation via `REAL_PAYMENTS_ENABLED=false`; do not accept screenshots/UTR alone as confirmed payment.
- **Webhook failure / delay:** Replay webhook safely (`gateway_txn_id` deduplication + state-machine guard prevents duplicates or regressions).
- **Animation / image failure:** Static dish photography fallback and `prefers-reduced-motion` keep menu and checkout operational.
