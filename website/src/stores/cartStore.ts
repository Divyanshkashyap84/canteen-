import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import type { AppLanguage, CartEntry, GuestIdentity, MenuItem } from '../types/canteen';
import { lineTotalInr, lineTotalPaise } from '../types/canteen';

interface CartStore {
  language: AppLanguage;
  items: CartEntry[];
  favouriteIds: string[];
  selectedSlotId: string | null;
  recentTokens: Array<{ tokenCode: string; slotLabel: string; totalInr: number; createdAt: string }>;
  identity: GuestIdentity;
  setLanguage: (lang: AppLanguage) => void;
  toggleFavourite: (dishId: string) => void;
  addItem: (params: {
    item: MenuItem;
    variantLabel: string;
    variantDeltaInr: number;
    addCheese: boolean;
    jainPrep: boolean;
    extraChutney: boolean;
    spiceLevel: 'Mild' | 'Medium' | 'Spicy';
    quantity: number;
  }) => void;
  increment: (key: string) => void;
  decrement: (key: string) => void;
  removeByDishId: (dishId: string) => number;
  clearCart: () => void;
  setSlot: (slotId: string) => void;
  setIdentity: (identity: GuestIdentity) => void;
  recordRecentToken: (entry: { tokenCode: string; slotLabel: string; totalInr: number }) => void;
  totalPaise: () => number;
  totalInr: () => number;
  totalCount: () => number;
}

const defaultIdentity: GuestIdentity = {
  customerType: 'STUDENT',
  fullName: '',
  mobileNumber: '',
  email: '',
  enrollmentNo: '',
  studentIdNo: '',
  course: 'Computer Engineering',
  semester: '1',
};

export const useCartStore = create<CartStore>()(
  persist(
    (set, get) => ({
      language: 'en',
      items: [],
      favouriteIds: [],
      selectedSlotId: null,
      recentTokens: [],
      identity: defaultIdentity,
      setLanguage: (language) => set({ language }),
      toggleFavourite: (dishId) =>
        set((state) => ({
          favouriteIds: state.favouriteIds.includes(dishId)
            ? state.favouriteIds.filter((id) => id !== dishId)
            : [...state.favouriteIds, dishId],
        })),
      addItem: ({ item, variantLabel, variantDeltaInr, addCheese, jainPrep, extraChutney, spiceLevel, quantity }) => {
        const key = `${item.id}|${variantLabel}|${addCheese}|${jainPrep}|${extraChutney}|${spiceLevel}`;
        set((state) => {
          const existing = state.items.find((e) => e.key === key);
          if (existing) {
            return {
              items: state.items.map((e) =>
                e.key === key ? { ...e, quantity: Math.min(20, e.quantity + quantity) } : e
              ),
            };
          }
          return {
            items: [
              ...state.items,
              { key, item, variantLabel, variantDeltaInr, addCheese, jainPrep, extraChutney, spiceLevel, quantity },
            ],
          };
        });
      },
      increment: (key) =>
        set((state) => ({
          items: state.items.map((e) => (e.key === key ? { ...e, quantity: Math.min(20, e.quantity + 1) } : e)),
        })),
      decrement: (key) =>
        set((state) => ({
          items: state.items
            .map((e) => (e.key === key ? { ...e, quantity: e.quantity - 1 } : e))
            .filter((e) => e.quantity > 0),
        })),
      removeByDishId: (dishId) => {
        let removed = 0;
        set((state) => {
          const next = state.items.filter((e) => {
            if (e.item.id === dishId) {
              removed += e.quantity;
              return false;
            }
            return true;
          });
          return { items: next };
        });
        return removed;
      },
      clearCart: () => set({ items: [], selectedSlotId: null }),
      setSlot: (slotId) => set({ selectedSlotId: slotId }),
      setIdentity: (identity) => set({ identity }),
      recordRecentToken: (entry) =>
        set((state) => ({
          recentTokens: [
            { ...entry, createdAt: new Date().toISOString() },
            ...state.recentTokens.filter((t) => t.tokenCode !== entry.tokenCode),
          ].slice(0, 8),
        })),
      totalPaise: () => get().items.reduce((sum, e) => sum + lineTotalPaise(e), 0),
      totalInr: () => get().items.reduce((sum, e) => sum + lineTotalInr(e), 0),
      totalCount: () => get().items.reduce((sum, e) => sum + e.quantity, 0),
    }),
    { name: 'su_smart_canteen_cart_v2' }
  )
);
