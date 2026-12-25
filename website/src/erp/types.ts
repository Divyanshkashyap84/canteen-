export type GstRegType = 'REGULAR' | 'COMPOSITION' | 'UNREGISTERED';
export type TaxMode = 'INCLUSIVE' | 'EXCLUSIVE';
export type SupplyScope = 'INTRA_STATE' | 'INTER_STATE';
export type VoucherType = 'SALES' | 'CREDIT_NOTE' | 'PAYMENT' | 'RECEIPT' | 'JOURNAL' | 'CONTRA' | 'PURCHASE';
export type AccountType = 'ASSET' | 'LIABILITY' | 'EQUITY' | 'INCOME' | 'EXPENSE';
export type PaymentSplitMode = 'UPI' | 'CASH' | 'SPLIT' | 'PENDING';

export interface GstConfig {
  legalName: string;
  tradeName: string;
  gstin: string;
  registrationType: GstRegType;
  stateCode: string;
  defaultRatePct: 0 | 5 | 12 | 18;
  compositionRatePct: 1 | 5;
  taxMode: TaxMode;
  defaultHsnSac: string;
  caApproved: boolean;
  invoicePrefix: string;
  financialYear: string;
}

export interface HsnSacEntry {
  code: string;
  description: string;
  category: string;
  ratePct: 0 | 5 | 12 | 18;
  type: 'HSN' | 'SAC';
}

export interface GlAccount {
  code: string;
  name: string;
  type: AccountType;
  group: string;
}

export interface JournalLine {
  accountCode: string;
  debitPaise: number;
  creditPaise: number;
  note?: string;
}

export interface JournalVoucher {
  id: string;
  voucherNo: string;
  type: VoucherType;
  date: string; // YYYY-MM-DD
  narration: string;
  referenceId?: string;
  lines: JournalLine[];
  createdAt: string;
}

export interface PosInvoiceLine {
  experienceId: string;
  dishName: string;
  category: string;
  hsnSac: string;
  quantity: number;
  unitPricePaise: number;
  grossPaise: number;
  gstRatePct: 0 | 5 | 12 | 18;
  taxablePaise: number;
  cgstPaise: number;
  sgstPaise: number;
  igstPaise: number;
  lineTotalPaise: number;
}

export interface PosInvoice {
  id: string;
  invoiceNo: string;
  date: string;
  customerName: string;
  customerType: 'STUDENT' | 'FACULTY_STAFF' | 'VISITOR' | 'COUNTER';
  channel: 'POS_COUNTER' | 'ONLINE_ORDER';
  supplyScope: SupplyScope;
  taxMode: TaxMode;
  registrationType: GstRegType;
  discountPaise: number;
  taxableTotalPaise: number;
  cgstTotalPaise: number;
  sgstTotalPaise: number;
  igstTotalPaise: number;
  grandTotalPaise: number;
  paymentMode: PaymentSplitMode;
  upiPaidPaise: number;
  cashPaidPaise: number;
  utrRef?: string;
  reprintCount: number;
  status: 'ISSUED' | 'CREDIT_NOTED';
  lines: PosInvoiceLine[];
  createdAt: string;
}

export interface PurchaseBill {
  id: string;
  billNo: string;
  date: string;
  supplierId: string;
  supplierName: string;
  supplierGstin: string;
  category: string;
  taxablePaise: number;
  gstRatePct: 0 | 5 | 12 | 18;
  cgstPaise: number;
  sgstPaise: number;
  totalPaise: number;
  itcEligible: boolean;
  paymentMode: 'CASH' | 'BANK' | 'CREDIT';
  description: string;
}

export interface SupplierRecord {
  id: string;
  name: string;
  gstin: string;
  contact: string;
  category: string;
  balancePayablePaise: number;
}

export interface RawMaterial {
  id: string;
  name: string;
  unit: string;
  currentStock: number;
  lowStockThreshold: number;
  unitCostPaise: number;
  supplierId: string;
  expiryDate: string;
}

export interface WastageLog {
  id: string;
  date: string;
  materialId: string;
  materialName: string;
  qty: number;
  unit: string;
  costPaise: number;
  reason: string;
}

export interface DishCostItem {
  ingredient: string;
  costPaise: number;
}

export interface DishCostingRecord {
  experienceId: string;
  dishName: string;
  category: string;
  sellingPricePaise: number;
  ingredients: DishCostItem[];
  packagingPaise: number;
  overheadPaise: number;
  primaryMaterialId?: string;
  qtyPerUnit?: number;
}

export interface SettlementRecord {
  id: string;
  date: string;
  gateway: string;
  onlineSalesPaise: number;
  gatewayFeePaise: number;
  expectedSettlementPaise: number;
  actualBankSettlementPaise: number;
  utrRef: string;
  status: 'MATCHED' | 'SHORTAGE' | 'EXCESS' | 'PENDING';
}

export interface DailyClosingRecord {
  id: string;
  date: string;
  cashierName: string;
  expectedCashPaise: number;
  countedCashPaise: number;
  upiTotalPaise: number;
  invoiceCount: number;
  variancePaise: number;
  closedAt: string;
}
