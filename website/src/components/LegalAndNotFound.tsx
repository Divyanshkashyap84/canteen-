import { useState } from 'react';
import { MapPin, Mail, Clock, ShieldCheck, X } from 'lucide-react';

export type LegalDocType = 'privacy' | 'terms' | 'refunds' | 'contact';

export function LegalModal({
  type,
  onClose,
}: {
  type: LegalDocType;
  onClose: () => void;
}) {
  const titleMap: Record<LegalDocType, string> = {
    privacy: 'Privacy Policy',
    terms: 'Terms & Conditions',
    refunds: 'Refund & Cancellation Policy',
    contact: 'Campus Contact & Address',
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={titleMap[type]}
      className="fixed inset-0 z-50 flex items-center justify-center bg-forest/60 p-4 backdrop-blur-sm"
    >
      <div className="w-full max-w-md rounded-card bg-cream p-5 shadow-2xl ring-1 ring-forest/10">
        <div className="flex items-center justify-between gap-2">
          <h2 className="font-heading text-lg font-bold text-forest">{titleMap[type]}</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="flex h-10 w-10 items-center justify-center rounded-full bg-white text-forest ring-1 ring-forest/10 transition active:scale-95"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="mt-3 space-y-2.5 text-xs leading-relaxed text-ink/80">
          {type === 'privacy' && (
            <>
              <p>
                <strong>No account required:</strong> Customers browse and order without passwords, registration, or OTP logins.
              </p>
              <p>
                We collect only your name and optional contact details needed to prepare and hand over your break order.
              </p>
              <p>
                Payment screenshots are routed to private encrypted storage when connected and are never publicly indexed.
              </p>
              <p>
                Your cart, guest favourites, and display preferences remain in your browser&apos;s local storage and can be cleared anytime.
              </p>
            </>
          )}

          {type === 'terms' && (
            <>
              <p>
                All menu prices are displayed in INR (₹) and recalculated strictly from authoritative server records at checkout.
              </p>
              <p>
                Items marked with <strong>*</strong> indicate provisional prices from blurred sections of the printed menu and must be confirmed by the canteen owner before live billing.
              </p>
              <p>
                Online orders accept <strong>prepaid UPI only</strong> (no cash on delivery, no wallet balance). An order enters the kitchen only after verified payment confirmation.
              </p>
              <p>
                Recipe and allergen notes remain marked as pending verification until approved by the head chef.
              </p>
            </>
          )}

          {type === 'refunds' && (
            <>
              <p>
                <strong>Before preparation begins:</strong> Duplicate debits, failed UPI settlements, or out-of-stock cancellations are eligible for full reversal to the original UPI account.
              </p>
              <p>
                <strong>After preparation starts:</strong> Freshly prepared food orders cannot be cancelled once accepted by the kitchen unless an item is unavailable or incorrectly served.
              </p>
              <p>
                Present your order token (<code>SC-XXXXXX</code>) and UTR reference at the canteen counter for bank reconciliation checks. Standard UPI refund timelines follow your bank&apos;s clearing cycle (typically 3–7 business days).
              </p>
            </>
          )}

          {type === 'contact' && (
            <div className="space-y-3">
              <div className="flex items-start gap-2.5 rounded-2xl bg-white p-3 ring-1 ring-forest/10">
                <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-forest" />
                <div>
                  <p className="font-bold text-forest">Swaminarayan University Canteen</p>
                  <p className="text-ink/70">On-campus main food court, Kalol, Gujarat, India (confirm exact block/counter details before live print).</p>
                </div>
              </div>
              <div className="flex items-start gap-2.5 rounded-2xl bg-white p-3 ring-1 ring-forest/10">
                <Clock className="mt-0.5 h-4 w-4 shrink-0 text-forest" />
                <div>
                  <p className="font-bold text-forest">Operating Hours</p>
                  <p className="text-ink/70">08:00 AM – 05:00 PM (subject to university schedule &amp; break slots).</p>
                </div>
              </div>
              <div className="flex items-start gap-2.5 rounded-2xl bg-white p-3 ring-1 ring-forest/10">
                <Mail className="mt-0.5 h-4 w-4 shrink-0 text-forest" />
                <div>
                  <p className="font-bold text-forest">Support &amp; Billing Inquiries</p>
                  <p className="text-ink/70">Contact the canteen manager desk directly for order issues. Official university support email to be added at launch.</p>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

export function CookieConsentBanner() {
  const STORAGE_KEY = 'su_smart_canteen_storage_notice_v1';
  const [dismissed, setDismissed] = useState<boolean>(() => {
    try {
      return window.localStorage.getItem(STORAGE_KEY) === '1';
    } catch {
      return true;
    }
  });

  if (dismissed) return null;

  return (
    <div className="fixed bottom-[76px] left-4 right-4 z-50 mx-auto max-w-2xl rounded-2xl bg-forest p-3.5 text-cream shadow-float ring-1 ring-lime/25 sm:bottom-20">
      <div className="flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-start gap-2 text-xs leading-relaxed text-cream/90">
          <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-lime" />
          <p>
            We use essential browser storage only to keep your cart, favourites, and break slot — no tracking ads or customer accounts.
          </p>
        </div>
        <button
          type="button"
          onClick={() => {
            try {
              window.localStorage.setItem(STORAGE_KEY, '1');
            } catch {
              // ignore storage failures
            }
            setDismissed(true);
          }}
          className="min-h-[40px] shrink-0 rounded-xl bg-lime px-4 text-xs font-bold text-forest transition active:scale-95"
        >
          Got it
        </button>
      </div>
    </div>
  );
}

export function NotFoundBanner({ onHome }: { onHome: () => void }) {
  return (
    <div className="rounded-[28px] bg-white p-8 text-center shadow-soft ring-1 ring-forest/10">
      <p className="font-serif text-6xl italic text-forest">404</p>
      <h2 className="mt-2 font-heading text-xl font-bold text-forest">
        That dish isn&apos;t on today&apos;s menu.
      </h2>
      <p className="mx-auto mt-1 max-w-xs text-xs text-ink/70">
        The link you opened may have expired or moved. Head back to browse fresh campus options.
      </p>
      <button
        type="button"
        onClick={onHome}
        className="mt-5 min-h-[48px] rounded-xl bg-forest px-6 text-xs font-bold text-lime transition active:scale-95"
      >
        Explore Menu
      </button>
    </div>
  );
}
