import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import healthHandler from '../api/health.js';
import menuHandler from '../api/menu.js';
import ordersHandler from '../api/orders.js';
import checkoutHandler from '../api/orders/checkout.js';
import trackHandler from '../api/orders/track.js';
import webhookHandler from '../api/payments/webhook.js';
import {
  ERROR_CODES,
  checkRateLimit,
  redactForLog,
  resetRateLimitsForTest,
} from '../api/_lib/errorAndRateLimit.js';
import { hashPinSalted, verifyPinSalted } from '../api/_lib/supabaseServer.js';

function makeRes() {
  const out = { status: 0, headers: {}, body: null };
  return {
    out,
    setHeader(k, v) { out.headers[k] = v; },
    status(code) {
      out.status = code;
      return {
        json(payload) { out.body = payload; },
        end() {},
      };
    },
  };
}

let passed = 0;
async function test(name, fn) {
  await fn();
  passed += 1;
  console.log(`PASS  ${name}`);
}

resetRateLimitsForTest();

// 1. Unconfigured API routes truthfully return 503 (never fake live DB)
await test('GET /api/health returns 503 not_configured without Supabase env', async () => {
  const res = makeRes();
  await healthHandler({ method: 'GET', headers: { 'x-forwarded-for': '10.0.0.1' } }, res);
  assert.equal(res.out.status, 503);
  assert.equal(res.out.body.mode, 'not_configured');
  assert.equal(res.out.body.dbConnected, false);
});

await test('GET /api/menu returns 503 not_configured without Supabase env', async () => {
  const res = makeRes();
  await menuHandler({ method: 'GET', headers: { 'x-forwarded-for': '10.0.0.2' } }, res);
  assert.equal(res.out.status, 503);
  assert.equal(res.out.body.mode, 'not_configured');
});

await test('GET /api/orders blocks unauthenticated order listing with 401', async () => {
  const res = makeRes();
  ordersHandler({ method: 'GET', headers: {} }, res);
  assert.equal(res.out.status, 401);
});

await test('POST /api/payments/webhook returns 503 when webhook secret is unset', async () => {
  const res = makeRes();
  await webhookHandler({
    method: 'POST',
    headers: { 'x-forwarded-for': '10.0.0.3' },
    body: { tokenCode: 'SC-TEST', gatewayTxnId: 'TXN1', paymentMethod: 'UPI', amountPaise: 5000, status: 'SUCCESS' },
  }, res);
  assert.equal(res.out.status, 503);
  assert.equal(res.out.body.mode, 'not_configured');
});

// 2. Webhook rejects forged HMAC signature
await test('POST /api/payments/webhook rejects invalid HMAC signature with 401', async () => {
  const prevUrl = process.env.SUPABASE_URL;
  const prevKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  const prevSec = process.env.PAYMENT_WEBHOOK_SECRET;
  process.env.SUPABASE_URL = 'https://example-test.supabase.co';
  process.env.SUPABASE_SERVICE_ROLE_KEY = 'unit-test-placeholder-not-real';
  process.env.PAYMENT_WEBHOOK_SECRET = 'unit-test-webhook-placeholder';
  try {
    const res = makeRes();
    await webhookHandler({
      method: 'POST',
      headers: {
        'x-forwarded-for': '10.0.0.4',
        'x-webhook-signature': crypto.createHmac('sha256', 'wrong-secret').update('{}').digest('hex'),
      },
      body: { tokenCode: 'SC-TEST', gatewayTxnId: 'TXN2', paymentMethod: 'UPI', amountPaise: 5000, status: 'SUCCESS' },
    }, res);
    assert.equal(res.out.status, 401);
  } finally {
    if (prevUrl === undefined) delete process.env.SUPABASE_URL; else process.env.SUPABASE_URL = prevUrl;
    if (prevKey === undefined) delete process.env.SUPABASE_SERVICE_ROLE_KEY; else process.env.SUPABASE_SERVICE_ROLE_KEY = prevKey;
    if (prevSec === undefined) delete process.env.PAYMENT_WEBHOOK_SECRET; else process.env.PAYMENT_WEBHOOK_SECRET = prevSec;
  }
});

