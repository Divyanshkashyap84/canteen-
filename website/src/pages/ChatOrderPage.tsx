import { useState } from 'react';
import { motion } from 'framer-motion';
import { Send, ShoppingBag, Sparkles, Clock, Layers } from 'lucide-react';
import type { AppLanguage, MenuItem, PickupSlot } from '../types/canteen';
import { useCartStore } from '../stores/cartStore';
import { runChatOrderingEngine } from '../services/chatAssistantEngine';
import { FoodStudioModal } from '../studio/FoodStudioModal';

interface Message {
  id: string;
  role: 'assistant' | 'user';
  text: string;
  suggestedItems?: MenuItem[];
  suggestedSlots?: PickupSlot[];
  executedTools?: string[];
  showCheckoutCta?: boolean;
}

const QUICK_COMMANDS: Record<AppLanguage, string[]> = {
  en: ['Add 2 Butter Vadapav', 'Add Cheese Maggi and Tea', 'Food under ₹100', 'Pickup 11:00 AM', 'Remove Tea'],
  gu: ['2 બટર વડાપાવ અને 1 ચા', 'Food under ₹100', 'Pickup 11:00 AM', 'Remove Tea'],
  hi: ['2 बटर वड़ापाव और 1 चाय', 'Food under ₹100', 'Pickup 11:00 AM', 'Remove Tea'],
};

