import { useState } from 'react';
import { CheckCircle2, AlertTriangle, RefreshCw } from 'lucide-react';
import { useErpStore } from '../erpStore';
import { formatInr } from '../gstEngine';

export function ErpReconciliationView() {
  const { settlements, recordSettlement } = useErpStore();
  const [gateway, setGateway] = useState('Paytm UPI');
  const [onlineSales, setOnlineSales] = useState('18000');
  const [fee, setFee] = useState('120');
  const [actual, setActual] = useState('17880');
  const [utr, setUtr] = useState('');

  const latest = settlements[0];
  const expectedNew = Math.max(0, (Number(onlineSales) || 0) - (Number(fee) || 0));
  const diffNew = (Number(actual) || 0) - expectedNew;

  return (
    <div className="space-y-4">
      {latest && (
        <section className="rounded-2xl bg-forest p-4 text-white shadow-soft text-xs">
          <p className="text-[10px] font-bold uppercase tracking-wider text-orange">Latest Settlement Snapshot ({latest.gateway})</p>
          <div className="mt-3 grid grid-cols-2 gap-2.5 sm:grid-cols-4">
            <div className="rounded-xl bg-white/10 p-3">
              <p className="text-[10px] text-white/70">Online Sales</p>
              <p className="font-heading text-base font-bold tabular-nums">{formatInr(latest.onlineSalesPaise, 0)}</p>
            </div>
            <div className="rounded-xl bg-white/10 p-3">
              <p className="text-[10px] text-white/70">Processing Charges</p>
              <p className="font-heading text-base font-bold tabular-nums">- {formatInr(latest.gatewayFeePaise, 0)}</p>
            </div>
            <div className="rounded-xl bg-white/10 p-3">
              <p className="text-[10px] text-white/70">Expected Bank</p>
              <p className="font-heading text-base font-bold tabular-nums text-sage">{formatInr(latest.expectedSettlementPaise, 0)}</p>
            </div>
            <div className="rounded-xl bg-white/10 p-3">
              <p className="text-[10px] text-white/70">Actual Bank</p>
              <p className="font-heading text-base font-bold tabular-nums">{formatInr(latest.actualBankSettlementPaise, 0)}</p>
            </div>
          </div>
          <p className="mt-3 inline-flex items-center gap-1.5 rounded-full bg-white/10 px-3 py-1 font-bold">
            {latest.status === 'MATCHED' ? <CheckCircle2 className="h-3.5 w-3.5 text-sage" /> : <AlertTriangle className="h-3.5 w-3.5 text-orange" />}
            Difference: {formatInr(latest.actualBankSettlementPaise - latest.expectedSettlementPaise, 0)} — {latest.status}
          </p>
        </section>
      )}

      <section className="space-y-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs">
        <h3 className="font-heading text-sm font-bold text-forest">Reconcile Bank / Paytm Batch</h3>
        <div className="grid grid-cols-1 gap-2 sm:grid-cols-5">
          <input value={gateway} onChange={(e) => setGateway(e.target.value)} placeholder="Gateway" className="min-h-[40px] rounded-xl border border-forest/15 px-3" />
          <input type="number" value={onlineSales} onChange={(e) => setOnlineSales(e.target.value)} placeholder="Online Sales ₹" className="min-h-[40px] rounded-xl border border-forest/15 px-3" />
          <input type="number" value={fee} onChange={(e) => setFee(e.target.value)} placeholder="Fee ₹" className="min-h-[40px] rounded-xl border border-forest/15 px-3" />
          <input type="number" value={actual} onChange={(e) => setActual(e.target.value)} placeholder="Actual Bank ₹" className="min-h-[40px] rounded-xl border border-forest/15 px-3" />
          <input value={utr} onChange={(e) => setUtr(e.target.value)} placeholder="Bank UTR Ref" className="min-h-[40px] rounded-xl border border-forest/15 px-3 font-mono" />
        </div>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className={`font-bold ${diffNew === 0 ? 'text-brandGreen' : 'text-orange'}`}>
            Expected ₹{expectedNew.toLocaleString('en-IN')} · Variance ₹{diffNew.toLocaleString('en-IN')}
          </span>
          <button
            type="button"
            onClick={() => {
              recordSettlement({
                gateway,
                onlineSalesPaise: Math.round((Number(onlineSales) || 0) * 100),
                gatewayFeePaise: Math.round((Number(fee) || 0) * 100),
                actualBankSettlementPaise: Math.round((Number(actual) || 0) * 100),
                utrRef: utr,
              });
              setUtr('');
            }}
            className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-forest px-4 font-bold text-white"
          >
            <RefreshCw className="h-3.5 w-3.5 text-sage" /> Record Settlement &amp; Fee JV
          </button>
        </div>
      </section>

      <section className="overflow-x-auto rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10">
        <table className="w-full min-w-[560px] text-left text-xs">
          <thead className="border-b border-forest/10 text-[10px] uppercase tracking-wider text-forest/55">
            <tr>
              <th className="py-2">Date</th>
              <th>Gateway</th>
              <th>UTR Reference</th>
              <th className="text-right">Expected</th>
              <th className="text-right">Actual</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-forest/5">
            {settlements.map((s) => (
              <tr key={s.id}>
                <td className="py-2.5">{s.date}</td>
                <td className="font-semibold text-forest">{s.gateway}</td>
                <td className="font-mono text-[11px]">{s.utrRef}</td>
                <td className="text-right tabular-nums">{formatInr(s.expectedSettlementPaise)}</td>
                <td className="text-right font-bold tabular-nums">{formatInr(s.actualBankSettlementPaise)}</td>
                <td>
                  <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${
                    s.status === 'MATCHED' ? 'bg-brandGreen/15 text-brandGreen' : s.status === 'PENDING' ? 'bg-creamDeep text-forest' : 'bg-orange/15 text-orange'
                  }`}>
                    {s.status}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </div>
  );
}
