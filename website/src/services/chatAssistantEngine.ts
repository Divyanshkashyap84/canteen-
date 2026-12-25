import type { AppLanguage, CartEntry, MenuItem, PickupSlot } from '../types/canteen';

export interface AssistantAction {
  type: 'add_item' | 'remove_item' | 'select_slot' | 'set_language' | 'open_checkout' | 'open_track';
  item?: MenuItem;
  variantLabel?: string;
  variantDeltaInr?: number;
  addCheese?: boolean;
  jainPrep?: boolean;
  spiceLevel?: 'Mild' | 'Medium' | 'Spicy';
  quantity?: number;
  slot?: PickupSlot;
  language?: AppLanguage;
}

export interface ChatResponse {
  reply: string;
  suggestedItems: MenuItem[];
  suggestedSlots: PickupSlot[];
  executedTools: string[];
  showCheckoutCta?: boolean;
}

const ALIAS_MAP: Array<{ patterns: string[]; dishName: string; variant?: string }> = [
  { patterns: ['butter vadapav', 'butter vada pav', 'બટર વડાપાવ', 'बटर वड़ापाव'], dishName: 'Vadapav', variant: 'Butter' },
  { patterns: ['cheese vadapav', 'ચીઝ વડાપાવ', 'चीज़ वड़ापाव'], dishName: 'Vadapav', variant: 'Cheese' },
  { patterns: ['vadapav', 'vada pav', 'વડાપાવ', 'वड़ापाव'], dishName: 'Vadapav' },
  { patterns: ['dabeli', 'દાબેલી', 'दाबेली'], dishName: 'Dabeli' },
  { patterns: ['cheese maggi', 'ચીઝ મેગી', 'चीज़ मैगी'], dishName: 'Cheese Maggi' },
  { patterns: ['veg cheese maggi'], dishName: 'Veg Cheese Maggi' },
  { patterns: ['plain maggi', 'maggi', 'મેગી', 'मैगी'], dishName: 'Plain Maggi' },
  { patterns: ['cheese grill sandwich', 'grill sandwich', 'sandwich', 'સેન્ડવીચ', 'सैंडविच'], dishName: 'Cheese Grill Sandwich' },
  { patterns: ['tea', 'chai', 'ચા', 'चाय'], dishName: 'Tea' },
  { patterns: ['coffee', 'કોફી', 'कॉफी'], dishName: 'Coffee' },
  { patterns: ['regular puff', 'puff', 'પફ', 'पफ'], dishName: 'Regular Puff' },
  { patterns: ['samosa', 'સમોસા', 'समोसा'], dishName: 'Samosa' },
  { patterns: ['poha', 'પૌઆ', 'पोहा'], dishName: 'Poha' },
  { patterns: ['momos', 'મોમોઝ', 'मोमोज़'], dishName: 'Fried Momos' },
  { patterns: ['fries', 'french fries', 'ફ્રાઈસ', 'फ्राइज़'], dishName: 'French Fries' },
  { patterns: ['aloo paratha', 'paratha', 'પરાઠા', 'पराठा'], dishName: 'Aloo Paratha' },
  { patterns: ['pulav', 'પુલાવ', 'पुलाव'], dishName: 'Veg Pulav' },
  { patterns: ['burger', 'બર્ગર', 'बर्गर'], dishName: 'Aloo Tikki Burger' },
  { patterns: ['maska bun', 'bun', 'મસ્કા બન'], dishName: 'Butter Maska Bun' },
];

const WORD_NUMS: Record<string, number> = {
  one: 1, a: 1, ek: 1, એક: 1, एक: 1,
  two: 2, do: 2, be: 2, બે: 2, दो: 2,
  three: 3, teen: 3, tran: 3, ત્રણ: 3, तीन: 3,
  four: 4, char: 4, ચાર: 4, चार: 4,
  five: 5, panch: 5, પાંચ: 5, पांच: 5,
};

function extractQty(segment: string): number {
  const digitMatch = segment.match(/\b(\d{1,2})\b/);
  if (digitMatch) return Math.max(1, Math.min(20, parseInt(digitMatch[1], 10)));
  const tokens = segment.toLowerCase().split(/\s+/);
  for (const t of tokens) {
    if (WORD_NUMS[t]) return WORD_NUMS[t];
  }
  return 1;
}

function findMatchingDish(text: string, menu: MenuItem[]): { dish: MenuItem; variant?: string } | null {
  const lower = text.toLowerCase();
  // Exact dish name match (longest first to avoid "Maggi" matching before "Cheese Maggi")
  const sortedMenu = [...menu].sort((a, b) => b.name.length - a.name.length);
  for (const d of sortedMenu) {
    if (lower.includes(d.name.toLowerCase())) return { dish: d };
  }
  // Multilingual aliases
  for (const alias of ALIAS_MAP) {
    if (alias.patterns.some((p) => lower.includes(p.toLowerCase()))) {
      const found = menu.find((m) => m.name.toLowerCase() === alias.dishName.toLowerCase());
      if (found) return { dish: found, variant: alias.variant };
    }
  }
  return null;
}

