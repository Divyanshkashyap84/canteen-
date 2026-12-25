import { buildGstr3bSummary, formatInr } from './gstEngine';
import type {
  DishCostingRecord,
  GstConfig,
  PosInvoice,
  PurchaseBill,
  RawMaterial,
  SettlementRecord,
  WastageLog,
} from './types';

export interface BiQueryContext {
  invoices: PosInvoice[];
  purchases: PurchaseBill[];
  materials: RawMaterial[];
  wastage: WastageLog[];
  dishCostings: DishCostingRecord[];
  settlements: SettlementRecord[];
  gstConfig: GstConfig;
}

export interface BiAnswer {
  title: string;
  body: string;
  metrics: Array<{ label: string; value: string }>;
  disclaimer: string;
}

export const BI_QUICK_PROMPTS = [
  'Which dish generated the highest profit margin?',
  'How much GST liability is currently recorded?',
  'Which raw materials need reordering tomorrow?',
  'Which ingredients are being wasted the most?',
  'Summarize payment reconciliation & variance',
  'Prepare accountant review report',
];

export function runBusinessIntelligenceQuery(question: string, ctx: BiQueryContext): BiAnswer {
  const q = question.toLowerCase();
  const activeInvoices = ctx.invoices.filter((i) => i.status === 'ISSUED');
  const totalSales = activeInvoices.reduce((s, i) => s + i.grandTotalPaise, 0);
  const totalPurchases = ctx.purchases.reduce((s, p) => s + p.totalPaise, 0);
  const totalWastage = ctx.wastage.reduce((s, w) => s + w.costPaise, 0);
  const gst3b = buildGstr3bSummary(ctx.invoices, ctx.purchases, ctx.gstConfig);
  const disclaimer = 'Read-only analytics computed from local ERP records. Cannot modify accounts, approve tax returns, or initiate payments.';

  // 1. Highest profit dish
  if (q.includes('profit') && (q.includes('dish') || q.includes('highest') || q.includes('margin'))) {
    const ranked = ctx.dishCostings
      .map((d) => {
        const cost = d.ingredients.reduce((s, x) => s + x.costPaise, 0) + d.packagingPaise + d.overheadPaise;
        const contrib = d.sellingPricePaise - cost;
        const pct = d.sellingPricePaise > 0 ? (contrib / d.sellingPricePaise) * 100 : 0;
        return { ...d, cost, contrib, pct };
      })
      .sort((a, b) => b.pct - a.pct);
    const top = ranked[0];
    const lowest = ranked[ranked.length - 1];
    return {
      title: 'Dish Profitability Ranking',
      body: top
        ? `${top.dishName} leads estimated contribution margin at ${top.pct.toFixed(1)}% (${formatInr(top.contrib)} before tax adjustments on a ${formatInr(top.sellingPricePaise)} selling price). ${lowest?.dishName} is tightest at ${lowest?.pct.toFixed(1)}%.`
        : 'No dish costing records available yet.',
      metrics: [
        { label: 'Top Margin Dish', value: top ? `${top.dishName} (${top.pct.toFixed(1)}%)` : '—' },
        { label: 'Est. Contribution', value: top ? formatInr(top.contrib) : '—' },
        { label: 'Lowest Margin', value: lowest ? `${lowest.dishName} (${lowest.pct.toFixed(1)}%)` : '—' },
      ],
      disclaimer,
    };
  }

  // 2. GST liability
  if (q.includes('gst') || q.includes('tax') || q.includes('liability')) {
    return {
      title: 'Recorded GST Liability Snapshot',
      body:
        ctx.gstConfig.registrationType === 'REGULAR'
          ? `Under Regular registration, output GST totals ${formatInr(gst3b.outputCgstPaise + gst3b.outputSgstPaise + gst3b.outputIgstPaise)} and recorded eligible ITC totals ${formatInr(gst3b.itcCgstPaise + gst3b.itcSgstPaise)}, leaving an estimated net payable of ${formatInr(gst3b.netTotalPayablePaise)}.`
          : `Under ${ctx.gstConfig.registrationType} mode, estimated turnover tax is ${formatInr(gst3b.netTotalPayablePaise)}. Consult your CA before filing.`,
      metrics: [
        { label: 'Output Tax', value: formatInr(gst3b.outputCgstPaise + gst3b.outputSgstPaise + gst3b.outputIgstPaise) },
        { label: 'Eligible ITC', value: formatInr(gst3b.itcCgstPaise + gst3b.itcSgstPaise) },
        { label: 'Est. Net Payable', value: formatInr(gst3b.netTotalPayablePaise) },
      ],
      disclaimer,
    };
  }

  // 3. Reorder raw material
  if (q.includes('material') || q.includes('reorder') || q.includes('purchase') || q.includes('tomorrow') || q.includes('stock')) {
    const low = ctx.materials.filter((m) => m.currentStock <= m.lowStockThreshold);
    const estCost = low.reduce((s, m) => s + Math.round(m.lowStockThreshold * 2 * m.unitCostPaise), 0);
    return {
      title: 'Raw Material Reorder Watchlist',
      body:
        low.length > 0
          ? `${low.length} ingredient(s) are at or below minimum threshold: ${low.map((m) => `${m.name} (${m.currentStock} ${m.unit})`).join(', ')}. Suggested replenishment budget (2× threshold): ${formatInr(estCost)}.`
          : 'All tracked ingredients are currently above their low-stock thresholds.',
      metrics: [
        { label: 'Low-Stock Items', value: String(low.length) },
        { label: 'Tracked Materials', value: String(ctx.materials.length) },
        { label: 'Est. Reorder Cost', value: formatInr(estCost) },
      ],
      disclaimer,
    };
  }

  // 4. Wastage
  if (q.includes('wast')) {
    const sorted = [...ctx.wastage].sort((a, b) => b.costPaise - a.costPaise);
    const top = sorted[0];
    return {
      title: 'Wastage Analysis',
      body: top
        ? `Total recorded wastage is ${formatInr(totalWastage)}. Highest loss item: ${top.materialName} (${top.qty} ${top.unit}, ${formatInr(top.costPaise)} — "${top.reason}").`
        : 'No wastage events recorded.',
      metrics: [
        { label: 'Total Wastage', value: formatInr(totalWastage) },
        { label: 'Entries Logged', value: String(ctx.wastage.length) },
        { label: 'Top Loss Item', value: top ? top.materialName : 'None' },
      ],
      disclaimer,
    };
  }

  // 5. Reconciliation
  if (q.includes('reconcil') || q.includes('settlement') || q.includes('variance') || q.includes('bank') || q.includes('paytm')) {
    const diff = ctx.settlements.reduce((s, r) => s + (r.actualBankSettlementPaise - r.expectedSettlementPaise), 0);
    const fees = ctx.settlements.reduce((s, r) => s + r.gatewayFeePaise, 0);
    return {
      title: 'Paytm & Bank Reconciliation Summary',
      body: `Across ${ctx.settlements.length} recorded settlement batch(es), processing charges total ${formatInr(fees)} and net settlement variance is ${formatInr(diff)}${diff === 0 ? ' (fully matched).' : ' — investigate discrepancy before closing period.'}`,
      metrics: [
        { label: 'Gateway Fees', value: formatInr(fees) },
        { label: 'Net Variance', value: formatInr(diff) },
        { label: 'Matched Batches', value: `${ctx.settlements.filter((s) => s.status === 'MATCHED').length}/${ctx.settlements.length}` },
      ],
      disclaimer,
    };
  }

  // 6. Default: Accountant Review Report
  const grossProfit = totalSales - totalPurchases - totalWastage;
  return {
    title: 'Monthly Accountant Review Summary',
    body: `Recorded ${activeInvoices.length} issued invoice(s) totaling ${formatInr(totalSales)}, against ${formatInr(totalPurchases)} in purchases/expenses and ${formatInr(totalWastage)} in wastage. Estimated operating contribution is ${formatInr(grossProfit)}. Net GST payable draft stands at ${formatInr(gst3b.netTotalPayablePaise)}. Export GSTR-1/3B JSON and Trial Balance CSV from the GST & Accounting tabs for CA review.`,
    metrics: [
      { label: 'Gross Sales', value: formatInr(totalSales) },
      { label: 'Purchases + Wastage', value: formatInr(totalPurchases + totalWastage) },
      { label: 'Est. Contribution', value: formatInr(grossProfit) },
    ],
    disclaimer,
  };
}