// 3. Checkout blocks non-UPI payment methods when configured
await test('POST /api/orders/checkout rejects COD / non-UPI paymentMode with 400', async () => {
  const prevUrl = process.env.SUPABASE_URL;
  const prevKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  process.env.SUPABASE_URL = 'https://example-test.supabase.co';
  process.env.SUPABASE_SERVICE_ROLE_KEY = 'unit-test-placeholder-not-real';
  try {
    const res = makeRes();
    await checkoutHandler({
      method: 'POST',
      headers: { 'x-forwarded-for': '10.0.0.5' },
      body: {
        identity: { fullName: 'Test Student' },
        paymentMethod: 'COD',
        slotId: 'slot_1030',
        items: [{ id: 'vd_01', quantity: 1 }],
      },
    }, res);
    assert.equal(res.out.status, 400);
    assert.match(res.out.body.error, /UPI-only/i);
  } finally {
    if (prevUrl === undefined) delete process.env.SUPABASE_URL; else process.env.SUPABASE_URL = prevUrl;
    if (prevKey === undefined) delete process.env.SUPABASE_SERVICE_ROLE_KEY; else process.env.SUPABASE_SERVICE_ROLE_KEY = prevKey;
  }
});

// 4. Scrypt per-order salted PIN hashing
await test('Scrypt salted PIN hashing validates match and rejects mismatch', async () => {
  const h1 = hashPinSalted('SC-ABCD:4829');
  const h2 = hashPinSalted('SC-ABCD:4829');
  assert.notEqual(h1, h2, 'Random salt must produce distinct hashes');
  assert.equal(verifyPinSalted('SC-ABCD:4829', h1), true);
  assert.equal(verifyPinSalted('SC-ABCD:4820', h1), false);
});

// 5. Rate limiter enforces 429 + Retry-After
await test('Rate limiter returns 429 with Retry-After after threshold', async () => {
  resetRateLimitsForTest();
  const req = { headers: { 'x-forwarded-for': '10.0.0.99' } };
  for (let i = 0; i < 3; i += 1) {
    assert.equal(checkRateLimit(req, makeRes(), { bucket: 'test', maxRequests: 3, windowMs: 60_000 }), true);
  }
  const blocked = makeRes();
  assert.equal(checkRateLimit(req, blocked, { bucket: 'test', maxRequests: 3, windowMs: 60_000 }), false);
  assert.equal(blocked.out.status, 429);
  assert.equal(blocked.out.body.code, 'RATE_LIMITED');
  assert.ok(blocked.out.headers['Retry-After']);
});

// 6. Log redaction masks secrets, email, phone, and UTR
await test('Log redaction strips passwords, secrets, tokens, emails, and phones', async () => {
  const redacted = redactForLog({
    password: 'super-secret-value',
    authorization: 'Bearer abc.def.ghi',
    utr: '432198765432',
    msg: 'Contact 9876543210 or student@example.edu',
  });
  assert.equal(redacted.password, '[REDACTED]');
  assert.equal(redacted.authorization, '[REDACTED]');
  assert.equal(redacted.utr, '[REDACTED]');
  assert.equal(redacted.msg.includes('9876543210'), false);
  assert.equal(redacted.msg.includes('student@example.edu'), false);
});

// 7. Track endpoint validates malformed token/PIN before DB calls
await test('GET /api/orders/track rejects malformed token/PIN cleanly', async () => {
  const prevUrl = process.env.SUPABASE_URL;
  const prevKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  process.env.SUPABASE_URL = 'https://example-test.supabase.co';
  process.env.SUPABASE_SERVICE_ROLE_KEY = 'unit-test-placeholder-not-real';
  try {
    const res = makeRes();
    await trackHandler({ method: 'GET', headers: { 'x-forwarded-for': '10.0.0.8' }, query: { token: 'BAD', pin: '12' } }, res);
    assert.equal(res.out.status, 400);
  } finally {
    if (prevUrl === undefined) delete process.env.SUPABASE_URL; else process.env.SUPABASE_URL = prevUrl;
    if (prevKey === undefined) delete process.env.SUPABASE_SERVICE_ROLE_KEY; else process.env.SUPABASE_SERVICE_ROLE_KEY = prevKey;
  }
});

// 8. Structured error catalog completeness
await test('Structured error catalog includes all 12 required codes', async () => {
  const required = [
    'MENU_UNAVAILABLE',
    'PRICE_CHANGED',
    'SLOT_FULL',
    'PAYMENT_PENDING',
    'PAYMENT_FAILED',
    'ORDER_DUPLICATE',
    'SESSION_EXPIRED',
    'TOKEN_ALREADY_USED',
    'NETWORK_ERROR',
    'SERVER_ERROR',
    'ACCESS_DENIED',
    'REFUND_PENDING',
  ];
  for (const code of required) {
    assert.ok(ERROR_CODES[code]?.message, `Missing error code ${code}`);
  }
});

console.log(`\nALL ${passed} SECURITY & CONFLICT UNIT CHECKS PASSED`);
