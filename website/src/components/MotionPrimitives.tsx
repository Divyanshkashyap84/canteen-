import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useSpring, useTransform } from 'framer-motion';
import { CheckCircle2 } from 'lucide-react';
import Lenis from 'lenis';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';

gsap.registerPlugin(ScrollTrigger);

/* ── 1. Count-Up Animated Price ── */
export function CountUpPrice({ value, prefix = '₹', className = '' }: { value: number; prefix?: string; className?: string }) {
  const spring = useSpring(value, { stiffness: 190, damping: 24, mass: 0.7 });
  const display = useTransform(spring, (latest) => `${prefix}${Math.round(latest)}`);
  const [text, setText] = useState(`${prefix}${Math.round(value)}`);

  useEffect(() => {
    spring.set(value);
  }, [value, spring]);

  useEffect(() => {
    return display.on('change', (v) => setText(v));
  }, [display]);

  return <span className={`tabular-nums ${className}`}>{text}</span>;
}

/* ── 2. Instant Form Validity Tick ── */
export function FormValidityTick({ valid, label }: { valid: boolean; label?: string }) {
  return (
    <AnimatePresence>
      {valid && (
        <motion.span
          initial={{ scale: 0.5, opacity: 0 }}
          animate={{ scale: 1, opacity: 1 }}
          exit={{ scale: 0.5, opacity: 0 }}
          transition={{ type: 'spring', stiffness: 420, damping: 22 }}
          className="inline-flex items-center gap-1 text-[11px] font-semibold text-brandGreen"
          aria-label={label ?? 'Field looks valid'}
        >
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          {label}
        </motion.span>
      )}
    </AnimatePresence>
  );
}

/* ── 3. Desktop Pointer Spotlight Surface ── */
export function SpotlightCard({
  children,
  className = '',
}: {
  children: React.ReactNode;
  className?: string;
}) {
  const ref = useRef<HTMLDivElement | null>(null);

  function handleMove(e: React.MouseEvent<HTMLDivElement>) {
    const el = ref.current;
    if (!el) return;
    const rect = el.getBoundingClientRect();
    el.style.setProperty('--spot-x', `${e.clientX - rect.left}px`);
    el.style.setProperty('--spot-y', `${e.clientY - rect.top}px`);
  }

  return (
    <div ref={ref} onMouseMove={handleMove} className={`spotlight-surface ${className}`}>
      {children}
    </div>
  );
}

/* ── 4. Basket Fly Thumbnail Event Bus + Overlay ── */
interface FlyParticle {
  id: number;
  imageUrl: string;
  startX: number;
  startY: number;
  endX: number;
  endY: number;
}

type FlyListener = (particle: FlyParticle) => void;
const listeners = new Set<FlyListener>();
let nextFlyId = 1;

export function triggerBasketFly(sourceEl: HTMLElement | null, imageUrl: string) {
  if (typeof window === 'undefined') return;
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const startRect = sourceEl?.getBoundingClientRect();
  const targetEl = document.querySelector('[data-cart-target="true"]') as HTMLElement | null;
  const endRect = targetEl?.getBoundingClientRect();

  const startX = startRect ? startRect.left + startRect.width / 2 : window.innerWidth / 2;
  const startY = startRect ? startRect.top + startRect.height / 2 : window.innerHeight / 2;
  const endX = endRect ? endRect.left + endRect.width / 2 : window.innerWidth - 72;
  const endY = endRect ? endRect.top + endRect.height / 2 : window.innerHeight - 40;

  const particle: FlyParticle = {
    id: nextFlyId++,
    imageUrl,
    startX,
    startY,
    endX,
    endY,
  };
  listeners.forEach((fn) => fn(particle));
}

export function BasketFlyOverlay() {
  const [particles, setParticles] = useState<FlyParticle[]>([]);

  useEffect(() => {
    const onFly: FlyListener = (p) => {
      setParticles((prev) => [...prev, p]);
      window.setTimeout(() => {
        setParticles((prev) => prev.filter((item) => item.id !== p.id));
      }, 650);
    };
    listeners.add(onFly);
    return () => {
      listeners.delete(onFly);
    };
  }, []);

  return (
    <div className="pointer-events-none fixed inset-0 z-[70] overflow-hidden" aria-hidden="true">
      <AnimatePresence>
        {particles.map((p) => (
          <motion.img
            key={p.id}
            src={p.imageUrl}
            alt=""
            initial={{ x: p.startX - 24, y: p.startY - 24, scale: 1, opacity: 1, rotate: 0 }}
            animate={{
              x: p.endX - 18,
              y: p.endY - 18,
              scale: 0.28,
              opacity: 0.2,
              rotate: 18,
            }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.56, ease: [0.22, 1, 0.36, 1] }}
            className="fixed h-12 w-12 rounded-2xl object-cover shadow-float ring-2 ring-lime"
          />
        ))}
      </AnimatePresence>
    </div>
  );
}

/* ── 5. Desktop-Only Lenis Smooth Scroll Hook ── */
export function useLenisSmoothScroll(enabled: boolean) {
  useEffect(() => {
    if (!enabled || typeof window === 'undefined') return;
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const isDesktopPointer = window.matchMedia('(hover: hover) and (pointer: fine)').matches;
    if (prefersReduced || !isDesktopPointer) return;

    const lenis = new Lenis({
      duration: 1.05,
      smoothWheel: true,
      touchMultiplier: 1.0,
    });

    lenis.on('scroll', ScrollTrigger.update);
    const raf = (time: number) => {
      lenis.raf(time * 1000);
    };
    gsap.ticker.add(raf);
    gsap.ticker.lagSmoothing(0);

    return () => {
      gsap.ticker.remove(raf);
      lenis.destroy();
    };
  }, [enabled]);
}

/* ── 6. GSAP ScrollTrigger Section Reveal Hook ── */
export function useScrollReveal(containerRef: React.RefObject<HTMLElement | null>, depsKey: string) {
  useEffect(() => {
    const el = containerRef.current;
    if (!el || typeof window === 'undefined') return;
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    const ctx = gsap.context(() => {
      const targets = el.querySelectorAll('[data-reveal]');
      targets.forEach((node) => {
        gsap.fromTo(
          node,
          { y: 18, opacity: 0 },
          {
            y: 0,
            opacity: 1,
            duration: 0.52,
            ease: 'power2.out',
            clearProps: 'transform,opacity',
            scrollTrigger: {
              trigger: node,
              start: 'top 92%',
              once: true,
            },
          }
        );
      });
    }, el);

    return () => ctx.revert();
  }, [containerRef, depsKey]);
}
