import { useState } from 'react';
import { motion } from 'framer-motion';
import { Sparkles, ArrowRight, ShoppingBag } from 'lucide-react';
import type { MenuItem } from '../types/canteen';
import { useCartStore } from '../stores/cartStore';
import { FOOD_EXPERIENCES } from './foodRegistry';
import { FoodConstructionStage } from './FoodConstructionStage';
import type { FoodTemplateId } from './types';

interface Props {
  allMenuItems: MenuItem[];
  onOpenStudio: (menuItem: MenuItem, expId: string) => void;
  onOpenCatalog: () => void;
}

const SHOWCASE_GROUPS: Array<{ id: FoodTemplateId; label: string }> = [
  { id: 'maggi', label: 'Maggi (6)' },
  { id: 'vadapav', label: 'Vadapav (4)' },
  { id: 'burger', label: 'Burgers (4)' },
  { id: 'sandwich', label: 'Sandwiches (18)' },
  { id: 'fries', label: 'Fries (4)' },
];

export function FoodStudioShowcase({ allMenuItems, onOpenStudio, onOpenCatalog }: Props) {
  const [group, setGroup] = useState<FoodTemplateId>('maggi');
  const [selectedId, setSelectedId] = useState<string>('maggi__veg-cheese');
  const addItem = useCartStore((s) => s.addItem);

  const groupItems = FOOD_EXPERIENCES.filter((e) => e.templateId === group);
  const activeExp = groupItems.find((e) => e.id === selectedId) ?? groupItems[0];
  const matchedMenu = allMenuItems.find((m) => m.id === activeExp.menuItemId);

  return (
    <section className="overflow-hidden rounded-[28px] bg-white p-4 shadow-soft ring-1 ring-forest/10 sm:p-5">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <span className="inline-flex items-center gap-1 rounded-full bg-creamDeep px-2.5 py-1 text-[10px] font-bold uppercase tracking-wider text-orange">
            <Sparkles className="h-3 w-3" /> Interactive Food Studio · 84 Experiences
          </span>
          <h2 className="mt-1.5 font-heading text-xl font-bold tracking-tight text-forest sm:text-2xl">
            See your food. <span className="font-serif text-2xl font-normal italic text-orange sm:text-3xl">Watch it assemble.</span>
          </h2>
        </div>
        <button
          type="button"
          onClick={onOpenCatalog}
          className="inline-flex min-h-[38px] items-center gap-1 rounded-full bg-forest px-3.5 text-[11px] font-bold text-white transition active:scale-95"
        >
          All 84 <ArrowRight className="h-3.5 w-3.5" />
        </button>
      </div>

      {/* Category Switcher */}
      <div className="no-scrollbar mt-3 flex gap-1.5 overflow-x-auto pb-1">
        {SHOWCASE_GROUPS.map((g) => (
          <button
            key={g.id}
            type="button"
            onClick={() => {
              setGroup(g.id);
              const first = FOOD_EXPERIENCES.find((e) => e.templateId === g.id);
              if (first) setSelectedId(first.id);
            }}
            className={`min-h-[36px] shrink-0 rounded-full px-3 text-xs font-bold transition ${
              group === g.id ? 'bg-orange text-white' : 'bg-cream text-forest ring-1 ring-forest/10'
            }`}
          >
            {g.label}
          </button>
        ))}
      </div>

      {/* Real-time Interactive Stage */}
      <div className="mt-3">
        <FoodConstructionStage config={activeExp} compact />
      </div>

      {/* Individual Variant Selector */}
      <div className="no-scrollbar mt-3 flex gap-1.5 overflow-x-auto pb-1">
        {groupItems.slice(0, 8).map((exp) => {
          const isActive = exp.id === activeExp.id;
          return (
            <button
              key={exp.id}
              type="button"
              onClick={() => setSelectedId(exp.id)}
              className={`min-h-[40px] shrink-0 rounded-xl px-3 text-xs font-bold transition active:scale-95 ${
                isActive
                  ? 'bg-forest text-white shadow-sm'
                  : 'bg-cream text-forest ring-1 ring-forest/10 hover:bg-creamDeep'
              }`}
            >
              {group === 'vadapav' ? exp.variantLabel : exp.name.replace(/ Maggi| Burger| Sandwich| Fries/g, '')}
              <span className={`ml-1.5 ${isActive ? 'text-sage' : 'text-orange'}`}>₹{exp.priceInr}</span>
            </button>
          );
        })}
      </div>

      {/* Action Footer */}
      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-forest/10 pt-3">
        <div>
          <p className="text-sm font-bold text-forest">{activeExp.name}</p>
          <p className="text-[11px] text-forest/60">
            ₹{activeExp.priceInr} · {activeExp.layers.length} distinct layers
          </p>
        </div>
        <div className="flex gap-2">
          {matchedMenu && (
            <button
              type="button"
              onClick={() => onOpenStudio(matchedMenu, activeExp.id)}
              className="min-h-[42px] rounded-xl border border-forest/15 px-3.5 text-xs font-bold text-forest transition active:scale-95"
            >
              Full Studio
            </button>
          )}
          {matchedMenu && (
            <motion.button
              type="button"
              whileTap={{ scale: 0.96 }}
              onClick={() =>
                addItem({
                  item: matchedMenu,
                  variantLabel: activeExp.variantLabel,
                  variantDeltaInr:
                    activeExp.templateId === 'vadapav' ? activeExp.variantDeltaInr : 0,
                  addCheese: false,
                  jainPrep: false,
                  extraChutney: false,
                  spiceLevel: 'Medium',
                  quantity: 1,
                })
              }
              className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl bg-forest px-4 text-xs font-bold text-white shadow-sm"
            >
              <ShoppingBag className="h-3.5 w-3.5 text-sage" /> Add · ₹{activeExp.priceInr}
            </motion.button>
          )}
        </div>
      </div>
    </section>
  );
}
