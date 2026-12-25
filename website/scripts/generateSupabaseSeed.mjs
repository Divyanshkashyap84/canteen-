import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import esbuild from 'esbuild';

const __dirname = dirname(fileURLToPath(import.meta.url));
const repoRoot = resolve(__dirname, '../..');
const tmpDir = resolve(__dirname, '.tmp_seed_build');
mkdirSync(tmpDir, { recursive: true });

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

const { REFERENCE_MENU, REFERENCE_SLOTS, CATEGORIES } = await import(resolve(tmpDir, 'referenceMenu.mjs'));
const { CHART_OF_ACCOUNTS, HSN_SAC_MASTER, DEFAULT_GST_CONFIG } = await import(resolve(tmpDir, 'erpSeed.mjs'));

const sqlStr = (s) => `'${String(s ?? '').replaceAll("'", "''")}'`;
const categories = CATEGORIES.filter((c) => c !== 'All');

const lines = [];
lines.push('-- =============================================================================');
lines.push('-- SU Smart Canteen — Idempotent Master Seed SQL (Generated)');
lines.push('-- Run AFTER: schema.sql, erp_schema_extension.sql, migrations/001_production_readiness.sql');
lines.push('-- Safe to re-run: preserves existing records and avoids duplicates.');
lines.push('-- =============================================================================');
lines.push('');
lines.push('BEGIN;');
lines.push('');

// 1. Default Canteen Settings (real_payments_enabled strictly FALSE until approved)
lines.push('-- 1. Canteen Settings (Unlimited pre-orders enabled; real payments OFF)');
lines.push('INSERT INTO canteen_settings (');
lines.push('  id, canteen_name, upi_vpa, canteen_open, real_payments_enabled, opening_hours,');
lines.push('  slot_duration_minutes, morning_advance_ordering_enabled, announcement');
lines.push(') VALUES (');
lines.push("  1, 'Smart Canteen — Sweet Heaven Cakes & Cafe', 'CONFIGURE_UPI_VPA', TRUE, FALSE,");
lines.push("  '08:00 AM – 05:00 PM', 15, TRUE, ''");
lines.push(') ON CONFLICT (id) DO NOTHING;');
lines.push('');

// 2. Categories
lines.push(`-- 2. Menu Categories (${categories.length})`);
categories.forEach((cat, idx) => {
  lines.push(
    `INSERT INTO menu_categories (name, display_order, active) VALUES (${sqlStr(cat)}, ${idx + 1}, TRUE) ` +
    `ON CONFLICT (name) DO UPDATE SET display_order = EXCLUDED.display_order, active = TRUE;`
  );
});
lines.push('');

// 3. Menu Items & Variants (77 dishes / 84 priced options)
let pricedOptions = 0;
lines.push(`-- 3. Master Menu Items (${REFERENCE_MENU.length} confirmed dishes)`);
REFERENCE_MENU.forEach((item, idx) => {
  const pricePaise = Math.round(Number(item.priceInr) * 100);
  lines.push(
    `INSERT INTO menu_items (sku, category_id, name, description, price_paise, prep_minutes, image_storage_path, jain_available, bestseller, available, display_order) ` +
    `VALUES (${sqlStr(item.id)}, (SELECT id FROM menu_categories WHERE name = ${sqlStr(item.category)}), ` +
    `${sqlStr(item.name)}, ${sqlStr(item.description)}, ${pricePaise}, ${Number(item.prepMinutes || 10)}, ` +
    `${sqlStr(item.imageUrl || '')}, ${item.jainAvailable ? 'TRUE' : 'FALSE'}, ${item.bestseller ? 'TRUE' : 'FALSE'}, TRUE, ${idx + 1}) ` +
    `ON CONFLICT (sku) DO UPDATE SET category_id = EXCLUDED.category_id, name = EXCLUDED.name, description = EXCLUDED.description, ` +
    `price_paise = EXCLUDED.price_paise, prep_minutes = EXCLUDED.prep_minutes, jain_available = EXCLUDED.jain_available, ` +
    `bestseller = EXCLUDED.bestseller, display_order = EXCLUDED.display_order, updated_at = NOW();`
  );

  if (Array.isArray(item.variants) && item.variants.length > 0) {
    pricedOptions += item.variants.length;
    item.variants.forEach((variant) => {
      const slug = String(variant.label).toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '');
      const variantKey = `${item.id}__${slug}`;
      const deltaPaise = Math.round(Number(variant.priceDeltaInr) * 100);
      lines.push(
        `INSERT INTO menu_variants (variant_key, menu_item_id, label, price_delta_paise, available) ` +
        `VALUES (${sqlStr(variantKey)}, (SELECT id FROM menu_items WHERE sku = ${sqlStr(item.id)}), ` +
        `${sqlStr(variant.label)}, ${deltaPaise}, TRUE) ` +
        `ON CONFLICT (variant_key) DO UPDATE SET label = EXCLUDED.label, price_delta_paise = EXCLUDED.price_delta_paise;`
      );
    });
  } else {
    pricedOptions += 1;
  }
});
lines.push('');

