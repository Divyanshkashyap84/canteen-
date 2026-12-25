import { useEffect, useRef, useState } from 'react';
import gsap from 'gsap';
import { Layers, RotateCcw, Sparkles, Flame } from 'lucide-react';
import type { FoodExperienceConfig } from './types';
import { renderIngredientLayer, renderServingVessel } from './layerRenderer';

interface Props {
  config: FoodExperienceConfig;
  compact?: boolean;
  initialMode?: 'assemble' | 'explode';
  onLayerTap?: (layerId: string) => void;
}

function prefersReducedMotion(): boolean {
  return typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

export function FoodConstructionStage({ config, compact = false, initialMode = 'assemble', onLayerTap }: Props) {
  const [mode, setMode] = useState<'assemble' | 'explode'>(initialMode);
  const [progress, setProgress] = useState<number>(initialMode === 'assemble' ? 1 : 0);
  const [activeLayerId, setActiveLayerId] = useState<string | null>(null);
  const [tilt, setTilt] = useState({ x: 0, y: 0 });
  const stageRef = useRef<SVGSVGElement | null>(null);
  const timelineRef = useRef<gsap.core.Timeline | null>(null);

  const sortedLayers = [...config.layers].sort((a, b) => a.order - b.order);

  useEffect(() => {
    const svg = stageRef.current;
    if (!svg) return;

    timelineRef.current?.kill();

    const reduced = prefersReducedMotion();
    const ctx = gsap.context(() => {
      const tl = gsap.timeline({
        paused: true,
        onUpdate: () => {
          setProgress(tl.progress());
        },
      });

      sortedLayers.forEach((layer, idx) => {
        const el = svg.querySelector(`[data-layer-id="${layer.id}"]`);
        if (!el) return;

        // Exploded start state vs assembled target state
        const startX =
          layer.motion === 'slide_left' ? -72 : layer.motion === 'slide_right' ? 72 : 0;
        const startScale =
          layer.motion === 'sprinkle' || layer.motion === 'pour' ? 0.88 : layer.motion === 'press' ? 1.04 : 0.96;

        gsap.set(el, {
          y: layer.offsetY,
          x: startX,
          scale: startScale,
          opacity: 1,
          transformOrigin: '50% 50%',
        });

        tl.to(
          el,
          {
            y: layer.assembledY,
            x: 0,
            scale: 1,
            duration: layer.duration,
            ease:
              layer.motion === 'drop'
                ? 'bounce.out'
                : layer.motion === 'press'
                  ? 'power3.out'
                  : 'power2.out',
          },
          idx * 0.14
        );
      });

      timelineRef.current = tl;

      if (reduced) {
        tl.progress(mode === 'assemble' ? 1 : 0);
        setProgress(mode === 'assemble' ? 1 : 0);
      } else if (mode === 'assemble') {
        tl.play(0);
      } else {
        tl.progress(0);
        setProgress(0);
      }
    }, svg);

    return () => {
      timelineRef.current?.kill();
      ctx.revert();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [config.id]);

  function handleModeChange(next: 'assemble' | 'explode') {
    setMode(next);
    const tl = timelineRef.current;
    if (!tl) return;
    if (prefersReducedMotion()) {
      tl.progress(next === 'assemble' ? 1 : 0);
      setProgress(next === 'assemble' ? 1 : 0);
      return;
    }
    if (next === 'assemble') {
      tl.play();
    } else {
      tl.reverse();
    }
  }

  function handleReplay() {
    setMode('assemble');
    const tl = timelineRef.current;
    if (!tl) return;
    if (prefersReducedMotion()) {
      tl.progress(1);
      setProgress(1);
      return;
    }
    tl.restart();
  }

  function handleScrub(nextProgress: number) {
    const clamped = Math.max(0, Math.min(1, nextProgress));
    setProgress(clamped);
    setMode(clamped > 0.5 ? 'assemble' : 'explode');
    timelineRef.current?.pause();
    timelineRef.current?.progress(clamped);
  }

  const activeStepIdx = Math.min(
    config.timelineSteps.length - 1,
    Math.floor(progress * config.timelineSteps.length)
  );

  return (
    <div
      className="relative overflow-hidden rounded-[24px] border border-forest/10 p-3.5 shadow-soft"
      style={{ backgroundColor: config.stageBackground }}
      onPointerMove={(e) => {
        if (compact || prefersReducedMotion()) return;
        const rect = e.currentTarget.getBoundingClientRect();
        const nx = (e.clientX - rect.left) / rect.width - 0.5;
        const ny = (e.clientY - rect.top) / rect.height - 0.5;
        setTilt({ x: ny * -5, y: nx * 6 });
      }}
      onPointerLeave={() => setTilt({ x: 0, y: 0 })}
    >
      {/* Top Status Strip */}
      <div className="mb-1 flex flex-wrap items-center justify-between gap-2">
        <span className="inline-flex items-center gap-1 rounded-full bg-white/85 px-2.5 py-1 text-[10px] font-bold uppercase tracking-wider text-forest ring-1 ring-forest/10">
          <Sparkles className="h-3 w-3 text-orange" />
          {config.categoryDisplay} · {sortedLayers.length} layers
        </span>
        <span className="inline-flex items-center gap-1 rounded-full bg-forest/90 px-2.5 py-1 text-[10px] font-semibold text-white">
          <Flame className="h-3 w-3 text-orange" />
          {config.timelineSteps[activeStepIdx] ?? config.cookingLabel}
        </span>
      </div>

      {/* Interactive Layered SVG Stage */}
      <div
        className="relative mx-auto flex w-full items-center justify-center"
        style={{
          height: compact ? '190px' : '248px',
          transform: `perspective(700px) rotateX(${tilt.x}deg) rotateY(${tilt.y}deg)`,
          transition: 'transform 180ms ease-out',
        }}
      >
        <svg
          ref={stageRef}
          viewBox="0 0 360 240"
          role="img"
          aria-label={`Interactive layered construction preview for ${config.name}`}
          className="h-full w-full max-w-[380px] overflow-visible"
        >
          {/* Ambient soft radial highlight */}
          <defs>
            <radialGradient id={`stageGlow-${config.id}`} cx="50%" cy="55%" r="50%">
              <stop offset="0%" stopColor="#FFFFFF" stopOpacity="0.82" />
              <stop offset="100%" stopColor={config.stageBackground} stopOpacity="0" />
            </radialGradient>
          </defs>
          <ellipse cx="180" cy="140" rx="140" ry="78" fill={`url(#stageGlow-${config.id})`} />

          {/* Optional steam wisps behind hot food */}
          {config.hasSteam && config.templateId !== 'beverages' && (
            <g opacity="0.38">
              <path d="M148 86 Q142 68 152 54" stroke="#8C8378" strokeWidth="3" strokeLinecap="round" fill="none" className="animate-steam-1" />
              <path d="M180 80 Q186 60 176 44" stroke="#8C8378" strokeWidth="3.5" strokeLinecap="round" fill="none" className="animate-steam-2" />
              <path d="M212 86 Q206 68 216 54" stroke="#8C8378" strokeWidth="3" strokeLinecap="round" fill="none" className="animate-steam-3" />
            </g>
          )}

          {/* Serving vessel base */}
          {renderServingVessel(config.servingVessel)}

          {/* Individual data-driven ingredient layers */}
          {sortedLayers.map((layer) => {
            const isHighlighted = activeLayerId === layer.id;
            return (
              <g
                key={layer.id}
                data-layer-id={layer.id}
                className="cursor-pointer transition-opacity"
                style={{
                  opacity: activeLayerId && !isHighlighted ? 0.38 : 1,
                  filter: isHighlighted ? 'drop-shadow(0 0 8px rgba(255, 107, 53, 0.55))' : 'drop-shadow(0 6px 8px rgba(20, 20, 16, 0.14))',
                }}
                onClick={() => {
                  const next = activeLayerId === layer.id ? null : layer.id;
                  setActiveLayerId(next);
                  if (next) onLayerTap?.(next);
                }}
              >
                {renderIngredientLayer(layer, config.visualFlags)}
              </g>
            );
          })}
        </svg>
      </div>

      {/* Controls: Assemble / Explode / Replay + Timeline Scrubber */}
      <div className="mt-2 space-y-2">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="inline-flex rounded-xl bg-white/85 p-1 ring-1 ring-forest/10">
            <button
              type="button"
              onClick={() => handleModeChange('explode')}
              className={`inline-flex min-h-[36px] items-center gap-1 rounded-lg px-3 text-xs font-bold transition ${
                mode === 'explode' ? 'bg-forest text-white' : 'text-forest/75 hover:text-forest'
              }`}
            >
              <Layers className="h-3.5 w-3.5" /> Explode
            </button>
            <button
              type="button"
              onClick={() => handleModeChange('assemble')}
              className={`inline-flex min-h-[36px] items-center gap-1 rounded-lg px-3 text-xs font-bold transition ${
                mode === 'assemble' ? 'bg-forest text-white' : 'text-forest/75 hover:text-forest'
              }`}
            >
              Assemble
            </button>
          </div>
          <button
            type="button"
            onClick={handleReplay}
            className="inline-flex min-h-[38px] items-center gap-1 rounded-xl bg-white/85 px-3 text-xs font-bold text-forest ring-1 ring-forest/10 transition active:scale-95"
          >
            <RotateCcw className="h-3.5 w-3.5" /> Replay
          </button>
        </div>

        {/* Scrubbable assembly slider */}
        <div className="flex items-center gap-2">
          <span className="text-[10px] font-bold uppercase tracking-wider text-forest/55">Layers</span>
          <input
            type="range"
            min={0}
            max={100}
            value={Math.round(progress * 100)}
            onChange={(e) => handleScrub(Number(e.target.value) / 100)}
            aria-label={`Scrub assembly animation for ${config.name}`}
            className="h-2 flex-1 cursor-pointer accent-orange"
          />
          <span className="w-8 text-right text-[10px] font-bold tabular-nums text-forest/75">
            {Math.round(progress * 100)}%
          </span>
        </div>

        {/* Interactive Ingredient Layer Pills */}
        <div className="flex flex-wrap gap-1.5 pt-0.5">
          {sortedLayers.map((layer) => {
            const selected = activeLayerId === layer.id;
            return (
              <button
                key={layer.id}
                type="button"
                onClick={() => setActiveLayerId(selected ? null : layer.id)}
                className={`inline-flex min-h-[30px] items-center gap-1.5 rounded-full px-2.5 text-[11px] font-semibold transition ${
                  selected
                    ? 'bg-orange text-white shadow-sm'
                    : 'bg-white/85 text-forest ring-1 ring-forest/10 hover:bg-white'
                }`}
              >
                <span
                  className="h-2.5 w-2.5 rounded-full ring-1 ring-black/15"
                  style={{ backgroundColor: layer.color }}
                />
                {layer.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Honest disclaimer */}
      <p className="mt-2.5 text-[10px] font-medium text-forest/55">
        {config.cookingLabel} · Illustrative vector prototype (pending canteen recipe approval)
      </p>
    </div>
  );
}
