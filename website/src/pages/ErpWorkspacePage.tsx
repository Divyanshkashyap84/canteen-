import { useState } from 'react';
import {
  LayoutDashboard,
  ReceiptText,
  BookOpen,
  Landmark,
  Boxes,
  Scale,
  Sparkles,
  ArrowLeft,
  RotateCcw,
  ShieldAlert,
} from 'lucide-react';
import { useErpStore } from '../erp/erpStore';
import { ErpDashboardView } from '../erp/components/ErpDashboardView';
import { ErpPosView } from '../erp/components/ErpPosView';
import { ErpGstView } from '../erp/components/ErpGstView';
import { ErpAccountingView } from '../erp/components/ErpAccountingView';
import { ErpInventoryCostingView } from '../erp/components/ErpInventoryCostingView';
import { ErpReconciliationView } from '../erp/components/ErpReconciliationView';
import { ErpBiAssistantView } from '../erp/components/ErpBiAssistantView';

type ErpSection = 'overview' | 'pos' | 'accounting' | 'gst' | 'inventory' | 'reconcile' | 'bi';

const NAV_GROUPS: Array<{
  title: string;
  items: Array<{ id: ErpSection; label: string; icon: typeof LayoutDashboard }>;
}> = [
  {
    title: 'Business Overview',
    items: [
      { id: 'overview', label: 'Revenue Dashboard', icon: LayoutDashboard },
      { id: 'bi', label: 'Smart Canteen BI', icon: Sparkles },
    ],
  },
  {
    title: 'Operations & Billing',
    items: [{ id: 'pos', label: 'POS & Invoices', icon: ReceiptText }],
  },
  {
    title: 'Finance & Accounts',
    items: [
      { id: 'accounting', label: 'Accounting Ledgers', icon: BookOpen },
      { id: 'reconcile', label: 'Bank Reconciliation', icon: Scale },
    ],
  },
  {
    title: 'GST & Compliance',
    items: [{ id: 'gst', label: 'GST Compliance', icon: Landmark }],
  },
  {
    title: 'Inventory & Costing',
    items: [{ id: 'inventory', label: 'Stock & 84 Costings', icon: Boxes }],
  },
];

export function ErpWorkspacePage({ onExit }: { onExit: () => void }) {
  const [section, setSection] = useState<ErpSection>('overview');
  const resetDemoData = useErpStore((s) => s.resetDemoData);

  const flatItems = NAV_GROUPS.flatMap((g) => g.items);

  return (
    <div className="min-h-screen bg-cream text-ink">
      <div className="mx-auto flex max-w-7xl flex-col lg:flex-row">
        {/* Desktop Sidebar */}
        <aside className="hidden min-h-screen w-64 shrink-0 flex-col justify-between bg-forest p-5 text-white lg:flex">
          <div>
            <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-orange">
              DSCYBER Smart Canteen OS
            </p>
            <h1 className="mt-1 font-heading text-xl font-bold">ERP &amp; Accounts</h1>
            <p className="text-[11px] text-white/60">One platform. Every rupee.</p>

            <nav className="mt-6 space-y-5">
              {NAV_GROUPS.map((group) => (
                <div key={group.title}>
                  <p className="mb-1.5 px-2 text-[10px] font-bold uppercase tracking-wider text-white/45">
                    {group.title}
                  </p>
                  <div className="space-y-1">
                    {group.items.map(({ id, label, icon: Icon }) => (
                      <button
                        key={id}
                        type="button"
                        onClick={() => setSection(id)}
                        className={`flex min-h-[40px] w-full items-center gap-2.5 rounded-xl px-3 text-xs font-bold transition ${
                          section === id
                            ? 'bg-orange text-white shadow-sm'
                            : 'text-white/75 hover:bg-white/10 hover:text-white'
                        }`}
                      >
                        <Icon className="h-4 w-4" /> {label}
                      </button>
                    ))}
                  </div>
                </div>
              ))}
            </nav>
          </div>

          <div className="space-y-2 border-t border-white/10 pt-4">
            <button
              type="button"
              onClick={resetDemoData}
              className="flex min-h-[38px] w-full items-center gap-2 rounded-xl bg-white/10 px-3 text-xs font-semibold text-white/85 hover:bg-white/15"
            >
              <RotateCcw className="h-3.5 w-3.5" /> Reset Sample Ledger
            </button>
            <button
              type="button"
              onClick={onExit}
              className="flex min-h-[40px] w-full items-center gap-2 rounded-xl bg-sage px-3 text-xs font-bold text-forest"
            >
              <ArrowLeft className="h-4 w-4" /> Student Website
            </button>
          </div>
        </aside>

        {/* Main Content */}
        <div className="min-w-0 flex-1 p-4 lg:p-6">
          {/* Mobile Header */}
          <div className="mb-4 flex flex-wrap items-center justify-between gap-2 lg:hidden">
            <div>
              <p className="text-[10px] font-bold uppercase tracking-widest text-orange">DSCYBER ERP OS</p>
              <h1 className="font-heading text-lg font-bold text-forest">Canteen Accounts &amp; GST</h1>
            </div>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={resetDemoData}
                aria-label="Reset sample ledger"
                className="flex min-h-[38px] items-center gap-1 rounded-xl bg-white px-2.5 text-xs font-bold text-forest ring-1 ring-forest/10"
              >
                <RotateCcw className="h-3.5 w-3.5" />
              </button>
              <button
                type="button"
                onClick={onExit}
                className="flex min-h-[38px] items-center gap-1 rounded-xl bg-forest px-3 text-xs font-bold text-white"
              >
                <ArrowLeft className="h-3.5 w-3.5" /> Menu
              </button>
            </div>
          </div>

          {/* Mobile Horizontal Nav */}
          <div className="no-scrollbar mb-4 flex gap-1.5 overflow-x-auto pb-1 lg:hidden">
            {flatItems.map(({ id, label, icon: Icon }) => (
              <button
                key={id}
                type="button"
                onClick={() => setSection(id)}
                className={`inline-flex min-h-[38px] shrink-0 items-center gap-1.5 rounded-full px-3.5 text-xs font-bold ${
                  section === id ? 'bg-forest text-white' : 'bg-white text-forest ring-1 ring-forest/10'
                }`}
              >
                <Icon className="h-3.5 w-3.5" /> {label}
              </button>
            ))}
          </div>

          {/* Honest Evaluation Disclaimer Banner */}
          <div className="mb-4 flex items-start gap-2 rounded-2xl border border-orange/35 bg-white p-3 text-xs text-forest shadow-soft">
            <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-orange" />
            <span>
              <strong>Local evaluation ERP workspace:</strong> All entries use sample seed records stored locally in your browser. Double-entry math, GST splits, CSV/JSON exports, and 58mm/80mm print views are live; server RBAC, Supabase PostgreSQL persistence (`backend/erp_schema_extension.sql`), CA tax approval, and live Paytm/bank feeds are required before production billing.
            </span>
          </div>

          {section === 'overview' && <ErpDashboardView onNavigate={(t) => setSection(t as ErpSection)} />}
          {section === 'pos' && <ErpPosView />}
          {section === 'gst' && <ErpGstView />}
          {section === 'accounting' && <ErpAccountingView />}
          {section === 'inventory' && <ErpInventoryCostingView />}
          {section === 'reconcile' && <ErpReconciliationView />}
          {section === 'bi' && <ErpBiAssistantView />}
        </div>
      </div>
    </div>
  );
}
