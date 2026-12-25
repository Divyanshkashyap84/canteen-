/**
 * Explicit business-invariant state machines for SU Smart Canteen.
 * Pure functions used by Vercel Serverless API routes AND automated invariant tests.
 */

export const ORDER_TRANSITIONS = Object.freeze({
  PAYMENT_PENDING: Object.freeze(['PAYMENT_UNDER_REVIEW', 'PAYMENT_VERIFIED', 'CONFIRMED', 'CANCELLED']),
  PAYMENT_UNDER_REVIEW: Object.freeze(['PAYMENT_VERIFIED', 'CONFIRMED', 'CANCELLED', 'REFUND_PENDING']),
  PAYMENT_VERIFIED: Object.freeze(['CONFIRMED', 'SCHEDULED', 'PREPARING', 'CANCELLED', 'REFUND_PENDING']),
  CONFIRMED: Object.freeze(['SCHEDULED', 'PREPARING', 'PARTIALLY_PREPARED', 'DELAYED', 'CANCELLED', 'REFUND_PENDING', 'RESCHEDULE_REQUIRED']),
  SCHEDULED: Object.freeze(['PREPARING', 'PARTIALLY_PREPARED', 'DELAYED', 'CANCELLED', 'REFUND_PENDING', 'RESCHEDULE_REQUIRED']),
  DELAYED: Object.freeze(['PREPARING', 'PARTIALLY_PREPARED', 'READY', 'CANCELLED', 'REFUND_PENDING', 'RESCHEDULE_REQUIRED']),
  RESCHEDULE_REQUIRED: Object.freeze(['SCHEDULED', 'PREPARING', 'CANCELLED', 'REFUND_PENDING']),
  PREPARING: Object.freeze(['PARTIALLY_PREPARED', 'READY', 'DELAYED', 'CANCELLED', 'REFUND_PENDING']),
  PARTIALLY_PREPARED: Object.freeze(['PREPARING', 'READY', 'DELAYED', 'CANCELLED', 'REFUND_PENDING']),
  READY: Object.freeze(['COLLECTED', 'REFUND_PENDING']),
  COLLECTED: Object.freeze([]),
  CANCELLED: Object.freeze(['REFUND_PENDING', 'REFUNDED']),
  REFUND_PENDING: Object.freeze(['REFUNDED']),
  REFUNDED: Object.freeze([]),
});

export const PAYMENT_TRANSITIONS = Object.freeze({
  UNVERIFIED: Object.freeze(['CONFIRMED', 'FAILED', 'SUSPICIOUS', 'DISPUTED']),
  SUSPICIOUS: Object.freeze(['CONFIRMED', 'FAILED', 'DISPUTED']),
  DISPUTED: Object.freeze(['CONFIRMED', 'FAILED', 'REFUND_PENDING']),
  FAILED: Object.freeze(['UNVERIFIED', 'CONFIRMED']),
  CONFIRMED: Object.freeze(['REFUND_PENDING', 'REFUNDED']),
  REFUND_PENDING: Object.freeze(['REFUNDED']),
  REFUNDED: Object.freeze([]),
});

export function canTransitionOrder(fromStatus, toStatus) {
  const allowed = ORDER_TRANSITIONS[String(fromStatus || '').toUpperCase()];
  if (!allowed) return false;
  return allowed.includes(String(toStatus || '').toUpperCase());
}

export function canTransitionPayment(fromState, toState) {
  const allowed = PAYMENT_TRANSITIONS[String(fromState || '').toUpperCase()];
  if (!allowed) return false;
  return allowed.includes(String(toState || '').toUpperCase());
}

/**
 * Determines whether a late or replayed payment webhook should update order_status.
 * Orders already in preparation, ready, collected, cancelled, or refunded are NEVER regressed.
 */
export function resolveOrderStatusAfterPaymentWebhook(currentStatus) {
  const status = String(currentStatus || 'PAYMENT_PENDING').toUpperCase();
  if (status === 'PAYMENT_PENDING' || status === 'PAYMENT_UNDER_REVIEW' || status === 'PAYMENT_VERIFIED') {
    return { nextStatus: 'CONFIRMED', needsManualReview: false };
  }
  if (status === 'CANCELLED' || status === 'REFUND_PENDING' || status === 'REFUNDED') {
    return { nextStatus: status, needsManualReview: true };
  }
  return { nextStatus: status, needsManualReview: false };
}

export function canCollectOrder(order) {
  if (!order) return false;
  return order.order_status === 'READY' && order.merchant_confirmed === true;
}

export function canReserveSlot({ slotStatus, maxOrdersPerSlot, currentBookedCount, requestedUnits = 1 }) {
  if (String(slotStatus || '').toUpperCase() !== 'OPEN') return false;
  const units = Number(requestedUnits);
  if (!Number.isInteger(units) || units <= 0) return false;
  const cap = maxOrdersPerSlot != null ? Number(maxOrdersPerSlot) : 0;
  if (cap <= 0) return true; // unlimited explicitly configured
  const booked = Math.max(0, Number(currentBookedCount ?? 0));
  return booked + units <= cap;
}

