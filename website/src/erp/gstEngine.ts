import type { GstConfig, GstRegType, PosInvoice, PurchaseBill, SupplyScope, TaxMode } from './types';

export interface GstBreakdown {
  taxablePaise: number;
  cgstPaise: number;
  sgstPaise: number;
  igstPaise: number;
  totalTaxPaise: number;
  grandTotalPaise: number;
}

export function formatInr(paise: number, decimals = 2): string {
  const sign = paise < 0 ? '-' : '';
  const abs = Math.abs(paise) / 100;
  return `${sign}₹${abs.toLocaleString('en-IN', {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  })}`;
}

export function formatInrWhole(paise: number): string {
  return formatInr(Math.round(paise / 100) * 100, 0);
}

/**
 * Exact integer-paise GST breakdown supporting Tax-Inclusive & Tax-Exclusive,
 * Intra-State (CGST + SGST) & Inter-State (IGST), and Regular vs Composition/Unregistered.
 */
export function computeGstBreakdown(params: {
  amountPaise: number;
  ratePct: number;
  taxMode: TaxMode;
  supplyScope: SupplyScope;
  registrationType: GstRegType;
}): GstBreakdown {
  const amount = Math.max(0, Math.round(params.amountPaise));
  if (params.registrationType !== 'REGULAR' || params.ratePct <= 0 || amount === 0) {
    return {
      taxablePaise: amount,
      cgstPaise: 0,
      sgstPaise: 0,
      igstPaise: 0,
      totalTaxPaise: 0,
      grandTotalPaise: amount,
    };
  }

  let taxablePaise: number;
  let totalTaxPaise: number;
  let grandTotalPaise: number;

  if (params.taxMode === 'INCLUSIVE') {
    taxablePaise = Math.round((amount * 100) / (100 + params.ratePct));
    totalTaxPaise = amount - taxablePaise;
    grandTotalPaise = amount;
  } else {
    taxablePaise = amount;
    totalTaxPaise = Math.round((amount * params.ratePct) / 100);
    grandTotalPaise = taxablePaise + totalTaxPaise;
  }

  if (params.supplyScope === 'INTER_STATE') {
    return {
      taxablePaise,
      cgstPaise: 0,
      sgstPaise: 0,
      igstPaise: totalTaxPaise,
      totalTaxPaise,
      grandTotalPaise,
    };
  }

  const cgstPaise = Math.floor(totalTaxPaise / 2);
  const sgstPaise = totalTaxPaise - cgstPaise;
  return {
    taxablePaise,
    cgstPaise,
    sgstPaise,
    igstPaise: 0,
    totalTaxPaise,
    grandTotalPaise,
  };
}

export function buildGstr1Summary(invoices: PosInvoice[], config: GstConfig) {
  const active = invoices.filter((i) => i.status === 'ISSUED');
  const b2csMap = new Map<string, { rate: number; taxablePaise: number; cgstPaise: number; sgstPaise: number; igstPaise: number; count: number }>();

  for (const inv of active) {
    for (const line of inv.lines) {
      const key = `${line.hsnSac}|${line.gstRatePct}`;
      const existing = b2csMap.get(key) ?? { rate: line.gstRatePct, taxablePaise: 0, cgstPaise: 0, sgstPaise: 0, igstPaise: 0, count: 0 };
      existing.taxablePaise += line.taxablePaise;
      existing.cgstPaise += line.cgstPaise;
      existing.sgstPaise += line.sgstPaise;
      existing.igstPaise += line.igstPaise;
      existing.count += line.quantity;
      b2csMap.set(key, existing);
    }
  }

  const creditNotes = invoices.filter((i) => i.status === 'CREDIT_NOTED');
  return {
    gstin: config.gstin,
    fp: new Date().toISOString().slice(0, 7).replace('-', ''),
    registrationType: config.registrationType,
    totalInvoices: active.length,
    creditNoteCount: creditNotes.length,
    taxableTotalPaise: active.reduce((s, i) => s + i.taxableTotalPaise, 0),
    cgstTotalPaise: active.reduce((s, i) => s + i.cgstTotalPaise, 0),
    sgstTotalPaise: active.reduce((s, i) => s + i.sgstTotalPaise, 0),
    igstTotalPaise: active.reduce((s, i) => s + i.igstTotalPaise, 0),
    hsnSummary: Array.from(b2csMap.entries()).map(([key, val]) => ({
      hsnSac: key.split('|')[0],
      ...val,
    })),
    compositionLiabilityPaise:
      config.registrationType === 'COMPOSITION'
        ? Math.round((active.reduce((s, i) => s + i.grandTotalPaise, 0) * config.compositionRatePct) / 100)
        : 0,
  };
}

export function buildGstr3bSummary(invoices: PosInvoice[], purchases: PurchaseBill[], config: GstConfig) {
  const g1 = buildGstr1Summary(invoices, config);
  const eligiblePurchases = purchases.filter((p) => p.itcEligible);
  const itcCgstPaise = eligiblePurchases.reduce((s, p) => s + p.cgstPaise, 0);
  const itcSgstPaise = eligiblePurchases.reduce((s, p) => s + p.sgstPaise, 0);
  const netCgstPayablePaise = Math.max(0, g1.cgstTotalPaise - itcCgstPaise);
  const netSgstPayablePaise = Math.max(0, g1.sgstTotalPaise - itcSgstPaise);

  return {
    outwardTaxablePaise: g1.taxableTotalPaise,
    outputCgstPaise: g1.cgstTotalPaise,
    outputSgstPaise: g1.sgstTotalPaise,
    outputIgstPaise: g1.igstTotalPaise,
    itcCgstPaise,
    itcSgstPaise,
    netCgstPayablePaise,
    netSgstPayablePaise,
    netTotalPayablePaise:
      config.registrationType === 'COMPOSITION'
        ? g1.compositionLiabilityPaise
        : netCgstPayablePaise + netSgstPayablePaise + g1.igstTotalPaise,
  };
}

export function downloadTextFile(filename: string, content: string, mimeType: string) {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

export function csvEscape(value: string | number): string {
  const s = String(value);
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}
