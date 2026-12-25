import crypto from 'node:crypto';

/**
 * Shared server-only Supabase helper for Vercel Serverless Functions.
 *
 * SECURITY BOUNDARY:
 * - Reads SUPABASE_SERVICE_ROLE_KEY strictly from server-side process.env.
 * - Never logs credentials, never exposes secrets in JSON responses.
 * - Never falls back to hardcoded URLs or localhost.
 */
export function getServerEnv() {
  const supabaseUrl = (process.env.SUPABASE_URL || process.env.VITE_SUPABASE_URL || '')
    .trim()
    .replace(/\/+$/, '');
  const serviceKey = (process.env.SUPABASE_SERVICE_ROLE_KEY || '').trim();
  const realPaymentsEnabled = (process.env.REAL_PAYMENTS_ENABLED || 'false').toLowerCase() === 'true';
  const adminJwtSecret = (process.env.ADMIN_JWT_SECRET || '').trim();
  const allowedOrigins = (process.env.ALLOWED_ORIGINS || '')
    .split(',')
    .map((v) => v.trim())
    .filter(Boolean);

  const isHttpsSupabase = /^https:\/\/[a-z0-9-]+\.supabase\.co$/i.test(supabaseUrl)
    || (supabaseUrl.startsWith('https://') && !/localhost|127\.0\.0\.1|0\.0\.0\.0/i.test(supabaseUrl));

  return {
    supabaseUrl,
    serviceKey,
    configured: Boolean(isHttpsSupabase && serviceKey.length > 0),
    realPaymentsEnabled,
    authConfigured: Boolean(isHttpsSupabase && (serviceKey.length > 0 || adminJwtSecret.length > 0)),
    allowedOrigins,
  };
}

export function applyCors(req, res, methods = 'GET, OPTIONS', { allowPublicRead = false } = {}) {
  const { allowedOrigins } = getServerEnv();
  const requestOrigin = typeof req.headers?.origin === 'string' ? req.headers.origin.trim() : '';

  res.setHeader('Access-Control-Allow-Methods', methods);
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization, X-Idempotency-Key');
  res.setHeader('Vary', 'Origin');

  if (requestOrigin && allowedOrigins.includes(requestOrigin)) {
    res.setHeader('Access-Control-Allow-Origin', requestOrigin);
  } else if (allowPublicRead && requestOrigin && requestOrigin.startsWith('https://') && allowedOrigins.length === 0) {
    // Public read-only endpoints (menu/health) allow HTTPS origins when ALLOWED_ORIGINS is not pinned.
    // Authenticated admin routes never pass allowPublicRead = true.
    res.setHeader('Access-Control-Allow-Origin', requestOrigin);
  }
}

export function handlePreflight(req, res) {
  if (req.method === 'OPTIONS') {
    res.status(204).end();
    return true;
  }
  return false;
}

export async function supabaseRest(path, { method = 'GET', body, headers = {}, timeoutMs = 6000 } = {}) {
  const env = getServerEnv();
  if (!env.configured) {
    const err = new Error('Supabase server credentials are not configured.');
    err.code = 'NOT_CONFIGURED';
    throw err;
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);

  try {
    const url = `${env.supabaseUrl}/rest/v1/${path.replace(/^\/+/, '')}`;
    const response = await fetch(url, {
      method,
      signal: controller.signal,
      headers: {
        apikey: env.serviceKey,
        Authorization: `Bearer ${env.serviceKey}`,
        'Content-Type': 'application/json',
        ...headers,
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });

    const text = await response.text();
    let json = null;
    if (text) {
      try {
        json = JSON.parse(text);
      } catch {
        json = null;
      }
    }

    if (!response.ok) {
      const message = (json && (json.message || json.error || json.hint)) || `Supabase REST HTTP ${response.status}`;
      const err = new Error(message);
      err.status = response.status;
      err.details = json;
      throw err;
    }

    return json;
  } finally {
    clearTimeout(timer);
  }
}

export function hashPinSalted(value) {
  const salt = crypto.randomBytes(16).toString('hex');
  const hash = crypto.scryptSync(String(value), salt, 32).toString('hex');
  return `${salt}:${hash}`;
}

export function verifyPinSalted(value, stored) {
  if (typeof stored !== 'string' || !stored.includes(':')) return false;
  const parts = stored.split(':');
  if (parts.length !== 2) return false;
  const [salt, expectedHex] = parts;
  if (!/^[0-9a-f]{16,}$/i.test(salt) || !/^[0-9a-f]{32,}$/i.test(expectedHex) || expectedHex.length % 2 !== 0) {
    return false;
  }
  try {
    const derived = crypto.scryptSync(String(value), salt, 32);
    const expected = Buffer.from(expectedHex, 'hex');
    if (derived.length !== expected.length) return false;
    return crypto.timingSafeEqual(derived, expected);
  } catch {
    return false;
  }
}

export function sha256Hex(value) {
  return crypto.createHash('sha256').update(String(value)).digest('hex');
}

export function generateTokenCode() {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const bytes = crypto.randomBytes(6);
  let code = '';
  for (let i = 0; i < 6; i += 1) {
    code += alphabet[bytes[i] % alphabet.length];
  }
  return `SC-${code}`;
}

export function generatePickupPin() {
  return String(crypto.randomInt(1000, 10000));
}

export function parseJsonBody(req) {
  if (!req.body) return {};
  if (typeof req.body === 'object') return req.body;
  if (typeof req.body === 'string') {
    try {
      return JSON.parse(req.body);
    } catch {
      return null;
    }
  }
  return null;
}

export function sanitizeText(value, maxLen = 120) {
  return String(value ?? '')
    .replace(/[\u0000-\u001F\u007F]/g, '')
    .trim()
    .slice(0, maxLen);
}
