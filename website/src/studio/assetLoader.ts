import { FOOD_EXPERIENCES } from './foodRegistry';
import type { FoodExperienceConfig } from './types';

const cache = new Map<string, FoodExperienceConfig>();

/**
 * Lazy on-demand loader for individual dish/variant construction configs.
 * Fetches only the requested dish's config.json instead of loading all 84 upfront.
 * Gracefully falls back to the built-in registry entry when offline or missing.
 */
export async function loadFoodExperienceConfig(
  experienceId: string
): Promise<{ config: FoodExperienceConfig; source: 'remote_manifest' | 'local_fallback' }> {
  const cached = cache.get(experienceId);
  if (cached) {
    return { config: cached, source: 'remote_manifest' };
  }

  const fallback = FOOD_EXPERIENCES.find((e) => e.id === experienceId) ?? FOOD_EXPERIENCES[0];
  try {
    const res = await fetch(fallback.assets.configJson, { cache: 'force-cache' });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const parsed = (await res.json()) as Partial<FoodExperienceConfig>;
    const merged: FoodExperienceConfig = {
      ...fallback,
      ...parsed,
      layers: Array.isArray(parsed.layers) && parsed.layers.length > 0 ? parsed.layers : fallback.layers,
      timelineSteps:
        Array.isArray(parsed.timelineSteps) && parsed.timelineSteps.length > 0
          ? parsed.timelineSteps
          : fallback.timelineSteps,
      assets: { ...fallback.assets, ...(parsed.assets ?? {}) },
    };
    cache.set(experienceId, merged);
    return { config: merged, source: 'remote_manifest' };
  } catch {
    return { config: fallback, source: 'local_fallback' };
  }
}

export function getCachedExperience(experienceId: string): FoodExperienceConfig | undefined {
  return cache.get(experienceId);
}
