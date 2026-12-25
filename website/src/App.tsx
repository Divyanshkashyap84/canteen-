import { useCallback, useEffect, useMemo, useState } from 'react';
import { AnimatePresence, MotionConfig, motion } from 'framer-motion';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  UtensilsCrossed,
  Layers,
  MessageCircle,
  ShoppingBag,
  ReceiptText,
  WifiOff,
  RefreshCw,
} from 'lucide-react';
import { fetchMenuItems, fetchPickupSlots, subscribeToLiveCatalog } from './services/canteenApi';
import { useCartStore } from './stores/cartStore';
import type { MenuItem } from './types/canteen';
import { MenuPage } from './pages/MenuPage';
import { DishDetailPage } from './pages/DishDetailPage';
import { StudioCatalogPage } from './pages/StudioCatalogPage';
import { ChatOrderPage } from './pages/ChatOrderPage';
import { CartPage } from './pages/CartPage';
import { PaymentPage } from './pages/PaymentPage';
import { TrackOrderPage } from './pages/TrackOrderPage';
import { FoodStudioModal } from './studio/FoodStudioModal';
import { ErpWorkspacePage } from './pages/ErpWorkspacePage';
import {
  CookieConsentBanner,
  LegalModal,
  NotFoundBanner,
  type LegalDocType,
} from './components/LegalAndNotFound';
import { PageMeta } from './components/PageMeta';
import { BasketFlyOverlay, useLenisSmoothScroll } from './components/MotionPrimitives';

type Tab = 'menu' | 'dish' | 'studio' | 'chat' | 'cart' | 'payment' | 'track' | 'erp' | 'not_found';

function parseLocation(): { tab: Tab; dishId: string | null } {
  const p = window.location.pathname.toLowerCase();
  if (p === '/' || p === '/menu' || p === '') return { tab: 'menu', dishId: null };
  if (p.startsWith('/dish/')) {
    const id = decodeURIComponent(p.slice('/dish/'.length).replace(/\/+$/, ''));
    return id ? { tab: 'dish', dishId: id } : { tab: 'not_found', dishId: null };
  }
  if (p === '/studio') return { tab: 'studio', dishId: null };
  if (p === '/chat') return { tab: 'chat', dishId: null };
  if (p === '/cart' || p === '/checkout') return { tab: 'cart', dishId: null };
  if (p === '/payment') return { tab: 'payment', dishId: null };
  if (p === '/track' || p === '/orders') return { tab: 'track', dishId: null };
  if (p === '/erp' || p === '/admin') return { tab: 'erp', dishId: null };
  return { tab: 'not_found', dishId: null };
}

