# Database Schema Reference — SU Smart Canteen

## Migration Execution Order (Idempotent SQL)
1. `backend/schema.sql`
2. `backend/erp_schema_extension.sql`
3. `backend/migrations/001_production_readiness.sql`
4. `backend/migrations/002_rbac_upi_slots_ledger.sql`
5. `backend/migrations/003_security_isolation_conflicts.sql`
6. `backend/seed_84_menu.sql` (14 categories, 77 confirmed dishes / 84 priced options, 7 pickup slots, 6 HSN/SAC entries, 19 GL accounts)

## Coverage Matrix (All Proposed Audit Entities)
| Domain | Tables |
|---|---|
| **Multi-tenant & RBAC** | `institutions`, `canteens`, `admin_users`, `staff_profiles`, `roles`, `permissions`, `staff_role_assignments`, `staff_activity_logs` |
| **Menu & Recipes** | `menu_categories`, `menu_items`, `menu_variants`, `ingredients`, `recipes`, `recipe_ingredients`, `menu_item_ingredients`, `allergens`, `food_assets` |
| **Inventory & Scheduling** | `inventory_ingredients`, `inventory_movements`, `wastage_logs`, `break_schedules`, `pickup_slots`, `slot_reservations` |
| **Orders & Guest Tracking** | `customers`, `students`, `guest_sessions`, `checkout_sessions`, `orders` (`version` optimistic lock), `order_items`, `order_status_history`, `collection_tokens`, `idempotency_keys` |
| **Payments & Reconciliation** | `payment_attempts`, `payment_events`, `payment_ledger` (UPI-only), `payment_evidence`, `payment_reconciliation`, `refunds` (`idempotency_key UNIQUE`), `bank_settlements` |
| **Billing, GST & Accounting** | `pos_invoices`, `pos_invoice_lines`, `invoice_counters`, `gst_config`, `hsn_sac_master`, `gst_records`, `gl_accounts`, `journal_vouchers`, `journal_lines`, `suppliers`, `purchase_bills`, `expenses`, `cashier_closings` |
| **Monitoring & Audits** | `audit_logs` (immutable trigger `trg_audit_logs_immutable`), `error_logs`, `notifications` |

## Atomic PostgreSQL Functions (Migration 003)
- `reserve_pickup_slot_atomic(p_slot_id, p_guest_session_id, p_ttl_seconds)` — row-locked capacity check & auto-close.
- `consume_collection_token_once(p_token_code, p_staff_id)` — prevents duplicate handover.
- `next_invoice_number(p_scope_key, p_prefix)` — transactional sequential invoice counter.
- `prevent_audit_log_mutation()` — blocks `UPDATE` and `DELETE` on `audit_logs`.

## Security Baseline
- Row Level Security is enabled on **every table**.
- Monetary amounts strictly use integer minor units (`BIGINT` paise).