// 4. Pickup Slots (Unlimited pre-orders — no 100-order cap)
lines.push(`-- 4. Pickup Slots (${REFERENCE_SLOTS.length} default campus break slots)`);
REFERENCE_SLOTS.forEach((slot) => {
  lines.push(
    `INSERT INTO pickup_slots (slot_code, department, label, window_text, slot_status, sort_order, is_advance_enabled) ` +
    `VALUES (${sqlStr(slot.id)}, ${sqlStr(slot.department)}, ${sqlStr(slot.label)}, ${sqlStr(slot.windowText)}, ` +
    `${sqlStr(slot.slotStatus)}, ${Number(slot.sortOrder)}, TRUE) ` +
    `ON CONFLICT (slot_code) DO UPDATE SET department = EXCLUDED.department, label = EXCLUDED.label, ` +
    `window_text = EXCLUDED.window_text, sort_order = EXCLUDED.sort_order;`
  );
});
lines.push('');

// 5. GST Config (Evaluation defaults; ca_approved strictly FALSE)
lines.push('-- 5. GST Configuration (Placeholder evaluation GSTIN; replace before filing)');
lines.push(
  `INSERT INTO gst_config (outlet_name, legal_name, gstin, registration_type, state_code, default_rate_pct, composition_rate_pct, tax_mode, default_hsn_sac, invoice_prefix, financial_year, ca_approved) ` +
  `SELECT ${sqlStr(DEFAULT_GST_CONFIG.tradeName)}, ${sqlStr(DEFAULT_GST_CONFIG.legalName)}, ${sqlStr(DEFAULT_GST_CONFIG.gstin)}, ` +
  `${sqlStr(DEFAULT_GST_CONFIG.registrationType)}, ${sqlStr(DEFAULT_GST_CONFIG.stateCode)}, ${DEFAULT_GST_CONFIG.defaultRatePct}, ` +
  `${DEFAULT_GST_CONFIG.compositionRatePct}, ${sqlStr(DEFAULT_GST_CONFIG.taxMode)}, ${sqlStr(DEFAULT_GST_CONFIG.defaultHsnSac)}, ` +
  `${sqlStr(DEFAULT_GST_CONFIG.invoicePrefix)}, ${sqlStr(DEFAULT_GST_CONFIG.financialYear)}, FALSE ` +
  `WHERE NOT EXISTS (SELECT 1 FROM gst_config);`
);
lines.push('');

// 6. HSN/SAC Master
lines.push(`-- 6. HSN / SAC Master (${HSN_SAC_MASTER.length})`);
HSN_SAC_MASTER.forEach((h) => {
  lines.push(
    `INSERT INTO hsn_sac_master (code, description, category, rate_pct, supply_type) ` +
    `VALUES (${sqlStr(h.code)}, ${sqlStr(h.description)}, ${sqlStr(h.category)}, ${h.ratePct}, ${sqlStr(h.type)}) ` +
    `ON CONFLICT (code) DO UPDATE SET description = EXCLUDED.description, category = EXCLUDED.category, rate_pct = EXCLUDED.rate_pct;`
  );
});
lines.push('');

// 7. Double-Entry Chart of Accounts
lines.push(`-- 7. GL Chart of Accounts (${CHART_OF_ACCOUNTS.length})`);
CHART_OF_ACCOUNTS.forEach((acc) => {
  lines.push(
    `INSERT INTO gl_accounts (code, name, account_type, account_group, active) ` +
    `VALUES (${sqlStr(acc.code)}, ${sqlStr(acc.name)}, ${sqlStr(acc.type)}, ${sqlStr(acc.group)}, TRUE) ` +
    `ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name, account_type = EXCLUDED.account_type, account_group = EXCLUDED.account_group;`
  );
});
lines.push('');
lines.push('COMMIT;');
lines.push('');

const outPath = resolve(repoRoot, 'backend/seed_84_menu.sql');
writeFileSync(outPath, lines.join('\n'), 'utf8');

console.log(JSON.stringify({
  outPath: 'backend/seed_84_menu.sql',
  categories: categories.length,
  dishes: REFERENCE_MENU.length,
  pricedOptions,
  slots: REFERENCE_SLOTS.length,
  hsnSac: HSN_SAC_MASTER.length,
  glAccounts: CHART_OF_ACCOUNTS.length,
}));
