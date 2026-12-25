import { useMemo, useRef, useState } from 'react';
import { motion } from 'framer-motion';
import {
  Search,
  SlidersHorizontal,
  Clock,
  Heart,
  MessageCircle,
  ShoppingBag,
  Sparkles,
  ArrowUpRight,
  Layers,
  AlertCircle,
} from 'lucide-react';
import { CATEGORIES } from '../data/referenceMenu';
import type { MenuItem, PickupSlot } from '../types/canteen';
import { useCartStore } from '../stores/cartStore';
import { FoodStudioModal } from '../studio/FoodStudioModal';
import { FoodStudioShowcase } from '../studio/FoodStudioShowcase';
import { getExperiencesForMenuItem } from '../studio/foodRegistry';
import {
  CountUpPrice,
  SpotlightCard,
  triggerBasketFly,
  useScrollReveal,
} from '../components/MotionPrimitives';

interface Props {
  items: MenuItem[];
  slots: PickupSlot[];
  source: 'supabase_live' | 'preview_catalog';
  onOpenChat: () => void;
  onOpenCart: () => void;
  onOpenCatalog: () => void;
  onOpenDish: (dish: MenuItem) => void;
}

export function MenuPage({
  items,
  slots,
  source,
  onOpenChat,
  onOpenCart,
  onOpenCatalog,
  onOpenDish,
}: Props) {
  const [category, setCategory] = useState('All');
  const [query, setQuery] = useState('');
  const [jainOnly, setJainOnly] = useState(false);
  const [favsOnly, setFavsOnly] = useState(false);
  const [availableOnly, setAvailableOnly] = useState(false);
  const [activeStudio, setActiveStudio] = useState<{ item: MenuItem; expId?: string } | null>(null);
  const { favouriteIds, toggleFavourite, addItem, totalCount, totalInr } = useCartStore();
  const rootRef = useRef<HTMLDivElement | null>(null);

  useScrollReveal(rootRef, `${category}-${jainOnly}-${favsOnly}`);

  const openSlots = useMemo(
    () =>
      slots.filter(
        (s) =>
          s.slotStatus === 'OPEN' &&
          !s.isFullyBooked &&
          !(s.maxOrdersPerSlot != null && s.maxOrdersPerSlot > 0 && (s.remainingSlots ?? 1) <= 0)
      ),
    [slots]
  );

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return items.filter((d) => {
      if (category !== 'All' && d.category !== category) return false;
      if (jainOnly && !d.jainAvailable) return false;
      if (favsOnly && !favouriteIds.includes(d.id)) return false;
      if (availableOnly && !d.available) return false;
      if (q && !d.name.toLowerCase().includes(q) && !d.description.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [items, category, query, jainOnly, favsOnly, availableOnly, favouriteIds]);

  const featuredCards = useMemo(() => {
    const byCat = (cat: string) => items.filter((i) => i.category === cat);
    const minOf = (list: MenuItem[], fallback: number) =>
      list.length ? Math.min(...list.map((i) => i.priceInr)) : fallback;
    return [
      {
        category: 'Maggi',
        label: 'Maggi',
        subtitle: `From ₹${minOf(byCat('Maggi'), 50)}`,
        image: '/assets/food/meals.jpg',
      },
      {
        category: 'Sandwiches',
        label: 'Sandwiches',
        subtitle: `${byCat('Sandwiches').length} varieties`,
        image: '/assets/food/hero.jpg',
      },
      {
        category: 'Puff',
        label: 'Puffs',
        subtitle: `From ₹${minOf(byCat('Puff'), 25)}`,
        image: '/assets/food/snacks.jpg',
      },
    ];
  }, [items]);

  const cartCount = totalCount();
  const hasAnyProvisional = useMemo(
    () => items.some((d) => d.priceNeedsConfirmation || (d.unverifiedVariants?.length ?? 0) > 0),
    [items]
  );

  return (
    <div ref={rootRef} className="space-y-6 pb-32">
      {/* Editorial Hero — Forest #153F32, Lime #C9F45B, Cream #FFF5E3 */}
      <SpotlightCard className="rounded-[28px] bg-forest text-cream shadow-soft">
        <div className="relative grid grid-cols-1 items-center gap-5 md:grid-cols-12">
          <img
            src="/assets/food/hero.jpg"
            alt="Freshly prepared Swaminarayan University Smart Canteen food"
            className="absolute inset-0 h-full w-full object-cover opacity-25 md:hidden"
          />
          <div className="relative z-10 space-y-4 bg-gradient-to-t from-forest via-forest/85 to-forest/55 p-6 sm:p-8 md:col-span-7 md:bg-none">
            <p className="inline-flex items-center gap-2 rounded-full bg-forestSoft/90 px-3.5 py-1 text-[11px] font-semibold tracking-wide text-lime ring-1 ring-lime/25">
              <span className="h-1.5 w-1.5 rounded-full bg-lime" />
              Fresh food. Smarter service.
            </p>

            <h1 className="font-heading text-4xl font-extrabold leading-[1.03] tracking-tight sm:text-5xl">
              Good food.
              <br />
              <span className="font-serif text-[2.9rem] font-normal italic text-lime sm:text-[3.5rem]">
                Zero queues.
              </span>
            </h1>

            <p className="max-w-md text-sm leading-relaxed text-cream/85">
              Order before your campus break. Customize dishes in real time, pay via UPI, and collect when your token calls.
            </p>

            <div className="flex flex-wrap items-center gap-2.5 pt-1">
              <motion.a
                href="#live-menu"
                whileTap={{ scale: 0.94 }}
                className="inline-flex min-h-[48px] items-center gap-1.5 rounded-xl bg-lime px-5 text-xs font-extrabold text-forest shadow-lime transition hover:bg-limeSoft"
              >
                Explore menu <ArrowUpRight className="h-4 w-4" />
              </motion.a>
              <motion.button
                type="button"
                whileTap={{ scale: 0.94 }}
                onClick={onOpenChat}
                className="inline-flex min-h-[48px] items-center gap-1.5 rounded-xl bg-white/10 px-4 text-xs font-bold text-cream ring-1 ring-white/20 backdrop-blur transition hover:bg-white/15"
              >
                <MessageCircle className="h-4 w-4 text-lime" /> Order via Chat
              </motion.button>
            </div>

            <div className="flex flex-wrap items-center gap-3 pt-1 text-[11px] font-medium text-cream/75">
              <span>{items.length} dishes · 14 categories</span>
              <span aria-hidden="true">·</span>
              <span>
                {openSlots.length > 0
                  ? `${openSlots.length} open break slot${openSlots.length === 1 ? '' : 's'}`
                  : 'Break slots updated by kitchen'}
              </span>
              <span aria-hidden="true">·</span>
              <span>
                {source === 'supabase_live' ? 'Live synced' : 'Preview catalog'}
              </span>
            </div>
          </div>

          <div className="relative hidden h-full min-h-[340px] md:col-span-5 md:block">
            <img
              src="/assets/food/hero.jpg"
              alt="Fresh sandwiches and campus meals prepared at Smart Canteen"
              className="h-full w-full rounded-r-[28px] object-cover"
            />
            <div className="absolute inset-0 bg-gradient-to-r from-forest via-forest/20 to-transparent" />
            <div className="liquid-glass-dark absolute bottom-4 right-4 rounded-2xl px-3.5 py-2.5 text-cream ring-1 ring-white/15">
              <p className="text-[10px] font-bold uppercase tracking-wider text-lime">Guest Checkout</p>
              <p className="text-xs font-semibold">No login · UPI only</p>
            </div>
          </div>
        </div>
      </SpotlightCard>

      {/* What's Cooking Today — Editorial 3-Card Row */}
      <section data-reveal className="space-y-3">
        <div className="flex items-end justify-between gap-2">
          <div>
            <p className="text-[10px] font-bold uppercase tracking-widest text-brandGreen">
              Campus Favorites
            </p>
            <h2 className="font-heading text-xl font-extrabold text-forest">
              What&apos;s cooking today?
            </h2>
          </div>
          <button
            type="button"
            onClick={onOpenCatalog}
            className="inline-flex min-h-[40px] items-center gap-1 rounded-full bg-white px-3.5 text-xs font-bold text-forest ring-1 ring-forest/10 transition active:scale-95"
          >
            <Layers className="h-3.5 w-3.5 text-brandGreen" /> Food Studio
          </button>
        </div>

        <div className="grid grid-cols-3 gap-2.5 sm:gap-4">
          {featuredCards.map((card) => (
            <motion.button
              key={card.label}
              type="button"
              whileTap={{ scale: 0.96 }}
              onClick={() => {
                setCategory(card.category);
                document.getElementById('live-menu')?.scrollIntoView({ behavior: 'smooth' });
              }}
              className="group overflow-hidden rounded-2xl bg-white text-left shadow-soft ring-1 ring-forest/10 transition hover:ring-forest/30"
            >
              <div className="relative aspect-[4/3] overflow-hidden bg-creamDeep">
                <img
                  src={card.image}
                  alt={card.label}
                  loading="lazy"
                  className="h-full w-full object-cover transition duration-500 group-hover:scale-105"
                />
              </div>
              <div className="p-2.5 sm:p-3">
                <p className="truncate font-heading text-xs font-extrabold text-forest sm:text-sm">
                  {card.label}
                </p>
                <p className="text-[10px] font-semibold text-brandGreen sm:text-xs">
                  {card.subtitle}
                </p>
              </div>
            </motion.button>
          ))}
        </div>
      </section>

      {/* Interactive Real-Time Food Studio Showcase */}
      <div data-reveal>
        <FoodStudioShowcase
          allMenuItems={items}
          onOpenStudio={(item, expId) => setActiveStudio({ item, expId })}
          onOpenCatalog={onOpenCatalog}
        />
      </div>

      {/* Live Search & Quick Filters */}
      <section id="live-menu" className="scroll-mt-20 space-y-3">
        <div className="flex flex-col gap-2 sm:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-forest/45" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search Maggi, Vadapav, Sandwich, Chai..."
              aria-label="Search menu items"
              className="min-h-[48px] w-full rounded-2xl border border-forest/15 bg-white pl-10 pr-3 text-sm outline-none transition focus:border-forest focus:ring-2 focus:ring-lime/60"
            />
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setJainOnly((v) => !v)}
              className={`inline-flex min-h-[48px] flex-1 items-center justify-center gap-1.5 rounded-2xl px-3.5 text-xs font-bold transition active:scale-95 sm:flex-initial ${
                jainOnly
                  ? 'bg-brandGreen text-white shadow-sm'
                  : 'bg-white text-forest ring-1 ring-forest/15'
              }`}
            >
              <SlidersHorizontal className="h-3.5 w-3.5" /> Jain
            </button>
            <button
              type="button"
              onClick={() => setFavsOnly((v) => !v)}
              className={`inline-flex min-h-[48px] flex-1 items-center justify-center gap-1.5 rounded-2xl px-3.5 text-xs font-bold transition active:scale-95 sm:flex-initial ${
                favsOnly
                  ? 'bg-orange text-white shadow-sm'
                  : 'bg-white text-forest ring-1 ring-forest/15'
              }`}
            >
              <Heart className={`h-3.5 w-3.5 ${favsOnly ? 'fill-white' : ''}`} /> Saved ({favouriteIds.length})
            </button>
            <button
              type="button"
              onClick={() => setAvailableOnly((v) => !v)}
              className={`inline-flex min-h-[48px] flex-1 items-center justify-center rounded-2xl px-3.5 text-xs font-bold transition active:scale-95 sm:flex-initial ${
                availableOnly
                  ? 'bg-forest text-lime shadow-sm'
                  : 'bg-white text-forest ring-1 ring-forest/15'
              }`}
            >
              In stock
            </button>
          </div>
        </div>

        {/* Sliding Animated Category Tabs */}
        <div className="no-scrollbar flex gap-1.5 overflow-x-auto pb-1" role="tablist" aria-label="Menu categories">
          {CATEGORIES.map((cat) => {
            const active = category === cat;
            return (
              <button
                key={cat}
                role="tab"
                aria-selected={active}
                type="button"
                onClick={() => setCategory(cat)}
                className={`relative min-h-[42px] shrink-0 rounded-full px-4 text-xs font-bold transition ${
                  active ? 'text-lime' : 'text-forest hover:bg-white/80'
                }`}
              >
                {active && (
                  <motion.span
                    layoutId="activeCategoryPill"
                    transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                    className="absolute inset-0 rounded-full bg-forest shadow-sm"
                  />
                )}
                {!active && (
                  <span className="absolute inset-0 rounded-full bg-white ring-1 ring-forest/10" />
                )}
                <span className="relative z-10">{cat}</span>
              </button>
            );
          })}
        </div>

        {hasAnyProvisional && (
          <p className="flex items-center gap-1.5 text-[11px] text-ink/65">
            <AlertCircle className="h-3.5 w-3.5 shrink-0 text-orange" />
            Prices marked with <strong className="text-orange">*</strong> are provisional from blurred menu sections and pending owner confirmation.
          </p>
        )}

        {/* Menu Grid */}
        {filtered.length === 0 ? (
          <div className="rounded-card bg-white p-8 text-center shadow-soft ring-1 ring-forest/10">
            <p className="font-heading text-base font-bold text-forest">No matching dishes found</p>
            <p className="mt-1 text-xs text-ink/65">Try clearing your search or switching back to All categories.</p>
            <button
              type="button"
              onClick={() => {
                setCategory('All');
                setQuery('');
                setJainOnly(false);
                setFavsOnly(false);
                setAvailableOnly(false);
              }}
              className="mt-4 min-h-[42px] rounded-xl bg-forest px-5 text-xs font-bold text-lime transition active:scale-95"
            >
              Reset Filters
            </button>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2 lg:grid-cols-3">
            {filtered.map((dish) => {
              const isFav = favouriteIds.includes(dish.id);
              const expCount = getExperiencesForMenuItem(dish.id).length;
              const isProvisional =
                Boolean(dish.priceNeedsConfirmation) || (dish.unverifiedVariants?.length ?? 0) > 0;
              return (
                <DishCard
                  key={dish.id}
                  dish={dish}
                  isFav={isFav}
                  expCount={expCount}
                  isProvisional={isProvisional}
                  onToggleFav={() => toggleFavourite(dish.id)}
                  onOpenDish={() => onOpenDish(dish)}
                  onOpenStudio={() => setActiveStudio({ item: dish })}
                  onAdd={(imgEl) => {
                    addItem({
                      item: dish,
                      variantLabel: dish.variants[0]?.label ?? 'Regular',
                      variantDeltaInr: dish.variants[0]?.priceDeltaInr ?? 0,
                      addCheese: false,
                      jainPrep: false,
                      extraChutney: false,
                      spiceLevel: 'Medium',
                      quantity: 1,
                    });
                    triggerBasketFly(imgEl, dish.imageUrl ?? '/assets/food/hero.jpg');
                  }}
                />
              );
            })}
          </div>
        )}
      </section>

      {/* Sticky Liquid-Glass Floating Cart Bar */}
      {cartCount > 0 && (
        <motion.button
          type="button"
          initial={{ y: 24, opacity: 0 }}
          animate={{ y: 0, opacity: 1 }}
          whileTap={{ scale: 0.985 }}
          onClick={onOpenCart}
          className="liquid-glass-dark fixed bottom-[76px] left-4 right-4 z-30 mx-auto flex min-h-[56px] max-w-2xl items-center justify-between rounded-2xl px-5 text-cream shadow-float ring-1 ring-lime/25"
        >
          <span className="inline-flex items-center gap-2 text-sm font-bold">
            <ShoppingBag className="h-4 w-4 text-lime" /> {cartCount} item{cartCount === 1 ? '' : 's'} in cart
          </span>
          <span className="inline-flex items-center gap-1.5 text-sm font-extrabold text-lime">
            View Cart · <CountUpPrice value={totalInr()} /> <ArrowUpRight className="h-4 w-4" />
          </span>
        </motion.button>
      )}

      {activeStudio && (
        <FoodStudioModal
          menuItem={activeStudio.item}
          allMenuItems={items}
          initialExperienceId={activeStudio.expId}
          onClose={() => setActiveStudio(null)}
        />
      )}
    </div>
  );
}

function DishCard({
  dish,
  isFav,
  expCount,
  isProvisional,
  onToggleFav,
  onOpenDish,
  onOpenStudio,
  onAdd,
}: {
  dish: MenuItem;
  isFav: boolean;
  expCount: number;
  isProvisional: boolean;
  onToggleFav: () => void;
  onOpenDish: () => void;
  onOpenStudio: () => void;
  onAdd: (imgEl: HTMLImageElement | null) => void;
}) {
  const imgRef = useRef<HTMLImageElement | null>(null);
  const [imgLoaded, setImgLoaded] = useState(false);

  return (
    <motion.article
      layout
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className={`group flex flex-col overflow-hidden rounded-card bg-white shadow-soft ring-1 ring-forest/10 transition hover:shadow-md hover:ring-forest/25 ${
        !dish.available ? 'opacity-65' : ''
      }`}
    >
      <div className="relative h-40 w-full overflow-hidden bg-creamDeep">
        {!imgLoaded && <div className="skeleton-shimmer absolute inset-0" />}
        <button
          type="button"
          onClick={onOpenDish}
          className="block h-full w-full text-left"
          aria-label={`View details for ${dish.name}`}
        >
          <img
            ref={imgRef}
            src={dish.imageUrl}
            alt={`${dish.name} prepared fresh at Swaminarayan University Smart Canteen`}
            loading="lazy"
            onLoad={() => setImgLoaded(true)}
            className={`h-full w-full object-cover transition duration-500 group-hover:scale-105 ${
              imgLoaded ? 'opacity-100' : 'opacity-0'
            }`}
          />
        </button>

        <button
          type="button"
          onClick={onToggleFav}
          aria-label={isFav ? `Remove ${dish.name} from favourites` : `Save ${dish.name} to favourites`}
          className="absolute right-2.5 top-2.5 flex h-10 w-10 items-center justify-center rounded-full bg-white/95 shadow-sm transition active:scale-90"
        >
          <motion.span
            key={String(isFav)}
            initial={{ scale: 0.65 }}
            animate={{ scale: 1 }}
            transition={{ type: 'spring', stiffness: 460, damping: 18 }}
          >
            <Heart className={`h-4 w-4 ${isFav ? 'fill-orange text-orange' : 'text-forest/65'}`} />
          </motion.span>
        </button>

        <button
          type="button"
          onClick={onOpenStudio}
          className="absolute bottom-2.5 left-2.5 inline-flex items-center gap-1 rounded-full bg-forest/90 px-2.5 py-1 text-[10px] font-bold text-lime backdrop-blur-sm transition active:scale-95"
        >
          <Sparkles className="h-3 w-3" />
          {expCount > 1 ? `${expCount} Variants` : 'Build'}
        </button>
      </div>

      <div className="flex flex-1 flex-col p-4">
        <button type="button" onClick={onOpenDish} className="text-left">
          <div className="flex items-start justify-between gap-2">
            <div>
              <span className="text-[10px] font-bold uppercase tracking-wider text-brandGreen">
                {dish.category}
              </span>
              <h3 className="font-heading text-base font-bold leading-snug text-forest">
                {dish.name}
              </h3>
            </div>
            <span className="shrink-0 rounded-xl bg-creamDeep px-2.5 py-1 text-sm font-extrabold text-forest tabular-nums">
              ₹{dish.priceInr}
              {isProvisional && <span className="text-orange">*</span>}
            </span>
          </div>
          <p className="mt-1 line-clamp-2 text-xs leading-relaxed text-ink/70">{dish.description}</p>
        </button>

        <div className="mt-auto flex items-center justify-between gap-2 pt-3">
          <div className="flex flex-wrap items-center gap-1.5 text-[11px] font-semibold text-ink/60">
            <span className="inline-flex items-center gap-1">
              <Clock className="h-3.5 w-3.5" /> {dish.prepMinutes}m
            </span>
            {dish.jainAvailable && (
              <span className="rounded bg-sage px-1.5 py-0.5 text-[10px] font-bold text-forest">
                Jain
              </span>
            )}
            {dish.servingUnit && (
              <span className="rounded bg-creamDeep px-1.5 py-0.5 text-[10px] font-semibold text-ink/70">
                {dish.servingUnit}
              </span>
            )}
          </div>

          <motion.button
            type="button"
            whileTap={{ scale: 0.92 }}
            disabled={!dish.available}
            onClick={() => onAdd(imgRef.current)}
            className="min-h-[42px] shrink-0 rounded-xl bg-forest px-4 text-xs font-bold text-lime shadow-sm transition hover:bg-forestSoft disabled:bg-forest/25 disabled:text-white"
          >
            {dish.available ? 'Add +' : 'Sold Out'}
          </motion.button>
        </div>
      </div>
    </motion.article>
  );
}
