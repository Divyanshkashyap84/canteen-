import { useState } from 'react';
import { Printer, Plus, Minus, RotateCcw, CheckCircle2, X, Search } from 'lucide-react';
import { FOOD_EXPERIENCES } from '../../studio/foodRegistry';
import { useErpStore } from '../erpStore';
import { formatInr } from '../gstEngine';
import type { PaymentSplitMode, PosInvoice, SupplyScope } from '../types';

export function ErpPosView() {
  const { invoices, gstConfig, dailyClosings, createPosInvoice, reprintInvoice, issueCreditNote, closeCashierDay } = useErpStore();
  const [search, setSearch] = useState('');
  const [customerName, setCustomerName] = useState('Walk-in Counter');
  const [supplyScope, setSupplyScope] = useState<SupplyScope>('INTRA_STATE');
  const [paymentMode, setPaymentMode] = useState<PaymentSplitMode>('UPI');
  const [discountInr, setDiscountInr] = useState(0);
  const [splitCashInr, setSplitCashInr] = useState(0);
  const [cart, setCart] = useState<Array<{ experienceId: string; dishName: string; category: string; unitPricePaise: number; quantity: number }>>([]);
  const [previewInvoice, setPreviewInvoice] = useState<{ inv: PosInvoice; width: '58mm' | '80mm' } | null>(null);
  const [cashierName, setCashierName] = useState('Main Counter');
  const [countedCashInr, setCountedCashInr] = useState('');

  const filtered = FOOD_EXPERIENCES.filter(
    (e) => !search.trim() || e.name.toLowerCase().includes(search.toLowerCase()) || e.categoryDisplay.toLowerCase().includes(search.toLowerCase())
  ).slice(0, 12);

  function addDish(expId: string) {
    const exp = FOOD_EXPERIENCES.find((e) => e.id === expId);
    if (!exp) return;
    setCart((prev) => {
      const existing = prev.find((c) => c.experienceId === exp.id);
      if (existing) {
        return prev.map((c) => (c.experienceId === exp.id ? { ...c, quantity: c.quantity + 1 } : c));
      }
      return [...prev, { experienceId: exp.id, dishName: exp.name, category: exp.categoryDisplay, unitPricePaise: exp.priceInr * 100, quantity: 1 }];
    });
  }

  function updateQty(expId: string, delta: number) {
    setCart((prev) =>
      prev.map((c) => (c.experienceId === expId ? { ...c, quantity: c.quantity + delta } : c)).filter((c) => c.quantity > 0)
    );
  }

  const grossPaise = cart.reduce((s, c) => s + c.unitPricePaise * c.quantity, 0);
  const discountPaise = Math.min(grossPaise, Math.round(Math.max(0, discountInr) * 100));
  const netPaise = Math.max(0, grossPaise - discountPaise);

  function handleIssueBill() {
    if (cart.length === 0) return;
    const inv = createPosInvoice({
      customerName,
      customerType: 'COUNTER',
      channel: 'POS_COUNTER',
      supplyScope,
      discountPaise,
      paymentMode,
      upiPaidPaise: paymentMode === 'UPI' ? netPaise : Math.max(0, netPaise - Math.round(splitCashInr * 100)),
      cashPaidPaise: paymentMode === 'CASH' ? netPaise : Math.round(splitCashInr * 100),
      cart,
    });
    setCart([]);
    setDiscountInr(0);
    setSplitCashInr(0);
    setPreviewInvoice({ inv, width: '80mm' });
  }

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-5">
        {/* Fast Dish Picker */}
        <section className="space-y-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 lg:col-span-3">
          <div className="flex items-center justify-between gap-2">
            <h3 className="font-heading text-sm font-bold text-forest">Quick POS — Pick from 84 Dishes</h3>
            <span className="rounded-full bg-creamDeep px-2.5 py-0.5 text-[10px] font-bold text-forest">
              {gstConfig.registrationType} · {gstConfig.taxMode}
            </span>
          </div>
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-forest/45" />
            <input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search Maggi, Vadapav, Tea, Club Grill..."
              className="min-h-[42px] w-full rounded-xl border border-forest/15 pl-9 pr-3 text-xs outline-none focus:border-forest"
            />
          </div>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
            {filtered.map((exp) => (
              <button
                key={exp.id}
                type="button"
                onClick={() => addDish(exp.id)}
                className="flex min-h-[60px] flex-col justify-between rounded-xl bg-cream p-2.5 text-left ring-1 ring-forest/10 transition hover:bg-creamDeep active:scale-95"
              >
                <span className="line-clamp-1 text-xs font-bold text-forest">{exp.name}</span>
                <div className="flex items-center justify-between">
                  <span className="text-[10px] text-forest/55">{exp.categoryDisplay}</span>
                  <span className="text-xs font-extrabold text-orange">₹{exp.priceInr}</span>
                </div>
              </button>
            ))}
          </div>
        </section>

        {/* Active Bill Composer */}
        <section className="space-y-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 lg:col-span-2">
          <h3 className="font-heading text-sm font-bold text-forest">Active Counter Bill</h3>
          <input
            value={customerName}
            onChange={(e) => setCustomerName(e.target.value)}
            placeholder="Customer / Table name"
            className="min-h-[40px] w-full rounded-xl border border-forest/15 px-3 text-xs"
          />
          {cart.length === 0 ? (
            <p className="rounded-xl bg-cream p-4 text-center text-xs text-forest/60">Tap any dish to add it to this bill.</p>
          ) : (
            <div className="space-y-2">
              {cart.map((c) => (
                <div key={c.experienceId} className="flex items-center justify-between gap-2 rounded-xl bg-cream px-2.5 py-2 text-xs">
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-bold text-forest">{c.dishName}</p>
                    <p className="text-[10px] text-forest/60">{formatInr(c.unitPricePaise)} each</p>
                  </div>
                  <div className="flex items-center gap-1">
                    <button type="button" onClick={() => updateQty(c.experienceId, -1)} className="flex h-7 w-7 items-center justify-center rounded-lg bg-white ring-1 ring-forest/15"><Minus className="h-3 w-3" /></button>
                    <span className="w-5 text-center font-bold tabular-nums">{c.quantity}</span>
                    <button type="button" onClick={() => updateQty(c.experienceId, 1)} className="flex h-7 w-7 items-center justify-center rounded-lg bg-white ring-1 ring-forest/15"><Plus className="h-3 w-3" /></button>
                  </div>
                </div>
              ))}
            </div>
          )}

          <div className="grid grid-cols-2 gap-2 text-xs">
            <label className="space-y-1">
              <span className="font-semibold text-forest/65">Discount (₹)</span>
              <input
                type="number"
                min={0}
                value={discountInr}
                onChange={(e) => setDiscountInr(Number(e.target.value) || 0)}
                className="min-h-[38px] w-full rounded-xl border border-forest/15 px-2.5"
              />
            </label>
            <label className="space-y-1">
              <span className="font-semibold text-forest/65">Supply Scope</span>
              <select
                value={supplyScope}
                onChange={(e) => setSupplyScope(e.target.value as SupplyScope)}
                className="min-h-[38px] w-full rounded-xl border border-forest/15 bg-white px-2"
              >
                <option value="INTRA_STATE">Intra-State (CGST+SGST)</option>
                <option value="INTER_STATE">Inter-State (IGST)</option>
              </select>
            </label>
          </div>

          <div className="grid grid-cols-3 gap-1.5">
            {(['UPI', 'CASH', 'SPLIT'] as const).map((m) => (
              <button
                key={m}
                type="button"
                onClick={() => setPaymentMode(m)}
                className={`min-h-[38px] rounded-xl text-xs font-bold ${
                  paymentMode === m ? 'bg-forest text-white' : 'bg-cream text-forest ring-1 ring-forest/10'
                }`}
              >
                {m}
              </button>
            ))}
          </div>
          {paymentMode === 'SPLIT' && (
            <label className="block space-y-1 text-xs">
              <span className="font-semibold text-forest/65">Cash portion (₹) — Remainder via UPI</span>
              <input
                type="number"
                min={0}
                value={splitCashInr}
                onChange={(e) => setSplitCashInr(Number(e.target.value) || 0)}
                className="min-h-[38px] w-full rounded-xl border border-forest/15 px-2.5"
              />
            </label>
          )}

          <div className="flex items-center justify-between border-t border-forest/10 pt-2 text-sm font-bold text-forest">
            <span>Net Bill</span>
            <span className="tabular-nums text-orange">{formatInr(netPaise)}</span>
          </div>
          <button
            type="button"
            disabled={cart.length === 0}
            onClick={handleIssueBill}
            className="min-h-[46px] w-full rounded-xl bg-forest text-xs font-bold text-white transition active:scale-95 disabled:bg-forest/25"
          >
            Generate Invoice &amp; Post Ledger Entry
          </button>
        </section>
      </div>

      {/* Issued Invoices & Credit Notes Table */}
      <section className="rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
        <h3 className="mb-3 font-heading text-sm font-bold text-forest">Sequential Invoice Register ({invoices.length})</h3>
        <div className="overflow-x-auto">
          <table className="w-full min-w-[600px] text-left text-xs">
            <thead className="border-b border-forest/10 text-[10px] uppercase tracking-wider text-forest/55">
              <tr>
                <th className="py-2">Invoice #</th>
                <th>Customer</th>
                <th>Mode</th>
                <th className="text-right">Taxable</th>
                <th className="text-right">GST</th>
                <th className="text-right">Total</th>
                <th>Status</th>
                <th className="text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-forest/5">
              {invoices.map((inv) => (
                <tr key={inv.id} className="hover:bg-cream/60">
                  <td className="py-2.5 font-mono font-bold text-forest">{inv.invoiceNo}</td>
                  <td>{inv.customerName}</td>
                  <td>{inv.paymentMode}</td>
                  <td className="text-right tabular-nums">{formatInr(inv.taxableTotalPaise)}</td>
                  <td className="text-right tabular-nums">{formatInr(inv.cgstTotalPaise + inv.sgstTotalPaise + inv.igstTotalPaise)}</td>
                  <td className="text-right font-bold tabular-nums">{formatInr(inv.grandTotalPaise)}</td>
                  <td>
                    <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${inv.status === 'ISSUED' ? 'bg-brandGreen/15 text-brandGreen' : 'bg-orange/15 text-orange'}`}>
                      {inv.status}
                    </span>
                  </td>
                  <td className="text-right">
                    <div className="inline-flex gap-1">
                      <button
                        type="button"
                        onClick={() => {
                          reprintInvoice(inv.id);
                          setPreviewInvoice({ inv, width: '58mm' });
                        }}
                        className="inline-flex min-h-[30px] items-center gap-1 rounded-lg bg-creamDeep px-2 text-[10px] font-bold text-forest"
                      >
                        <Printer className="h-3 w-3" /> Print{inv.reprintCount > 0 ? ` (${inv.reprintCount})` : ''}
                      </button>
                      {inv.status === 'ISSUED' && (
                        <button
                          type="button"
                          onClick={() => issueCreditNote(inv.id)}
                          className="inline-flex min-h-[30px] items-center gap-1 rounded-lg bg-orange/15 px-2 text-[10px] font-bold text-orange"
                        >
                          <RotateCcw className="h-3 w-3" /> Credit Note
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Cashier Daily Closing */}
      <section className="rounded-2xl bg-creamDeep p-4 ring-1 ring-forest/10">
        <h3 className="font-heading text-sm font-bold text-forest">Daily Cashier Closing</h3>
        <div className="mt-2 flex flex-wrap items-end gap-2 text-xs">
          <input value={cashierName} onChange={(e) => setCashierName(e.target.value)} placeholder="Cashier name" className="min-h-[40px] rounded-xl border border-forest/15 bg-white px-3" />
          <input
            type="number"
            value={countedCashInr}
            onChange={(e) => setCountedCashInr(e.target.value)}
            placeholder="Counted drawer cash (₹)"
            className="min-h-[40px] rounded-xl border border-forest/15 bg-white px-3"
          />
          <button
            type="button"
            onClick={() => {
              closeCashierDay({ cashierName, countedCashPaise: Math.round((Number(countedCashInr) || 0) * 100) });
              setCountedCashInr('');
            }}
            className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-forest px-4 font-bold text-white"
          >
            <CheckCircle2 className="h-4 w-4 text-sage" /> Close Register
          </button>
        </div>
        {dailyClosings.length > 0 && (
          <div className="mt-3 space-y-1 text-xs">
            {dailyClosings.slice(0, 3).map((c) => (
              <p key={c.id} className="rounded-lg bg-white px-3 py-1.5 text-forest/80">
                <strong>{c.date}</strong> · {c.cashierName} · Expected {formatInr(c.expectedCashPaise)} vs Counted {formatInr(c.countedCashPaise)} · Variance:{' '}
                <strong className={c.variancePaise === 0 ? 'text-brandGreen' : 'text-orange'}>{formatInr(c.variancePaise)}</strong>
              </p>
            ))}
          </div>
        )}
      </section>

      {/* Thermal 58mm / 80mm Receipt Print Preview Modal */}
      {previewInvoice && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-forest/65 p-4 backdrop-blur-sm">
          <div className="w-full max-w-sm rounded-2xl bg-white p-4 shadow-2xl">
            <div className="mb-3 flex items-center justify-between">
              <div className="flex gap-1">
                {(['58mm', '80mm'] as const).map((w) => (
                  <button
                    key={w}
                    type="button"
                    onClick={() => setPreviewInvoice({ ...previewInvoice, width: w })}
                    className={`rounded-lg px-2.5 py-1 text-xs font-bold ${previewInvoice.width === w ? 'bg-forest text-white' : 'bg-cream text-forest'}`}
                  >
                    {w}
                  </button>
                ))}
              </div>
              <button type="button" onClick={() => setPreviewInvoice(null)} className="flex h-8 w-8 items-center justify-center rounded-full bg-cream">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className={`mx-auto rounded-lg border border-dashed border-forest/35 bg-cream/40 p-3 font-mono text-[11px] text-forest ${previewInvoice.width === '58mm' ? 'max-w-[230px]' : 'max-w-[300px]'}`}>
              <p className="text-center font-bold">{gstConfig.tradeName.toUpperCase()}</p>
              <p className="text-center text-[10px]">Swaminarayan University · {gstConfig.registrationType}</p>
              <p className="text-center text-[10px]">GSTIN: {gstConfig.gstin}</p>
              <hr className="my-2 border-dashed border-forest/30" />
              <p>Inv: {previewInvoice.inv.invoiceNo}</p>
              <p>Date: {previewInvoice.inv.date} · {previewInvoice.inv.paymentMode}</p>
              <p>Name: {previewInvoice.inv.customerName}</p>
              <hr className="my-2 border-dashed border-forest/30" />
              {previewInvoice.inv.lines.map((l) => (
                <div key={l.experienceId} className="flex justify-between">
                  <span className="truncate pr-2">{l.quantity}× {l.dishName}</span>
                  <span>{formatInr(l.lineTotalPaise)}</span>
                </div>
              ))}
              <hr className="my-2 border-dashed border-forest/30" />
              <div className="flex justify-between"><span>Taxable</span><span>{formatInr(previewInvoice.inv.taxableTotalPaise)}</span></div>
              {previewInvoice.inv.cgstTotalPaise > 0 && (
                <>
                  <div className="flex justify-between"><span>CGST</span><span>{formatInr(previewInvoice.inv.cgstTotalPaise)}</span></div>
                  <div className="flex justify-between"><span>SGST</span><span>{formatInr(previewInvoice.inv.sgstTotalPaise)}</span></div>
                </>
              )}
              {previewInvoice.inv.igstTotalPaise > 0 && (
                <div className="flex justify-between"><span>IGST</span><span>{formatInr(previewInvoice.inv.igstTotalPaise)}</span></div>
              )}
              <div className="mt-1 flex justify-between text-xs font-bold">
                <span>TOTAL</span>
                <span>{formatInr(previewInvoice.inv.grandTotalPaise)}</span>
              </div>
              <p className="mt-2 text-center text-[9px] opacity-70">Draft evaluation receipt · Duplicate count: {previewInvoice.inv.reprintCount}</p>
            </div>
            <button
              type="button"
              onClick={() => window.print()}
              className="mt-3 min-h-[44px] w-full rounded-xl bg-forest text-xs font-bold text-white"
            >
              Print / Save PDF Receipt
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
