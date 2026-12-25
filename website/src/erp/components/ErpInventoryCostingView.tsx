import { useState } from 'react';
import { AlertTriangle, Trash2, Search } from 'lucide-react';
import { useErpStore } from '../erpStore';
import { formatInr } from '../gstEngine';

export function ErpInventoryCostingView() {
  const { dishCostings, materials, suppliers, wastage, recordWastage } = useErpStore();
  const [sub, setSub] = useState<'costing' | 'inventory' | 'suppliers' | 'wastage'>('costing');
  const [q, setQ] = useState('');
  const [wMat, setWMat] = useState(materials[0]?.id ?? 'mat_pav');
  const [wQty, setWQty] = useState('1');
  const [wReason, setWReason] = useState('');

  const filteredCosting = dishCostings.filter(
    (d) => !q.trim() || d.dishName.toLowerCase().includes(q.toLowerCase()) || d.category.toLowerCase().includes(q.toLowerCase())
  );
  const featured = filteredCosting.find((d) => d.experienceId === 'burger__aloo-tikki') ?? filteredCosting[0];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap gap-1.5">
        {(
          [
            ['costing', `Dish Costing (${dishCostings.length})`],
            ['inventory', `Raw Materials (${materials.length})`],
            ['suppliers', `Suppliers (${suppliers.length})`],
            ['wastage', `Wastage (${wastage.length})`],
          ] as const
        ).map(([id, label]) => (
          <button
            key={id}
            type="button"
            onClick={() => setSub(id)}
            className={`min-h-[38px] rounded-full px-3.5 text-xs font-bold ${
              sub === id ? 'bg-forest text-white' : 'bg-white text-forest ring-1 ring-forest/10'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {sub === 'costing' && (
        <div className="space-y-3">
          {featured && (() => {
            const ingCost = featured.ingredients.reduce((s, i) => s + i.costPaise, 0);
            const totalCost = ingCost + featured.packagingPaise + featured.overheadPaise;
            const contrib = featured.sellingPricePaise - totalCost;
            const costPct = (totalCost / featured.sellingPricePaise) * 100;
            const contribPct = 100 - costPct;
            return (
              <section className="rounded-2xl bg-forest p-4 text-white shadow-soft text-xs">
                <p className="text-[10px] font-bold uppercase tracking-wider text-orange">Illustrative Recipe Costing Card</p>
                <div className="mt-1 flex items-center justify-between">
                  <h3 className="font-heading text-lg font-bold">{featured.dishName}</h3>
                  <span className="font-heading text-lg font-bold text-sage">{formatInr(featured.sellingPricePaise, 0)}</span>
                </div>
                <div className="mt-3 grid grid-cols-2 gap-1.5 sm:grid-cols-4">
                  {featured.ingredients.map((i) => (
                    <div key={i.ingredient} className="rounded-xl bg-white/10 px-2.5 py-2">
                      <p className="text-[10px] text-white/70">{i.ingredient}</p>
                      <p className="font-bold tabular-nums">{formatInr(i.costPaise, 0)}</p>
                    </div>
                  ))}
                  <div className="rounded-xl bg-white/10 px-2.5 py-2">
                    <p className="text-[10px] text-white/70">Packaging</p>
                    <p className="font-bold tabular-nums">{formatInr(featured.packagingPaise, 0)}</p>
                  </div>
                  <div className="rounded-xl bg-white/10 px-2.5 py-2">
                    <p className="text-[10px] text-white/70">Prep overhead</p>
                    <p className="font-bold tabular-nums">{formatInr(featured.overheadPaise, 0)}</p>
                  </div>
                </div>
                <div className="mt-3 flex h-3 overflow-hidden rounded-full bg-white/15">
                  <div className="bg-orange" style={{ width: `${costPct}%` }} />
                  <div className="bg-brandGreen" style={{ width: `${contribPct}%` }} />
                </div>
                <div className="mt-2 flex flex-wrap justify-between gap-2 font-bold">
                  <span>Est. Cost: {formatInr(totalCost, 0)} ({costPct.toFixed(1)}%)</span>
                  <span className="text-sage">Contribution before tax: {formatInr(contrib, 0)} ({contribPct.toFixed(1)}%)</span>
                </div>
              </section>
            );
          })()}

          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-forest/45" />
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search costing across all 84 dishes..." className="min-h-[42px] w-full rounded-xl border border-forest/15 bg-white pl-9 pr-3 text-xs" />
          </div>

          <section className="overflow-x-auto rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
            <table className="w-full min-w-[540px] text-left text-xs">
              <thead className="border-b border-forest/10 text-[10px] uppercase tracking-wider text-forest/55">
                <tr>
                  <th className="py-2">Dish</th>
                  <th>Category</th>
                  <th className="text-right">Selling</th>
                  <th className="text-right">Est. Cost</th>
                  <th className="text-right">Contribution</th>
                  <th className="text-right">Margin %</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-forest/5">
                {filteredCosting.slice(0, 24).map((d) => {
                  const cost = d.ingredients.reduce((s, i) => s + i.costPaise, 0) + d.packagingPaise + d.overheadPaise;
                  const contrib = d.sellingPricePaise - cost;
                  const pct = (contrib / d.sellingPricePaise) * 100;
                  return (
                    <tr key={d.experienceId}>
                      <td className="py-2 font-bold text-forest">{d.dishName}</td>
                      <td className="text-forest/65">{d.category}</td>
                      <td className="text-right tabular-nums">{formatInr(d.sellingPricePaise, 0)}</td>
                      <td className="text-right tabular-nums">{formatInr(cost, 0)}</td>
                      <td className="text-right font-bold tabular-nums text-brandGreen">{formatInr(contrib, 0)}</td>
                      <td className={`text-right font-bold tabular-nums ${pct < 35 ? 'text-orange' : 'text-brandGreen'}`}>{pct.toFixed(1)}%</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </section>
        </div>
      )}

      {sub === 'inventory' && (
        <section className="overflow-x-auto rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
          <table className="w-full min-w-[560px] text-left text-xs">
            <thead className="border-b border-forest/10 text-[10px] uppercase tracking-wider text-forest/55">
              <tr>
                <th className="py-2">Raw Material</th>
                <th className="text-right">Stock</th>
                <th className="text-right">Threshold</th>
                <th className="text-right">Unit Cost</th>
                <th>Expiry</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-forest/5">
              {materials.map((m) => {
                const isLow = m.currentStock <= m.lowStockThreshold;
                return (
                  <tr key={m.id}>
                    <td className="py-2.5 font-bold text-forest">{m.name}</td>
                    <td className="text-right font-semibold tabular-nums">{m.currentStock} {m.unit}</td>
                    <td className="text-right tabular-nums text-forest/60">{m.lowStockThreshold} {m.unit}</td>
                    <td className="text-right tabular-nums">{formatInr(m.unitCostPaise, 0)}</td>
                    <td className="font-mono text-[11px]">{m.expiryDate}</td>
                    <td>
                      {isLow ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-orange/15 px-2 py-0.5 text-[10px] font-bold text-orange">
                          <AlertTriangle className="h-3 w-3" /> Low
                        </span>
                      ) : (
                        <span className="rounded-full bg-brandGreen/12 px-2 py-0.5 text-[10px] font-bold text-brandGreen">OK</span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </section>
      )}

      {sub === 'suppliers' && (
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 text-xs">
          {suppliers.map((s) => (
            <div key={s.id} className="rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
              <div className="flex items-start justify-between">
                <div>
                  <h3 className="font-heading text-sm font-bold text-forest">{s.name}</h3>
                  <p className="text-[11px] text-forest/60">{s.category} · {s.contact}</p>
                </div>
                <span className="rounded-xl bg-creamDeep px-2.5 py-1 text-[11px] font-bold text-forest">
                  {formatInr(s.balancePayablePaise, 0)}
                </span>
              </div>
              <p className="mt-2 font-mono text-[10px] text-forest/55">GSTIN: {s.gstin}</p>
            </div>
          ))}
        </div>
      )}

      {sub === 'wastage' && (
        <div className="space-y-3 text-xs">
          <section className="rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
            <h3 className="mb-2 font-heading text-sm font-bold text-forest">Log Food / Ingredient Wastage</h3>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-4">
              <select value={wMat} onChange={(e) => setWMat(e.target.value)} className="min-h-[40px] rounded-xl border border-forest/15 bg-white px-2">
                {materials.map((m) => <option key={m.id} value={m.id}>{m.name} ({m.unit})</option>)}
              </select>
              <input type="number" step="0.1" value={wQty} onChange={(e) => setWQty(e.target.value)} placeholder="Qty" className="min-h-[40px] rounded-xl border border-forest/15 px-3" />
              <input value={wReason} onChange={(e) => setWReason(e.target.value)} placeholder="Reason (e.g. Spoilage)" className="min-h-[40px] rounded-xl border border-forest/15 px-3" />
              <button
                type="button"
                onClick={() => {
                  const qty = Number(wQty);
                  if (qty > 0) {
                    recordWastage({ materialId: wMat, qty, reason: wReason });
                    setWReason('');
                  }
                }}
                className="inline-flex min-h-[40px] items-center justify-center gap-1.5 rounded-xl bg-orange font-bold text-white"
              >
                <Trash2 className="h-3.5 w-3.5" /> Record Wastage
              </button>
            </div>
          </section>
          <section className="space-y-2 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
            {wastage.map((w) => (
              <div key={w.id} className="flex items-center justify-between rounded-xl bg-cream px-3 py-2">
                <div>
                  <p className="font-bold text-forest">{w.materialName} · {w.qty} {w.unit}</p>
                  <p className="text-[10px] text-forest/65">{w.date} · {w.reason}</p>
                </div>
                <span className="font-bold tabular-nums text-orange">{formatInr(w.costPaise)}</span>
              </div>
            ))}
          </section>
        </div>
      )}
    </div>
  );
}
