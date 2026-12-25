/**
 * Centralized error catalog, log redaction, and per-IP rate limiting
 * for SU Smart Canteen Vercel Serverless Functions.
 *
 * SECURITY:
 * - Never exposes database queries, stack traces, internal file paths, or credentials.
 * - Redacts tokens, secrets, phone numbers, and emails from server logs.
 */

export const ERROR_CODES = Object.freeze({
  MENU_UNAVAILABLE: {
    status: 409,
    message: 'This item is currently unavailable.',
  },
  PRICE_CHANGED: {
    status: 409,
    message: 'The price has changed. Review your cart.',
  },
  SLOT_FULL: {
    status: 409,
    message: 'Please select another pickup time.',
  },
  PAYMENT_PENDING: {
    status: 202,
    message: 'Your payment is being verified.',
  },
  PAYMENT_FAILED: {
    status: 402,
    message: 'Payment was unsuccessful. Please try again.',
  },
  ORDER_DUPLICATE: {
    status: 200,
    message: 'Your existing order has been recovered.',
  },
  SESSION_EXPIRED: {
    status: 401,
    message: 'Your checkout session has expired.',
  },
  TOKEN_ALREADY_USED: {
    status: 409,
    message: 'This order has already been collected.',
  },
  NETWORK_ERROR: {
    status: 503,
    message: 'Connection interrupted. Please reconnect.',
  },
  SERVER_ERROR: {
    status: 500,
    message: 'Something went wrong. Please try again.',
  },
  ACCESS_DENIED: {
    status: 403,
    message: 'You do not have permission for this action.',
  },
  REFUND_PENDING: {
    status: 202,
    message: 'Your refund is being processed.',
  },
  NOT_CONFIGURED: {
    status: 503,
    message: 'Service is not configured yet. Please contact the administrator.',
  },
  BAD_REQUEST: {
    status: 400,
    message: 'Please check your input and try again.',
  },
  RATE_LIMITED: {
    status: 429,
    message: 'Too many requests. Please wait a moment and try again.',
  },
  NOT_FOUND: {
    status: 404,
    message: 'Requested record was not found.',
  },
});

const REDACT_KEYS = /password|secret|token|key|authorization|signature|utr|email|mobile|phone|service/i;

export function redactForLog(value) {
  if (value === null || value === undefined) return value;
  if (typeof value === 'string') {
    return value
      .replace(/\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b/g, '[REDACTED_EMAIL]')
      .replace(/\b(?:\+?91[-\s]?)?[6-9]\d{9}\b/g, '[REDACTED_PHONE]')
      .replace(/Bearer\s+[A-Za-z0-9._-]+/gi, 'Bearer [REDACTED]')
      .slice(0, 240);
  }
  if (typeof value !== 'object') return value;
  if (Array.isArray(value)) return value.slice(0, 10).map(redactForLog);
  const out = {};
  for (const [k, v] of Object.entries(value)) {
    out[k] = REDACT_KEYS.test(k) ? '[REDACTED]' : redactForLog(v);
  }
  return out;
}

export function sendError(res, code, { customMessage, statusOverride, logContext } = {}) {
  const def = ERROR_CODES[code] || ERROR_CODES.SERVER_ERROR;
  const httpStatus = statusOverride ?? def.status;
  if (logContext) {
    console.error(`[API:${code}]`, JSON.stringify(redactForLog(logContext)));
  }
  res.status(httpStatus).json({
    ok: false,
    code,
    error: customMessage || def.message,
  });
}

// Per-instance sliding-window rate limiter (note: combine with Vercel Firewall / Redis in multi-region prod).
const buckets = new Map();

export function resetRateLimitsForTest() {
  buckets.clear();
}

function getClientIp(req) {
  const forwarded = req?.headers?.['x-forwarded-for'];
  if (typeof forwarded === 'string' && forwarded.trim()) {
    return forwarded.split(',')[0].trim();
  }
  return req?.socket?.remoteAddress || 'unknown';
}

export function checkRateLimit(req, res, { bucket = 'default', maxRequests = 60, windowMs = 60_000 } = {}) {
  const now = Date.now();
  const key = `${bucket}:${getClientIp(req)}`;
  const entry = buckets.get(key);

  if (!entry || now >= entry.resetAt) {
    buckets.set(key, { count: 1, resetAt: now + windowMs });
    // Prevent unbounded growth on long-lived warm serverless instances
    if (buckets.size > 5000) {
      for (const [k, v] of buckets.entries()) {
        if (now >= v.resetAt) buckets.delete(k);
      }
    }
    return true;
  }

  entry.count += 1;
  if (entry.count > maxRequests) {
    const retryAfterSec = Math.max(1, Math.ceil((entry.resetAt - now) / 1000));
    res.setHeader('Retry-After', String(retryAfterSec));
    sendError(res, 'RATE_LIMITED');
    return false;
  }
  return true;
}
