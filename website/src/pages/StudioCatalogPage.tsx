import { useMemo, useState } from 'react';
import { motion } from 'framer-motion';
import { Search, Sparkles, CheckCircle2, FileJson, Layers, AlertTriangle, Play } from 'lucide-react';
import type { MenuItem } from '../types/canteen';
import { CATEGORY_TEMPLATES, FOOD_EXPERIENCES } from '../studio/foodRegistry';
import type { FoodExperienceConfig, FoodTemplateId } from '../studio/types';

interface Props {
  allMenuItems: MenuItem[];
  onOpenStudio: (menuItem: MenuItem, expId: string) => void;
}

export function StudioCatalogPage({ allMenuItems, onOpenStudio }: Props) {
  const [templateFilter, setTemplateFilter] = useState<'all' | FoodTemplateId>('all');
  const [query, setQuery] = useState('');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return FOOD_EXPERIENCES.filter((e) => {
      if (templateFilter !== 'all' && e.templateId !== templateFilter) return false;
      if (q && !e.name.toLowerCase().includes(q) && !e.categoryDisplay.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [templateFilter, query]);

  function openExp(exp: FoodExperienceConfig) {
    const matched = allMenuItems.find((m) => m.id === exp.menuItemId) ?? allMenuItems[0];
    if (matched) onOpenStudio(matched, exp.id);
  }

  return (
    <div className="space-y-4 pb-28">
      {/* Header Summary */}
      <section className="rounded-[28px] bg-forest p-5 text-white shadow-soft">
        <span className="inline-flex items-center gap-1.5 rounded-full bg-orange/20 px-3 py-1 text-[11px] font-bold text-orange">
          <Sparkles className="h-3.5 w-3.5" /> Food Construction Studio & Asset Registry
        </span>
        <h1 className="mt-2 font-heading text-2xl font-bold leading-tight sm:text-3xl">
          84 Individual Experiences.
          <br />
          <span className="font-serif text-3xl font-normal italic text-sage">16 Reusable Templates.</span>
        </h1>
        <p className="mt-1.5 text-xs text-white/80">
          Every dish and variant has its own layer stack, GSAP timeline, and lazy-loaded{' '}
          <code className="rounded bg-white/10 px-1 font-mono text-[10px]">config.json</code> manifest.
        </p>

        {/* Honest Production Readiness Stats */}
        <div className="mt-4 grid grid-cols-2 gap-2 sm:grid-cols-4">
          {[
            ['84 / 84', 'Dish configs'],
            ['16 / 16', 'Animation engines'],
            ['84 / 84', 'JSON manifests'],
            ['Draft', 'Recipe sign-off'],
          ].map(([value, label]) => (
            <div key={label} className="rounded-2xl bg-white/10 p-3">
              <p className="font-heading text-lg font-bold text-sage">{value}</p>
              <p className="text-[10px] font-semibold text-white/75">{label}</p>
            </div>
          ))}
        </div>

        <div className="mt-3 flex items-start gap-2 rounded-2xl border border-orange/35 bg-orange/15 p-3 text-[11px] leading-relaxed text-white/90">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-orange" />
          <span>
            <strong>Asset honesty note:</strong> <code>smart-canteen-food-assets-updated.zip</code> was not attached
            in this workspace, so all 84 previews use bespoke interactive vector artwork and local bundled food photos
            as fallbacks. Replace individual <code>.webp</code> / <code>.glb</code> files inside{' '}
            <code>public/assets/food/&lt;category&gt;/&lt;variant&gt;/</code> once approved photographs are supplied.
          </span>
        </div>
      </section>

      {/* Search */}
      <div className="relative">
        <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-forest/45" />
        <input
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search all 84 experiences (e.g. Veg Cheese Maggi, Dahi Puri, 3-in-1)..."
          className="min-h-[48px] w-full rounded-2xl border border-forest/15 bg-white pl-10 pr-3 text-sm outline-none focus:border-forest"
        />
      </div>

      {/* 16 Category Template Filter Pills */}
      <div className="no-scrollbar flex gap-1.5 overflow-x-auto pb-1">
        <button
          type="button"
          onClick={() => setTemplateFilter('all')}
          className={`min-h-[40px] shrink-0 rounded-full px-3.5 text-xs font-bold transition ${
            templateFilter === 'all' ? 'bg-forest text-white' : 'bg-white text-forest ring-1 ring-forest/10'
          }`}
        >
          All (84)
        </button>
        {CATEGORY_TEMPLATES.map((tpl) => (
          <button
            key={tpl.id}
            type="button"
            onClick={() => setTemplateFilter(tpl.id)}
            className={`min-h-[40px] shrink-0 rounded-full px-3.5 text-xs font-bold transition ${
              templateFilter === tpl.id ? 'bg-orange text-white' : 'bg-white text-forest ring-1 ring-forest/10'
            }`}
          >
            {tpl.label} ({tpl.count})
          </button>
        ))}
      </div>

      {/* Phase Overview Chips when viewing All */}
      {templateFilter === 'all' && !query && (
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
          {[
            ['Phase 1', 'Layered', 'Vadapav, Dabeli, Samosa Pav, Burger, Sandwich, Maska Bun'],
            ['Phase 2', 'Mixed', 'Maggi, Chinese, Pulav, Chaat'],
            ['Phase 3', 'Stuffed & Fried', 'Paratha, Puff, Momos, Fries, Breakfast'],
            ['Phase 4', 'Liquid', 'Tea & Coffee'],
          ].map(([phase, title, desc]) => (
            <div key={phase} className="rounded-2xl bg-creamDeep p-3">
              <p className="text-[10px] font-bold uppercase tracking-wider text-orange">{phase}</p>
              <p className="text-xs font-bold text-forest">{title}</p>
              <p className="mt-0.5 text-[10px] leading-snug text-forest/70">{desc}</p>
            </div>
          ))}
        </div>
      )}

      {/* Experience Matrix Grid */}
      <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
        {filtered.map((exp) => (
          <motion.article
            key={exp.id}
            layout
            className="flex flex-col justify-between rounded-[22px] bg-white p-3.5 shadow-soft ring-1 ring-forest/10"
          >
            <div>
              <div className="flex items-start justify-between gap-2">
                <div>
                  <span className="text-[10px] font-bold uppercase tracking-wider text-orange">
                    {exp.categoryDisplay}
                  </span>
                  <h3 className="font-heading text-base font-bold leading-snug text-forest">
                    {exp.name}
                  </h3>
                </div>
                <span className="shrink-0 rounded-xl bg-creamDeep px-2.5 py-1 text-xs font-extrabold text-forest">
                  ₹{exp.priceInr}
                </span>
              </div>

              <div className="mt-2 flex flex-wrap gap-1">
                {exp.layers.map((layer) => (
                  <span
                    key={layer.id}
                    className="inline-flex items-center gap-1 rounded-full bg-cream px-2 py-0.5 text-[10px] font-semibold text-forest/80 ring-1 ring-forest/10"
                  >
                    <span className="h-2 w-2 rounded-full" style={{ backgroundColor: layer.color }} />
                    {layer.label}
                  </span>
                ))}
              </div>
            </div>

            <div className="mt-3 flex items-center justify-between gap-2 border-t border-forest/10 pt-2.5">
              <div className="flex flex-wrap items-center gap-1.5 text-[10px] font-semibold">
                <span className="inline-flex items-center gap-0.5 rounded bg-brandGreen/10 px-1.5 py-0.5 text-brandGreen">
                  <CheckCircle2 className="h-3 w-3" /> Vector
                </span>
                <span className="inline-flex items-center gap-0.5 rounded bg-creamDeep px-1.5 py-0.5 text-forest">
                  <FileJson className="h-3 w-3 text-orange" /> JSON
                </span>
                <span className="inline-flex items-center gap-0.5 rounded bg-orange/10 px-1.5 py-0.5 text-orange">
                  <Layers className="h-3 w-3" /> {exp.layers.length}
                </span>
              </div>
              <button
                type="button"
                onClick={() => openExp(exp)}
                className="inline-flex min-h-[38px] items-center gap-1 rounded-xl bg-forest px-3 text-xs font-bold text-white transition active:scale-95"
              >
                <Play className="h-3 w-3 fill-sage text-sage" /> Preview
              </button>
            </div>
          </motion.article>
        ))}
      </div>
    </div>
  );
}
