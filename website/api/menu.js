import { applyCors, getServerEnv, handlePreflight, supabaseRest } from './_lib/supabaseServer.js';
import { checkRateLimit, sendError } from './_lib/errorAndRateLimit.js';

/**
 * GET /api/menu
 * Public read-only live menu and pickup slot catalog from Supabase PostgreSQL.
 * No login required for QR-entry student browsing.
 */
export default async function handler(req, res) {
  applyCors(req, res, 'GET, OPTIONS', { allowPublicRead: true });
  if (handlePreflight(req, res)) return;
  if (!checkRateLimit(req, res, { bucket: 'menu', maxRequests: 120, windowMs: 60_000 })) return;

  if (req.method !== 'GET') {
    res.status(405).json({ error: 'Method not allowed.' });
    return;
  }

  const env = getServerEnv();
  if (!env.configured) {
    res.status(503).json({
      mode: 'not_configured',
      error: 'Supabase backend is not configured yet. Configure SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY on Vercel.',
    });
    return;
  }

  try {
    const [categories, items, slots] = await Promise.all([
      supabaseRest('menu_categories?select=id,name,display_order,active&active=eq.true&order=display_order.asc'),
      supabaseRest(
        'menu_items?select=id,sku,name,description,price_paise,prep_minutes,jain_available,bestseller,available,display_order,image_storage_path,menu_categories(name),menu_variants(id,label,price_delta_paise,available)&order=display_order.asc'
      ),
      supabaseRest(
        'pickup_slots?select=id,slot_code,department,label,window_text,slot_status,sort_order,is_advance_enabled,max_orders_per_slot,current_booked_count,auto_close_when_full&order=sort_order.asc'
      ),
    ]);

    const normalizedSlots = (Array.isArray(slots) ? slots : []).map((s) => {
      const cap = s.max_orders_per_slot != null ? Number(s.max_orders_per_slot) : null;
      const booked = Number(s.current_booked_count ?? 0);
      const remaining = cap && cap > 0 ? Math.max(cap - booked, 0) : null;
      const isFullyBooked = s.slot_status !== 'OPEN' || (cap !== null && cap > 0 && booked >= cap);
      return { ...s, remaining_slots: remaining, is_fully_booked: isFullyBooked };
    });

    res.setHeader('Cache-Control', 'public, s-maxage=15, stale-while-revalidate=60');
    res.status(200).json({
      source: 'supabase_live',
      categories: Array.isArray(categories) ? categories : [],
      items: Array.isArray(items) ? items : [],
      slots: normalizedSlots,
      fetchedAt: new Date().toISOString(),
    });
  } catch (err) {
    sendError(res, 'SERVER_ERROR', {
      statusOverride: 502,
      logContext: { route: '/api/menu', err: err?.message || 'db_error' },
    });
  }
}
