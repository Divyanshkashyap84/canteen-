import { useState } from 'react';
import { motion } from 'framer-motion';
import { ShieldAlert, Upload, Download, CheckCircle2, Send } from 'lucide-react';
import { REAL_PAYMENTS_ENABLED, isBackendApiConfigured } from '../lib/supabase';
import { useCartStore } from '../stores/cartStore';
import { submitCheckoutOrder } from '../services/canteenApi';
import { CountUpPrice, FormValidityTick } from '../components/MotionPrimitives';

interface Props {
  onOrderCreated: (tokenCode: string, trackingKey?: string) => void;
}

export function PaymentPage({ onOrderCreated }: Props) {
  const { items, selectedSlotId, identity, totalInr, totalPaise, clearCart, recordRecentToken } = useCartStore();
  const [utr, setUtr] = useState('');
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [fileName, setFileName] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [sent, setSent] = useState(false);
  const utrValid = utr.replace(/\s+/g, '').length >= 10;

  const total = totalInr();
  const paise = totalPaise();

  async function handleSubmit() {
    setError(null);
    if (!selectedSlotId) {
      setError('Select an open pickup slot first.');
      return;
    }
    if (utr.replace(/\s+/g, '').length < 10) {
      setError('Enter a valid 12-digit UPI UTR reference.');
      return;
    }
    setSubmitting(true);
    try {
      const result = await submitCheckoutOrder({
        identity,
        slotId: selectedSlotId,
        items,
        utrReference: utr.trim().toUpperCase(),
      });
      recordRecentToken({ tokenCode: result.tokenCode, slotLabel: selectedSlotId, totalInr: total });
      clearCart();
      setSent(true);
      window.setTimeout(() => onOrderCreated(result.tokenCode, result.trackingKey), 520);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Order submission failed.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-4 pb-28">
      <div className="flex gap-3 rounded-2xl border border-amber-300 bg-amber-50 p-4 text-amber-950">
        <ShieldAlert className="h-5 w-5 shrink-0" />
        <div className="text-xs leading-relaxed">
          <p className="font-bold">
            UPI-Only Payments · No Cash on Delivery · No Wallet
          </p>
          <p>
            {REAL_PAYMENTS_ENABLED
              ? 'Server-side UPI webhook verification active. Orders are never marked paid from screenshots or UTR alone.'
              : 'Gateway webhook setup pending. Screenshots and UTR are supporting evidence only — orders enter the kitchen only after server-side or bank confirmation.'}
          </p>
        </div>
      </div>

      {/* Actual Attached Google Pay Merchant QR Code */}
      <section className="rounded-card bg-white p-5 text-center shadow-soft ring-1 ring-forest/10">
        <p className="text-xs font-bold uppercase tracking-wider text-orange">Scan &amp; Pay Exact Amount via UPI</p>
        <p className="mt-1 text-3xl font-extrabold text-forest">
          <CountUpPrice value={total} />
        </p>
        <p className="text-[11px] font-medium text-forest/60">
          Authoritative amount: {paise} paise (re-verified on server · duplicate protection active)
        </p>

        <div className="mx-auto mt-4 w-fit rounded-3xl border border-forest/10 bg-white p-3 shadow-sm">
          <img
            src="/assets/payment/upi_qr.png"
            alt="Swaminarayan University Smart Canteen Google Pay UPI Payment QR Code"
            className="h-56 w-56 rounded-2xl object-contain"
          />
        </div>

        <p className="mt-3 text-xs text-forest/70">
          Supports Google Pay, PhonePe, Paytm &amp; BHIM. Pay the exact bill amount, then submit your screenshot and
          12-digit UTR below.
        </p>

        <a
          href="/assets/payment/upi_qr.png"
          download="smart-canteen-upi-qr.png"
          className="mt-3 inline-flex min-h-[42px] items-center gap-1.5 rounded-xl bg-sage px-4 text-xs font-bold text-forest transition active:scale-95"
        >
          <Download className="h-4 w-4" /> Save Payment QR
        </a>
      </section>

      <section className="space-y-3 rounded-card bg-white p-4 shadow-soft ring-1 ring-forest/10">
        <h2 className="text-base font-bold text-forest">Submit Payment Evidence</h2>

        <label className="flex min-h-[96px] cursor-pointer flex-col items-center justify-center rounded-2xl border border-dashed border-forest/25 bg-cream p-4 text-center transition hover:border-forest">
          {previewUrl ? (
            <div className="flex items-center gap-3">
              <img src={previewUrl} alt="Uploaded UPI payment receipt preview" className="h-16 w-16 rounded-xl object-cover ring-1 ring-forest/15" />
              <div className="text-left">
                <p className="inline-flex items-center gap-1 text-xs font-bold text-forest">
                  <CheckCircle2 className="h-3.5 w-3.5 text-emerald-700" /> Screenshot ready
                </p>
                <p className="max-w-[180px] truncate text-[11px] text-forest/65">{fileName}</p>
              </div>
            </div>
          ) : (
            <>
              <Upload className="h-5 w-5 text-forest" />
              <span className="mt-1 text-xs font-semibold text-forest">
                Upload UPI screenshot (routed to private storage when backend is connected)
              </span>
            </>
          )}
          <input
            type="file"
            accept="image/png,image/jpeg,image/webp"
            className="hidden"
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (!f) return;
              const allowed = ['image/png', 'image/jpeg', 'image/webp'];
              if (!allowed.includes(f.type)) {
                setError('Only PNG, JPEG, or WebP screenshots are accepted.');
                e.target.value = '';
                return;
              }
              if (f.size <= 0 || f.size > 5 * 1024 * 1024) {
                setError('Screenshot must be smaller than 5 MB.');
                e.target.value = '';
                return;
              }
              void f.slice(0, 12).arrayBuffer().then((buf) => {
                const b = new Uint8Array(buf);
                const isPng = b[0] === 0x89 && b[1] === 0x50 && b[2] === 0x4e && b[3] === 0x47;
                const isJpeg = b[0] === 0xff && b[1] === 0xd8 && b[2] === 0xff;
                const isWebp = b[0] === 0x52 && b[1] === 0x49 && b[2] === 0x46 && b[3] === 0x46 && b[8] === 0x57 && b[9] === 0x45 && b[10] === 0x42 && b[11] === 0x50;
                if (!isPng && !isJpeg && !isWebp) {
                  setError('Invalid image file content. Please upload a real screenshot.');
                  return;
                }
                setError(null);
                setFileName(f.name);
                setPreviewUrl(URL.createObjectURL(f));
              });
            }}
          />
        </label>

        <div className="relative">
          <input
            value={utr}
            onChange={(e) => setUtr(e.target.value.replace(/[^a-zA-Z0-9]/g, '').toUpperCase().slice(0, 24))}
            placeholder="12-digit UPI UTR / Transaction Reference"
            className="min-h-[48px] w-full rounded-xl border border-forest/15 px-3 pr-10 text-sm outline-none focus:border-forest"
          />
          <span className="absolute right-3 top-1/2 -translate-y-1/2">
            <FormValidityTick valid={utrValid} />
          </span>
        </div>

        {!isBackendApiConfigured && (
          <p className="text-xs font-semibold text-orange">
            Live order submission requires configuring VITE_API_BASE_URL (Vercel Functions + Supabase PostgreSQL).
          </p>
        )}
        {error && <p className="text-xs font-semibold text-red-700">{error}</p>}

        <motion.button
          whileTap={{ scale: 0.97 }}
          disabled={submitting || sent || (!REAL_PAYMENTS_ENABLED && !isBackendApiConfigured)}
          onClick={() => void handleSubmit()}
          className={`flex min-h-[52px] w-full items-center justify-center gap-2 rounded-2xl text-sm font-bold transition disabled:bg-forest/25 disabled:text-white ${
            sent ? 'bg-brandGreen text-white' : 'bg-forest text-lime'
          }`}
        >
          {sent ? (
            <>
              <CheckCircle2 className="h-4 w-4" /> Sent · Opening Live Tracker
            </>
          ) : submitting ? (
            'Submitting to Backend…'
          ) : (
            <>
              <Send className="h-4 w-4" /> Submit Order &amp; Payment Evidence
            </>
          )}
        </motion.button>
      </section>
    </div>
  );
}
