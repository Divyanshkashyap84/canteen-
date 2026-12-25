import { useMemo, useState } from 'react';
import { Download, CheckCircle2, AlertTriangle, PlusCircle } from 'lucide-react';
import { CHART_OF_ACCOUNTS } from '../erpSeed';
import { useErpStore } from '../erpStore';
import { csvEscape, downloadTextFile, formatInr } from '../gstEngine';
import type { JournalVoucher } from '../types';

export function ErpAccountingView() {
  const { vouchers, suppliers, recordManualVoucher, recordPurchaseOrExpense } = useErpStore();
  const [subTab, setSubTab] = useState<'trial' | 'pnl' | 'bs' | 'ledger' | 'voucher'>('trial');
  const [vType, setVType] = useState<JournalVoucher['type']>('CONTRA');
  const [vDebit, setVDebit] = useState('1020');
  const [vCredit, setVCredit] = useState('1010');
  const [vAmount, setVAmount] = useState('');
  const [vNarration, setVNarration] = useState('');

  const [expSupplier, setExpSupplier] = useState(suppliers[0]?.id ?? 'sup_1');
  const [expCategory, setExpCategory] = useState('Raw Material Purchases');
  const [expAmount, setExpAmount] = useState('');
  const [expDesc, setExpDesc] = useState('');
  const [expRate, setExpRate] = useState<0 | 5 | 12 | 18>(5);
  const [expMode, setExpMode] = useState<'CASH' | 'BANK' | 'CREDIT'>('CASH');

  const balances = useMemo(() => {
    const map = new Map<string, { debit: number; credit: number }>();
    for (const acc of CHART_OF_ACCOUNTS) map.set(acc.code, { debit: 0, credit: 0 });
    for (const v of vouchers) {
      for (const l of v.lines) {
        const cur = map.get(l.accountCode) ?? { debit: 0, credit: 0 };
        cur.debit += l.debitPaise;
        cur.credit += l.creditPaise;
        map.set(l.accountCode, cur);
      }
    }
    return map;
  }, [vouchers]);

  const totalDr = Array.from(balances.values()).reduce((s, b) => s + b.debit, 0);
  const totalCr = Array.from(balances.values()).reduce((s, b) => s + b.credit, 0);
  const isBalanced = totalDr === totalCr;

  const netSales = (balances.get('4010')?.credit ?? 0) - (balances.get('4020')?.debit ?? 0);
  const expenses = CHART_OF_ACCOUNTS.filter((a) => a.type === 'EXPENSE').map((a) => {
    const b = balances.get(a.code) ?? { debit: 0, credit: 0 };
    return { ...a, amount: b.debit - b.credit };
  });
  const totalExpenses = expenses.reduce((s, e) => s + e.amount, 0);
  const netProfit = netSales - totalExpenses;

  const assets = CHART_OF_ACCOUNTS.filter((a) => a.type === 'ASSET').map((a) => {
    const b = balances.get(a.code) ?? { debit: 0, credit: 0 };
    return { ...a, amount: b.debit - b.credit };
  });
  const liabilities = CHART_OF_ACCOUNTS.filter((a) => a.type === 'LIABILITY').map((a) => {
    const b = balances.get(a.code) ?? { debit: 0, credit: 0 };
    return { ...a, amount: b.credit - b.debit };
  });
  const capital = (balances.get('3010')?.credit ?? 0) - (balances.get('3010')?.debit ?? 0);
  const totalAssets = assets.reduce((s, a) => s + a.amount, 0);
  const totalLiabEquity = liabilities.reduce((s, l) => s + l.amount, 0) + capital + netProfit;

  function exportTallyCsv() {
    const header = ['VoucherNo', 'Date', 'Type', 'AccountCode', 'AccountName', 'DebitINR', 'CreditINR', 'Narration'].join(',');
    const rows: string[] = [];
    for (const v of vouchers) {
      for (const l of v.lines) {
        const acc = CHART_OF_ACCOUNTS.find((a) => a.code === l.accountCode);
        rows.push(
          [v.voucherNo, v.date, v.type, l.accountCode, acc?.name ?? '', (l.debitPaise / 100).toFixed(2), (l.creditPaise / 100).toFixed(2), v.narration]
            .map(csvEscape)
            .join(',')
        );
      }
    }
    downloadTextFile('SmartCanteen_Tally_Vouchers.csv', [header, ...rows].join('\n'), 'text/csv;charset=utf-8');
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap gap-1.5">
          {(
            [
              ['trial', 'Trial Balance'],
              ['pnl', 'Profit & Loss'],
              ['bs', 'Balance Sheet'],
              ['ledger', 'General Ledger'],
              ['voucher', 'Vouchers & Expenses'],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              onClick={() => setSubTab(id)}
              className={`min-h-[38px] rounded-full px-3.5 text-xs font-bold ${
                subTab === id ? 'bg-forest text-white' : 'bg-white text-forest ring-1 ring-forest/10'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
        <button
          type="button"
          onClick={exportTallyCsv}
          className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl bg-creamDeep px-3 text-xs font-bold text-forest ring-1 ring-forest/10"
        >
          <Download className="h-3.5 w-3.5 text-orange" /> Tally CSV
        </button>
      </div>

      {/* Double-Entry Integrity Pill */}
      <div className={`flex items-center gap-2 rounded-2xl px-4 py-2.5 text-xs font-bold ${isBalanced ? 'bg-brandGreen/12 text-brandGreen' : 'bg-orange/15 text-orange'}`}>
        {isBalanced ? <CheckCircle2 className="h-4 w-4" /> : <AlertTriangle className="h-4 w-4" />}
        {isBalanced
          ? `Books Balanced · Total Debits ${formatInr(totalDr)} = Total Credits ${formatInr(totalCr)}`
          : `Imbalance detected: Dr ${formatInr(totalDr)} vs Cr ${formatInr(totalCr)}`}
      </div>

      {subTab === 'trial' && (
        <section className="overflow-x-auto rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
          <table className="w-full min-w-[520px] text-left text-xs">
            <thead className="border-b border-forest/10 text-[10px] uppercase tracking-wider text-forest/55">
              <tr>
                <th className="py-2">Code</th>
                <th>Account Name</th>
                <th>Type</th>
                <th className="text-right">Debit</th>
                <th className="text-right">Credit</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-forest/5">
              {CHART_OF_ACCOUNTS.map((acc) => {
                const b = balances.get(acc.code) ?? { debit: 0, credit: 0 };
                if (b.debit === 0 && b.credit === 0) return null;
                return (
                  <tr key={acc.code}>
                    <td className="py-2 font-mono font-bold text-forest">{acc.code}</td>
                    <td className="font-semibold text-forest">{acc.name}</td>
                    <td className="text-forest/60">{acc.type}</td>
                    <td className="text-right tabular-nums">{b.debit > 0 ? formatInr(b.debit) : '—'}</td>
                    <td className="text-right tabular-nums">{b.credit > 0 ? formatInr(b.credit) : '—'}</td>
                  </tr>
                );
              })}
              <tr className="border-t-2 border-forest/15 bg-cream font-bold text-forest">
                <td colSpan={3} className="py-2.5 pl-1">Total</td>
                <td className="text-right tabular-nums">{formatInr(totalDr)}</td>
                <td className="text-right tabular-nums">{formatInr(totalCr)}</td>
              </tr>
            </tbody>
          </table>
        </section>
      )}

      {subTab === 'pnl' && (
        <section className="space-y-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs">
          <h3 className="font-heading text-sm font-bold text-forest">Profit &amp; Loss Statement</h3>
          <div className="flex justify-between rounded-xl bg-cream p-3 font-bold">
            <span>Net Sales (Excl. GST &amp; Credit Notes)</span>
            <span className="tabular-nums text-brandGreen">{formatInr(netSales)}</span>
          </div>
          <div className="space-y-1.5">
            {expenses.filter((e) => e.amount > 0).map((e) => (
              <div key={e.code} className="flex justify-between px-3 py-1">
                <span>{e.name}</span>
                <span className="tabular-nums text-orange">- {formatInr(e.amount)}</span>
              </div>
            ))}
          </div>
          <div className="flex justify-between rounded-xl bg-forest p-3.5 text-sm font-bold text-white">
            <span>Net Operating {netProfit >= 0 ? 'Profit' : 'Loss'}</span>
            <span className="tabular-nums text-sage">{formatInr(netProfit)}</span>
          </div>
        </section>
      )}

      {subTab === 'bs' && (
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2 text-xs">
          <section className="space-y-2 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
            <h3 className="font-heading text-sm font-bold text-forest">Assets</h3>
            {assets.filter((a) => a.amount !== 0).map((a) => (
              <div key={a.code} className="flex justify-between py-1">
                <span>{a.name}</span>
                <span className="font-semibold tabular-nums">{formatInr(a.amount)}</span>
              </div>
            ))}
            <div className="flex justify-between border-t border-forest/15 pt-2 font-bold text-forest">
              <span>Total Assets</span>
              <span className="tabular-nums">{formatInr(totalAssets)}</span>
            </div>
          </section>
          <section className="space-y-2 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
            <h3 className="font-heading text-sm font-bold text-forest">Liabilities &amp; Equity</h3>
            {liabilities.filter((l) => l.amount !== 0).map((l) => (
              <div key={l.code} className="flex justify-between py-1">
                <span>{l.name}</span>
                <span className="font-semibold tabular-nums">{formatInr(l.amount)}</span>
              </div>
            ))}
            <div className="flex justify-between py-1"><span>Owner Capital</span><span className="font-semibold tabular-nums">{formatInr(capital)}</span></div>
            <div className="flex justify-between py-1"><span>Retained Net Profit</span><span className="font-semibold tabular-nums text-brandGreen">{formatInr(netProfit)}</span></div>
            <div className="flex justify-between border-t border-forest/15 pt-2 font-bold text-forest">
              <span>Total Liabilities + Equity</span>
              <span className="tabular-nums">{formatInr(totalLiabEquity)}</span>
            </div>
          </section>
        </div>
      )}

      {subTab === 'ledger' && (
        <section className="space-y-2 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs">
          <h3 className="font-heading text-sm font-bold text-forest">General Ledger Vouchers ({vouchers.length})</h3>
          {vouchers.slice(0, 20).map((v) => (
            <div key={v.id} className="rounded-xl bg-cream p-3">
              <div className="flex items-center justify-between font-bold text-forest">
                <span className="font-mono">{v.voucherNo} · {v.type}</span>
                <span className="text-[10px] text-forest/55">{v.date}</span>
              </div>
              <p className="text-forest/75">{v.narration}</p>
              <div className="mt-1.5 flex flex-wrap gap-2 text-[10px]">
                {v.lines.map((l, idx) => (
                  <span key={idx} className="rounded bg-white px-2 py-0.5 font-mono">
                    {l.accountCode}: {l.debitPaise > 0 ? `Dr ${formatInr(l.debitPaise)}` : `Cr ${formatInr(l.creditPaise)}`}
                  </span>
                ))}
              </div>
            </div>
          ))}
        </section>
      )}

      {subTab === 'voucher' && (
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2 text-xs">
          <section className="space-y-2.5 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
            <h3 className="font-heading text-sm font-bold text-forest">Record Purchase / Expense</h3>
            <select value={expSupplier} onChange={(e) => setExpSupplier(e.target.value)} className="min-h-[40px] w-full rounded-xl border border-forest/15 bg-white px-2.5">
              {suppliers.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
            </select>
            <select value={expCategory} onChange={(e) => setExpCategory(e.target.value)} className="min-h-[40px] w-full rounded-xl border border-forest/15 bg-white px-2.5">
              <option>Raw Material Purchases</option>
              <option>Gas &amp; Utilities</option>
              <option>Packaging &amp; Disposables</option>
              <option>Staff Wages</option>
            </select>
            <div className="grid grid-cols-3 gap-2">
              <input type="number" value={expAmount} onChange={(e) => setExpAmount(e.target.value)} placeholder="Amount ₹" className="min-h-[40px] rounded-xl border border-forest/15 px-2.5" />
              <select value={expRate} onChange={(e) => setExpRate(Number(e.target.value) as 0 | 5 | 12 | 18)} className="min-h-[40px] rounded-xl border border-forest/15 bg-white px-2">
                {[0, 5, 12, 18].map((r) => <option key={r} value={r}>GST {r}%</option>)}
              </select>
              <select value={expMode} onChange={(e) => setExpMode(e.target.value as 'CASH' | 'BANK' | 'CREDIT')} className="min-h-[40px] rounded-xl border border-forest/15 bg-white px-2">
                <option value="CASH">Cash</option>
                <option value="BANK">Bank</option>
                <option value="CREDIT">Credit</option>
              </select>
            </div>
            <input value={expDesc} onChange={(e) => setExpDesc(e.target.value)} placeholder="Bill description" className="min-h-[40px] w-full rounded-xl border border-forest/15 px-3" />
            <button
              type="button"
              onClick={() => {
                const amt = Math.round((Number(expAmount) || 0) * 100);
                if (amt <= 0) return;
                recordPurchaseOrExpense({
                  billNo: `EXP-${Date.now().toString().slice(-4)}`,
                  supplierId: expSupplier,
                  category: expCategory,
                  amountPaise: amt,
                  gstRatePct: expRate,
                  itcEligible: expRate > 0,
                  paymentMode: expMode,
                  description: expDesc,
                });
                setExpAmount('');
                setExpDesc('');
              }}
              className="inline-flex min-h-[42px] w-full items-center justify-center gap-1.5 rounded-xl bg-forest font-bold text-white"
            >
              <PlusCircle className="h-4 w-4 text-sage" /> Post Expense &amp; ITC Entry
            </button>
          </section>

          <section className="space-y-2.5 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
            <h3 className="font-heading text-sm font-bold text-forest">Manual Voucher (Journal / Contra)</h3>
            <select value={vType} onChange={(e) => setVType(e.target.value as JournalVoucher['type'])} className="min-h-[40px] w-full rounded-xl border border-forest/15 bg-white px-2.5">
              <option value="CONTRA">Contra (Cash ↔ Bank)</option>
              <option value="PAYMENT">Payment Voucher</option>
              <option value="RECEIPT">Receipt Voucher</option>
              <option value="JOURNAL">Journal Adjustment</option>
            </select>
            <div className="grid grid-cols-2 gap-2">
              <select value={vDebit} onChange={(e) => setVDebit(e.target.value)} className="min-h-[40px] rounded-xl border border-forest/15 bg-white px-2">
                {CHART_OF_ACCOUNTS.map((a) => <option key={a.code} value={a.code}>Dr {a.code} {a.name}</option>)}
              </select>
              <select value={vCredit} onChange={(e) => setVCredit(e.target.value)} className="min-h-[40px] rounded-xl border border-forest/15 bg-white px-2">
                {CHART_OF_ACCOUNTS.map((a) => <option key={a.code} value={a.code}>Cr {a.code} {a.name}</option>)}
              </select>
            </div>
            <input type="number" value={vAmount} onChange={(e) => setVAmount(e.target.value)} placeholder="Amount ₹" className="min-h-[40px] w-full rounded-xl border border-forest/15 px-3" />
            <input value={vNarration} onChange={(e) => setVNarration(e.target.value)} placeholder="Narration (e.g. Deposit cash to bank)" className="min-h-[40px] w-full rounded-xl border border-forest/15 px-3" />
            <button
              type="button"
              onClick={() => {
                const amt = Math.round((Number(vAmount) || 0) * 100);
                if (amt <= 0 || vDebit === vCredit) return;
                recordManualVoucher({ type: vType, narration: vNarration, debitAccountCode: vDebit, creditAccountCode: vCredit, amountPaise: amt });
                setVAmount('');
                setVNarration('');
              }}
              className="min-h-[42px] w-full rounded-xl bg-orange font-bold text-white"
            >
              Post Balanced Voucher
            </button>
          </section>
        </div>
      )}
    </div>
  );
}
