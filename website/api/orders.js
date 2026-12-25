import { applyCors, handlePreflight } from './_lib/supabaseServer.js';

/**
 * /api/orders
 * Collection listing is NEVER public. Staff order management requires an
 * authenticated admin session (implemented once Supabase Auth / RBAC is provisioned).
 */
export default function handler(req, res) {
  applyCors(req, res, 'GET, POST, OPTIONS');
  res.setHeader('Cache-Control', 'no-store');
  if (handlePreflight(req, res)) return;

  if (req.method === 'POST') {
    res.status(400).json({
      error: 'Use POST /api/orders/checkout for guest order submission.',
    });
    return;
  }

  res.status(401).json({
    error: 'Authentication required. Guests should use GET /api/orders/track?token=...&pin=....',
  });
}
