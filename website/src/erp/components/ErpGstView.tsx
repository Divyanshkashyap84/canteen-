import { useState } from 'react';
import { Download, ShieldAlert, Calculator, Calendar } from 'lucide-react';
import { useErpStore } from '../erpStore';
import { HSN_SAC_MASTER } from '../erpSeed';
import { buildGstr1Summary, buildGstr3bSummary, computeGstBreakdown, csvEscape, downloadTextFile, formatInr } from '../gstEngine';
import type { GstRegType, SupplyScope, TaxMode } from '../types';

export function ErpGstView() {
  const { gstConfig, invoices, purchases, updateGstConfig } = useErpStore();

  // Interactive Simulator State
  const [simAmount, setSimAmount] = useState(100);
  const [simRate, setSimRate] = useState<0 | 5 | 12 | 18>(5);
  const [simMode, setSimMode] = useState<TaxMode>('INCLUSIVE');
  const [simScope, setSimScope] = useState<SupplyScope>('INTRA_STATE');

  const sim = computeGstBreakdown({
    amountPaise: Math.round(Math.max(0, simAmount) * 100),
    ratePct: simRate,
    taxMode: simMode,
    supplyScope: simScope,
    registrationType: 'REGULAR',
  });

  const g1 = buildGstr1Summary(invoices, gstConfig);
  const g3b = buildGstr3bSummary(invoices, purchases, gstConfig);

  function exportGstr1Json() {
    downloadTextFile(
      `GSTR1_DRAFT_${g1.fp}.json`,
      JSON.stringify({ status: 'DRAFT_FOR_CA_REVIEW', ...g1 }, null, 2),
      'application/json'
    );
  }

  function exportSalesRegisterCsv() {
    const header = ['InvoiceNo', 'Date', 'Customer', 'Status', 'TaxableINR', 'CGST_INR', 'SGST_INR', 'IGST_INR', 'TotalINR'].join(',');
    const rows = invoices.map((i) =>
      [
        i.invoiceNo,
        i.date,
        i.customerName,
        i.status,
        (i.taxableTotalPaise / 100).toFixed(2),
        (i.cgstTotalPaise / 100).toFixed(2),
        (i.sgstTotalPaise / 100).toFixed(2),
        (i.igstTotalPaise / 100).toFixed(2),
        (i.grandTotalPaise / 100).toFixed(2),
      ]
        .map(csvEscape)
        .join(',')
    );
    downloadTextFile('GST_Sales_Register.csv', [header, ...rows].join('\n'), 'text/csv;charset=utf-8');
  }

  return (
    <div className="space-y-4">
      <div className="flex items-start gap-2 rounded-2xl border border-orange/35 bg-orange/10 p-3.5 text-xs text-forest">
        <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-orange" />
        <span>
          <strong>CA verification required:</strong> Actual GST treatment depends on who operates the university canteen, registration type, and nature of supplies. Confirm settings with your Chartered Accountant before live tax collection or portal filing.
        </span>
      </div>

      {/* GST Registration Configuration */}
      <section className="rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
        <h3 className="font-heading text-sm font-bold text-forest">GST Configuration</h3>
        <div className="mt-3 grid grid-cols-1 gap-3 text-xs sm:grid-cols-4">
          <label className="space-y-1">
            <span className="font-semibold text-forest/65">GSTIN</span>
            <input
              value={gstConfig.gstin}
              onChange={(e) => updateGstConfig({ gstin: e.target.value.toUpperCase() })}
              className="min-h-[40px] w-full rounded-xl border border-forest/15 px-3 font-mono"
            />
          </label>
          <label className="space-y-1">
            <span className="font-semibold text-forest/65">Registration Type</span>
            <select
              value={gstConfig.registrationType}
              onChange={(e) => updateGstConfig({ registrationType: e.target.value as GstRegType })}
              className="min-h-[40px] w-full rounded-xl border border-forest/15 bg-white px-2.5"
            >
              <option value="REGULAR">Regular Taxpayer (GSTR-1 / 3B)</option>
              <option value="COMPOSITION">Composition (CMP-08 / GSTR-4)</option>
              <option value="UNREGISTERED">Unregistered (Bill of Supply)</option>
            </select>
          </label>
          <label className="space-y-1">
            <span className="font-semibold text-forest/65">Default Rate</span>
            <select
              value={gstConfig.defaultRatePct}
              onChange={(e) => updateGstConfig({ defaultRatePct: Number(e.target.value) as 0 | 5 | 12 | 18 })}
              className="min-h-[40px] w-full rounded-xl border border-forest/15 bg-white px-2.5"
            >
              {[0, 5, 12, 18].map((r) => (
                <option key={r} value={r}>{r}%</option>
              ))}
            </select>
          </label>
          <label className="space-y-1">
            <span className="font-semibold text-forest/65">Pricing Mode</span>
            <select
              value={gstConfig.taxMode}
              onChange={(e) => updateGstConfig({ taxMode: e.target.value as TaxMode })}
              className="min-h-[40px] w-full rounded-xl border border-forest/15 bg-white px-2.5"
            >
              <option value="INCLUSIVE">Tax Inclusive</option>
              <option value="EXCLUSIVE">Tax Exclusive</option>
            </select>
          </label>
        </div>
      </section>

      {/* Interactive GST Calculation Simulator */}
      <section className="rounded-2xl bg-forest p-4 text-white shadow-soft">
        <div className="flex items-center gap-2">
          <Calculator className="h-4 w-4 text-orange" />
          <h3 className="font-heading text-sm font-bold">Interactive GST Calculation Simulator</h3>
        </div>
        <div className="mt-3 grid grid-cols-1 gap-4 md:grid-cols-2">
          <div className="space-y-3 text-xs">
            <label className="block space-y-1">
              <span className="text-white/75">Food Price (₹)</span>
              <input
                type="number"
                min={0}
                value={simAmount}
                onChange={(e) => setSimAmount(Number(e.target.value) || 0)}
                className="min-h-[42px] w-full rounded-xl bg-white/10 px-3 text-sm font-bold text-white outline-none ring-1 ring-white/20"
              />
            </label>
            <div className="flex gap-1.5">
              {([0, 5, 12, 18] as const).map((r) => (
                <button
                  key={r}
                  type="button"
                  onClick={() => setSimRate(r)}
                  className={`min-h-[38px] flex-1 rounded-xl font-bold ${simRate === r ? 'bg-orange text-white' : 'bg-white/10 text-white/80'}`}
                >
                  {r}%
                </button>
              ))}
            </div>
            <div className="grid grid-cols-2 gap-1.5">
              {(['INCLUSIVE', 'EXCLUSIVE'] as const).map((m) => (
                <button
                  key={m}
                  type="button"
                  onClick={() => setSimMode(m)}
                  className={`min-h-[38px] rounded-xl font-bold ${simMode === m ? 'bg-sage text-forest' : 'bg-white/10 text-white/80'}`}
                >
                  {m === 'INCLUSIVE' ? 'Tax Inclusive' : 'Tax Exclusive'}
                </button>
              ))}
            </div>
            <div className="grid grid-cols-2 gap-1.5">
              {(['INTRA_STATE', 'INTER_STATE'] as const).map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => setSimScope(s)}
                  className={`min-h-[36px] rounded-xl font-bold ${simScope === s ? 'bg-white text-forest' : 'bg-white/10 text-white/75'}`}
                >
                  {s === 'INTRA_STATE' ? 'Intra-State' : 'Inter-State'}
                </button>
              ))}
            </div>
          </div>

          <div className="flex flex-col justify-between rounded-2xl bg-white/10 p-4 text-xs">
            <div className="space-y-2">
              <div className="flex justify-between"><span className="text-white/75">Taxable Amount</span><span className="font-bold tabular-nums">{formatInr(sim.taxablePaise)}</span></div>
              {simScope === 'INTRA_STATE' ? (
                <>
                  <div className="flex justify-between"><span className="text-white/75">CGST ({simRate / 2}%)</span><span className="font-bold tabular-nums">{formatInr(sim.cgstPaise)}</span></div>
                  <div className="flex justify-between"><span className="text-white/75">SGST ({simRate / 2}%)</span><span className="font-bold tabular-nums">{formatInr(sim.sgstPaise)}</span></div>
                </>
              ) : (
                <div className="flex justify-between"><span className="text-white/75">IGST ({simRate}%)</span><span className="font-bold tabular-nums">{formatInr(sim.igstPaise)}</span></div>
              )}
            </div>
            <div className="mt-4 flex items-center justify-between border-t border-white/15 pt-3 text-base font-bold">
              <span>Final Student Bill</span>
              <span className="tabular-nums text-sage">{formatInr(sim.grandTotalPaise)}</span>
            </div>
          </div>
        </div>
      </section>

      {/* Conditional Return Preparation (Regular vs Composition) */}
      <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
        {gstConfig.registrationType === 'REGULAR' ? (
          <>
            <section className="space-y-2 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs">
              <div className="flex items-center justify-between">
                <h3 className="font-heading text-sm font-bold text-forest">GSTR-1 Draft (Outward Supplies)</h3>
                <button type="button" onClick={exportGstr1Json} className="inline-flex min-h-[34px] items-center gap-1 rounded-lg bg-forest px-2.5 text-[11px] font-bold text-white">
                  <Download className="h-3.5 w-3.5" /> JSON
                </button>
              </div>
              <p className="text-forest/65">Period {g1.fp} · {g1.totalInvoices} active invoices · {g1.creditNoteCount} credit notes</p>
              <div className="space-y-1 rounded-xl bg-cream p-3">
                <div className="flex justify-between"><span>Taxable Turnover</span><span className="font-bold tabular-nums">{formatInr(g1.taxableTotalPaise)}</span></div>
                <div className="flex justify-between"><span>CGST + SGST Output</span><span className="font-bold tabular-nums">{formatInr(g1.cgstTotalPaise + g1.sgstTotalPaise)}</span></div>
                <div className="flex justify-between"><span>IGST Output</span><span className="font-bold tabular-nums">{formatInr(g1.igstTotalPaise)}</span></div>
              </div>
              <button type="button" onClick={exportSalesRegisterCsv} className="inline-flex min-h-[36px] w-full items-center justify-center gap-1.5 rounded-xl border border-forest/15 font-bold text-forest">
                <Download className="h-3.5 w-3.5" /> Export Sales Register CSV
              </button>
            </section>

            <section className="space-y-2 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs">
              <h3 className="font-heading text-sm font-bold text-forest">GSTR-3B &amp; GSTR-2B ITC Summary</h3>
              <p className="text-forest/65">Draft liability after recorded eligible input tax credit</p>
              <div className="space-y-1 rounded-xl bg-cream p-3">
                <div className="flex justify-between"><span>Output Tax Liability</span><span className="font-bold tabular-nums">{formatInr(g3b.outputCgstPaise + g3b.outputSgstPaise + g3b.outputIgstPaise)}</span></div>
                <div className="flex justify-between text-brandGreen"><span>Eligible ITC (Purchases)</span><span className="font-bold tabular-nums">- {formatInr(g3b.itcCgstPaise + g3b.itcSgstPaise)}</span></div>
                <div className="flex justify-between border-t border-forest/10 pt-1 text-sm font-bold text-forest">
                  <span>Net Payable (Draft)</span><span className="tabular-nums text-orange">{formatInr(g3b.netTotalPayablePaise)}</span>
                </div>
              </div>
            </section>
          </>
        ) : (
          <section className="space-y-2 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs md:col-span-2">
            <h3 className="font-heading text-sm font-bold text-forest">
              {gstConfig.registrationType === 'COMPOSITION' ? 'CMP-08 / GSTR-4 Composition Draft' : 'Unregistered — Bill of Supply Mode'}
            </h3>
            <p className="text-forest/70">
              {gstConfig.registrationType === 'COMPOSITION'
                ? 'GSTR-1/3B and Input Tax Credit are hidden because Composition taxpayers file CMP-08 (quarterly) and GSTR-4 (annual) without collecting GST on bills.'
                : 'No GST returns or tax collection are enabled in Unregistered mode.'}
            </p>
            <div className="rounded-xl bg-cream p-3 font-bold text-forest">
              Estimated Turnover Tax Liability: <span className="text-orange">{formatInr(g3b.netTotalPayablePaise)}</span>
            </div>
          </section>
        )}
      </div>

      {/* HSN/SAC Master + Compliance Calendar */}
      <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
        <section className="rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs">
          <h3 className="mb-2 font-heading text-sm font-bold text-forest">HSN / SAC Master (Draft Reference)</h3>
          <div className="space-y-1.5">
            {HSN_SAC_MASTER.map((h) => (
              <div key={h.code} className="flex items-center justify-between rounded-xl bg-cream px-3 py-2">
                <div>
                  <span className="font-mono font-bold text-forest">{h.code}</span>{' '}
                  <span className="text-forest/70">· {h.description}</span>
                </div>
                <span className="shrink-0 font-bold text-orange">{h.ratePct}%</span>
              </div>
            ))}
          </div>
        </section>

        <section className="rounded-2xl bg-creamDeep p-4 ring-1 ring-forest/10 text-xs">
          <div className="mb-2 flex items-center gap-1.5">
            <Calendar className="h-4 w-4 text-orange" />
            <h3 className="font-heading text-sm font-bold text-forest">GST Compliance Calendar</h3>
          </div>
          <div className="space-y-1.5">
            {(gstConfig.registrationType === 'REGULAR'
              ? [
                  ['11th of next month', 'GSTR-1 Outward Supplies (Monthly)'],
                  ['14th of next month', 'GSTR-2B ITC Statement Check'],
                  ['20th of next month', 'GSTR-3B Summary & Tax Payment'],
                ]
              : [
                  ['18th after quarter', 'CMP-08 Quarterly Payment Statement'],
                  ['30th April', 'GSTR-4 Annual Composition Return'],
                ]
            ).map(([due, label]) => (
              <div key={label} className="flex items-center justify-between rounded-xl bg-white px-3 py-2">
                <span className="font-semibold text-forest">{label}</span>
                <span className="rounded bg-creamDeep px-2 py-0.5 text-[10px] font-bold text-orange">{due}</span>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}