export function reserveStockSafe(availableQty, deductQty) {
  const avail = Number(availableQty);
  const deduct = Number(deductQty);
  if (!Number.isFinite(avail) || !Number.isFinite(deduct) || avail < 0 || deduct < 0) {
    return { ok: false, remaining: Math.max(0, Number.isFinite(avail) ? avail : 0) };
  }
  if (deduct > avail) {
    return { ok: false, remaining: avail };
  }
  return { ok: true, remaining: avail - deduct };
}

export function canProcessRefund({ capturedPaise, alreadyRefundedPaise, requestedRefundPaise }) {
  if (
    !Number.isInteger(capturedPaise) ||
    !Number.isInteger(alreadyRefundedPaise) ||
    !Number.isInteger(requestedRefundPaise)
  ) {
    return false;
  }
  if (capturedPaise <= 0 || alreadyRefundedPaise < 0 || requestedRefundPaise <= 0) {
    return false;
  }
  return alreadyRefundedPaise + requestedRefundPaise <= capturedPaise;
}

export function isJournalBalanced(lines) {
  if (!Array.isArray(lines) || lines.length === 0) return false;
  let debit = 0;
  let credit = 0;
  for (const line of lines) {
    const d = Number(line?.debitPaise ?? 0);
    const c = Number(line?.creditPaise ?? 0);
    if (!Number.isInteger(d) || !Number.isInteger(c) || d < 0 || c < 0) return false;
    debit += d;
    credit += c;
  }
  return debit > 0 && debit === credit;
}

export function calculateAuthoritativeTotalPaise(lines) {
  if (!Array.isArray(lines) || lines.length === 0) return 0;
  let total = 0;
  for (const line of lines) {
    const unit = Number(line?.unitPricePaise);
    const qty = Number(line?.quantity);
    if (!Number.isInteger(unit) || unit <= 0 || !Number.isInteger(qty) || qty < 1 || qty > 50) {
      throw new Error('INVALID_LINE_ITEM');
    }
    total += unit * qty;
  }
  return total;
}

export const ROLE_PERMISSION_MATRIX = Object.freeze({
  INSTITUTION_ADMIN: Object.freeze(['DASHBOARD', 'INSTITUTION_DASHBOARD', 'REPORTS_AND_AUDITS', 'ACCOUNTING_FINANCE', 'GST_COMPLIANCE', 'PAYMENT_LEDGER', 'ANALYTICS', 'STAFF_MANAGEMENT']),
  CANTEEN_OWNER: Object.freeze(['DASHBOARD', 'ORDERS', 'POS_BILLING', 'KITCHEN_KDS', 'MENU_AND_SLOTS', 'INVENTORY', 'COLLECTION_COUNTER', 'PAYMENT_LEDGER', 'GST_COMPLIANCE', 'ACCOUNTING_FINANCE', 'REPORTS_AND_AUDITS', 'INSTITUTION_DASHBOARD', 'STAFF_MANAGEMENT', 'ANALYTICS', 'SYNC_SETTINGS']),
  MANAGER: Object.freeze(['DASHBOARD', 'ORDERS', 'POS_BILLING', 'KITCHEN_KDS', 'MENU_AND_SLOTS', 'INVENTORY', 'COLLECTION_COUNTER', 'PAYMENT_LEDGER', 'STAFF_MANAGEMENT', 'REPORTS_AND_AUDITS', 'ANALYTICS', 'SYNC_SETTINGS']),
  HEAD_CHEF: Object.freeze(['DASHBOARD', 'KITCHEN_KDS', 'INVENTORY', 'MENU_AND_SLOTS', 'ANALYTICS']),
  KITCHEN_STAFF: Object.freeze(['KITCHEN_KDS', 'COLLECTION_COUNTER']),
  CASHIER: Object.freeze(['DASHBOARD', 'ORDERS', 'POS_BILLING', 'PAYMENT_LEDGER', 'COLLECTION_COUNTER']),
  ACCOUNTANT: Object.freeze(['DASHBOARD', 'ACCOUNTING_FINANCE', 'GST_COMPLIANCE', 'PAYMENT_LEDGER', 'REPORTS_AND_AUDITS', 'ANALYTICS']),
  COLLECTION_STAFF: Object.freeze(['ORDERS', 'COLLECTION_COUNTER', 'KITCHEN_KDS']),
  GUEST_CUSTOMER: Object.freeze([]),
});

export function roleHasPermission(role, permission) {
  const perms = ROLE_PERMISSION_MATRIX[String(role || '').toUpperCase()];
  if (!perms) return false;
  return perms.includes(String(permission || '').toUpperCase());
}
