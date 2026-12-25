import { mkdirSync, rmSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import esbuild from 'esbuild';

/**
 * Idempotent local-to-Supabase data migration utility.
 *
 * Transfers the full SU Smart Canteen master menu (14 categories, 77 dishes,
 * 84 priced options), pickup slots, HSN/SAC master, and GL Chart of Accounts
 * into Supabase PostgreSQL without creating duplicates on re-runs.
 *
 * Usage:
 *   Dry run (no credentials needed):
 *     node website/scripts/migrateToSupabase.mjs --dry-run
 *
 *   Live idempotent import:
 *     SUPABASE_URL=https://<ref>.supabase.co \
 *     SUPABASE_SERVICE_ROLE_KEY=<service-role-key> \
 *     node website/scripts/migrateToSupabase.mjs
 */

const __dirname = dirname(fileURLToPath(import.meta.url));
const repoRoot = resolve(__dirname, '../..');
const tmpDir = resolve(__dirname, '.tmp_migrate_build');
const isDryRun = process.argv.includes('--dry-run');

async function loadMasterData() {
  mkdirSync(tmpDir, { recursive: true });
  try {
    await esbuild.build({
      entryPoints: [resolve(repoRoot, 'website/src/data/referenceMenu.ts')],
      outfile: resolve(tmpDir, 'referenceMenu.mjs'),
      bundle: true,
      format: 'esm',
      platform: 'node',
    });
    await esbuild.build({
      entryPoints: [resolve(repoRoot, 'website/src/erp/erpSeed.ts')],
      outfile: resolve(tmpDir, 'erpSeed.mjs'),
      bundle: true,
      format: 'esm',
      platform: 'node',
    });
    const menuMod = await import(resolve(tmpDir, 'referenceMenu.mjs'));
    const erpMod = await import(resolve(tmpDir, 'erpSeed.mjs'));
    return {
      categories: menuMod.CATEGORIES.filter((c) => c !== 'All'),
      items: menuMod.REFERENCE_MENU,
      slots: menuMod.REFERENCE_SLOTS,
      hsnSac: erpMod.HSN_SAC_MASTER,
      glAccounts: erpMod.CHART_OF_ACCOUNTS,
    };
  } finally {
    rmSync(tmpDir, { recursive: true, force: true });
  }
}

async function upsert(baseUrl, serviceKey, table, onConflict, rows) {
  const url = `${baseUrl}/rest/v1/${table}?on_conflict=${encodeURIComponent(onConflict)}`;
  const res = await fetch(url, {
    method: 'POST',
    headers: {
      apikey: serviceKey,
      Authorization: `Bearer ${serviceKey}`,
      'Content-Type': 'application/json',
      Prefer: 'resolution=merge-duplicates,return=representation',
    },
    body: JSON.stringify(rows),
  });
  const text = await res.text();
  if (!res.ok) {
    throw new Error(`Upsert ${table} failed (HTTP ${res.status}): ${text}`);
  }
  return text ? JSON.parse(text) : [];
}

const data = await loadMasterData();
const totalPricedOptions = data.items.reduce(
  (sum, item) => sum + (Array.isArray(item.variants) && item.variants.length > 0 ? item.variants.length : 1),
  0
);

if (isDryRun) {
  console.log(
    JSON.stringify(
      {
        mode: 'dry-run',
        categories: data.categories.length,
        dishes: data.items.length,
        pricedOptions: totalPricedOptions,
        slots: data.slots.length,
        hsnSac: data.hsnSac.length,
        glAccounts: data.glAccounts.length,
        message: 'Dry run complete. No network calls made.',
      },
      null,
      2
    )
  );
  process.exit(0);
}

const supabaseUrl = (process.env.SUPABASE_URL || '').trim().replace(/\/+$/, '');
const serviceKey = (process.env.SUPABASE_SERVICE_ROLE_KEY || '').trim();

if (!supabaseUrl.startsWith('https://') || !serviceKey) {
  console.error(
    'Missing required server environment variables: SUPABASE_URL (https://...) and SUPABASE_SERVICE_ROLE_KEY.\n' +
      'Run with --dry-run to verify records locally without connecting to Supabase.'
  );
  process.exit(1);
}

console.log(`Migrating SU Smart Canteen master data to ${supabaseUrl}…`);

// 1. Categories
const catRows = await upsert(
  supabaseUrl,
  serviceKey,
  'menu_categories',
  'name',
  data.categories.map((name, idx) => ({ name, display_order: idx + 1, active: true }))
);
const catIdByName = new Map(catRows.map((c) => [c.name, c.id]));

// 2. Menu items (77 confirmed dishes)
const itemRows = await upsert(
  supabaseUrl,
  serviceKey,
  'menu_items',
  'sku',
  data.items.map((item, idx) => ({
    sku: item.id,
    category_id: catIdByName.get(item.category) ?? null,
    name: item.name,
    description: item.description ?? '',
    price_paise: Math.round(Number(item.priceInr) * 100),
    prep_minutes: Number(item.prepMinutes ?? 10),
    image_storage_path: item.imageUrl ?? '',
    jain_available: Boolean(item.jainAvailable),
    bestseller: Boolean(item.bestseller),
    available: true,
    display_order: idx + 1,
  }))
);
const itemIdBySku = new Map(itemRows.map((r) => [r.sku, r.id]));

// 3. Variants (keeps 84 priced options intact)
const variantPayload = [];
for (const item of data.items) {
  const menuItemId = itemIdBySku.get(item.id);
  if (!menuItemId || !Array.isArray(item.variants) || item.variants.length === 0) continue;
  for (const v of item.variants) {
    const slug = String(v.label).toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '');
    variantPayload.push({
      variant_key: `${item.id}__${slug}`,
      menu_item_id: menuItemId,
      label: v.label,
      price_delta_paise: Math.round(Number(v.priceDeltaInr) * 100),
      available: true,
    });
  }
}
if (variantPayload.length > 0) {
  await upsert(supabaseUrl, serviceKey, 'menu_variants', 'variant_key', variantPayload);
}

// 4. Pickup slots
await upsert(
  supabaseUrl,
  serviceKey,
  'pickup_slots',
  'slot_code',
  data.slots.map((slot) => ({
    slot_code: slot.id,
    department: slot.department,
    label: slot.label,
    window_text: slot.windowText,
    slot_status: slot.slotStatus,
    sort_order: Number(slot.sortOrder),
    is_advance_enabled: true,
  }))
);

// 5. HSN/SAC Master
await upsert(
  supabaseUrl,
  serviceKey,
  'hsn_sac_master',
  'code',
  data.hsnSac.map((h) => ({
    code: h.code,
    description: h.description,
    category: h.category,
    rate_pct: h.ratePct,
    supply_type: h.type,
  }))
);

// 6. GL Chart of Accounts
await upsert(
  supabaseUrl,
  serviceKey,
  'gl_accounts',
  'code',
  data.glAccounts.map((acc) => ({
    code: acc.code,
    name: acc.name,
    account_type: acc.type,
    account_group: acc.group,
    active: true,
  }))
);

console.log(
  JSON.stringify(
    {
      status: 'completed',
      categories: catRows.length,
      dishes: itemRows.length,
      variantRows: variantPayload.length,
      totalPricedOptions,
      slots: data.slots.length,
      hsnSac: data.hsnSac.length,
      glAccounts: data.glAccounts.length,
    },
    null,
    2
  )
);
