import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import { buildSeedErpState } from './erpSeed';
import { computeGstBreakdown } from './gstEngine';
import type {
  DailyClosingRecord,
  DishCostingRecord,
  GstConfig,
  JournalLine,
  JournalVoucher,
  PaymentSplitMode,
  PosInvoice,
  PosInvoiceLine,
  PurchaseBill,
  RawMaterial,
  SettlementRecord,
  SupplierRecord,
  SupplyScope,
  WastageLog,
} from './types';

interface ErpState {
  gstConfig: GstConfig;
  nextInvoiceSeq: number;
  nextVoucherSeq: number;
  invoices: PosInvoice[];
  vouchers: JournalVoucher[];
  purchases: PurchaseBill[];
  suppliers: SupplierRecord[];
  materials: RawMaterial[];
  wastage: WastageLog[];
  dishCostings: DishCostingRecord[];
  settlements: SettlementRecord[];
  dailyClosings: DailyClosingRecord[];

  updateGstConfig: (patch: Partial<GstConfig>) => void;
  createPosInvoice: (params: {
    customerName: string;
    customerType: PosInvoice['customerType'];
    channel: PosInvoice['channel'];
    supplyScope: SupplyScope;
    discountPaise: number;
    paymentMode: PaymentSplitMode;
    upiPaidPaise: number;
    cashPaidPaise: number;
    utrRef?: string;
    cart: Array<{ experienceId: string; dishName: string; category: string; unitPricePaise: number; quantity: number }>;
  }) => PosInvoice;
  reprintInvoice: (invoiceId: string) => void;
  issueCreditNote: (invoiceId: string) => void;
  recordPurchaseOrExpense: (params: {
    billNo: string;
    supplierId: string;
    category: string;
    amountPaise: number;
    gstRatePct: 0 | 5 | 12 | 18;
    itcEligible: boolean;
    paymentMode: 'CASH' | 'BANK' | 'CREDIT';
    description: string;
  }) => void;
  recordManualVoucher: (params: {
    type: JournalVoucher['type'];
    narration: string;
    debitAccountCode: string;
    creditAccountCode: string;
    amountPaise: number;
  }) => void;
  recordWastage: (params: { materialId: string; qty: number; reason: string }) => void;
  recordSettlement: (params: {
    gateway: string;
    onlineSalesPaise: number;
    gatewayFeePaise: number;
    actualBankSettlementPaise: number;
    utrRef: string;
  }) => void;
  closeCashierDay: (params: { cashierName: string; countedCashPaise: number }) => void;
  resetDemoData: () => void;
}

const todayIso = () => new Date().toISOString().slice(0, 10);
const padSeq = (n: number) => String(n).padStart(4, '0');

