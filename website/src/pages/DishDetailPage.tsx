import { useRef, useState } from 'react';
import { motion } from 'framer-motion';
import {
  ArrowLeft,
  Clock,
  Heart,
  Layers,
  Minus,
  Plus,
  AlertTriangle,
  Info,
  Check,
} from 'lucide-react';
import type { MenuItem } from '../types/canteen';
import { useCartStore } from '../stores/cartStore';
import { CountUpPrice, triggerBasketFly } from '../components/MotionPrimitives';
import { getExperiencesForMenuItem } from '../studio/foodRegistry';

interface DishDetailPageProps {
  dish: MenuItem;
  relatedItems: MenuItem[];
  onBack: () => void;
  onSelectDish: (dish: MenuItem) => void;
  onOpenStudio: (dish: MenuItem) => void;
}

export function DishDetailPage({
  dish,
  relatedItems,
  onBack,
  onSelectDish,
  onOpenStudio,
}: DishDetailPageProps) {
  const { addItem, favouriteIds, toggleFavourite } = useCartStore();
  const isFav = favouriteIds.includes(dish.id);
  const imgRef = useRef<HTMLImageElement | null>(null);

  const [variantIdx, setVariantIdx] = useState(0);
  const [addCheese, setAddCheese] = useState(false);
  const [extraChutney, setExtraChutney] = useState(false);
  const [jainPrep, setJainPrep] = useState(false);
  const [spiceLevel, setSpiceLevel] = useState<'Mild' | 'Medium' | 'Spicy'>('Medium');
  const [quantity, setQuantity] = useState(1);
  const [addedFlash, setAddedFlash] = useState(false);

  const selectedVariant = dish.variants[variantIdx] ?? null;
  const variantLabel = selectedVariant?.label ?? 'Regular';
  const variantDelta = selectedVariant?.priceDeltaInr ?? 0;
  const unitPrice = dish.priceInr + variantDelta + (addCheese ? 20 : 0) + (extraChutney ? 10 : 0);
  const totalPrice = unitPrice * quantity;
  const hasProvisionalPrice =
    Boolean(dish.priceNeedsConfirmation) ||
    Boolean(dish.unverifiedVariants?.includes(variantLabel));
  const expCount = getExperiencesForMenuItem(dish.id).length;

  function handleAdd() {
    if (!dish.available) return;
    addItem({
      item: dish,
      variantLabel,
      variantDeltaInr: variantDelta,
      addCheese,
      jainPrep,
      extraChutney,
      spiceLevel,
      quantity,
    });
    triggerBasketFly(imgRef.current, dish.imageUrl ?? '/assets/food/hero.jpg');
    setAddedFlash(true);
    window.setTimeout(() => setAddedFlash(false), 1200);
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, y: -8 }}
      transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
      className="space-y-5 pb-32"
    >
      <div className="flex items-center justify-between gap-2">
        <button
          type="button"
          onClick={onBack}
          className="inline-flex min-h-[44px] items-center gap-1.5 rounded-full bg-white px-4 text-xs font-bold text-forest ring-1 ring-forest/10 transition active:scale-95"
        >
          <ArrowLeft className="h-4 w-4" /> Back to Menu
        </button>
        <button
          type="button"
          onClick={() => toggleFavourite(dish.id)}
          aria-label={isFav ? `Remove ${dish.name} from favourites` : `Save ${dish.name} to favourites`}
          className="flex h-11 w-11 items-center justify-center rounded-full bg-white shadow-soft ring-1 ring-forest/10 transition active:scale-90"
        >
          <motion.span
            key={String(isFav)}
            initial={{ scale: 0.7 }}
            animate={{ scale: 1 }}
            transition={{ type: 'spring', stiffness: 450, damping: 18 }}
          >
            <Heart className={`h-5 w-5 ${isFav ? 'fill-orange text-orange' : 'text-forest/65'}`} />
          </motion.span>
        </button>
      </div>

      <article className="overflow-hidden rounded-[28px] bg-white shadow-soft ring-1 ring-forest/10">
        <div className="relative aspect-[16/10] w-full overflow-hidden bg-creamDeep">
          <img
            ref={imgRef}
            src={dish.imageUrl ?? '/assets/food/hero.jpg'}
            alt={`${dish.name} served at Swaminarayan University Smart Canteen`}
            className="h-full w-full object-cover"
          />
          <button
            type="button"
            onClick={() => onOpenStudio(dish)}
            className="absolute bottom-3 left-3 inline-flex min-h-[42px] items-center gap-1.5 rounded-full bg-forest/90 px-4 text-xs font-bold text-lime backdrop-blur-md transition active:scale-95"
          >
            <Layers className="h-4 w-4" />
            {expCount > 1 ? `Build in Studio (${expCount} variants)` : 'Open Interactive Studio'}
          </button>
          {!dish.available && (
            <span className="absolute right-3 top-3 rounded-full bg-red-700 px-3 py-1 text-[11px] font-bold text-white">
              Sold Out
            </span>
          )}
        </div>

        <div className="space-y-4 p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-[11px] font-bold uppercase tracking-wider text-brandGreen">
                {dish.category}
              </p>
              <h1 className="mt-0.5 font-heading text-2xl font-extrabold text-forest">
                {dish.name}
              </h1>
              <div className="mt-1.5 flex flex-wrap items-center gap-2 text-xs text-ink/70">
                <span className="inline-flex items-center gap-1">
                  <Clock className="h-3.5 w-3.5 text-forest" /> {dish.prepMinutes} mins
                </span>
                {dish.servingUnit && (
                  <span className="rounded-full bg-creamDeep px-2.5 py-0.5 text-[11px] font-semibold text-forest">
                    {dish.servingUnit}
                  </span>
                )}
                {dish.jainAvailable && (
                  <span className="rounded-full bg-sage px-2.5 py-0.5 text-[11px] font-bold text-forest">
                    Jain option
                  </span>
                )}
              </div>
            </div>
            <div className="rounded-2xl bg-creamDeep px-3.5 py-2 text-right">
              <p className="font-heading text-xl font-extrabold text-forest">
                ₹{dish.priceInr + variantDelta}
                {hasProvisionalPrice && <span className="text-orange">*</span>}
              </p>
              <p className="text-[10px] font-semibold text-ink/60">Base price</p>
            </div>
          </div>

          <p className="text-sm leading-relaxed text-ink/80">{dish.description}</p>

          {hasProvisionalPrice && (
            <div className="flex items-start gap-2.5 rounded-2xl border border-amber-300 bg-amber-50 p-3 text-xs text-amber-950">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
              <p>
                <strong>Price confirmation required:</strong> This price is marked provisional from a blurred section of the printed menu. Please confirm with the canteen counter before live checkout.
              </p>
            </div>
          )}

          {dish.variants.length > 0 && (
            <div className="space-y-2">
              <p className="text-xs font-bold uppercase tracking-wider text-forest/70">
                Choose Preparation
              </p>
              <div className="flex flex-wrap gap-2">
                {dish.variants.map((v, idx) => {
                  const active = idx === variantIdx;
                  const provisional = dish.unverifiedVariants?.includes(v.label);
                  return (
                    <button
                      key={v.label}
                      type="button"
                      onClick={() => setVariantIdx(idx)}
                      className={`min-h-[44px] rounded-xl px-4 text-xs font-bold transition active:scale-95 ${
                        active
                          ? 'bg-forest text-lime shadow-sm'
                          : 'bg-cream text-forest ring-1 ring-forest/15 hover:bg-creamDeep'
                      }`}
                    >
                      {v.label} · ₹{dish.priceInr + v.priceDeltaInr}
                      {provisional ? '*' : ''}
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          <div className="space-y-2 border-t border-forest/10 pt-4">
            <p className="text-xs font-bold uppercase tracking-wider text-forest/70">Customize</p>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => setAddCheese((v) => !v)}
                className={`min-h-[42px] rounded-xl px-3.5 text-xs font-bold transition active:scale-95 ${
                  addCheese ? 'bg-forest text-lime' : 'bg-cream text-forest ring-1 ring-forest/15'
                }`}
              >
                + Cheese (₹20)
              </button>
              <button
                type="button"
                onClick={() => setExtraChutney((v) => !v)}
                className={`min-h-[42px] rounded-xl px-3.5 text-xs font-bold transition active:scale-95 ${
                  extraChutney ? 'bg-forest text-lime' : 'bg-cream text-forest ring-1 ring-forest/15'
                }`}
              >
                + Extra Chutney (₹10)
              </button>
              {dish.jainAvailable && (
                <button
                  type="button"
                  onClick={() => setJainPrep((v) => !v)}
                  className={`min-h-[42px] rounded-xl px-3.5 text-xs font-bold transition active:scale-95 ${
                    jainPrep ? 'bg-brandGreen text-white' : 'bg-cream text-forest ring-1 ring-forest/15'
                  }`}
                >
                  Jain Prep
                </button>
              )}
            </div>

            <div className="flex items-center gap-2 pt-1">
              <span className="text-xs font-semibold text-ink/70">Spice:</span>
              {(['Mild', 'Medium', 'Spicy'] as const).map((lvl) => (
                <button
                  key={lvl}
                  type="button"
                  onClick={() => setSpiceLevel(lvl)}
                  className={`min-h-[38px] rounded-full px-3.5 text-xs font-bold transition active:scale-95 ${
                    spiceLevel === lvl ? 'bg-forest text-white' : 'bg-cream text-ink/75 ring-1 ring-forest/10'
                  }`}
                >
                  {lvl}
                </button>
              ))}
            </div>
          </div>

          <div className="flex items-start gap-2.5 rounded-2xl bg-cream p-3.5 text-xs text-ink/75 ring-1 ring-forest/10">
            <Info className="mt-0.5 h-4 w-4 shrink-0 text-forest" />
            <div>
              <p className="font-bold text-forest">Ingredients &amp; Allergen Notice</p>
              <p className="mt-0.5">
                Detailed recipe &amp; allergen records are marked <strong>Pending Head Chef verification</strong>. If you have food allergies, please check directly with the canteen counter before ordering.
              </p>
            </div>
          </div>

          <div className="flex items-center gap-3 pt-1">
            <div className="flex items-center rounded-2xl bg-cream ring-1 ring-forest/15">
              <button
                type="button"
                onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                aria-label="Decrease quantity"
                className="flex h-12 w-12 items-center justify-center text-forest transition active:scale-90"
              >
                <Minus className="h-4 w-4" />
              </button>
              <span className="w-7 text-center text-sm font-extrabold text-forest">{quantity}</span>
              <button
                type="button"
                onClick={() => setQuantity((q) => Math.min(20, q + 1))}
                aria-label="Increase quantity"
                className="flex h-12 w-12 items-center justify-center text-forest transition active:scale-90"
              >
                <Plus className="h-4 w-4" />
              </button>
            </div>

            <motion.button
              type="button"
              whileTap={{ scale: 0.95 }}
              disabled={!dish.available}
              onClick={handleAdd}
              className="flex min-h-[52px] flex-1 items-center justify-center gap-2 rounded-2xl bg-forest px-5 text-sm font-bold text-lime shadow-soft transition disabled:bg-forest/30 disabled:text-white"
            >
              {addedFlash ? (
                <>
                  <Check className="h-4 w-4" /> Added to Cart
                </>
              ) : dish.available ? (
                <>
                  Add to Cart · <CountUpPrice value={totalPrice} />
                </>
              ) : (
                'Currently Sold Out'
              )}
            </motion.button>
          </div>
        </div>
      </article>

      {relatedItems.length > 0 && (
        <section className="space-y-3">
          <h2 className="font-heading text-base font-bold text-forest">More in {dish.category}</h2>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            {relatedItems.slice(0, 4).map((rel) => (
              <button
                key={rel.id}
                type="button"
                onClick={() => onSelectDish(rel)}
                className="flex items-center gap-3 rounded-2xl bg-white p-3 text-left shadow-soft ring-1 ring-forest/10 transition hover:ring-forest/30 active:scale-[0.99]"
              >
                <img
                  src={rel.imageUrl ?? '/assets/food/hero.jpg'}
                  alt={rel.name}
                  loading="lazy"
                  className="h-16 w-16 shrink-0 rounded-xl object-cover"
                />
                <div className="min-w-0 flex-1">
                  <p className="truncate font-heading text-sm font-bold text-forest">{rel.name}</p>
                  <p className="text-xs font-bold text-brandGreen">
                    ₹{rel.priceInr}
                    {rel.priceNeedsConfirmation ? '*' : ''}
                  </p>
                </div>
              </button>
            ))}
          </div>
        </section>
      )}
    </motion.div>
  );
}
