import crypto from 'node:crypto';
import {
  getServerEnv,
  parseJsonBody,
  sanitizeText,
  supabaseRest,
} from '../_lib/supabaseServer.js';
import { checkRateLimit, sendError } from '../_lib/errorAndRateLimit.js';
import {
  canProcessRefund,
  resolveOrderStatusAfterPaymentWebhook,
} from '../_lib/stateMachines.js';

/**
 * POST /api/payments/webhook
 * Server-side UPI payment gateway webhook verification endpoint.
 *
 * SECURITY RULES:
 * - Requires PAYMENT_WEBHOOK_SECRET in server process.env (returns 503 if unset).
 * - Validates HMAC-SHA256 signature in X-Webhook-Signature with timingSafeEqual.
 * - Accepts UPI payments only (never COD/wallet).
 * - Deduplicates via unique gateway_txn_id in payment_ledger.
 * - Matches exact order total_paise before marking merchant_confirmed = true.
 */
export default async function handler(req, res) {
  res.setHeader('Cache-Control', 'no-store');
  if (!checkRateLimit(req, res, { bucket: 'webhook', maxRequests: 120, windowMs: 60_000 })) return;
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed.' });
    return;
  }

  const env = getServerEnv();
  const webhookSecret = (process.env.PAYMENT_WEBHOOK_SECRET || '').trim();
  if (!env.configured || !webhookSecret) {
    res.status(503).json({
      mode: 'not_configured',
      error: 'Webhook verification requires SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, and PAYMENT_WEBHOOK_SECRET on Vercel.',
    });
    return;
  }

  const providedSig = typeof req.headers?.['x-webhook-signature'] === 'string'
    ? req.headers['x-webhook-signature'].trim()
    : '';
  const body = parseJsonBody(req);
  if (!body || typeof body !== 'object') {
    res.status(400).json({ error: 'Invalid JSON payload.' });
    return;
  }

  const rawPayload = typeof req.rawBody === 'string'
    ? req.rawBody
    : typeof req.body === 'string'
      ? req.body
      : JSON.stringify(body);
  const expectedSig = crypto
    .createHmac('sha256', webhookSecret)
    .update(rawPayload)
    .digest('hex');

  const bufA = Buffer.from(providedSig, 'utf8');
  const bufB = Buffer.from(expectedSig, 'utf8');
  if (bufA.length !== bufB.length || !crypto.timingSafeEqual(bufA, bufB)) {
    res.status(401).json({ error: 'Invalid webhook signature.' });
    return;
  }

  const tokenCode = sanitizeText(body.tokenCode || body.orderRef || '', 24).toUpperCase();
  const gatewayTxnId = sanitizeText(body.gatewayTxnId || body.transactionId || '', 80);
  const utrRef = sanitizeText(body.utrRef || body.utr || '', 40) || null;
  const method = sanitizeText(body.paymentMethod || 'UPI', 20).toUpperCase();
  const paidPaise = Number(body.amountPaise);
  const eventStatus = sanitizeText(body.status || '', 20).toUpperCase();

  if (method !== 'UPI') {
    res.status(400).json({ error: 'Only UPI payments are accepted by Smart Canteen.' });
    return;
  }
  if (!tokenCode || !gatewayTxnId || !Number.isInteger(paidPaise) || paidPaise <= 0) {
    res.status(400).json({ error: 'Missing required webhook fields (tokenCode, gatewayTxnId, amountPaise).' });
    return;
  }

  try {
    // 1. Idempotency / duplicate transaction guard
    const existing = await supabaseRest(
      `payment_ledger?select=id,status&gateway_txn_id=eq.${encodeURIComponent(gatewayTxnId)}&limit=1`
    );
    if (Array.isArray(existing) && existing.length > 0) {
      res.status(200).json({ ok: true, duplicate: true, ledgerId: existing[0].id });
      return;
    }

    // 2. Locate authoritative order
    const orders = await supabaseRest(
      `orders?select=id,token_code,total_paise,payment_state,order_status&token_code=eq.${encodeURIComponent(tokenCode)}&limit=1`
    );
    const order = Array.isArray(orders) ? orders[0] : null;
    if (!order) {
      res.status(404).json({ error: 'Order not found.' });
      return;
    }

    if (eventStatus === 'FAILED') {
      await supabaseRest('payment_ledger', {
        method: 'POST',
        body: {
          order_id: order.id,
          gateway_txn_id: gatewayTxnId,
          utr_ref: utrRef,
          payment_method: 'UPI',
          entry_type: 'PAYMENT',
          amount_paise: paidPaise,
          status: 'FAILED',
          verified_via_webhook: true,
          webhook_payload: { eventStatus, gatewayTxnId },
        },
      });
      res.status(200).json({ ok: true, orderStatus: order.order_status, paymentState: 'UNVERIFIED' });
      return;
    }

    if (eventStatus === 'REFUNDED' || eventStatus === 'REFUND_PENDING') {
      const existingLedger = await supabaseRest(
        `payment_ledger?select=entry_type,amount_paise,status&order_id=eq.${encodeURIComponent(order.id)}`
      );
      const rows = Array.isArray(existingLedger) ? existingLedger : [];
      const capturedPaise = rows
        .filter((r) => r.entry_type === 'PAYMENT' && r.status === 'VERIFIED')
        .reduce((s, r) => s + Number(r.amount_paise || 0), 0);
      const alreadyRefundedPaise = rows
        .filter((r) => r.entry_type === 'REFUND' && (r.status === 'VERIFIED' || r.status === 'PENDING'))
        .reduce((s, r) => s + Number(r.amount_paise || 0), 0);

      if (!canProcessRefund({ capturedPaise, alreadyRefundedPaise, requestedRefundPaise: paidPaise })) {
        res.status(409).json({ ok: false, code: 'REFUND_PENDING', error: 'Refund exceeds captured payment amount.' });
        return;
      }

      await supabaseRest('payment_ledger', {
        method: 'POST',
        body: {
          order_id: order.id,
          gateway_txn_id: gatewayTxnId,
          utr_ref: utrRef,
          payment_method: 'UPI',
          entry_type: 'REFUND',
          amount_paise: paidPaise,
          status: eventStatus === 'REFUNDED' ? 'VERIFIED' : 'PENDING',
          verified_via_webhook: true,
          webhook_payload: { eventStatus, gatewayTxnId },
        },
      });
      await supabaseRest(`orders?id=eq.${encodeURIComponent(order.id)}`, {
        method: 'PATCH',
        body: {
          order_status: eventStatus,
          updated_at: new Date().toISOString(),
        },
      });
      res.status(200).json({ ok: true, tokenCode, orderStatus: eventStatus });
      return;
    }

    if (eventStatus !== 'SUCCESS' && eventStatus !== 'PAID') {
      res.status(200).json({ ok: true, ignored: true, status: eventStatus });
      return;
    }

    // 3. Exact amount validation
    if (paidPaise !== Number(order.total_paise)) {
      await supabaseRest('payment_ledger', {
        method: 'POST',
        body: {
          order_id: order.id,
          gateway_txn_id: gatewayTxnId,
          utr_ref: utrRef,
          payment_method: 'UPI',
          entry_type: 'PAYMENT',
          amount_paise: paidPaise,
          status: 'DISPUTED',
          verified_via_webhook: true,
          webhook_payload: { expectedPaise: Number(order.total_paise), paidPaise },
        },
      });
      res.status(409).json({ error: 'Paid amount does not match authoritative order total.' });
      return;
    }

    // 4. State-machine guard prevents late webhooks from regressing PREPARING/READY/COLLECTED/CANCELLED orders
    const { nextStatus, needsManualReview } = resolveOrderStatusAfterPaymentWebhook(order.order_status);

    // 5. Write ledger, reconciliation, confirm order & log audit
    await supabaseRest('payment_ledger', {
      method: 'POST',
      body: {
        order_id: order.id,
        gateway_txn_id: gatewayTxnId,
        utr_ref: utrRef,
        payment_method: 'UPI',
        entry_type: 'PAYMENT',
        amount_paise: paidPaise,
        status: needsManualReview ? 'DISPUTED' : 'VERIFIED',
        verified_via_webhook: true,
        webhook_payload: { gatewayTxnId, utrRef, eventStatus, needsManualReview },
      },
    });

    await supabaseRest('payment_reconciliation', {
      method: 'POST',
      body: {
        order_id: order.id,
        merchant_reference_id: gatewayTxnId,
        verified_amount_paise: paidPaise,
        verification_source: 'MERCHANT_WEBHOOK',
      },
    });

    await supabaseRest(`orders?id=eq.${encodeURIComponent(order.id)}`, {
      method: 'PATCH',
      body: {
        payment_state: needsManualReview ? 'SUSPICIOUS' : 'CONFIRMED',
        merchant_confirmed: !needsManualReview,
        order_status: nextStatus,
        updated_at: new Date().toISOString(),
      },
    });

    await supabaseRest('audit_logs', {
      method: 'POST',
      body: {
        actor_label: 'webhook:upi_gateway',
        entity_type: 'PAYMENT',
        entity_id: String(order.id),
        action: needsManualReview ? 'LATE_WEBHOOK_FLAGGED' : 'WEBHOOK_CONFIRMED',
        summary: needsManualReview
          ? `Late UPI payment flagged for refund/review (${gatewayTxnId}, status=${order.order_status}).`
          : `UPI payment verified via webhook (${gatewayTxnId}, ₹${(paidPaise / 100).toFixed(2)}).`,
      },
    });

    res.status(200).json({
      ok: true,
      tokenCode,
      paymentState: needsManualReview ? 'SUSPICIOUS' : 'CONFIRMED',
      orderStatus: nextStatus,
      needsManualReview,
    });
  } catch (err) {
    sendError(res, 'SERVER_ERROR', {
      logContext: { route: '/api/payments/webhook', err: err?.message || 'webhook_error' },
    });
  }
}
