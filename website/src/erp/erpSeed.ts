import { FOOD_EXPERIENCES } from '../studio/foodRegistry';
import type {
  DishCostingRecord,
  GlAccount,
  GstConfig,
  HsnSacEntry,
  JournalVoucher,
  PosInvoice,
  PurchaseBill,
  RawMaterial,
  SettlementRecord,
  SupplierRecord,
  WastageLog,
} from './types';
import { computeGstBreakdown } from './gstEngine';

export const DEFAULT_GST_CONFIG: GstConfig = {
  legalName: 'Swaminarayan University Canteen (Evaluation)',
  tradeName: 'Smart Canteen',
  gstin: '24AAAAA0000A1Z5',
  registrationType: 'REGULAR',
  stateCode: '24',
  defaultRatePct: 5,
  compositionRatePct: 5,
  taxMode: 'INCLUSIVE',
  defaultHsnSac: '996331',
  caApproved: false,
  invoicePrefix: 'SC/26-27/',
  financialYear: '2026-27',
};

export const HSN_SAC_MASTER: HsnSacEntry[] = [
  { code: '996331', description: 'Canteen / Restaurant food & beverage service', category: 'Food Service', ratePct: 5, type: 'SAC' },
  { code: '210690', description: 'Prepared snacks, chaat & savouries', category: 'Snacks', ratePct: 5, type: 'HSN' },
  { code: '190230', description: 'Cooked noodles & Maggi preparations', category: 'Noodles', ratePct: 5, type: 'HSN' },
  { code: '090230', description: 'Brewed tea & masala chai service', category: 'Beverages', ratePct: 5, type: 'HSN' },
  { code: '210111', description: 'Hot brewed coffee & beverages', category: 'Beverages', ratePct: 5, type: 'HSN' },
  { code: '190590', description: 'Baked puffs, pav & bakery items', category: 'Bakery', ratePct: 5, type: 'HSN' },
];

export const CHART_OF_ACCOUNTS: GlAccount[] = [
  { code: '1010', name: 'Cash in Hand', type: 'ASSET', group: 'Current Assets' },
  { code: '1020', name: 'Bank / Paytm Settlement A/c', type: 'ASSET', group: 'Current Assets' },
  { code: '1110', name: 'Input CGST Receivable', type: 'ASSET', group: 'Duties & Taxes' },
  { code: '1120', name: 'Input SGST Receivable', type: 'ASSET', group: 'Duties & Taxes' },
  { code: '1130', name: 'Raw Material Inventory', type: 'ASSET', group: 'Current Assets' },
  { code: '1200', name: 'Kitchen Equipment', type: 'ASSET', group: 'Fixed Assets' },
  { code: '2010', name: 'Output CGST Payable', type: 'LIABILITY', group: 'Duties & Taxes' },
  { code: '2020', name: 'Output SGST Payable', type: 'LIABILITY', group: 'Duties & Taxes' },
  { code: '2030', name: 'Output IGST Payable', type: 'LIABILITY', group: 'Duties & Taxes' },
  { code: '2100', name: 'Supplier Payables', type: 'LIABILITY', group: 'Current Liabilities' },
  { code: '3010', name: 'Owner Capital', type: 'EQUITY', group: 'Capital Account' },
  { code: '4010', name: 'Food & Beverage Sales', type: 'INCOME', group: 'Direct Income' },
  { code: '4020', name: 'Sales Returns / Credit Notes', type: 'INCOME', group: 'Direct Income' },
  { code: '5010', name: 'Raw Material Purchases', type: 'EXPENSE', group: 'Direct Expenses' },
  { code: '5020', name: 'Gas & Utilities', type: 'EXPENSE', group: 'Indirect Expenses' },
  { code: '5030', name: 'Packaging & Disposables', type: 'EXPENSE', group: 'Direct Expenses' },
  { code: '5040', name: 'Staff Wages & Operations', type: 'EXPENSE', group: 'Indirect Expenses' },
  { code: '5050', name: 'Food Wastage & Spoilage', type: 'EXPENSE', group: 'Indirect Expenses' },
  { code: '5060', name: 'Payment Gateway Charges', type: 'EXPENSE', group: 'Indirect Expenses' },
];

