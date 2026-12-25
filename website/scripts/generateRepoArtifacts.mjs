import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const AUDIT_DIR = path.join(ROOT, 'audit');
fs.mkdirSync(AUDIT_DIR, { recursive: true });

const SKIP_DIRS = new Set(['node_modules', '.git', 'dist', 'build', '.gradle', '.idea', '.aistudio']);
const CODE_EXTS = new Set(['.ts', '.tsx', '.js', '.mjs', '.kt', '.kts', '.sql', '.xml', '.json', '.md', '.css', '.html']);

function walk(dir, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (SKIP_DIRS.has(entry.name)) continue;
    const abs = path.join(dir, entry.name);
    const rel = path.relative(ROOT, abs).replace(/\\/g, '/');
    if (entry.isDirectory()) {
      walk(abs, out);
    } else {
      const stat = fs.statSync(abs);
      const ext = path.extname(entry.name).toLowerCase();
      out.push({
        path: rel,
        ext: ext || '(none)',
        bytes: stat.size,
        category: categorize(rel),
      });
    }
  }
  return out;
}

function categorize(rel) {
  if (rel.startsWith('website/api/')) return 'serverless_api';
  if (rel.startsWith('website/src/erp/')) return 'web_erp';
  if (rel.startsWith('website/src/studio/')) return 'web_food_studio';
  if (rel.startsWith('website/src/')) return 'web_customer';
  if (rel.startsWith('website/scripts/')) return 'tooling_script';
  if (rel.startsWith('website/public/assets/food/')) return 'food_asset';
  if (rel.startsWith('backend/')) return 'supabase_sql';
  if (rel.startsWith('app/src/main/')) return 'android_app';
  if (rel.startsWith('app/src/test/')) return 'android_test';
  if (rel.startsWith('audit/')) return 'audit_report';
  return 'config_or_docs';
}

const files = walk(ROOT).sort((a, b) => a.path.localeCompare(b.path));
const byCategory = {};
const byExt = {};
let totalBytes = 0;

for (const f of files) {
  totalBytes += f.bytes;
  byCategory[f.category] = (byCategory[f.category] || 0) + 1;
  byExt[f.ext] = (byExt[f.ext] || 0) + 1;
}

const inventory = {
  generatedAt: new Date().toISOString(),
  excludedDirectories: Array.from(SKIP_DIRS),
  totalFiles: files.length,
  totalBytes,
  countsByCategory: byCategory,
  countsByExtension: byExt,
  // Store full listing excluding bulky individual food asset placeholders to keep JSON scannable
  files: files.filter((f) => f.category !== 'food_asset'),
  foodAssetFileCount: byCategory.food_asset || 0,
};

fs.writeFileSync(path.join(AUDIT_DIR, 'SOURCE_FILE_INVENTORY.json'), JSON.stringify(inventory, null, 2));

// Build real ES module dependency graph for website/src + website/api
const nodes = [];
const edges = [];
const importRe = /from\s+['"](\.[^'"]+)['"]/g;

function resolveRel(fromFile, spec) {
  const base = path.resolve(path.dirname(path.join(ROOT, fromFile)), spec);
  const candidates = [
    base,
    `${base}.ts`,
    `${base}.tsx`,
    `${base}.js`,
    `${base}.mjs`,
    path.join(base, 'index.ts'),
    path.join(base, 'index.tsx'),
    path.join(base, 'index.js'),
  ];
  for (const c of candidates) {
    if (fs.existsSync(c) && fs.statSync(c).isFile()) {
      return path.relative(ROOT, c).replace(/\\/g, '/');
    }
  }
  return null;
}

const webCodeFiles = files.filter(
  (f) => (f.path.startsWith('website/src/') || f.path.startsWith('website/api/')) && CODE_EXTS.has(f.ext) && /\.(ts|tsx|js|mjs)$/.test(f.ext)
);

const adj = new Map();
for (const f of webCodeFiles) {
  nodes.push({ id: f.path, category: f.category, bytes: f.bytes });
  const text = fs.readFileSync(path.join(ROOT, f.path), 'utf8');
  const deps = [];
  for (const match of text.matchAll(importRe)) {
    const resolved = resolveRel(f.path, match[1]);
    if (resolved) {
      edges.push({ from: f.path, to: resolved });
      deps.push(resolved);
    }
  }
  adj.set(f.path, deps);
}

// Cycle detection via DFS
const cycles = [];
const visited = new Set();
const onStack = new Set();
function dfs(node, stack) {
  visited.add(node);
  onStack.add(node);
  for (const nxt of adj.get(node) || []) {
    if (!visited.has(nxt)) {
      dfs(nxt, [...stack, nxt]);
    } else if (onStack.has(nxt)) {
      const idx = stack.indexOf(nxt);
      if (idx >= 0) cycles.push([...stack.slice(idx), nxt]);
    }
  }
  onStack.delete(node);
}
for (const n of adj.keys()) {
  if (!visited.has(n)) dfs(n, [n]);
}

const depGraph = {
  generatedAt: new Date().toISOString(),
  scope: 'website/src and website/api',
  nodeCount: nodes.length,
  edgeCount: edges.length,
  circularDependencyCount: cycles.length,
  circularDependencies: cycles,
  nodes,
  edges,
};

fs.writeFileSync(path.join(AUDIT_DIR, 'DEPENDENCY_GRAPH.json'), JSON.stringify(depGraph, null, 2));

// Build Software Bill of Materials (SBOM) from real website/package.json + package-lock.json
const webPkg = JSON.parse(fs.readFileSync(path.join(ROOT, 'website/package.json'), 'utf8'));
const webLock = JSON.parse(fs.readFileSync(path.join(ROOT, 'website/package-lock.json'), 'utf8'));
const packages = [];
for (const [pkgPath, info] of Object.entries(webLock.packages || {})) {
  if (!pkgPath) continue;
  const name = pkgPath.replace(/^node_modules\//, '');
  packages.push({
    name,
    version: info.version || 'unknown',
    license: info.license || 'unspecified',
    dev: Boolean(info.dev),
    integrityPresent: Boolean(info.integrity),
  });
}

// Extract Android Gradle version catalog entries if present
const tomlPath = path.join(ROOT, 'gradle/libs.versions.toml');
const androidLibs = [];
if (fs.existsSync(tomlPath)) {
  const toml = fs.readFileSync(tomlPath, 'utf8');
  for (const line of toml.split(/\r?\n/)) {
    const m = line.match(/^([a-zA-Z0-9_-]+)\s*=\s*"([^"]+)"/);
    if (m) androidLibs.push({ key: m[1], version: m[2] });
  }
}

const sbom = {
  generatedAt: new Date().toISOString(),
  format: 'smart-canteen-sbom-v1',
  webDirectDependencies: webPkg.dependencies,
  webDirectDevDependencies: webPkg.devDependencies,
  webLockedPackageCount: packages.length,
  webLockedPackagesMissingIntegrity: packages.filter((p) => !p.integrityPresent).length,
  webPackagesSample: packages.slice(0, 60),
  androidVersionCatalogEntries: androidLibs,
};

fs.writeFileSync(path.join(AUDIT_DIR, 'SOFTWARE_BILL_OF_MATERIALS.json'), JSON.stringify(sbom, null, 2));

console.log(`INVENTORY_OK files=${files.length} webNodes=${nodes.length} webEdges=${edges.length} cycles=${cycles.length} sbomPkgs=${packages.length} androidCatalog=${androidLibs.length}`);