export function App() {
  const initial = useMemo(() => parseLocation(), []);
  const [tab, setTab] = useState<Tab>(initial.tab);
  const [activeDishId, setActiveDishId] = useState<string | null>(initial.dishId);
  const [recentToken, setRecentToken] = useState('');
  const [legalModal, setLegalModal] = useState<LegalDocType | null>(null);
  const [globalStudio, setGlobalStudio] = useState<{ item: MenuItem; expId?: string } | null>(null);
  const [isOnline, setIsOnline] = useState<boolean>(navigator.onLine);

  const cartCount = useCartStore((s) => s.totalCount());
  const qc = useQueryClient();

  const menuQuery = useQuery({ queryKey: ['menu'], queryFn: fetchMenuItems });
  const slotsQuery = useQuery({ queryKey: ['slots'], queryFn: fetchPickupSlots });

  useLenisSmoothScroll(tab !== 'erp' && tab !== 'payment' && tab !== 'cart');

  const navigate = useCallback((nextTab: Tab, options?: { path?: string; dishId?: string | null }) => {
    setTab(nextTab);
    if (options && 'dishId' in options) {
      setActiveDishId(options.dishId ?? null);
    } else if (nextTab !== 'dish') {
      setActiveDishId(null);
    }
    const targetPath =
      options?.path ??
      (nextTab === 'menu'
        ? '/'
        : nextTab === 'dish' && options?.dishId
          ? `/dish/${encodeURIComponent(options.dishId)}`
          : `/${nextTab}`);
    if (window.location.pathname !== targetPath) {
      window.history.pushState(null, '', targetPath);
    }
    window.scrollTo({ top: 0, behavior: 'auto' });
  }, []);

  useEffect(() => {
    const onPop = () => {
      const next = parseLocation();
      setTab(next.tab);
      setActiveDishId(next.dishId);
    };
    window.addEventListener('popstate', onPop);
    return () => window.removeEventListener('popstate', onPop);
  }, []);

  useEffect(() => {
    const onOnline = () => setIsOnline(true);
    const onOffline = () => setIsOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  useEffect(() => {
    return subscribeToLiveCatalog(() => {
      void qc.invalidateQueries({ queryKey: ['menu'] });
      void qc.invalidateQueries({ queryKey: ['slots'] });
    });
  }, [qc]);

  const menuItems = menuQuery.data?.items ?? [];
  const slots = slotsQuery.data?.slots ?? [];
  const activeDish = useMemo(
    () => (activeDishId ? menuItems.find((m) => m.id === activeDishId) ?? null : null),
    [activeDishId, menuItems]
  );

  const meta = useMemo(() => {
    switch (tab) {
      case 'menu':
        return {
          title: 'smartcanteen. — Fresh Food. Smarter Service. | Swaminarayan University',
          description: 'Browse 77 campus dishes across 14 categories, customize in real time, select your break slot, and skip the queue with UPI pre-ordering.',
          noIndex: false,
        };
      case 'dish':
        return {
          title: activeDish ? `${activeDish.name} — smartcanteen.` : 'Dish Details — smartcanteen.',
          description: activeDish?.description ?? 'Customize dish variants and reserve your pickup slot.',
          noIndex: false,
        };
      case 'studio':
        return {
          title: 'Interactive Food Studio — smartcanteen.',
          description: 'Explore layer-by-layer visual construction for all 84 campus canteen food options.',
          noIndex: false,
        };
      case 'chat':
        return {
          title: 'Order via Chat — smartcanteen.',
          description: 'Describe what you want in natural language and build your campus canteen cart effortlessly.',
          noIndex: false,
        };
      case 'cart':
        return { title: 'Checkout — smartcanteen.', description: 'Review your items and choose an open pickup slot.', noIndex: true };
      case 'payment':
        return { title: 'UPI Payment — smartcanteen.', description: 'Complete prepaid UPI payment for your Smart Canteen order.', noIndex: true };
      case 'track':
        return { title: 'Live Order Tracking — smartcanteen.', description: 'Track your campus canteen token status privately.', noIndex: true };
      case 'erp':
        return { title: 'ERP / Staff Workspace — smartcanteen.', description: 'Internal operations workspace.', noIndex: true };
      default:
        return { title: 'Page Not Found — smartcanteen.', description: 'Return to the Smart Canteen menu.', noIndex: true };
    }
  }, [tab, activeDish]);

  if (tab === 'erp') {
    return (
      <MotionConfig reducedMotion="user">
        <PageMeta {...meta} />
        <ErpWorkspacePage onExit={() => navigate('menu', { path: '/' })} />
      </MotionConfig>
    );
  }

  return (
    <MotionConfig reducedMotion="user">
      <PageMeta {...meta} />
      <div className="sunset-canvas min-h-screen">
        {/* Liquid-Glass Sticky Header */}
        <header className="liquid-glass sticky top-0 z-30 border-b border-forest/10">
          <div className="mx-auto flex max-w-5xl items-center justify-between gap-3 px-4 py-3 sm:px-6">
            <button
              type="button"
              onClick={() => navigate('menu', { path: '/' })}
              className="text-left focus-visible:outline-none"
            >
              <p className="text-[10px] font-bold uppercase tracking-[0.14em] text-brandGreen">
                Swaminarayan University
              </p>
              <p className="font-heading text-xl font-extrabold tracking-tight text-forest sm:text-2xl">
                smartcanteen<span className="text-orange">.</span>
              </p>
            </button>

            <div className="hidden items-center gap-1 md:flex">
              {([
                ['menu', 'Menu'],
                ['studio', 'Food Studio'],
                ['chat', 'Order via Chat'],
                ['track', 'Track Order'],
              ] as Array<[Tab, string]>).map(([id, label]) => (
                <button
                  key={id}
                  type="button"
                  onClick={() => navigate(id)}
                  className={`min-h-[40px] rounded-full px-4 text-xs font-bold transition ${
                    tab === id ? 'bg-forest text-lime' : 'text-forest hover:bg-forest/5'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            <div className="flex items-center gap-2">
              <span className="hidden rounded-full bg-creamDeep px-3 py-1.5 text-[11px] font-bold text-forest ring-1 ring-forest/10 sm:inline-flex">
                08:00 AM – 05:00 PM
              </span>
              <button
                type="button"
                data-cart-target="true"
                onClick={() => navigate('cart')}
                aria-label={`Open cart (${cartCount} items)`}
                className="relative hidden min-h-[42px] items-center gap-1.5 rounded-full bg-forest px-4 text-xs font-bold text-lime shadow-sm transition active:scale-95 md:inline-flex"
              >
                <ShoppingBag className="h-4 w-4" />
                Cart{cartCount > 0 ? ` (${cartCount})` : ''}
              </button>
            </div>
          </div>
        </header>

        <div className="mx-auto max-w-5xl px-4 pt-4 sm:px-6">
          {!isOnline && (
            <div className="mb-4 flex items-center gap-2 rounded-2xl border border-orange/35 bg-orange/10 px-4 py-3 text-xs font-semibold text-forest">
              <WifiOff className="h-4 w-4 shrink-0 text-orange" />
              You appear offline. Your cart and favourites are saved locally — reconnect before submitting an order.
            </div>
          )}

          <main>
            {menuQuery.isLoading ? (
              <div className="space-y-4 pb-24">
                <div className="skeleton-shimmer h-64 rounded-[28px]" />
                <div className="grid grid-cols-3 gap-3">
                  <div className="skeleton-shimmer h-28 rounded-2xl" />
                  <div className="skeleton-shimmer h-28 rounded-2xl" />
                  <div className="skeleton-shimmer h-28 rounded-2xl" />
                </div>
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                  <div className="skeleton-shimmer h-64 rounded-card" />
                  <div className="skeleton-shimmer h-64 rounded-card" />
                  <div className="skeleton-shimmer h-64 rounded-card" />
                </div>
              </div>
            ) : menuQuery.isError ? (
              <div className="rounded-[28px] bg-white p-8 text-center shadow-soft ring-1 ring-forest/10">
                <p className="font-heading text-lg font-bold text-forest">Unable to load the menu</p>
                <p className="mt-1 text-xs text-ink/70">
                  {menuQuery.error instanceof Error
                    ? menuQuery.error.message
                    : 'Please check your network connection and try again.'}
                </p>
                <button
                  type="button"
                  onClick={() => void menuQuery.refetch()}
                  className="mt-4 inline-flex min-h-[46px] items-center gap-1.5 rounded-xl bg-forest px-5 text-xs font-bold text-lime"
                >
                  <RefreshCw className="h-4 w-4" /> Retry Loading Menu
                </button>
              </div>
            ) : (
              <AnimatePresence mode="wait">
                <motion.div
                  key={tab === 'dish' ? `dish-${activeDishId}` : tab}
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                >
                  {tab === 'menu' && (
                    <MenuPage
                      items={menuItems}
                      slots={slots}
                      source={menuQuery.data?.source ?? 'preview_catalog'}
                      onOpenChat={() => navigate('chat')}
                      onOpenCart={() => navigate('cart')}
                      onOpenCatalog={() => navigate('studio')}
                      onOpenDish={(dish) => navigate('dish', { dishId: dish.id })}
                    />
                  )}
                  {tab === 'dish' &&
                    (activeDish ? (
                      <DishDetailPage
                        dish={activeDish}
                        relatedItems={menuItems.filter(
                          (m) => m.category === activeDish.category && m.id !== activeDish.id
                        )}
                        onBack={() => navigate('menu', { path: '/' })}
                        onSelectDish={(next) => navigate('dish', { dishId: next.id })}
                        onOpenStudio={(item) => setGlobalStudio({ item })}
                      />
                    ) : (
                      <NotFoundBanner onHome={() => navigate('menu', { path: '/' })} />
                    ))}
                  {tab === 'studio' && (
                    <StudioCatalogPage
                      allMenuItems={menuItems}
                      onOpenStudio={(item, expId) => setGlobalStudio({ item, expId })}
                    />
                  )}
                  {tab === 'chat' && (
                    <ChatOrderPage
                      menu={menuItems}
                      slots={slots}
                      onGoCart={() => navigate('cart')}
                    />
                  )}
                  {tab === 'cart' && (
                    <CartPage
                      slots={slots}
                      onProceedPayment={() => navigate('payment')}
                      onBrowseMenu={() => navigate('menu', { path: '/' })}
                    />
                  )}
                  {tab === 'payment' && (
                    <PaymentPage
                      onOrderCreated={(tok, trackingKey) => {
                        setRecentToken(tok);
                        const trackPath = trackingKey
                          ? `/track?token=${encodeURIComponent(tok)}&key=${encodeURIComponent(trackingKey)}`
                          : `/track?token=${encodeURIComponent(tok)}`;
                        window.history.replaceState(null, '', trackPath);
                        setTab('track');
                        window.scrollTo({ top: 0, behavior: 'auto' });
                      }}
                    />
                  )}
                  {tab === 'track' && <TrackOrderPage initialToken={recentToken} />}
                  {tab === 'not_found' && <NotFoundBanner onHome={() => navigate('menu', { path: '/' })} />}
                </motion.div>
              </AnimatePresence>
            )}
          </main>

          <footer className="border-t border-forest/10 pb-24 pt-6 text-center text-[11px] text-ink/60 md:pb-10">
            <div className="flex flex-wrap items-center justify-center gap-x-3 gap-y-1">
              <button type="button" onClick={() => setLegalModal('privacy')} className="hover:text-forest hover:underline">
                Privacy Policy
              </button>
              <span aria-hidden="true">·</span>
              <button type="button" onClick={() => setLegalModal('terms')} className="hover:text-forest hover:underline">
                Terms &amp; Conditions
              </button>
              <span aria-hidden="true">·</span>
              <button type="button" onClick={() => setLegalModal('refunds')} className="hover:text-forest hover:underline">
                Refund &amp; Cancellation
              </button>
              <span aria-hidden="true">·</span>
              <button type="button" onClick={() => setLegalModal('contact')} className="hover:text-forest hover:underline">
                Campus Contact
              </button>
              <span aria-hidden="true">·</span>
              <button
                type="button"
                onClick={() => navigate('erp')}
                className="font-bold text-brandGreen hover:underline"
              >
                ERP / Admin OS
              </button>
            </div>
            <p className="mt-2 font-medium text-forest/70">
              smartcanteen. · Fresh food. Smarter service. · Swaminarayan University
            </p>
            <p className="mt-0.5 text-[10px] text-ink/50">
              Guest Checkout · Prepaid UPI Only · Provisional prices (*) &amp; allergens pending owner/chef confirmation
            </p>
          </footer>
        </div>

        {/* Mobile Liquid-Glass Bottom Navigation */}
        <nav
          aria-label="Primary navigation"
          className="liquid-glass fixed bottom-0 left-0 right-0 z-40 border-t border-forest/10 md:hidden"
        >
          <div className="mx-auto grid max-w-2xl grid-cols-5">
            <button
              type="button"
              onClick={() => navigate('menu', { path: '/' })}
              className={`flex min-h-[60px] flex-col items-center justify-center gap-0.5 text-[10px] font-bold transition ${
                tab === 'menu' || tab === 'dish' ? 'text-forest' : 'text-forest/45'
              }`}
            >
              <UtensilsCrossed className="h-5 w-5" /> Menu
            </button>
            <button
              type="button"
              onClick={() => navigate('studio')}
              className={`flex min-h-[60px] flex-col items-center justify-center gap-0.5 text-[10px] font-bold transition ${
                tab === 'studio' ? 'text-brandGreen' : 'text-forest/45'
              }`}
            >
              <Layers className="h-5 w-5" /> Studio
            </button>
            <button
              type="button"
              onClick={() => navigate('chat')}
              className={`flex min-h-[60px] flex-col items-center justify-center gap-0.5 text-[10px] font-bold transition ${
                tab === 'chat' ? 'text-brandGreen' : 'text-forest/45'
              }`}
            >
              <MessageCircle className="h-5 w-5" /> Chat
            </button>
            <button
              type="button"
              data-cart-target="true"
              onClick={() => navigate('cart')}
              className={`flex min-h-[60px] flex-col items-center justify-center gap-0.5 text-[10px] font-bold transition ${
                tab === 'cart' || tab === 'payment' ? 'text-forest' : 'text-forest/45'
              }`}
            >
              <ShoppingBag className="h-5 w-5" /> Cart{cartCount > 0 ? ` (${cartCount})` : ''}
            </button>
            <button
              type="button"
              onClick={() => navigate('track')}
              className={`flex min-h-[60px] flex-col items-center justify-center gap-0.5 text-[10px] font-bold transition ${
                tab === 'track' ? 'text-forest' : 'text-forest/45'
              }`}
            >
              <ReceiptText className="h-5 w-5" /> Orders
            </button>
          </div>
        </nav>

        <BasketFlyOverlay />
        <CookieConsentBanner />

        {globalStudio && (
          <FoodStudioModal
            menuItem={globalStudio.item}
            allMenuItems={menuItems}
            initialExperienceId={globalStudio.expId}
            onClose={() => setGlobalStudio(null)}
          />
        )}

        {legalModal && <LegalModal type={legalModal} onClose={() => setLegalModal(null)} />}
      </div>
    </MotionConfig>
  );
}
