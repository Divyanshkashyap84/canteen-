import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { execFileSync } from 'node:child_process';

const __dirname = dirname(fileURLToPath(import.meta.url));
const rootDir = resolve(__dirname, '..');
const outTmp = join(rootDir, '.tmp-registry.mjs');

// Bundle foodRegistry.ts using Vite's bundled esbuild to stay 100% single-source-of-truth
execFileSync(
  join(rootDir, 'node_modules', '.bin', 'esbuild'),
  [
    join(rootDir, 'src', 'studio', 'foodRegistry.ts'),
    '--bundle',
    '--platform=node',
    '--format=esm',
    `--outfile=${outTmp}`,
  ],
  { stdio: 'inherit' }
);

const { FOOD_EXPERIENCES, CATEGORY_TEMPLATES } = await import(pathToFileURL(outTmp).href);
const publicFoodDir = join(rootDir, 'public', 'assets', 'food');

let createdCount = 0;
for (const exp of FOOD_EXPERIENCES) {
  const dishDir = join(publicFoodDir, exp.templateId, exp.slug);
  mkdirSync(join(dishDir, 'ingredients'), { recursive: true });
  const payload = {
    schemaVersion: '1.0',
    sourceStatus: 'DRAFT_ILLUSTRATIVE_VECTOR_PROTOTYPE',
    note: 'Generated from Smart Canteen menu registry. Replace photo/GLB files and flip recipeStatus to APPROVED after canteen sign-off.',
    ...exp,
  };
  writeFileSync(join(dishDir, 'config.json'), JSON.stringify(payload, null, 2) + '\n', 'utf8');
  createdCount += 1;
}

const manifest = {
  schemaVersion: '1.0',
  brand: 'SU Smart Canteen',
  campus: 'Swaminarayan University',
  generatedAt: new Date().toISOString(),
  externalZipStatus: 'NOT_ATTACHED_IN_WORKSPACE',
  totalTemplates: CATEGORY_TEMPLATES.length,
  totalExperiences: createdCount,
  templates: CATEGORY_TEMPLATES,
  items: FOOD_EXPERIENCES.map((e) => ({
    id: e.id,
    menuItemId: e.menuItemId,
    name: e.name,
    templateId: e.templateId,
    variantLabel: e.variantLabel,
    priceInr: e.priceInr,
    recipeStatus: e.recipeStatus,
    assetStatus: e.assetStatus,
    configJson: e.assets.configJson,
    fallbackPhoto: e.assets.fallbackPhoto,
    layerCount: e.layers.length,
    expectedMedia: {
      thumbnail: e.assets.thumbnail,
      hero: e.assets.hero,
      assembled: e.assets.assembled,
      exploded: e.assets.exploded,
      modelGlb: e.assets.modelGlb,
    },
  })),
  attributionNotice:
    'Current photographic fallbacks are local bundled project images. No external third-party photos were downloaded without explicit licensing review. Interactive layers are bespoke SVG vector prototypes.',
};

writeFileSync(join(publicFoodDir, 'manifest.json'), JSON.stringify(manifest, null, 2) + '\n', 'utf8');
console.log(`Generated ${createdCount} per-dish config.json files across ${CATEGORY_TEMPLATES.length} categories + manifest.json`);
