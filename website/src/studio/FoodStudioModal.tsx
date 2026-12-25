import { useEffect, useState } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { X, Plus, Minus, Check, Clock, ShieldAlert, FileJson } from 'lucide-react';
import type { MenuItem } from '../types/canteen';
import { useCartStore } from '../stores/cartStore';
import {
  findExperienceByIdOrMenuItem,
  getExperienceSiblings,
} from './foodRegistry';
import { loadFoodExperienceConfig } from './assetLoader';
import type { FoodExperienceConfig } from './types';
import { FoodConstructionStage } from './FoodConstructionStage';

interface Props {
  menuItem: MenuItem;
  allMenuItems: MenuItem[];
  initialExperienceId?: string;
  onClose: () => void;
}

export function FoodStudioModal({ menuItem, allMenuItems, initialExperienceId, onClose }: Props) {
  const addItem = useCartStore((s) => s.addItem);

  const initialExp =
    (initialExperienceId ? findExperienceByIdOrMenuItem(initialExperienceId) : undefined) ??
    findExperienceByIdOrMenuItem(menuItem.id) ??
    findExperienceByIdOrMenuItem('maggi__veg-cheese')!;

  const [activeExp, setActiveExp] = useState<FoodExperienceConfig>(initialExp);
  const [manifestSource, setManifestSource] = useState<'remote_manifest' | 'local_fallback' | 'loading'>('loading');
  const [addCheese, setAddCheese] = useState(false);
  const [extraChutney, setExtraChutney] = useState(false);
  const [jainPrep, setJainPrep] = useState(false);
  const [spiceLevel, setSpiceLevel] = useState<'Mild' | 'Medium' | 'Spicy'>('Medium');
  const [quantity, setQuantity] = useState(1);
  const [justAdded, setJustAdded] = useState(false);

  const siblings = getExperienceSiblings(activeExp);

  // Lazy-load the selected dish's config.json on demand
  useEffect(() => {
    let alive = true;
    setManifestSource('loading');
    void loadFoodExperienceConfig(activeExp.id).then(({ config, source }) => {
      if (!alive) return;
      setActiveExp(config);
      setManifestSource(source);
    });
    return () => {
      alive = false;
    };
  }, [activeExp.id]);

  // Match authoritative MenuItem for cart operations when switching sibling dishes in category
  const activeMenuItem: MenuItem =
    allMenuItems.find((m) => m.id === activeExp.menuItemId) ?? menuItem;

  const isMultiVariantSameDish =
    activeExp.templateId === 'vadapav' ||
    activeExp.templateId === 'dabeli' ||
    activeExp.templateId === 'samosa-pav';

  const unitInr =
    activeMenuItem.priceInr +
    (isMultiVariantSameDish ? activeExp.variantDeltaInr : 0) +
    (addCheese ? 20 : 0) +
    (extraChutney ? 10 : 0);
  const totalInr = unitInr * quantity;

  function handleAddToCart() {
    addItem({
      item: activeMenuItem,
      variantLabel: activeExp.variantLabel,
      variantDeltaInr: isMultiVariantSameDish ? activeExp.variantDeltaInr : 0,
      addCheese,
      jainPrep,
      extraChutney,
      spiceLevel,
      quantity,
    });
    setJustAdded(true);
    setTimeout(() => {
      onClose();
    }, 320);
  }

  return (
    <AnimatePresence>
      <div className="fixed inset-0 z-50 flex items-end justify-center bg-forest/65 backdrop-blur-sm sm:items-center sm:p-4">
        <motion.div
          initial={{ y: 40, opacity: 0 }}
          animate={{ y: 0, opacity: 1 }}
          exit={{ y: 40, opacity: 0 }}
          transition={{ type: 'spring', stiffness: 320, damping: 28 }}
          className="max-h-[94vh] w-full max-w-lg overflow-y-auto rounded-t-[28px] bg-cream p-5 shadow-2xl sm:rounded-[28px]"
        >
          {/* Header */}
          <div className="mb-3 flex items-start justify-between gap-3">
            <div>
              <p className="text-[10px] font-bold uppercase tracking-[0.16em] text-orange">
                Smart Canteen / Food Studio · {activeExp.categoryDisplay}
              </p>
              <h2 className="font-heading text-2xl font-bold leading-tight text-forest">
                {activeExp.name}
              </h2>
              <div className="mt-1 flex flex-wrap items-center gap-2 text-[11px] font-semibold text-forest/65">
                <span className="inline-flex items-center gap-1">
                  <Clock className="h-3.5 w-3.5" /> {activeMenuItem.prepMinutes}m prep
                </span>
                <span>·</span>
                <span className="inline-flex items-center gap-1 rounded bg-creamDeep px-1.5 py-0.5 text-[10px] font-bold text-forest">
                  <FileJson className="h-3 w-3 text-orange" />
                  {manifestSource === 'remote_manifest'
                    ? 'config.json loaded'
                    : manifestSource === 'loading'
                      ? 'loading manifest…'
                      : 'local registry fallback'}
                </span>
                <span className="inline-flex items-center gap-1 rounded bg-orange/15 px-1.5 py-0.5 text-[10px] font-bold text-orange">
                  <ShieldAlert className="h-3 w-3" /> Recipe Draft
                </span>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label="Close Food Studio"
              className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-white text-forest shadow-sm ring-1 ring-forest/10"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          {/* Interactive Real-Time Layered Food Construction Stage */}
          <FoodConstructionStage config={activeExp} />

          {/* Description */}
          <p className="mt-3 text-xs leading-relaxed text-forest/75">
            {activeMenuItem.description}
          </p>

          {/* Individual Variant / Sibling Switcher */}
          {siblings.length > 1 && (
            <div className="mt-4">
              <p className="mb-2 text-xs font-bold uppercase tracking-wider text-forest/65">
                {isMultiVariantSameDish
                  ? `Select ${activeExp.categoryDisplay} variant`
                  : `Compare ${activeExp.categoryDisplay} experiences (${siblings.length})`}
              </p>
              <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1">
                {siblings.map((sib) => {
                  const selected = sib.id === activeExp.id;
                  return (
                    <button
                      key={sib.id}
                      type="button"
                      onClick={() => {
                        setActiveExp(sib);
                        setAddCheese(false);
                      }}
                      className={`min-h-[42px] shrink-0 rounded-xl px-3.5 text-xs font-bold transition active:scale-95 ${
                        selected
                          ? 'bg-forest text-white shadow-sm'
                          : 'bg-white text-forest ring-1 ring-forest/15 hover:bg-creamDeep'
                      }`}
                    >
                      {isMultiVariantSameDish ? sib.variantLabel : sib.name}
                      <span className={`ml-1.5 ${selected ? 'text-sage' : 'text-orange'}`}>
                        ₹{sib.priceInr}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          {/* Optional Add-ons & Prep Preferences */}
          <div className="mt-4 space-y-2">
            <p className="text-xs font-bold uppercase tracking-wider text-forest/65">
              Customize preparation
            </p>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
              {!activeExp.visualFlags.cheese && (
                <button
                  type="button"
                  onClick={() => setAddCheese((v) => !v)}
                  className={`flex min-h-[44px] items-center justify-between rounded-xl px-3.5 text-xs font-bold transition ${
                    addCheese ? 'bg-forest text-white' : 'bg-white text-forest ring-1 ring-forest/15'
                  }`}
                >
                  <span>Extra Cheese</span>
                  <span className={addCheese ? 'text-sage' : 'text-orange'}>+₹20</span>
                </button>
              )}
              <button
                type="button"
                onClick={() => setExtraChutney((v) => !v)}
                className={`flex min-h-[44px] items-center justify-between rounded-xl px-3.5 text-xs font-bold transition ${
                  extraChutney ? 'bg-forest text-white' : 'bg-white text-forest ring-1 ring-forest/15'
                }`}
              >
                <span>Extra Chutney</span>
                <span className={extraChutney ? 'text-sage' : 'text-orange'}>+₹10</span>
              </button>
              {activeMenuItem.jainAvailable && (
                <button
                  type="button"
                  onClick={() => setJainPrep((v) => !v)}
                  className={`flex min-h-[44px] items-center justify-between rounded-xl px-3.5 text-xs font-bold transition ${
                    jainPrep ? 'bg-brandGreen text-white' : 'bg-white text-forest ring-1 ring-forest/15'
                  }`}
                >
                  <span>Jain Prep</span>
                  <span>{jainPrep ? 'Selected' : 'No onion/garlic'}</span>
                </button>
              )}
            </div>

            {/* Spice Selector */}
            <div className="grid grid-cols-3 gap-2 pt-1">
              {(['Mild', 'Medium', 'Spicy'] as const).map((lvl) => (
                <button
                  key={lvl}
                  type="button"
                  onClick={() => setSpiceLevel(lvl)}
                  className={`min-h-[40px] rounded-xl text-xs font-bold transition ${
                    spiceLevel === lvl
                      ? 'bg-orange text-white'
                      : 'bg-white text-forest ring-1 ring-forest/15'
                  }`}
                >
                  {lvl}
                </button>
              ))}
            </div>
          </div>

          {/* Sticky Bottom Quantity & Instant Add-to-Cart */}
          <div className="mt-5 flex items-center gap-3">
            <div className="flex items-center rounded-xl bg-white p-1 ring-1 ring-forest/15">
              <button
                type="button"
                aria-label="Decrease quantity"
                onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                className="flex h-10 w-10 items-center justify-center rounded-lg text-forest active:bg-creamDeep"
              >
                <Minus className="h-4 w-4" />
              </button>
              <span className="w-8 text-center text-sm font-extrabold tabular-nums text-forest">
                {quantity}
              </span>
              <button
                type="button"
                aria-label="Increase quantity"
                onClick={() => setQuantity((q) => Math.min(20, q + 1))}
                className="flex h-10 w-10 items-center justify-center rounded-lg text-forest active:bg-creamDeep"
              >
                <Plus className="h-4 w-4" />
              </button>
            </div>
            <motion.button
              type="button"
              whileTap={{ scale: 0.97 }}
              disabled={!activeMenuItem.available}
              onClick={handleAddToCart}
              className="flex min-h-[50px] flex-1 items-center justify-center gap-2 rounded-2xl bg-forest px-4 text-sm font-bold text-white shadow-soft transition disabled:bg-forest/30"
            >
              {justAdded ? (
                <>
                  <Check className="h-4 w-4 text-sage" /> Added to cart!
                </>
              ) : (
                <>
                  Add {activeExp.name} ·{' '}
                  <motion.span key={totalInr} initial={{ y: -6, opacity: 0 }} animate={{ y: 0, opacity: 1 }} className="tabular-nums text-sage">
                    ₹{totalInr}
                  </motion.span>
                </>
              )}
            </motion.button>
          </div>
          <p className="mt-2 text-center text-[10px] text-forest/55">
            Manifest path: <code className="font-mono">{activeExp.assets.configJson}</code>
          </p>
        </motion.div>
      </div>
    </AnimatePresence>
  );
}
