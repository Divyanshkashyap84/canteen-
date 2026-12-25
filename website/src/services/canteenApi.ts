import { REFERENCE_MENU, REFERENCE_SLOTS } from '../data/referenceMenu';
import { API_BASE_URL, isBackendApiConfigured, isSupabaseConfigured, supabase } from '../lib/supabase';
import type { CartEntry, GuestIdentity, MenuItem, PickupSlot, TrackedOrder } from '../types/canteen';

export interface LiveMenuResponse {
  items: MenuItem[];
  source: 'supabase_live' | 'preview_catalog';
}

export interface LiveSlotsResponse {
  slots: PickupSlot[];
  source: 'supabase_live' | 'preview_catalog';
}

export async function fetchMenuItems(): Promise<LiveMenuResponse> {
  if (!supabase || !isSupabaseConfigured) {
    return { items: REFERENCE_MENU, source: 'preview_catalog' };
  }
  const { data, error } = await supabase
    .from('menu_items')
    .select('id, name, description, price_paise, prep_minutes, jain_available, bestseller, available, menu_categories(name), menu_variants(label, price_delta_paise)')
    .order('display_order', { ascending: true });

  if (error || !data) {
    throw new Error(error?.message ?? 'Could not load live menu from Supabase.');
  }

  const items: MenuItem[] = data.map((row: Record<string, unknown>) => {
    const catObj = row.menu_categories as { name?: string } | null;
    const vars = Array.isArray(row.menu_variants)
      ? row.menu_variants.map((v: { label: string; price_delta_paise: number }) => ({
          label: v.label,
          priceDeltaInr: Math.round(v.price_delta_paise / 100),
        }))
      : [];
    return {
      id: String(row.id),
      name: String(row.name),
      category: catObj?.name ?? 'Snacks',
      description: String(row.description ?? ''),
      priceInr: Math.round(Number(row.price_paise) / 100),
      prepMinutes: Number(row.prep_minutes ?? 10),
      jainAvailable: Boolean(row.jain_available),
      bestseller: Boolean(row.bestseller),
      available: Boolean(row.available),
      variants: vars,
    };
  });
  return { items, source: 'supabase_live' };
}

export async function fetchPickupSlots(): Promise<LiveSlotsResponse> {
  if (!supabase || !isSupabaseConfigured) {
    return { slots: REFERENCE_SLOTS, source: 'preview_catalog' };
  }
  const { data, error } = await supabase
    .from('pickup_slots')
    .select('id, department, label, window_text, slot_status, sort_order, max_orders_per_slot, current_booked_count')
    .order('sort_order', { ascending: true });

  if (error || !data) {
    throw new Error(error?.message ?? 'Could not load pickup slots.');
  }
  const slots: PickupSlot[] = data.map((row: Record<string, unknown>) => {
    const cap = row.max_orders_per_slot != null ? Number(row.max_orders_per_slot) : null;
    const booked = Number(row.current_booked_count ?? 0);
    const remaining = cap && cap > 0 ? Math.max(cap - booked, 0) : null;
    const status = row.slot_status as PickupSlot['slotStatus'];
    return {
      id: String(row.id),
      department: String(row.department),
      label: String(row.label),
      windowText: String(row.window_text),
      slotStatus: status,
      sortOrder: Number(row.sort_order ?? 0),
      maxOrdersPerSlot: cap,
      currentBookedCount: booked,
      remainingSlots: remaining,
      isFullyBooked: status !== 'OPEN' || (cap !== null && cap > 0 && booked >= cap),
    };
  });
  return { slots, source: 'supabase_live' };
}

export function subscribeToLiveCatalog(onChange: () => void): () => void {
  if (!supabase) return () => {};
  const channel = supabase
    .channel('public_catalog_sync')
    .on('postgres_changes', { event: '*', schema: 'public', table: 'menu_items' }, onChange)
    .on('postgres_changes', { event: '*', schema: 'public', table: 'pickup_slots' }, onChange)
    .subscribe();
  return () => {
    void supabase?.removeChannel(channel);
  };
}

export interface CheckoutResponse {
  tokenCode: string;
  pickupPin?: string;
  trackingKey?: string;
  trackingUrl?: string;
  upiIntentUrl?: string | null;
}

export async function submitCheckoutOrder(payload: {
  identity: GuestIdentity;
  slotId: string;
  items: CartEntry[];
  utrReference: string;
}): Promise<CheckoutResponse> {
  if (!isBackendApiConfigured) {
    throw new Error(
      'Backend API is not configured yet. Set VITE_API_BASE_URL to your deployed HTTPS Vercel Functions endpoint to submit live orders.'
    );
  }
  let idempotencyKey: string;
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    idempotencyKey = `checkout_${crypto.randomUUID()}`;
  } else {
    const bytes = new Uint8Array(12);
    crypto.getRandomValues(bytes);
    const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
    idempotencyKey = `checkout_${Date.now()}_${hex}`;
  }

  const res = await fetch(`${API_BASE_URL}/api/orders/checkout`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'X-Idempotency-Key': idempotencyKey,
    },
    body: JSON.stringify({
      ...payload,
      paymentMethod: 'UPI',
    }),
  });
  if (!res.ok) {
    const errText = await res.text();
    let parsedMessage = errText;
    try {
      const json = JSON.parse(errText) as { error?: string };
      if (json.error) parsedMessage = json.error;
    } catch {
      // keep raw text fallback
    }
    throw new Error(parsedMessage || `Order submission failed (HTTP ${res.status}).`);
  }
  return (await res.json()) as CheckoutResponse;
}

export async function lookupTrackedOrder(
  tokenCode: string,
  pinOrKey: string,
  mode: 'pin' | 'key' = 'pin'
): Promise<TrackedOrder> {
  if (!isBackendApiConfigured) {
    throw new Error('Live order tracking requires VITE_API_BASE_URL pointing to your deployed backend.');
  }
  const param = mode === 'key' ? `key=${encodeURIComponent(pinOrKey)}` : `pin=${encodeURIComponent(pinOrKey)}`;
  const res = await fetch(`${API_BASE_URL}/api/orders/track?token=${encodeURIComponent(tokenCode)}&${param}`);
  if (!res.ok) {
    throw new Error('No order matched that token and verification key.');
  }
  return (await res.json()) as TrackedOrder;
}