export const SEED_SUPPLIERS: SupplierRecord[] = [
  { id: 'sup_1', name: 'Shree Ganesh Bakery & Pav', gstin: '24BBBBB1111B1Z2', contact: '98250 11220', category: 'Bakery & Bread', balancePayablePaise: 145000 },
  { id: 'sup_2', name: 'Amul / Fresh Dairy Hub', gstin: '24CCCCC2222C1Z8', contact: '98250 33445', category: 'Dairy & Cheese', balancePayablePaise: 280000 },
  { id: 'sup_3', name: 'Sardar Mandi Produce', gstin: 'UNREGISTERED', contact: '98250 55667', category: 'Fresh Vegetables', balancePayablePaise: 0 },
  { id: 'sup_4', name: 'Navkar Kirana & Spices', gstin: '24DDDDD4444D1Z4', contact: '98250 77889', category: 'Noodles, Oil & Masala', balancePayablePaise: 96000 },
];

export const SEED_MATERIALS: RawMaterial[] = [
  { id: 'mat_pav', name: 'Fresh Pav & Buns', unit: 'pcs', currentStock: 86, lowStockThreshold: 40, unitCostPaise: 500, supplierId: 'sup_1', expiryDate: '2026-12-27' },
  { id: 'mat_bread', name: 'Sandwich Bread Loaf', unit: 'loaf', currentStock: 14, lowStockThreshold: 10, unitCostPaise: 3200, supplierId: 'sup_1', expiryDate: '2026-12-28' },
  { id: 'mat_cheese', name: 'Processed Cheese Block', unit: 'kg', currentStock: 2.4, lowStockThreshold: 3.0, unitCostPaise: 52000, supplierId: 'sup_2', expiryDate: '2027-01-20' },
  { id: 'mat_butter', name: 'Salted Butter', unit: 'kg', currentStock: 1.8, lowStockThreshold: 2.0, unitCostPaise: 54000, supplierId: 'sup_2', expiryDate: '2027-02-05' },
  { id: 'mat_potato', name: 'Potato (Aloo)', unit: 'kg', currentStock: 28, lowStockThreshold: 12, unitCostPaise: 3000, supplierId: 'sup_3', expiryDate: '2027-01-10' },
  { id: 'mat_maggi', name: 'Maggi Noodle Cakes', unit: 'pack', currentStock: 42, lowStockThreshold: 25, unitCostPaise: 1200, supplierId: 'sup_4', expiryDate: '2027-06-15' },
  { id: 'mat_paneer', name: 'Fresh Malai Paneer', unit: 'kg', currentStock: 1.2, lowStockThreshold: 2.5, unitCostPaise: 38000, supplierId: 'sup_2', expiryDate: '2026-12-26' },
  { id: 'mat_oil', name: 'Refined Cooking Oil', unit: 'L', currentStock: 11, lowStockThreshold: 6, unitCostPaise: 14000, supplierId: 'sup_4', expiryDate: '2027-08-01' },
];

export const SEED_WASTAGE: WastageLog[] = [
  { id: 'w_1', date: '2026-12-24', materialId: 'mat_pav', materialName: 'Fresh Pav & Buns', qty: 8, unit: 'pcs', costPaise: 4000, reason: 'Day-end unsold stale buns' },
  { id: 'w_2', date: '2026-12-23', materialId: 'mat_paneer', materialName: 'Fresh Malai Paneer', qty: 0.3, unit: 'kg', costPaise: 11400, reason: 'Chiller shelf spoilage' },
];

/**
 * Generates illustrative dish costing profiles for ALL 84 Food Studio experiences
 * so recipe costing & BI queries stay synchronized with the full catalog.
 */
