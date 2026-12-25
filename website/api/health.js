import { applyCors, getServerEnv, handlePreflight, supabaseRest } from './_lib/supabaseServer.js';
import { checkRateLimit, redactForLog } from './_lib/errorAndRateLimit.js';

/**
 * GET /api/health
 * Honest health-check endpoint consumed by both the Vercel website and
 * the Android Admin APK (CentralSyncClient).
 *
 * Returns HTTP 503 whenever Supabase env vars are missing or unreachable —
 * never fabricates a healthy database state.
 */
export default async function handler(req, res) {
  applyCors(req, res, 'GET, OPTIONS', { allowPublicRead: true });
  res.setHeader('Cache-Control', 'no-store');
  if (handlePreflight(req, res)) return;
  if (!checkRateLimit(req, res, { bucket: 'health', maxRequests: 60, windowMs: 60_000 })) return;

  if (req.method !== 'GET') {
    res.status(405).json({ ok: false, error: 'Method not allowed.' });
    return;
  }

  const env = getServerEnv();
  const timestamp = new Date().toISOString();

  if (!env.configured) {
    res.status(503).json({
      ok: false,
      mode: 'not_configured',
      apiStatus: 'online',
      dbConnected: false,
      dbStatus: 'not_configured',
      authConfigured: env.authConfigured,
      authStatus: env.authConfigured ? 'configured' : 'not_configured',
      realPaymentsEnabled: false,
      version: '1.0.0',
      timestamp,
      message: 'API is online, but SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are not yet configured in Vercel.',
    });
    return;
  }

  try {
    await supabaseRest('menu_categories?select=id&limit=1', { timeoutMs: 5000 });
    res.status(200).json({
      ok: true,
      mode: 'connected',
      apiStatus: 'online',
      dbConnected: true,
      dbStatus: 'connected',
      authConfigured: env.authConfigured,
      authStatus: 'supabase_ready',
      realPaymentsEnabled: env.realPaymentsEnabled,
      version: '1.0.0',
      timestamp,
      message: 'Centralized HTTPS API and Supabase PostgreSQL database are reachable.',
    });
  } catch (err) {
    console.error('[API:health]', JSON.stringify(redactForLog({ error: err?.message || 'db_error' })));
    res.status(503).json({
      ok: false,
      mode: 'degraded',
      apiStatus: 'online',
      dbConnected: false,
      dbStatus: 'unreachable',
      authConfigured: env.authConfigured,
      authStatus: env.authConfigured ? 'configured' : 'not_configured',
      realPaymentsEnabled: false,
      version: '1.0.0',
      timestamp,
      message: 'Database health check failed. Verify Supabase availability and credentials.',
    });
  }
}
