import crypto from 'node:crypto';
import {
  applyCors,
  generatePickupPin,
  generateTokenCode,
  getServerEnv,
  handlePreflight,
  hashPinSalted,
  parseJsonBody,
  sanitizeText,
  sha256Hex,
  supabaseRest,
} from '../_lib/supabaseServer.js';
import { checkRateLimit, sendError } from '../_lib/errorAndRateLimit.js';

const VALID_CUSTOMER_TYPES = new Set(['STUDENT', 'FACULTY_STAFF', 'VISITOR']);
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * POST /api/orders/checkout
 * Guest checkout endpoint:
 * - No login required for students.
 * - Supports X-Idempotency-Key header to prevent duplicate orders.
 * - Recalculates ALL totals strictly from live Supabase menu_items/menu_variants.
 * - Never marks orders as merchant_confirmed or payment CONFIRMED.
 */
export default async function handler(req, res) {
  applyCors(req, res, 'POST, OPTIONS');
  res.setHeader('Cache-Control', 'no-store');
  if (handlePreflight(req, res)) return;
  if (!checkRateLimit(req, res, { bucket: 'checkout', maxRequests: 25, windowMs: 60_000 })) return;

  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed.' });
    return;
  }

  const env = getServerEnv();
  if (!env.configured) {
    res.status(503).json({
      mode: 'not_configured',
      error: 'Live order submission requires SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY on Vercel.',
    });
    return;
  }

  const body = parseJsonBody(req);
  if (!body || typeof body !== 'object') {
    res.status(400).json({ error: 'Invalid JSON request body.' });
    return;
  }

  // Idempotency check
  const rawIdemKey = typeof req.headers?.['x-idempotency-key'] === 'string'
    ? req.headers['x-idempotency-key'].trim()
    : '';
  const idemKey = rawIdemKey ? sanitizeText(rawIdemKey, 128) : '';
  if (idemKey) {
    try {
      const existing = await supabaseRest(
        `idempotency_keys?select=response_code,response_body&key=eq.${encodeURIComponent(idemKey)}&limit=1`
      );
      if (Array.isArray(existing) && existing.length > 0 && existing[0].response_body) {
        res.status(Number(existing[0].response_code) || 200).json(existing[0].response_body);
        return;
      }
    } catch (idemErr) {
      sendError(res, 'NETWORK_ERROR', {
        customMessage: 'Could not verify duplicate-order protection right now. Please retry.',
        logContext: { route: '/api/orders/checkout', stage: 'idempotency_read', err: idemErr?.message },
      });
      return;
    }
  }

  // Validate customer identity
  const identity = body.identity && typeof body.identity === 'object' ? body.identity : {};
  const rawType = sanitizeText(identity.customerType || identity.customer_type || 'STUDENT', 20).toUpperCase();
  const customerType = VALID_CUSTOMER_TYPES.has(rawType) ? rawType : 'STUDENT';
  const fullName = sanitizeText(identity.fullName || identity.name, 100);
  if (fullName.length < 2) {
    res.status(400).json({ error: 'Please enter your full name (at least 2 characters).' });
    return;
  }

  const mobileNumber = sanitizeText(identity.mobileNumber || identity.mobile || '', 20) || null;
  const email = sanitizeText(identity.email || '', 120) || null;
  const enrollmentNo = sanitizeText(identity.enrollmentNo || '', 40) || null;
  const department = sanitizeText(identity.department || 'All Departments', 80);
  const utrReference = sanitizeText(body.utrReference || '', 40);

  if (utrReference && !/^[A-Za-z0-9]{6,32}$/.test(utrReference)) {
    res.status(400).json({ error: 'UTR reference format is invalid.' });
    return;
  }

  // Enforce UPI-only online payments (no cash-on-delivery or wallet)
  const paymentMethod = sanitizeText(body.paymentMethod || 'UPI', 20).toUpperCase();
  if (paymentMethod !== 'UPI') {
    res.status(400).json({ error: 'Online Smart Canteen orders are UPI-only. Cash on delivery is not available.' });
    return;
  }

  // Validate pickup slot
  const slotRef = sanitizeText(body.slotId || '', 80);
  if (!slotRef) {
    res.status(400).json({ error: 'Please select a pickup slot.' });
    return;
  }

  // Validate cart lines
  const rawItems = Array.isArray(body.items) ? body.items : [];
  if (rawItems.length === 0 || rawItems.length > 50) {
    res.status(400).json({ error: 'Cart must contain between 1 and 50 items.' });
    return;
  }

  try {
    // 1. Resolve and verify pickup slot is OPEN and within configured capacity (NULL/0 = unlimited)
    const slotFilter = UUID_RE.test(slotRef)
      ? `id=eq.${encodeURIComponent(slotRef)}`
      : `slot_code=eq.${encodeURIComponent(slotRef)}`;
    const slots = await supabaseRest(
      `pickup_slots?select=id,department,label,window_text,slot_status,max_orders_per_slot,current_booked_count,auto_close_when_full&${slotFilter}&limit=1`
    );
    const slot = Array.isArray(slots) ? slots[0] : null;
    if (!slot) {
      res.status(400).json({ error: 'Selected pickup slot does not exist.' });
      return;
    }
    if (slot.slot_status !== 'OPEN') {
      sendError(res, 'SLOT_FULL');
      return;
    }
    const maxCap = slot.max_orders_per_slot != null ? Number(slot.max_orders_per_slot) : 0;
    const bookedCount = Number(slot.current_booked_count ?? 0);
    if (maxCap > 0 && bookedCount >= maxCap) {
      sendError(res, 'SLOT_FULL');
      return;
    }

    // 2. Fetch authoritative menu items & variants from DB (NEVER trust client prices)
    const menuRows = await supabaseRest(
      'menu_items?select=id,sku,name,price_paise,available,menu_variants(id,label,price_delta_paise,available)'
    );
    const byId = new Map();
    const bySku = new Map();
    for (const row of Array.isArray(menuRows) ? menuRows : []) {
      byId.set(String(row.id), row);
      if (row.sku) bySku.set(String(row.sku), row);
    }

    const snapshots = [];
    let subtotalPaise = 0;

    for (const entry of rawItems) {
      const refId = sanitizeText(entry?.menuItem?.id || entry?.menuItemId || entry?.id || '', 80);
      const qty = Number(entry?.quantity);
      if (!refId || !Number.isInteger(qty) || qty < 1 || qty > 50) {
        res.status(400).json({ error: 'Each cart line must have a valid dish ID and integer quantity (1–50).' });
        return;
      }

      const dbItem = byId.get(refId) || bySku.get(refId);
      if (!dbItem) {
        res.status(400).json({ error: `Menu item "${refId}" was not found.` });
        return;
      }
      if (!dbItem.available) {
        res.status(409).json({ error: `"${dbItem.name}" is currently unavailable.` });
        return;
      }

      const requestedVariant = sanitizeText(entry?.variantLabel || entry?.variant || 'Regular', 60);
      const variants = Array.isArray(dbItem.menu_variants) ? dbItem.menu_variants : [];
      let variantDeltaPaise = 0;
      let resolvedVariant = requestedVariant || 'Regular';

      if (requestedVariant && requestedVariant.toLowerCase() !== 'regular') {
        const matched = variants.find(
          (v) => String(v.label).toLowerCase() === requestedVariant.toLowerCase()
        );
        if (!matched) {
          sendError(res, 'BAD_REQUEST', {
            customMessage: `Variant "${requestedVariant}" is not valid for "${dbItem.name}".`,
          });
          return;
        }
        if (!matched.available) {
          sendError(res, 'MENU_UNAVAILABLE', {
            customMessage: `Variant "${matched.label}" for "${dbItem.name}" is currently unavailable.`,
          });
          return;
        }
        variantDeltaPaise = Number(matched.price_delta_paise || 0);
        resolvedVariant = String(matched.label);
      }

      const unitPricePaise = Number(dbItem.price_paise) + variantDeltaPaise;
      if (!Number.isFinite(unitPricePaise) || unitPricePaise <= 0) {
        res.status(400).json({ error: `Invalid server price for "${dbItem.name}".` });
        return;
      }

      const customArr = Array.isArray(entry?.customizations)
        ? entry.customizations.map((c) => sanitizeText(c, 40)).filter(Boolean).slice(0, 12)
        : [];
      const customizationsText = customArr.join(', ');

      subtotalPaise += unitPricePaise * qty;
      snapshots.push({
        menu_item_id: dbItem.id,
        dish_name_snapshot: String(dbItem.name),
        variant_label_snapshot: resolvedVariant,
        customizations_snapshot: customizationsText,
        unit_price_paise_snapshot: unitPricePaise,
        quantity: qty,
      });
    }

    if (subtotalPaise <= 0) {
      sendError(res, 'BAD_REQUEST', { customMessage: 'Order total must be greater than zero.' });
      return;
    }

    // Conflict guard: if client sent expectedTotalPaise and menu price changed during checkout, abort safely.
    const expectedTotalPaise = body.expectedTotalPaise != null ? Number(body.expectedTotalPaise) : null;
    if (expectedTotalPaise !== null && Number.isFinite(expectedTotalPaise) && expectedTotalPaise !== subtotalPaise) {
      sendError(res, 'PRICE_CHANGED');
      return;
    }

    // 3. Reserve finite pickup slot atomically BEFORE inserting customer/order (prevents orphan rows under peak load)
    if (maxCap > 0) {
      let reservedViaRpc = false;
      try {
        const rpcRes = await supabaseRest('rpc/reserve_pickup_slot_atomic', {
          method: 'POST',
          body: { p_slot_id: slot.id },
        });
        if (rpcRes === false || (Array.isArray(rpcRes) && rpcRes[0] === false)) {
          sendError(res, 'SLOT_FULL');
          return;
        }
        reservedViaRpc = true;
      } catch (rpcErr) {
        if (rpcErr?.status !== 404) {
          throw rpcErr;
        }
      }
      if (!reservedViaRpc) {
        const nextBooked = bookedCount + 1;
        const patchBody = {
          current_booked_count: nextBooked,
          ...(slot.auto_close_when_full && nextBooked >= maxCap ? { slot_status: 'CLOSED' } : {}),
        };
        await supabaseRest(`pickup_slots?id=eq.${encodeURIComponent(slot.id)}`, {
          method: 'PATCH',
          body: patchBody,
        }).catch(() => {});
      }
    }

    // 4. Create guest customer record
    const customerRows = await supabaseRest('customers', {
      method: 'POST',
      headers: { Prefer: 'return=representation' },
      body: {
        customer_type: customerType,
        full_name: fullName,
        mobile_number: mobileNumber,
        email,
        enrollment_no: enrollmentNo,
        course: sanitizeText(identity.course || '', 80) || null,
        semester: sanitizeText(identity.semester || '', 20) || null,
      },
    });
    const customer = Array.isArray(customerRows) ? customerRows[0] : customerRows;

    // 4. Create authoritative order (always UNVERIFIED until server webhook / bank reconciliation)
    const tokenCode = generateTokenCode();
    const pickupPin = generatePickupPin();
    const trackingKey = crypto.randomBytes(18).toString('base64url');
    const pickupPinHash = hashPinSalted(`${tokenCode}:${pickupPin}`);
    const trackingTokenHash = sha256Hex(`${tokenCode}:${trackingKey}`);

    const orderRows = await supabaseRest('orders', {
      method: 'POST',
      headers: { Prefer: 'return=representation' },
      body: {
        token_code: tokenCode,
        pickup_pin_hash: pickupPinHash,
        tracking_token_hash: trackingTokenHash,
        customer_id: customer.id,
        slot_id: slot.id,
        department,
        order_status: utrReference ? 'PAYMENT_UNDER_REVIEW' : 'PAYMENT_PENDING',
        payment_state: 'UNVERIFIED',
        merchant_confirmed: false,
        subtotal_paise: subtotalPaise,
        total_paise: subtotalPaise,
        is_advance_order: true,
        prepared_item_count: 0,
      },
    });
    const order = Array.isArray(orderRows) ? orderRows[0] : orderRows;

    // 5. Insert immutable order_items price snapshots
    await supabaseRest('order_items', {
      method: 'POST',
      body: snapshots.map((s) => ({ ...s, order_id: order.id })),
    });

    // 6. Optional Layer-1 payment reference record (never confirms payment!)
    if (utrReference) {
      await supabaseRest('payment_evidence', {
        method: 'POST',
        body: {
          order_id: order.id,
          private_storage_path: 'pending_upload/utr_only',
          image_sha256: sha256Hex(`utr:${utrReference}`),
          submitted_utr: utrReference,
          extracted_amount_paise: subtotalPaise,
          consistency_score: 0,
          evidence_state: 'UTR_SUBMITTED_AWAITING_RECONCILIATION',
          report_json: {
            source: 'web_checkout',
            note: 'Mandatory Layer-7 merchant bank reconciliation still required.',
          },
        },
      });
    }

    // 7. Append-only audit log
    await supabaseRest('audit_logs', {
      method: 'POST',
      body: {
        actor_label: `guest:${customerType.toLowerCase()}`,
        entity_type: 'ORDER',
        entity_id: String(order.id),
        action: 'ORDER_CREATED',
        summary: `Token ${tokenCode} created (${snapshots.length} lines, ₹${(subtotalPaise / 100).toFixed(2)}, UNVERIFIED).`,
      },
    });

    const upiVpa = (process.env.MERCHANT_UPI_VPA || '').trim();
    const amountStr = (subtotalPaise / 100).toFixed(2);
    const upiIntentUrl = upiVpa
      ? `upi://pay?pa=${encodeURIComponent(upiVpa)}&pn=${encodeURIComponent('Smart Canteen')}&am=${amountStr}&cu=INR&tr=${encodeURIComponent(tokenCode)}&tn=${encodeURIComponent(`Order ${tokenCode}`)}`
      : null;

    const responsePayload = {
      tokenCode,
      pickupPin,
      trackingKey,
      trackingUrl: `/track?token=${encodeURIComponent(tokenCode)}&key=${encodeURIComponent(trackingKey)}`,
      upiIntentUrl,
      paymentMethod: 'UPI',
      orderStatus: order.order_status,
      paymentState: order.payment_state,
      merchantConfirmed: false,
      totalPaise: subtotalPaise,
      totalInr: Math.round(subtotalPaise / 100),
      slotLabel: slot.label,
      slotWindow: slot.window_text,
      realPaymentsEnabled: env.realPaymentsEnabled,
    };

    if (idemKey) {
      await supabaseRest('idempotency_keys', {
        method: 'POST',
        body: {
          key: idemKey,
          response_code: 201,
          response_body: responsePayload,
        },
      }).catch(() => {});
    }

    res.status(201).json(responsePayload);
  } catch (err) {
    sendError(res, 'SERVER_ERROR', {
      statusOverride: err?.status >= 400 && err?.status < 500 ? err.status : 500,
      logContext: { route: '/api/orders/checkout', err: err?.message || 'checkout_error' },
    });
  }
}