/**
 * Strictly scoped deterministic conversational ordering engine.
 * - Executes ONLY narrow authorized functions against live menu & shared cart.
 * - NEVER invents items, prices, stock, payment confirmations, or order status.
 */
export function runChatOrderingEngine(params: {
  message: string;
  language: AppLanguage;
  menu: MenuItem[];
  slots: PickupSlot[];
  cart: CartEntry[];
  cartTotalInr: number;
  addCartItem: (action: {
    item: MenuItem;
    variantLabel: string;
    variantDeltaInr: number;
    addCheese: boolean;
    jainPrep: boolean;
    extraChutney: boolean;
    spiceLevel: 'Mild' | 'Medium' | 'Spicy';
    quantity: number;
  }) => void;
  removeByDishId: (dishId: string) => number;
  selectSlot: (slotId: string) => void;
  setLanguage: (lang: AppLanguage) => void;
}): ChatResponse {
  const { message, menu, slots, cart, cartTotalInr, addCartItem, removeByDishId, selectSlot, setLanguage } = params;
  const lower = message.trim().toLowerCase();
  const tools: string[] = [];

  // 1. Language switches
  if (lower.includes('gujarati') || lower.includes('ગુજરાતી')) {
    setLanguage('gu');
    return {
      reply: 'ગુજરાતી ભાષા પસંદ થઈ ગઈ છે! તમારે શું ઓર્ડર કરવું છે? દા.ત. "2 બટર વડાપાવ અને 1 ચા"',
      suggestedItems: menu.filter((m) => m.bestseller && m.available).slice(0, 4),
      suggestedSlots: [],
      executedTools: ['set_language(gu)'],
    };
  }
  if (lower.includes('hindi') || lower.includes('हिन्दी') || lower.includes('हिंदी')) {
    setLanguage('hi');
    return {
      reply: 'हिन्दी भाषा चुन ली गई है! बताएं क्या ऑर्डर करना है — जैसे "2 मैगी और 1 चाय"।',
      suggestedItems: menu.filter((m) => m.bestseller && m.available).slice(0, 4),
      suggestedSlots: [],
      executedTools: ['set_language(hi)'],
    };
  }
  if (lower.includes('english')) {
    setLanguage('en');
    return {
      reply: 'Switched to English! Tell me what you would like to order or your next break time.',
      suggestedItems: menu.filter((m) => m.bestseller && m.available).slice(0, 4),
      suggestedSlots: [],
      executedTools: ['set_language(en)'],
    };
  }

  // 2. Cart total query
  if (lower.includes('total') || lower.includes('bill') || lower.includes('kitna') || lower.includes('કેટલું')) {
    tools.push('get_cart_total()');
    const summary = cart.length
      ? cart.map((c) => `${c.quantity}× ${c.item.name}`).join(', ')
      : 'empty';
    return {
      reply: `Your shared cart is currently ${summary}. Estimated subtotal: ₹${cartTotalInr} (final price validated on server at checkout).`,
      suggestedItems: [],
      suggestedSlots: [],
      executedTools: tools,
      showCheckoutCta: cart.length > 0,
    };
  }

  // 3. Order status honesty check (never fabricates live kitchen progress!)
  if (lower.includes('ready') || lower.includes('status') || lower.includes('where is my order') || lower.includes('તૈયાર')) {
    tools.push('get_authorized_order_status()');
    return {
      reply: 'For your privacy, live order status is retrieved strictly via your pickup token and 4-digit PIN inside the Track tab. I never guess or invent kitchen status.',
      suggestedItems: [],
      suggestedSlots: [],
      executedTools: tools,
    };
  }

  // 4. Budget filter ("under 100", "below ₹60")
  const budgetMatch = lower.match(/(?:under|below|within|less than|<=?)\s*₹?\s*(\d{2,3})/);
  if (budgetMatch) {
    const cap = parseInt(budgetMatch[1], 10);
    tools.push(`search_menu(maxPrice=${cap})`);
    const matches = menu.filter((m) => m.available && m.priceInr <= cap).slice(0, 6);
    return {
      reply: matches.length
        ? `Here are ${matches.length} available dishes from the live menu under ₹${cap}:`
        : `No available dishes matched under ₹${cap}.`,
      suggestedItems: matches,
      suggestedSlots: [],
      executedTools: tools,
    };
  }

  // 5. Pickup slot selection ("pickup 11:00", "break at 11:30", "12:45")
  const timeMatch = lower.match(/\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b/);
  if ((lower.includes('pickup') || lower.includes('break') || lower.includes('slot') || lower.includes('time') || lower.includes('બ્રેક')) && timeMatch) {
    const hourNum = timeMatch[1].padStart(2, '0');
    const minNum = timeMatch[2] ?? '00';
    const needle = `${hourNum}:${minNum}`;
    tools.push(`get_available_pickup_slots(${needle})`);
    const matchedSlot = slots.find(
      (s) => s.slotStatus === 'OPEN' && (s.windowText.includes(needle) || s.label.toLowerCase().includes(needle))
    );
    if (matchedSlot) {
      selectSlot(matchedSlot.id);
      tools.push(`select_pickup_slot(${matchedSlot.id})`);
      return {
        reply: `Selected pickup slot: ${matchedSlot.label} (${matchedSlot.windowText}). Unlimited valid pre-orders are open for this slot!`,
        suggestedItems: [],
        suggestedSlots: [matchedSlot],
        executedTools: tools,
        showCheckoutCta: cart.length > 0,
      };
    }
    return {
      reply: `I couldn't find an open slot matching ${needle}. Choose from our currently open pickup slots below:`,
      suggestedItems: [],
      suggestedSlots: slots.filter((s) => s.slotStatus === 'OPEN'),
      executedTools: tools,
    };
  }

  // 6. Remove command ("remove tea", "delete maggi", "હટાવી")
  if (lower.includes('remove') || lower.includes('delete') || lower.includes('cancel') || lower.includes('હટાવ') || lower.includes('हटा')) {
    const hit = findMatchingDish(lower, menu);
    if (hit) {
      const removedQty = removeByDishId(hit.dish.id);
      tools.push(`remove_cart_item(${hit.dish.id})`);
      return {
        reply: removedQty > 0
          ? `Removed ${removedQty}× ${hit.dish.name} from your shared cart.`
          : `${hit.dish.name} wasn't in your cart.`,
        suggestedItems: [],
        suggestedSlots: [],
        executedTools: tools,
        showCheckoutCta: cart.length > 0,
      };
    }
  }

  // 7. Multi-item natural language add ("Add 2 Butter Vadapav and 1 Tea")
  const segments = lower.split(/\band\b|,|\+|અને|और/i).map((s) => s.trim()).filter(Boolean);
  const addedSummary: string[] = [];
  const unavailableSummary: string[] = [];
  const matchedCards: MenuItem[] = [];
  const wantCheese = lower.includes('extra cheese') || lower.includes('add cheese');
  const wantJain = lower.includes('jain') || lower.includes('જૈન') || lower.includes('जैन');
  const spice: 'Mild' | 'Medium' | 'Spicy' =
    lower.includes('less spicy') || lower.includes('mild') ? 'Mild' :
    lower.includes('extra spicy') || lower.includes('spicy') ? 'Spicy' : 'Medium';

  for (const seg of segments) {
    const hit = findMatchingDish(seg, menu);
    if (!hit) continue;
    if (!hit.dish.available) {
      unavailableSummary.push(hit.dish.name);
      continue;
    }
    const qty = extractQty(seg);
    let variantLabel = hit.dish.variants[0]?.label ?? 'Regular';
    let variantDelta = hit.dish.variants[0]?.priceDeltaInr ?? 0;
    if (hit.variant) {
      const vObj = hit.dish.variants.find((v) => v.label.toLowerCase() === hit.variant?.toLowerCase());
      if (vObj) {
        variantLabel = vObj.label;
        variantDelta = vObj.priceDeltaInr;
      }
    }
    const applyCheese = wantCheese && !variantLabel.toLowerCase().includes('cheese');
    const applyJain = wantJain && hit.dish.jainAvailable;
    addCartItem({
      item: hit.dish,
      variantLabel,
      variantDeltaInr: variantDelta,
      addCheese: applyCheese,
      jainPrep: applyJain,
      extraChutney: false,
      spiceLevel: spice,
      quantity: qty,
    });
    tools.push(`add_cart_item(${hit.dish.id}, qty=${qty}, variant=${variantLabel})`);
    const unitPrice = hit.dish.priceInr + variantDelta + (applyCheese ? 20 : 0);
    addedSummary.push(`${qty}× ${variantLabel !== 'Regular' ? `${variantLabel} ` : ''}${hit.dish.name} (₹${unitPrice * qty})`);
    matchedCards.push(hit.dish);
  }

  if (addedSummary.length > 0 || unavailableSummary.length > 0) {
    const parts: string[] = [];
    if (addedSummary.length > 0) parts.push(`Added to your shared cart: ${addedSummary.join(', ')}.`);
    if (unavailableSummary.length > 0) parts.push(`Currently sold out: ${unavailableSummary.join(', ')}.`);
    return {
      reply: parts.join(' '),
      suggestedItems: matchedCards,
      suggestedSlots: [],
      executedTools: tools,
      showCheckoutCta: addedSummary.length > 0,
    };
  }

  // 8. Fallback recommendation without inventing anything
  tools.push('search_menu(bestsellers)');
  return {
    reply: 'I can only act on real items in the Smart Canteen menu. Try: "Add 2 Butter Vadapav", "Add Cheese Maggi and Tea", "Food under ₹100", "Pickup 11:00 AM", or "Remove Tea".',
    suggestedItems: menu.filter((m) => m.bestseller && m.available).slice(0, 4),
    suggestedSlots: [],
    executedTools: tools,
  };
}
