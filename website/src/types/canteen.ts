export type AppLanguage = 'en' | 'gu' | 'hi';

export type CustomerType = 'STUDENT' | 'FACULTY_STAFF' | 'VISITOR';

export type SlotStatus =
  | 'OPEN'
  | 'MANUALLY_PAUSED'
  | 'CLOSED'
  | 'EXPIRED'
  | 'HOLIDAY'
  | 'TEMPORARILY_UNAVAILABLE';

export type OrderStatus =
  | 'PAYMENT_PENDING'
  | 'PAYMENT_UNDER_REVIEW'
  | 'PAYMENT_VERIFIED'
  | 'CONFIRMED'
  | 'SCHEDULED'
  | 'PREPARING'
  | 'PARTIALLY_PREPARED'
  | 'READY'
  | 'COLLECTED'
  | 'DELAYED'
  | 'CANCELLED'
  | 'REFUND_PENDING'
  | 'REFUNDED'
  | 'RESCHEDULE_REQUIRED';

export interface MenuVariant {
  label: string;
  priceDeltaInr: number;
}

export interface MenuItem {
  id: string;
  name: string;
  category: string;
  description: string;
  priceInr: number;
  prepMinutes: number;
  jainAvailable: boolean;
  bestseller: boolean;
  available: boolean;
  imageUrl?: string;
  variants: MenuVariant[];
  servingUnit?: string;
  priceNeedsConfirmation?: boolean;
  unverifiedVariants?: string[];
  recipeVerified?: boolean;
}

export interface PickupSlot {
  id: string;
  department: string;
  label: string;
  windowText: string;
  slotStatus: SlotStatus;
  sortOrder: number;
  maxOrdersPerSlot?: number | null;
  currentBookedCount?: number;
  remainingSlots?: number | null;
  isFullyBooked?: boolean;
}

export interface CartEntry {
  key: string;
  item: MenuItem;
  variantLabel: string;
  variantDeltaInr: number;
  addCheese: boolean;
  jainPrep: boolean;
  extraChutney: boolean;
  spiceLevel: 'Mild' | 'Medium' | 'Spicy';
  quantity: number;
}

export interface GuestIdentity {
  customerType: CustomerType;
  fullName: string;
  mobileNumber: string;
  email: string;
  enrollmentNo: string;
  studentIdNo: string;
  course: string;
  semester: string;
}

export interface TrackingMilestone {
  step: number;
  label: string;
  completed: boolean;
}

export interface TrackedOrder {
  tokenCode: string;
  orderStatus: OrderStatus;
  paymentMethod?: 'UPI';
  paymentState: 'SUSPICIOUS' | 'UNVERIFIED' | 'CONFIRMED';
  merchantConfirmed: boolean;
  slotLabel: string;
  slotWindow?: string;
  totalInr: number;
  itemsSummary: string;
  milestones?: TrackingMilestone[];
  updatedAt: string;
}

export function foodImageForCategory(category: string): string {
  const cat = category.toLowerCase();
  if (cat.includes('burger')) return '/assets/food/burger.jpg';
  if (cat.includes('beverage') || cat.includes('maska')) return '/assets/food/beverages.jpg';
  if (cat.includes('chinese') || cat.includes('maggi') || cat.includes('pulav') || cat.includes('paratha')) {
    return '/assets/food/meals.jpg';
  }
  if (cat.includes('sandwich')) return '/assets/food/hero.jpg';
  return '/assets/food/snacks.jpg';
}

export function unitPricePaise(entry: CartEntry): number {
  const inr =
    entry.item.priceInr +
    entry.variantDeltaInr +
    (entry.addCheese ? 20 : 0) +
    (entry.extraChutney ? 10 : 0);
  return Math.round(inr * 100);
}

export function unitPriceInr(entry: CartEntry): number {
  return Math.round(unitPricePaise(entry) / 100);
}

export function lineTotalPaise(entry: CartEntry): number {
  return unitPricePaise(entry) * entry.quantity;
}

export function lineTotalInr(entry: CartEntry): number {
  return Math.round(lineTotalPaise(entry) / 100);
}

export function validateGuestIdentity(id: GuestIdentity): string | null {
  if (id.fullName.trim().length < 2) return 'Full name is required (at least 2 characters).';
  const digits = id.mobileNumber.replace(/\D/g, '');
  if (digits.length > 0 && digits.length < 10) return 'Enter a valid 10-digit mobile number or leave it blank.';
  const email = id.email.trim();
  if (email.length > 0 && (!email.includes('@') || !email.includes('.'))) {
    return 'Enter a valid email address or leave it blank.';
  }
  return null;
}
