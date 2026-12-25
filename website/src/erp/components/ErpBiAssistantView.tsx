import { useState } from 'react';
import { Sparkles, Send, ShieldCheck } from 'lucide-react';
import { useErpStore } from '../erpStore';
import { BI_QUICK_PROMPTS, runBusinessIntelligenceQuery, type BiAnswer } from '../biEngine';

export function ErpBiAssistantView() {
  const { invoices, purchases, materials, wastage, dishCostings, settlements, gstConfig } = useErpStore();
  const [question, setQuestion] = useState('');
  const [history, setHistory] = useState<Array<{ q: string; a: BiAnswer }>>([
    {
      q: 'Prepare accountant review report',
      a: runBusinessIntelligenceQuery('Prepare accountant review report', {
        invoices,
        purchases,
        materials,
        wastage,
        dishCostings,
        settlements,
        gstConfig,
      }),
    },
  ]);

  function ask(raw: string) {
    const clean = raw.trim();
    if (!clean) return;
    const ans = runBusinessIntelligenceQuery(clean, {
      invoices,
      purchases,
      materials,
      wastage,
      dishCostings,
      settlements,
      gstConfig,
    });
    setHistory((prev) => [{ q: clean, a: ans }, ...prev]);
    setQuestion('');
  }

  return (
    <div className="space-y-4">
      <section className="rounded-2xl bg-forest p-4 text-white shadow-soft">
        <div className="flex items-center gap-2">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-orange text-white">
            <Sparkles className="h-4 w-4" />
          </div>
          <div>
            <h3 className="font-heading text-base font-bold">Smart Canteen BI Assistant</h3>
            <p className="text-[11px] text-white/75">Local read-only analytics over live ERP records · Server LLM endpoint pending deployment</p>
          </div>
        </div>
        <div className="mt-3 flex flex-wrap gap-1.5">
          {BI_QUICK_PROMPTS.map((p) => (
            <button
              key={p}
              type="button"
              onClick={() => ask(p)}
              className="min-h-[34px] rounded-full bg-white/10 px-3 text-[11px] font-semibold text-white/90 transition hover:bg-white/20"
            >
              {p}
            </button>
          ))}
        </div>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            ask(question);
          }}
          className="mt-3 flex gap-2"
        >
          <input
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            placeholder="Ask about profit margins, GST liability, wastage, or stock..."
            className="min-h-[42px] flex-1 rounded-xl bg-white/10 px-3 text-xs text-white placeholder:text-white/50 outline-none ring-1 ring-white/20"
          />
          <button type="submit" aria-label="Ask BI Assistant" className="flex h-[42px] w-[42px] items-center justify-center rounded-xl bg-orange text-white">
            <Send className="h-4 w-4" />
          </button>
        </form>
      </section>

      <div className="space-y-3">
        {history.map((item, idx) => (
          <article key={idx} className="space-y-2.5 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-forest/10 text-xs">
            <p className="text-[11px] font-bold text-orange">Q: {item.q}</p>
            <h4 className="font-heading text-sm font-bold text-forest">{item.a.title}</h4>
            <p className="leading-relaxed text-forest/80">{item.a.body}</p>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
              {item.a.metrics.map((m) => (
                <div key={m.label} className="rounded-xl bg-cream px-3 py-2">
                  <p className="text-[10px] font-semibold text-forest/60">{m.label}</p>
                  <p className="font-heading text-sm font-bold text-forest">{m.value}</p>
                </div>
              ))}
            </div>
            <p className="inline-flex items-center gap-1 text-[10px] text-forest/55">
              <ShieldCheck className="h-3.5 w-3.5 text-brandGreen" /> {item.a.disclaimer}
            </p>
          </article>
        ))}
      </div>
    </div>
  );
}