export function buildSeedDishCostings(): DishCostingRecord[] {
  return FOOD_EXPERIENCES.map((exp) => {
    const sell = exp.priceInr * 100;
    const isCheese = Boolean(exp.visualFlags.cheese);
    const isPaneer = Boolean(exp.visualFlags.hasPaneer || exp.visualFlags.paneer);
    const isButter = Boolean(exp.visualFlags.butter);

    // Highlight exact example from user brief for Aloo Tikki Burger (₹80)
    if (exp.id === 'burger__aloo-tikki') {
      return {
        experienceId: exp.id,
        dishName: exp.name,
        category: exp.categoryDisplay,
        sellingPricePaise: sell,
        ingredients: [
          { ingredient: 'Burger bun', costPaise: 800 },
          { ingredient: 'Vegetable patty', costPaise: 1200 },
          { ingredient: 'Cheese / Spread', costPaise: 800 },
          { ingredient: 'Fresh vegetables', costPaise: 400 },
          { ingredient: 'Sauce & seasoning', costPaise: 300 },
        ],
        packagingPaise: 300,
        overheadPaise: 400,
        primaryMaterialId: 'mat_pav',
        qtyPerUnit: 1,
      };
    }

    const baseRatio = exp.templateId === 'beverages' ? 0.32 : exp.templateId === 'maggi' ? 0.40 : 0.44;
    const coreIngredient = Math.round((sell * baseRatio) / 100) * 100;
    const ingredients = [{ ingredient: `${exp.categoryDisplay} base mix`, costPaise: Math.max(200, coreIngredient) }];
    if (isButter) ingredients.push({ ingredient: 'Butter layer', costPaise: 400 });
    if (isCheese) ingredients.push({ ingredient: 'Cheese portion', costPaise: 800 });
    if (isPaneer) ingredients.push({ ingredient: 'Paneer cubes', costPaise: 1600 });

    const matMap: Record<string, string> = {
      vadapav: 'mat_pav',
      dabeli: 'mat_pav',
      'samosa-pav': 'mat_pav',
      burger: 'mat_pav',
      'maska-bun': 'mat_pav',
      sandwich: 'mat_bread',
      maggi: 'mat_maggi',
      pulav: 'mat_paneer',
    };

    return {
      experienceId: exp.id,
      dishName: exp.name,
      category: exp.categoryDisplay,
      sellingPricePaise: sell,
      ingredients,
      packagingPaise: exp.templateId === 'beverages' ? 150 : 300,
      overheadPaise: exp.priceInr <= 35 ? 200 : 400,
      primaryMaterialId: matMap[exp.templateId] ?? 'mat_potato',
      qtyPerUnit: exp.templateId === 'sandwich' ? 0.1 : exp.templateId === 'maggi' ? 1 : 0.25,
    };
  });
}