export function ChatOrderPage({
  menu,
  slots,
  onGoCart,
}: {
  menu: MenuItem[];
  slots: PickupSlot[];
  onGoCart: () => void;
}) {
  const { language, setLanguage, items, selectedSlotId, addItem, removeByDishId, setSlot, totalInr } = useCartStore();
  const [input, setInput] = useState('');
  const [studioDish, setStudioDish] = useState<MenuItem | null>(null);
  const [messages, setMessages] = useState<Message[]>([
    {
      id: 'welcome',
      role: 'assistant',
      text: 'Welcome to Smart Canteen! Tell me what you would like to eat or when your next break is. Both chat and visual ordering share your live cart.',
      suggestedItems: menu.filter((d) => d.bestseller && d.available).slice(0, 3),
    },
  ]);

  const selectedSlot = slots.find((s) => s.id === selectedSlotId) ?? null;

  function sendCommand(raw: string) {
    const clean = raw.trim();
    if (!clean) return;
    const userMsg: Message = { id: `u_${Date.now()}`, role: 'user', text: clean };
    const result = runChatOrderingEngine({
      message: clean,
      language,
      menu,
      slots,
      cart: items,
      cartTotalInr: totalInr(),
      addCartItem: addItem,
      removeByDishId,
      selectSlot: setSlot,
      setLanguage,
    });
    const botMsg: Message = {
      id: `a_${Date.now() + 1}`,
      role: 'assistant',
      text: result.reply,
      suggestedItems: result.suggestedItems,
      suggestedSlots: result.suggestedSlots,
      executedTools: result.executedTools,
      showCheckoutCta: result.showCheckoutCta,
    };
    setMessages((prev) => [...prev, userMsg, botMsg]);
    setInput('');
  }

  return (
    <div className="space-y-4 pb-28">
      <section className="rounded-card bg-forest p-4 text-white shadow-soft">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-sage text-forest">
              <Sparkles className="h-4 w-4" />
            </div>
            <div>
              <h1 className="text-base font-bold leading-tight">Smart Canteen Assistant</h1>
              <p className="text-[11px] text-sage/90">Local rule-based menu engine · Server AI endpoint pending deployment</p>
            </div>
          </div>
          <div className="flex rounded-full bg-white/10 p-1 text-xs font-bold">
            {(
              [
                ['en', 'English'],
                ['gu', 'ગુજરાતી'],
                ['hi', 'हिन्दी'],
              ] as const
            ).map(([code, label]) => (
              <button
                key={code}
                onClick={() => setLanguage(code)}
                className={`min-h-[34px] rounded-full px-3 transition ${
                  language === code ? 'bg-sage text-forest' : 'text-white/80'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>
      </section>

      <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1">
        {QUICK_COMMANDS[language].map((cmd) => (
          <button
            key={cmd}
            onClick={() => sendCommand(cmd)}
            className="min-h-[40px] shrink-0 rounded-full border border-forest/15 bg-white px-3.5 text-xs font-semibold text-forest shadow-sm transition active:scale-95"
          >
            {cmd}
          </button>
        ))}
      </div>

      <div className="space-y-3">
        {messages.map((msg) => (
          <motion.div
            key={msg.id}
            initial={{ opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
            className={`flex ${msg.role === 'user' ? 'justify-end' : 'justify-start'}`}
          >
            <div
              className={`max-w-[90%] space-y-2.5 rounded-2xl px-4 py-3 text-sm shadow-sm ${
                msg.role === 'user'
                  ? 'bg-forest text-white'
                  : 'border border-forest/10 bg-white text-forest'
              }`}
            >
              <p className="leading-relaxed">{msg.text}</p>

              {msg.executedTools && msg.executedTools.length > 0 && (
                <div className="flex flex-wrap gap-1">
                  {msg.executedTools.map((t) => (
                    <span
                      key={t}
                      className="rounded-md bg-sage/60 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-forest"
                    >
                      {t}
                    </span>
                  ))}
                </div>
              )}

              {msg.suggestedItems && msg.suggestedItems.length > 0 && (
                <div className="grid grid-cols-1 gap-2 pt-1 sm:grid-cols-2">
                  {msg.suggestedItems.map((dish) => (
                    <div key={dish.id} className="flex items-center gap-2 rounded-xl bg-cream p-2 ring-1 ring-forest/10">
                      <img
                        src={dish.imageUrl}
                        alt={dish.name}
                        className="h-11 w-11 shrink-0 rounded-lg object-cover"
                      />
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-xs font-bold text-forest">{dish.name}</p>
                        <p className="text-[11px] font-semibold text-orange">₹{dish.priceInr}</p>
                      </div>
                      <div className="flex shrink-0 gap-1">
                        <button
                          type="button"
                          onClick={() => setStudioDish(dish)}
                          aria-label={`Preview ${dish.name} in Food Studio`}
                          className="flex min-h-[36px] min-w-[36px] items-center justify-center rounded-lg border border-forest/15 bg-white text-forest transition active:scale-95"
                        >
                          <Layers className="h-3.5 w-3.5 text-orange" />
                        </button>
                        <button
                          type="button"
                          disabled={!dish.available}
                          onClick={() =>
                            addItem({
                              item: dish,
                              variantLabel: dish.variants[0]?.label ?? 'Regular',
                              variantDeltaInr: dish.variants[0]?.priceDeltaInr ?? 0,
                              addCheese: false,
                              jainPrep: false,
                              extraChutney: false,
                              spiceLevel: 'Medium',
                              quantity: 1,
                            })
                          }
                          className="min-h-[36px] rounded-lg bg-forest px-2.5 text-[11px] font-bold text-white transition active:scale-95 disabled:bg-forest/25"
                        >
                          Add +
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}

              {msg.suggestedSlots && msg.suggestedSlots.length > 0 && (
                <div className="flex flex-wrap gap-1.5 pt-1">
                  {msg.suggestedSlots.map((slot) => (
                    <button
                      key={slot.id}
                      onClick={() => setSlot(slot.id)}
                      className="inline-flex min-h-[38px] items-center gap-1 rounded-lg bg-sage px-2.5 text-xs font-bold text-forest"
                    >
                      <Clock className="h-3.5 w-3.5" /> {slot.label} ({slot.windowText})
                    </button>
                  ))}
                </div>
              )}

              {msg.showCheckoutCta && (
                <button
                  onClick={onGoCart}
                  className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-orange px-3.5 text-xs font-bold text-white transition active:scale-95"
                >
                  <ShoppingBag className="h-3.5 w-3.5" /> Review Cart & Checkout (₹{totalInr()})
                </button>
              )}
            </div>
          </motion.div>
        ))}
      </div>

      {/* Shared Live Cart Summary */}
      <section className="rounded-card bg-white p-4 ring-1 ring-forest/10">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-bold uppercase tracking-wider text-forest/60">Shared Live Cart</p>
            <p className="text-sm font-bold text-forest">
              {items.length === 0
                ? 'Your cart is empty.'
                : `${items.reduce((s, e) => s + e.quantity, 0)} item(s) · ₹${totalInr()}`}
            </p>
            <p className="text-xs text-forest/65">
              Pickup: {selectedSlot ? `${selectedSlot.label} (${selectedSlot.windowText})` : 'Not selected'}
            </p>
          </div>
          <button
            disabled={items.length === 0}
            onClick={onGoCart}
            className="min-h-[44px] rounded-xl bg-forest px-4 text-xs font-bold text-white disabled:bg-forest/25"
          >
            Continue
          </button>
        </div>
      </section>

      {/* Fixed Chat Input Bar */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          sendCommand(input);
        }}
        className="fixed bottom-[64px] left-0 right-0 z-20 mx-auto max-w-2xl px-4"
      >
        <div className="flex items-center gap-2 rounded-2xl border border-forest/15 bg-white p-1.5 shadow-float">
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Tell us what you'd like to order..."
            className="min-h-[44px] flex-1 bg-transparent px-3 text-sm outline-none placeholder:text-forest/45"
          />
          <button
            type="submit"
            aria-label="Send ordering message"
            className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-forest text-white transition active:scale-95"
          >
            <Send className="h-4 w-4" />
          </button>
        </div>
      </form>

      {studioDish && (
        <FoodStudioModal
          menuItem={studioDish}
          allMenuItems={menu}
          onClose={() => setStudioDish(null)}
        />
      )}
    </div>
  );
}
