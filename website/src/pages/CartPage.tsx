import { Minus, Plus } from 'lucide-react';
import { motion } from 'framer-motion';
import { useCartStore } from '../stores/cartStore';
import { lineTotalInr, validateGuestIdentity, type CustomerType, type PickupSlot } from '../types/canteen';
import { CountUpPrice, FormValidityTick } from '../components/MotionPrimitives';

interface Props {
  slots: PickupSlot[];
  onProceedPayment: () => void;
  onBrowseMenu: () => void;
}

export function CartPage({ slots, onProceedPayment, onBrowseMenu }: Props) {
  const { items, selectedSlotId, identity, increment, decrement, setSlot, setIdentity, totalInr } = useCartStore();
  const total = totalInr();
  const validationError = validateGuestIdentity(identity);
  const selectedSlot = slots.find((s) => s.id === selectedSlotId) ?? null;
  const nameValid = identity.fullName.trim().length >= 2;
  const mobileDigits = identity.mobileNumber.replace(/\D/g, '');
  const mobileValid = mobileDigits.length >= 10;
  const emailValid = identity.email.trim().length > 0 && identity.email.includes('@') && identity.email.includes('.');

  if (items.length === 0) {
    return (
      <div className="rounded-3xl bg-white p-8 text-center shadow-soft ring-1 ring-forest/10">
        <h2 className="font-heading text-lg font-bold text-forest">Your cart is empty</h2>
        <p className="mt-1 text-sm text-ink/70">Pick fresh campus dishes from the menu to start your pre-order.</p>
        <motion.button
          whileTap={{ scale: 0.95 }}
          onClick={onBrowseMenu}
          className="mt-4 min-h-[48px] rounded-xl bg-forest px-6 text-sm font-bold text-lime"
        >
          Browse Menu
        </motion.button>
      </div>
    );
  }

  return (
    <div className="space-y-4 pb-24">
      <section className="space-y-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
        <h2 className="font-heading text-base font-bold text-forest">Your Items</h2>
        {items.map((entry) => (
          <div key={entry.key} className="flex items-center justify-between gap-3 border-t border-forest/10 pt-3">
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-bold text-forest">{entry.item.name}</p>
              <p className="text-xs text-ink/60">
                {entry.variantLabel}
                {entry.addCheese ? ' · +Cheese' : ''}
                {entry.extraChutney ? ' · +Chutney' : ''}
                {entry.jainPrep ? ' · Jain' : ''}
                {' · '}
                {entry.spiceLevel}
              </p>
              <p className="mt-0.5 text-xs font-bold text-brandGreen">₹{lineTotalInr(entry)}</p>
            </div>
            <div className="flex items-center rounded-xl bg-cream ring-1 ring-forest/10">
              <button onClick={() => decrement(entry.key)} className="flex h-11 w-11 items-center justify-center text-forest active:scale-90" aria-label="Decrease">
                <Minus className="h-4 w-4" />
              </button>
              <span className="w-6 text-center text-sm font-bold tabular-nums">{entry.quantity}</span>
              <button onClick={() => increment(entry.key)} className="flex h-11 w-11 items-center justify-center text-forest active:scale-90" aria-label="Increase">
                <Plus className="h-4 w-4" />
              </button>
            </div>
          </div>
        ))}
        <div className="flex items-center justify-between border-t border-forest/10 pt-3">
          <span className="text-sm font-semibold">Subtotal (validated on server)</span>
          <CountUpPrice value={total} className="text-lg font-extrabold text-forest" />
        </div>
      </section>

      <section className="space-y-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
        <div className="flex items-center justify-between gap-2">
          <h2 className="font-heading text-base font-bold text-forest">Select Your Pickup Slot</h2>
          <FormValidityTick valid={Boolean(selectedSlot)} label="Slot selected" />
        </div>
        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
          {slots.map((slot) => {
            const fullyBooked = Boolean(slot.isFullyBooked) || (slot.maxOrdersPerSlot != null && slot.maxOrdersPerSlot > 0 && (slot.remainingSlots ?? 1) <= 0);
            const open = slot.slotStatus === 'OPEN' && !fullyBooked;
            const selected = selectedSlotId === slot.id;
            const capacityText = !open
              ? fullyBooked && slot.slotStatus === 'OPEN'
                ? 'Fully booked'
                : slot.slotStatus.replace(/_/g, ' ')
              : slot.remainingSlots != null
                ? `${slot.remainingSlots} slots left`
                : 'Accepting orders';
            return (
              <button
                key={slot.id}
                disabled={!open}
                onClick={() => setSlot(slot.id)}
                className={`min-h-[60px] rounded-xl border p-3 text-left transition active:scale-[0.98] ${
                  selected
                    ? 'border-forest bg-lime/35'
                    : open
                      ? 'border-forest/15 bg-cream hover:border-forest'
                      : 'border-ink/10 bg-ink/5 opacity-60'
                }`}
              >
                <p className="text-sm font-bold text-forest">{slot.label}</p>
                <p className="text-xs text-ink/70">{slot.windowText}</p>
                <p className={`mt-0.5 text-[11px] font-semibold ${open ? 'text-brandGreen' : 'text-red-700'}`}>
                  {capacityText}
                </p>
              </button>
            );
          })}
        </div>
      </section>

      <section className="space-y-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
        <div className="flex items-center justify-between">
          <h2 className="font-heading text-base font-bold text-forest">Customer Details (No Account Needed)</h2>
          <FormValidityTick valid={!validationError} label="Ready" />
        </div>
        <div className="grid grid-cols-3 gap-2">
          {(['STUDENT', 'FACULTY_STAFF', 'VISITOR'] as CustomerType[]).map((t) => (
            <button
              key={t}
              onClick={() => setIdentity({ ...identity, customerType: t })}
              className={`min-h-[44px] rounded-xl text-xs font-bold transition active:scale-95 ${
                identity.customerType === t ? 'bg-forest text-lime' : 'bg-cream text-forest ring-1 ring-forest/10'
              }`}
            >
              {t === 'STUDENT' ? 'Student' : t === 'FACULTY_STAFF' ? 'Faculty' : 'Visitor'}
            </button>
          ))}
        </div>

        <div className="relative">
          <input
            value={identity.fullName}
            onChange={(e) => setIdentity({ ...identity, fullName: e.target.value })}
            placeholder="Full name (required)"
            className="min-h-[48px] w-full rounded-xl border border-forest/15 px-3 pr-10 text-sm outline-none focus:border-forest"
          />
          <span className="absolute right-3 top-1/2 -translate-y-1/2">
            <FormValidityTick valid={nameValid} />
          </span>
        </div>
        <div className="relative">
          <input
            value={identity.mobileNumber}
            onChange={(e) => setIdentity({ ...identity, mobileNumber: e.target.value })}
            placeholder="Mobile number (optional)"
            className="min-h-[48px] w-full rounded-xl border border-forest/15 px-3 pr-10 text-sm outline-none focus:border-forest"
          />
          <span className="absolute right-3 top-1/2 -translate-y-1/2">
            <FormValidityTick valid={mobileValid} />
          </span>
        </div>
        <div className="relative">
          <input
            value={identity.email}
            onChange={(e) => setIdentity({ ...identity, email: e.target.value })}
            placeholder="Email address (optional)"
            className="min-h-[48px] w-full rounded-xl border border-forest/15 px-3 pr-10 text-sm outline-none focus:border-forest"
          />
          <span className="absolute right-3 top-1/2 -translate-y-1/2">
            <FormValidityTick valid={emailValid} />
          </span>
        </div>
        {identity.customerType === 'STUDENT' && (
          <div className="grid grid-cols-2 gap-2">
            <input
              value={identity.enrollmentNo}
              onChange={(e) => setIdentity({ ...identity, enrollmentNo: e.target.value })}
              placeholder="Enrollment no. (optional)"
              className="min-h-[48px] w-full rounded-xl border border-forest/15 px-3 text-sm outline-none focus:border-forest"
            />
            <input
              value={identity.studentIdNo}
              onChange={(e) => setIdentity({ ...identity, studentIdNo: e.target.value })}
              placeholder="Student ID (optional)"
              className="min-h-[48px] w-full rounded-xl border border-forest/15 px-3 text-sm outline-none focus:border-forest"
            />
          </div>
        )}
      </section>

      {validationError && <p className="text-xs font-semibold text-orange">{validationError}</p>}

      <motion.button
        whileTap={{ scale: 0.98 }}
        disabled={Boolean(validationError) || !selectedSlot}
        onClick={onProceedPayment}
        className="min-h-[52px] w-full rounded-2xl bg-forest text-sm font-bold text-lime shadow-soft transition disabled:bg-forest/25 disabled:text-white"
      >
        {selectedSlot ? (
          <>
            Continue to UPI Payment · <CountUpPrice value={total} />
          </>
        ) : (
          'Select an Open Pickup Slot'
        )}
      </motion.button>
    </div>
  );
}