export const useErpStore = create<ErpState>()(
  persist(
    (set, get) => ({
      ...buildSeedErpState(),

      updateGstConfig: (patch) =>
        set((state) => ({ gstConfig: { ...state.gstConfig, ...patch } })),

      createPosInvoice: (params) => {
        const state = get();
        const cfg = state.gstConfig;
        const invoiceNo = `${cfg.invoicePrefix}${padSeq(state.nextInvoiceSeq)}`;
        const voucherNo = `JV-${padSeq(state.nextVoucherSeq)}`;
        const date = todayIso();

        const rawGrossTotal = params.cart.reduce((s, c) => s + c.unitPricePaise * c.quantity, 0);
        const safeDiscount = Math.min(rawGrossTotal, Math.max(0, Math.round(params.discountPaise)));

        const lines: PosInvoiceLine[] = params.cart.map((c) => {
          const lineGross = c.unitPricePaise * c.quantity;
          const share = rawGrossTotal > 0 ? Math.round((safeDiscount * lineGross) / rawGrossTotal) : 0;
          const netGross = Math.max(0, lineGross - share);
          const g = computeGstBreakdown({
            amountPaise: netGross,
            ratePct: cfg.defaultRatePct,
            taxMode: cfg.taxMode,
            supplyScope: params.supplyScope,
            registrationType: cfg.registrationType,
          });
          return {
            experienceId: c.experienceId,
            dishName: c.dishName,
            category: c.category,
            hsnSac: cfg.defaultHsnSac,
            quantity: c.quantity,
            unitPricePaise: c.unitPricePaise,
            grossPaise: netGross,
            gstRatePct: cfg.registrationType === 'REGULAR' ? cfg.defaultRatePct : 0,
            taxablePaise: g.taxablePaise,
            cgstPaise: g.cgstPaise,
            sgstPaise: g.sgstPaise,
            igstPaise: g.igstPaise,
            lineTotalPaise: g.grandTotalPaise,
          };
        });

        const taxableTotalPaise = lines.reduce((s, l) => s + l.taxablePaise, 0);
        const cgstTotalPaise = lines.reduce((s, l) => s + l.cgstPaise, 0);
        const sgstTotalPaise = lines.reduce((s, l) => s + l.sgstPaise, 0);
        const igstTotalPaise = lines.reduce((s, l) => s + l.igstPaise, 0);
        const grandTotalPaise = lines.reduce((s, l) => s + l.lineTotalPaise, 0);

        const cashPaidPaise =
          params.paymentMode === 'CASH'
            ? grandTotalPaise
            : params.paymentMode === 'SPLIT'
              ? Math.min(grandTotalPaise, Math.max(0, params.cashPaidPaise))
              : 0;
        const upiPaidPaise =
          params.paymentMode === 'UPI'
            ? grandTotalPaise
            : params.paymentMode === 'SPLIT'
              ? Math.max(0, grandTotalPaise - cashPaidPaise)
              : 0;

        const invoice: PosInvoice = {
          id: `inv_${state.nextInvoiceSeq}_${Date.now()}`,
          invoiceNo,
          date,
          customerName: params.customerName.trim() || 'Walk-in Counter',
          customerType: params.customerType,
          channel: params.channel,
          supplyScope: params.supplyScope,
          taxMode: cfg.taxMode,
          registrationType: cfg.registrationType,
          discountPaise: safeDiscount,
          taxableTotalPaise,
          cgstTotalPaise,
          sgstTotalPaise,
          igstTotalPaise,
          grandTotalPaise,
          paymentMode: params.paymentMode,
          upiPaidPaise,
          cashPaidPaise,
          utrRef: params.utrRef,
          reprintCount: 0,
          status: 'ISSUED',
          lines,
          createdAt: new Date().toISOString(),
        };

        // Post strictly balanced double-entry Sales Journal Voucher
        const jvLines: JournalLine[] = [];
        if (cashPaidPaise > 0) jvLines.push({ accountCode: '1010', debitPaise: cashPaidPaise, creditPaise: 0 });
        if (upiPaidPaise > 0) jvLines.push({ accountCode: '1020', debitPaise: upiPaidPaise, creditPaise: 0 });
        if (cashPaidPaise === 0 && upiPaidPaise === 0 && grandTotalPaise > 0) {
          jvLines.push({ accountCode: '1020', debitPaise: grandTotalPaise, creditPaise: 0, note: 'Pending settlement' });
        }
        if (taxableTotalPaise > 0) jvLines.push({ accountCode: '4010', debitPaise: 0, creditPaise: taxableTotalPaise });
        if (cgstTotalPaise > 0) jvLines.push({ accountCode: '2010', debitPaise: 0, creditPaise: cgstTotalPaise });
        if (sgstTotalPaise > 0) jvLines.push({ accountCode: '2020', debitPaise: 0, creditPaise: sgstTotalPaise });
        if (igstTotalPaise > 0) jvLines.push({ accountCode: '2030', debitPaise: 0, creditPaise: igstTotalPaise });

        const voucher: JournalVoucher = {
          id: `jv_${state.nextVoucherSeq}_${Date.now()}`,
          voucherNo,
          type: 'SALES',
          date,
          narration: `POS Invoice ${invoiceNo} (${invoice.customerName})`,
          referenceId: invoice.id,
          lines: jvLines,
          createdAt: invoice.createdAt,
        };

        // Auto-deduct mapped raw materials when stock exists
        const updatedMaterials = state.materials.map((mat) => {
          let deduct = 0;
          for (const line of params.cart) {
            const recipe = state.dishCostings.find((d) => d.experienceId === line.experienceId);
            if (recipe?.primaryMaterialId === mat.id) {
              deduct += (recipe.qtyPerUnit ?? 0.25) * line.quantity;
            }
          }
          if (deduct <= 0) return mat;
          return { ...mat, currentStock: Math.max(0, Number((mat.currentStock - deduct).toFixed(2))) };
        });

        set({
          nextInvoiceSeq: state.nextInvoiceSeq + 1,
          nextVoucherSeq: state.nextVoucherSeq + 1,
          invoices: [invoice, ...state.invoices],
          vouchers: [voucher, ...state.vouchers],
          materials: updatedMaterials,
        });

        return invoice;
      },

      reprintInvoice: (invoiceId) =>
        set((state) => ({
          invoices: state.invoices.map((i) =>
            i.id === invoiceId ? { ...i, reprintCount: i.reprintCount + 1 } : i
          ),
        })),

      issueCreditNote: (invoiceId) => {
        const state = get();
        const target = state.invoices.find((i) => i.id === invoiceId && i.status === 'ISSUED');
        if (!target) return;
        const voucherNo = `CN-${padSeq(state.nextVoucherSeq)}`;
        const jvLines: JournalLine[] = [];
        if (target.taxableTotalPaise > 0) jvLines.push({ accountCode: '4020', debitPaise: target.taxableTotalPaise, creditPaise: 0 });
        if (target.cgstTotalPaise > 0) jvLines.push({ accountCode: '2010', debitPaise: target.cgstTotalPaise, creditPaise: 0 });
        if (target.sgstTotalPaise > 0) jvLines.push({ accountCode: '2020', debitPaise: target.sgstTotalPaise, creditPaise: 0 });
        if (target.igstTotalPaise > 0) jvLines.push({ accountCode: '2030', debitPaise: target.igstTotalPaise, creditPaise: 0 });
        if (target.cashPaidPaise > 0) jvLines.push({ accountCode: '1010', debitPaise: 0, creditPaise: target.cashPaidPaise });
        if (target.upiPaidPaise > 0) jvLines.push({ accountCode: '1020', debitPaise: 0, creditPaise: target.upiPaidPaise });
        if (target.cashPaidPaise === 0 && target.upiPaidPaise === 0 && target.grandTotalPaise > 0) {
          jvLines.push({ accountCode: '1020', debitPaise: 0, creditPaise: target.grandTotalPaise, note: 'Reversal of pending settlement' });
        }

        const creditVoucher: JournalVoucher = {
          id: `jv_cn_${state.nextVoucherSeq}_${Date.now()}`,
          voucherNo,
          type: 'CREDIT_NOTE',
          date: todayIso(),
          narration: `Credit Note / Refund for ${target.invoiceNo}`,
          referenceId: target.id,
          lines: jvLines,
          createdAt: new Date().toISOString(),
        };

        set({
          nextVoucherSeq: state.nextVoucherSeq + 1,
          invoices: state.invoices.map((i) => (i.id === invoiceId ? { ...i, status: 'CREDIT_NOTED' } : i)),
          vouchers: [creditVoucher, ...state.vouchers],
        });
      },

      recordPurchaseOrExpense: (params) => {
        const state = get();
        const sup = state.suppliers.find((s) => s.id === params.supplierId) ?? state.suppliers[0];
        const g = computeGstBreakdown({
          amountPaise: params.amountPaise,
          ratePct: params.gstRatePct,
          taxMode: 'INCLUSIVE',
          supplyScope: 'INTRA_STATE',
          registrationType: 'REGULAR',
        });
        const bill: PurchaseBill = {
          id: `pb_${Date.now()}`,
          billNo: params.billNo.trim() || `BILL-${Date.now().toString().slice(-4)}`,
          date: todayIso(),
          supplierId: sup.id,
          supplierName: sup.name,
          supplierGstin: sup.gstin,
          category: params.category,
          taxablePaise: g.taxablePaise,
          gstRatePct: params.gstRatePct,
          cgstPaise: g.cgstPaise,
          sgstPaise: g.sgstPaise,
          totalPaise: g.grandTotalPaise,
          itcEligible: params.itcEligible && sup.gstin !== 'UNREGISTERED',
          paymentMode: params.paymentMode,
          description: params.description.trim() || params.category,
        };
        const expCode =
          params.category === 'Gas & Utilities'
            ? '5020'
            : params.category === 'Packaging & Disposables'
              ? '5030'
              : params.category === 'Staff Wages'
                ? '5040'
                : '5010';
        const voucher: JournalVoucher = {
          id: `jv_pb_${Date.now()}`,
          voucherNo: `JV-${padSeq(state.nextVoucherSeq)}`,
          type: 'PURCHASE',
          date: bill.date,
          narration: `${bill.category}: ${bill.billNo} (${bill.supplierName})`,
          referenceId: bill.id,
          createdAt: new Date().toISOString(),
          lines: [
            { accountCode: expCode, debitPaise: g.taxablePaise, creditPaise: 0 },
            ...(g.cgstPaise > 0 ? [{ accountCode: '1110', debitPaise: g.cgstPaise, creditPaise: 0 }] : []),
            ...(g.sgstPaise > 0 ? [{ accountCode: '1120', debitPaise: g.sgstPaise, creditPaise: 0 }] : []),
            {
              accountCode: params.paymentMode === 'CASH' ? '1010' : params.paymentMode === 'BANK' ? '1020' : '2100',
              debitPaise: 0,
              creditPaise: g.grandTotalPaise,
            },
          ],
        };
        set({
          nextVoucherSeq: state.nextVoucherSeq + 1,
          purchases: [bill, ...state.purchases],
          vouchers: [voucher, ...state.vouchers],
          suppliers: state.suppliers.map((s) =>
            s.id === sup.id && params.paymentMode === 'CREDIT'
              ? { ...s, balancePayablePaise: s.balancePayablePaise + g.grandTotalPaise }
              : s
          ),
        });
      },

      recordManualVoucher: ({ type, narration, debitAccountCode, creditAccountCode, amountPaise }) => {
        if (amountPaise <= 0 || debitAccountCode === creditAccountCode) return;
        const state = get();
        const voucher: JournalVoucher = {
          id: `jv_m_${Date.now()}`,
          voucherNo: `JV-${padSeq(state.nextVoucherSeq)}`,
          type,
          date: todayIso(),
          narration: narration.trim() || `${type} Voucher`,
          createdAt: new Date().toISOString(),
          lines: [
            { accountCode: debitAccountCode, debitPaise: Math.round(amountPaise), creditPaise: 0 },
            { accountCode: creditAccountCode, debitPaise: 0, creditPaise: Math.round(amountPaise) },
          ],
        };
        set({
          nextVoucherSeq: state.nextVoucherSeq + 1,
          vouchers: [voucher, ...state.vouchers],
        });
      },

      recordWastage: ({ materialId, qty, reason }) => {
        const state = get();
        const mat = state.materials.find((m) => m.id === materialId);
        if (!mat || qty <= 0) return;
        const costPaise = Math.round(qty * mat.unitCostPaise);
        const log: WastageLog = {
          id: `w_${Date.now()}`,
          date: todayIso(),
          materialId: mat.id,
          materialName: mat.name,
          qty,
          unit: mat.unit,
          costPaise,
          reason: reason.trim() || 'Recorded spoilage',
        };
        const voucher: JournalVoucher = {
          id: `jv_w_${Date.now()}`,
          voucherNo: `JV-${padSeq(state.nextVoucherSeq)}`,
          type: 'JOURNAL',
          date: log.date,
          narration: `Wastage: ${qty} ${mat.unit} ${mat.name} (${log.reason})`,
          createdAt: new Date().toISOString(),
          lines: [
            { accountCode: '5050', debitPaise: costPaise, creditPaise: 0 },
            { accountCode: '1010', debitPaise: 0, creditPaise: costPaise, note: 'Inventory write-down proxy' },
          ],
        };
        set({
          nextVoucherSeq: state.nextVoucherSeq + 1,
          materials: state.materials.map((m) =>
            m.id === mat.id ? { ...m, currentStock: Math.max(0, Number((m.currentStock - qty).toFixed(2))) } : m
          ),
          wastage: [log, ...state.wastage],
          vouchers: [voucher, ...state.vouchers],
        });
      },

      recordSettlement: ({ gateway, onlineSalesPaise, gatewayFeePaise, actualBankSettlementPaise, utrRef }) => {
        const expected = Math.max(0, onlineSalesPaise - gatewayFeePaise);
        const diff = actualBankSettlementPaise - expected;
        const status: SettlementRecord['status'] = diff === 0 ? 'MATCHED' : diff < 0 ? 'SHORTAGE' : 'EXCESS';
        const rec: SettlementRecord = {
          id: `set_${Date.now()}`,
          date: todayIso(),
          gateway: gateway.trim() || 'Paytm UPI',
          onlineSalesPaise,
          gatewayFeePaise,
          expectedSettlementPaise: expected,
          actualBankSettlementPaise,
          utrRef: utrRef.trim() || `UTR-${Date.now().toString().slice(-6)}`,
          status,
        };
        const state = get();
        const feeVoucher: JournalVoucher[] =
          gatewayFeePaise > 0
            ? [
                {
                  id: `jv_fee_${Date.now()}`,
                  voucherNo: `JV-${padSeq(state.nextVoucherSeq)}`,
                  type: 'PAYMENT',
                  date: rec.date,
                  narration: `Gateway fee — ${rec.gateway} (${rec.utrRef})`,
                  createdAt: new Date().toISOString(),
                  lines: [
                    { accountCode: '5060', debitPaise: gatewayFeePaise, creditPaise: 0 },
                    { accountCode: '1020', debitPaise: 0, creditPaise: gatewayFeePaise },
                  ],
                },
              ]
            : [];
        set({
          nextVoucherSeq: state.nextVoucherSeq + feeVoucher.length,
          settlements: [rec, ...state.settlements],
          vouchers: [...feeVoucher, ...state.vouchers],
        });
      },

      closeCashierDay: ({ cashierName, countedCashPaise }) => {
        const state = get();
        const date = todayIso();
        const todays = state.invoices.filter((i) => i.date === date && i.status === 'ISSUED');
        const expectedCashPaise = todays.reduce((s, i) => s + i.cashPaidPaise, 0);
        const upiTotalPaise = todays.reduce((s, i) => s + i.upiPaidPaise, 0);
        const rec: DailyClosingRecord = {
          id: `cls_${Date.now()}`,
          date,
          cashierName: cashierName.trim() || 'Counter Cashier',
          expectedCashPaise,
          countedCashPaise,
          upiTotalPaise,
          invoiceCount: todays.length,
          variancePaise: countedCashPaise - expectedCashPaise,
          closedAt: new Date().toISOString(),
        };
        set({ dailyClosings: [rec, ...state.dailyClosings] });
      },

      resetDemoData: () => set(buildSeedErpState()),
    }),
    { name: 'su_smart_canteen_erp_v1' }
  )
);