function seedInvoice(
  invoiceNo: string,
  date: string,
  customerName: string,
  channel: 'POS_COUNTER' | 'ONLINE_ORDER',
  paymentMode: 'UPI' | 'CASH',
  items: Array<{ id: string; qty: number }>
): { invoice: PosInvoice; voucher: JournalVoucher } {
  const lines = items.map(({ id, qty }) => {
    const exp = FOOD_EXPERIENCES.find((e) => e.id === id) ?? FOOD_EXPERIENCES[0];
    const gross = exp.priceInr * 100 * qty;
    const g = computeGstBreakdown({
      amountPaise: gross,
      ratePct: 5,
      taxMode: 'INCLUSIVE',
      supplyScope: 'INTRA_STATE',
      registrationType: 'REGULAR',
    });
    return {
      experienceId: exp.id,
      dishName: exp.name,
      category: exp.categoryDisplay,
      hsnSac: '996331',
      quantity: qty,
      unitPricePaise: exp.priceInr * 100,
      grossPaise: gross,
      gstRatePct: 5 as const,
      taxablePaise: g.taxablePaise,
      cgstPaise: g.cgstPaise,
      sgstPaise: g.sgstPaise,
      igstPaise: g.igstPaise,
      lineTotalPaise: g.grandTotalPaise,
    };
  });

  const taxableTotal = lines.reduce((s, l) => s + l.taxablePaise, 0);
  const cgstTotal = lines.reduce((s, l) => s + l.cgstPaise, 0);
  const sgstTotal = lines.reduce((s, l) => s + l.sgstPaise, 0);
  const grandTotal = lines.reduce((s, l) => s + l.lineTotalPaise, 0);

  const inv: PosInvoice = {
    id: `inv_${invoiceNo.replace(/\W/g, '_')}`,
    invoiceNo,
    date,
    customerName,
    customerType: channel === 'ONLINE_ORDER' ? 'STUDENT' : 'COUNTER',
    channel,
    supplyScope: 'INTRA_STATE',
    taxMode: 'INCLUSIVE',
    registrationType: 'REGULAR',
    discountPaise: 0,
    taxableTotalPaise: taxableTotal,
    cgstTotalPaise: cgstTotal,
    sgstTotalPaise: sgstTotal,
    igstTotalPaise: 0,
    grandTotalPaise: grandTotal,
    paymentMode,
    upiPaidPaise: paymentMode === 'UPI' ? grandTotal : 0,
    cashPaidPaise: paymentMode === 'CASH' ? grandTotal : 0,
    utrRef: paymentMode === 'UPI' ? `6359${invoiceNo.slice(-4)}1024` : undefined,
    reprintCount: 0,
    status: 'ISSUED',
    lines,
    createdAt: `${date}T11:15:00Z`,
  };

  const voucher: JournalVoucher = {
    id: `jv_${inv.id}`,
    voucherNo: `JV-${invoiceNo.slice(-4)}`,
    type: 'SALES',
    date,
    narration: `Sales Invoice ${invoiceNo} (${customerName})`,
    referenceId: inv.id,
    createdAt: inv.createdAt,
    lines: [
      { accountCode: paymentMode === 'UPI' ? '1020' : '1010', debitPaise: grandTotal, creditPaise: 0 },
      { accountCode: '4010', debitPaise: 0, creditPaise: taxableTotal },
      { accountCode: '2010', debitPaise: 0, creditPaise: cgstTotal },
      { accountCode: '2020', debitPaise: 0, creditPaise: sgstTotal },
    ],
  };

  return { invoice: inv, voucher };
}

