import { useEffect, useState } from 'react';
import { CheckCircle2, Circle, Copy } from 'lucide-react';
import { lookupTrackedOrder } from '../services/canteenApi';
import type { TrackedOrder } from '../types/canteen';

const DEFAULT_STEPS = [
  'Payment confirmed',
  'Order accepted',
  'Preparing your food',
  'Ready for pickup',
  'Collected',
];

export function TrackOrderPage({ initialToken = '' }: { initialToken?: string }) {
  const [token, setToken] = useState(initialToken);
  const [pin, setPin] = useState('');
  const [trackingKey, setTrackingKey] = useState('');
  const [order, setOrder] = useState<TrackedOrder | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const urlToken = (params.get('token') ?? '').trim().toUpperCase();
    const urlKey = (params.get('key') ?? '').trim();
    if (urlToken) setToken(urlToken);
    if (urlKey) {
      setTrackingKey(urlKey);
      setLoading(true);
      lookupTrackedOrder(urlToken, urlKey, 'key')
        .then(setOrder)
        .catch((e) => setError(e instanceof Error ? e.message : 'Unable to load order.'))
        .finally(() => setLoading(false));
    }
  }, []);

  async function handleLookup() {
    setError(null);
    setOrder(null);
    setLoading(true);
    try {
      const secret = trackingKey || pin.trim();
      const mode = trackingKey ? 'key' : 'pin';
      setOrder(await lookupTrackedOrder(token.trim().toUpperCase(), secret, mode));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Order lookup failed.');
    } finally {
      setLoading(false);
    }
  }

  const milestones = order?.milestones?.length
    ? order.milestones
    : DEFAULT_STEPS.map((label, idx) => ({
        step: idx + 1,
        label,
        completed: Boolean(
          order &&
            ((idx === 0 && order.merchantConfirmed) ||
              (idx === 1 && ['CONFIRMED', 'SCHEDULED', 'PREPARING', 'PARTIALLY_PREPARED', 'READY', 'COLLECTED'].includes(order.orderStatus)) ||
              (idx === 2 && ['PREPARING', 'PARTIALLY_PREPARED', 'READY', 'COLLECTED'].includes(order.orderStatus)) ||
              (idx === 3 && ['READY', 'COLLECTED'].includes(order.orderStatus)) ||
              (idx === 4 && order.orderStatus === 'COLLECTED'))
        ),
      }));

  return (
    <div className="space-y-4 pb-24">
      <section className="space-y-3 rounded-2xl bg-white p-4 ring-1 ring-ink/10">
        <h2 className="text-base font-bold text-forest">Live Order Tracking (No Login Required)</h2>
        <p className="text-xs text-ink/70">
          Reopen your private tracking link anytime, or enter your pickup token and 4-digit PIN below.
        </p>
        <div className="grid grid-cols-2 gap-2">
          <input
            value={token}
            onChange={(e) => setToken(e.target.value.toUpperCase())}
            placeholder="Token (SC-XXXXXX)"
            className="min-h-[48px] rounded-xl border border-ink/15 px-3 text-sm"
          />
          <input
            value={pin}
            onChange={(e) => {
              setTrackingKey('');
              setPin(e.target.value.replace(/\D/g, '').slice(0, 4));
            }}
            placeholder={trackingKey ? 'Private link active' : '4-digit PIN'}
            className="min-h-[48px] rounded-xl border border-ink/15 px-3 text-sm"
          />
        </div>
        <button
          disabled={loading || !token.trim() || (!trackingKey && pin.length < 4)}
          onClick={() => void handleLookup()}
          className="min-h-[48px] w-full rounded-xl bg-forest text-sm font-bold text-white disabled:bg-ink/25"
        >
          {loading ? 'Checking Live Status…' : 'Check Live Status'}
        </button>
        {error && <p className="text-xs font-semibold text-orange">{error}</p>}
      </section>

      {order && (
        <section className="space-y-4 rounded-2xl bg-white p-5 ring-1 ring-ink/10">
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-[11px] font-bold uppercase tracking-wider text-ink/55">Order Token</p>
              <p className="text-2xl font-extrabold text-forest">{order.tokenCode}</p>
              <p className="text-xs text-ink/70">
                Pickup: {order.slotLabel}
                {order.slotWindow ? ` · ${order.slotWindow}` : ''}
              </p>
            </div>
            <span
              className={`rounded-full px-3 py-1 text-xs font-bold ${
                order.merchantConfirmed ? 'bg-sage text-forest' : 'bg-amber-100 text-amber-900'
              }`}
            >
              {order.merchantConfirmed ? 'Paid via UPI' : 'Awaiting UPI verification'}
            </span>
          </div>

          <ol className="space-y-2.5 border-t border-ink/10 pt-3">
            {milestones.map((m) => (
              <li key={m.step} className="flex items-center gap-2.5 text-sm">
                {m.completed ? (
                  <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-700" />
                ) : (
                  <Circle className="h-5 w-5 shrink-0 text-ink/25" />
                )}
                <span className={m.completed ? 'font-bold text-forest' : 'text-ink/55'}>
                  {m.step}. {m.label}
                </span>
              </li>
            ))}
          </ol>

          <div className="flex items-center justify-between border-t border-ink/10 pt-3 text-xs text-ink/75">
            <span className="truncate pr-2">{order.itemsSummary}</span>
            <span className="shrink-0 font-bold text-forest">₹{order.totalInr}</span>
          </div>

          {trackingKey && (
            <button
              onClick={() => {
                const url = `${window.location.origin}/track?token=${encodeURIComponent(order.tokenCode)}&key=${encodeURIComponent(trackingKey)}`;
                void navigator.clipboard?.writeText(url);
                setCopied(true);
                setTimeout(() => setCopied(false), 2000);
              }}
              className="inline-flex min-h-[44px] w-full items-center justify-center gap-1.5 rounded-xl bg-cream text-xs font-bold text-forest ring-1 ring-ink/10"
            >
              <Copy className="h-4 w-4" />
              {copied ? 'Private link copied' : 'Copy private reopenable tracking link'}
            </button>
          )}
        </section>
      )}
    </div>
  );
}
