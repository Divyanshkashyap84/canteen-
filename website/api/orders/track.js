import {
  applyCors,
  getServerEnv,
  handlePreflight,
  sanitizeText,
  sha256Hex,
  supabaseRest,
  verifyPinSalted,
} from '../_lib/supabaseServer.js';
import { checkRateLimit, sendError } from '../_lib/errorAndRateLimit.js';
import crypto from 'node:crypto';

function safeEq(a, b) {
  const bufA = Buffer.from(String(a || ''), 'utf8');
  const bufB = Buffer.from(String(b || ''), 'utf8');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

/**
 * GET /api/orders/track?token=SC-XXXXXX&key=<privateKey>
 *   OR fallback: ?token=SC-XXXXXX&pin=<4-digit>
 * Privacy-safe guest order tracking without requiring customer login.
 * Returns the 5-stage live preparation milestones and excludes contact PII.
 */
export default async function handler(req, res) {
  applyCors(req, res, 'GET, OPTIONS');
  res.setHeader('Cache-Control', 'no-store');
  if (handlePreflight(req, res)) return;
  if (!checkRateLimit(req, res, { bucket: 'track', maxRequests: 40, windowMs: 60_000 })) return;

  if (req.method !== 'GET') {
    res.status(405).json({ error: 'Method not allowed.' });
    return;
  }

  const env = getServerEnv();
  if (!env.configured) {
    res.status(503).json({
      mode: 'not_configured',
      error: 'Live order tracking requires SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY on Vercel.',
    });
    return;
  }

  const token = sanitizeText(req.query?.token || '', 24).toUpperCase();
  const key = sanitizeText(req.query?.key || '', 80);
  const pin = sanitizeText(req.query?.pin || '', 8);

  if (!/^SC-[A-Z0-9]{4,10}$/.test(token) || (!key && !/^\d{4}$/.test(pin))) {
    res.status(400).json({ error: 'Provide your token code plus either your private tracking link key or 4-digit PIN.' });
    return;
  }

  try {
    const rows = await supabaseRest(
      `orders?select=id,token_code,pickup_pin_hash,tracking_token_hash,department,order_status,payment_state,merchant_confirmed,total_paise,created_at,updated_at,pickup_slots(label,window_text),order_items(dish_name_snapshot,variant_label_snapshot,customizations_snapshot,unit_price_paise_snapshot,quantity)&token_code=eq.${encodeURIComponent(token)}&limit=1`
    );
    const order = Array.isArray(rows) ? rows[0] : null;
    if (!order) {
      res.status(404).json({ error: 'No order matched that token and verification key.' });
      return;
    }

    const authorized = key
      ? safeEq(sha256Hex(`${token}:${key}`), order.tracking_token_hash)
      : verifyPinSalted(`${token}:${pin}`, order.pickup_pin_hash);

    if (!authorized) {
      res.status(404).json({ error: 'No order matched that token and verification key.' });
      return;
    }

    const slot = order.pickup_slots || {};
    const status = String(order.order_status || 'PAYMENT_PENDING').toUpperCase();
    const isTerminalCancelled = ['CANCELLED', 'REFUND_PENDING', 'REFUNDED'].includes(status);
    const paidConfirmed = Boolean(order.merchant_confirmed) && order.payment_state === 'CONFIRMED';
    const accepted = !isTerminalCancelled && (paidConfirmed || ['CONFIRMED', 'SCHEDULED', 'PREPARING', 'PARTIALLY_PREPARED', 'READY', 'COLLECTED'].includes(status));
    const preparing = !isTerminalCancelled && ['PREPARING', 'PARTIALLY_PREPARED', 'READY', 'COLLECTED'].includes(status);
    const ready = !isTerminalCancelled && ['READY', 'COLLECTED'].includes(status);
    const collected = status === 'COLLECTED';

    const items = Array.isArray(order.order_items)
      ? order.order_items.map((line) => ({
          name: line.dish_name_snapshot,
          variant: line.variant_label_snapshot,
          customizations: line.customizations_snapshot,
          unitPriceInr: Math.round(Number(line.unit_price_paise_snapshot) / 100),
          quantity: Number(line.quantity),
        }))
      : [];

    res.status(200).json({
      tokenCode: order.token_code,
      orderStatus: status,
      paymentMethod: 'UPI',
      paymentState: order.payment_state,
      merchantConfirmed: Boolean(order.merchant_confirmed),
      department: order.department,
      slotLabel: slot.label || '',
      slotWindow: slot.window_text || '',
      totalInr: Math.round(Number(order.total_paise) / 100),
      itemsSummary: items.map((i) => `${i.quantity}x ${i.name}`).join(', '),
      milestones: [
        { step: 1, label: 'Payment confirmed', completed: paidConfirmed },
        { step: 2, label: 'Order accepted', completed: accepted },
        { step: 3, label: 'Preparing your food', completed: preparing },
        { step: 4, label: 'Ready for pickup', completed: ready },
        { step: 5, label: 'Collected', completed: collected },
      ],
      createdAt: order.created_at,
      updatedAt: order.updated_at,
      items,
    });
  } catch (err) {
    sendError(res, 'SERVER_ERROR', {
      statusOverride: 502,
      logContext: { route: '/api/orders/track', err: err?.message || 'track_error' },
    });
  }
}