export function buildSeedErpState() {
  const s1 = seedInvoice('SC/26-27/0001', '2026-12-25', 'Aarav Patel (CE-3)', 'ONLINE_ORDER', 'UPI', [
    { id: 'maggi__veg-cheese', qty: 2 },
    { id: 'beverages__tea', qty: 2 },
  ]);
  const s2 = seedInvoice('SC/26-27/0002', '2026-12-25', 'Diya Shah (IT-5)', 'ONLINE_ORDER', 'UPI', [
    { id: 'vadapav__butter', qty: 4 },
    { id: 'sandwich__cheese-club-grill', qty: 1 },
  ]);
  const s3 = seedInvoice('SC/26-27/0003', '2026-12-25', 'Walk-in Counter', 'POS_COUNTER', 'CASH', [
    { id: 'burger__cheese-veg-aloo-tikki', qty: 2 },
    { id: 'fries__cheese-peri-peri', qty: 1 },
  ]);
  const s4 = seedInvoice('SC/26-27/0004', '2026-12-24', 'Faculty Desk Order', 'ONLINE_ORDER', 'UPI', [
    { id: 'pulav__veg-paneer-pulav', qty: 3 },
    { id: 'beverages__coffee', qty: 4 },
  ]);

  const openingVoucher: JournalVoucher = {
    id: 'jv_open',
    voucherNo: 'JV-0000',
    type: 'JOURNAL',
    date: '2026-12-01',
    narration: 'Opening balances (Cash, Bank/Paytm & Kitchen Equipment)',
    createdAt: '2026-12-01T08:00:00Z',
    lines: [
      { accountCode: '1010', debitPaise: 1500000, creditPaise: 0 },
      { accountCode: '1020', debitPaise: 8500000, creditPaise: 0 },
      { accountCode: '1200', debitPaise: 12000000, creditPaise: 0 },
      { accountCode: '3010', debitPaise: 0, creditPaise: 22000000 },
    ],
  };

  const purchases: PurchaseBill[] = [
    {
      id: 'pb_1',
      billNo: 'GB/442',
      date: '2026-12-24',
      supplierId: 'sup_1',
      supplierName: 'Shree Ganesh Bakery & Pav',
      supplierGstin: '24BBBBB1111B1Z2',
      category: 'Raw Material Purchases',
      taxablePaise: 138095,
      gstRatePct: 5,
      cgstPaise: 3452,
      sgstPaise: 3453,
      totalPaise: 145000,
      itcEligible: true,
      paymentMode: 'CREDIT',
      description: 'Weekly pav, burger buns & bread loaves',
    },
    {
      id: 'pb_2',
      billNo: 'ADH/908',
      date: '2026-12-24',
      supplierId: 'sup_2',
      supplierName: 'Amul / Fresh Dairy Hub',
      supplierGstin: '24CCCCC2222C1Z8',
      category: 'Raw Material Purchases',
      taxablePaise: 266667,
      gstRatePct: 5,
      cgstPaise: 6667,
      sgstPaise: 6666,
      totalPaise: 280000,
      itcEligible: true,
      paymentMode: 'CREDIT',
      description: 'Cheese blocks, salted butter & paneer stock',
    },
    {
      id: 'pb_3',
      billNo: 'GAS/112',
      date: '2026-12-25',
      supplierId: 'sup_4',
      supplierName: 'Navkar Kirana & Spices',
      supplierGstin: '24DDDDD4444D1Z4',
      category: 'Gas & Utilities',
      taxablePaise: 96000,
      gstRatePct: 0,
      cgstPaise: 0,
      sgstPaise: 0,
      totalPaise: 96000,
      itcEligible: false,
      paymentMode: 'CASH',
      description: 'Commercial LPG cylinder refill & spices',
    },
  ];

  const purchaseVouchers: JournalVoucher[] = purchases.map((p, idx) => ({
    id: `jv_${p.id}`,
    voucherNo: `JV-P00${idx + 1}`,
    type: 'PURCHASE',
    date: p.date,
    narration: `Purchase ${p.billNo} — ${p.supplierName}`,
    referenceId: p.id,
    createdAt: `${p.date}T10:00:00Z`,
    lines: [
      { accountCode: p.category === 'Gas & Utilities' ? '5020' : '5010', debitPaise: p.taxablePaise, creditPaise: 0 },
      ...(p.cgstPaise > 0 ? [{ accountCode: '1110', debitPaise: p.cgstPaise, creditPaise: 0 }] : []),
      ...(p.sgstPaise > 0 ? [{ accountCode: '1120', debitPaise: p.sgstPaise, creditPaise: 0 }] : []),
      {
        accountCode: p.paymentMode === 'CASH' ? '1010' : p.paymentMode === 'BANK' ? '1020' : '2100',
        debitPaise: 0,
        creditPaise: p.totalPaise,
      },
    ],
  }));

  const settlements: SettlementRecord[] = [
    {
      id: 'set_1',
      date: '2026-12-24',
      gateway: 'Paytm UPI (Sample)',
      onlineSalesPaise: 1800000,
      gatewayFeePaise: 12000,
      expectedSettlementPaise: 1788000,
      actualBankSettlementPaise: 1788000,
      utrRef: 'PYTM26122488910',
      status: 'MATCHED',
    },
    {
      id: 'set_2',
      date: '2026-12-25',
      gateway: 'Paytm UPI (Pending)',
      onlineSalesPaise: s1.invoice.grandTotalPaise + s2.invoice.grandTotalPaise,
      gatewayFeePaise: 0,
      expectedSettlementPaise: s1.invoice.grandTotalPaise + s2.invoice.grandTotalPaise,
      actualBankSettlementPaise: s1.invoice.grandTotalPaise + s2.invoice.grandTotalPaise,
      utrRef: 'PYTM261225-PENDING',
      status: 'PENDING',
    },
  ];

  return {
    gstConfig: DEFAULT_GST_CONFIG,
    nextInvoiceSeq: 5,
    nextVoucherSeq: 12,
    invoices: [s1.invoice, s2.invoice, s3.invoice, s4.invoice],
    vouchers: [openingVoucher, s1.voucher, s2.voucher, s3.voucher, s4.voucher, ...purchaseVouchers],
    purchases,
    suppliers: SEED_SUPPLIERS,
    materials: SEED_MATERIALS,
    wastage: SEED_WASTAGE,
    dishCostings: buildSeedDishCostings(),
    settlements,
    dailyClosings: [],
  };
}
