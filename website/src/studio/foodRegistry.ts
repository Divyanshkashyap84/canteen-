import type {
  CategoryTemplateMeta,
  CookingEffect,
  FoodExperienceConfig,
  FoodTemplateId,
  IngredientLayerSpec,
} from './types';

function makeAssets(templateId: FoodTemplateId, slug: string, fallbackPhoto: string) {
  const dir = `/assets/food/${templateId}/${slug}`;
  return {
    dir,
    configJson: `${dir}/config.json`,
    thumbnail: `${dir}/thumbnail.webp`,
    hero: `${dir}/hero.webp`,
    assembled: `${dir}/assembled.webp`,
    exploded: `${dir}/exploded.webp`,
    modelGlb: `${dir}/model.glb`,
    fallbackPhoto,
  };
}

function l(
  id: string,
  label: string,
  kind: string,
  color: string,
  offsetY: number,
  assembledY: number,
  motion: IngredientLayerSpec['motion'],
  order: number,
  accent?: string,
  duration = 0.42
): IngredientLayerSpec {
  return { id, label, kind, color, accent, offsetY, assembledY, motion, duration, order };
}

function buildExp(params: {
  menuItemId: string;
  templateId: FoodTemplateId;
  categoryDisplay: string;
  slug: string;
  name: string;
  variantLabel: string;
  basePriceInr: number;
  variantDeltaInr?: number;
  prepMinutes: number;
  jainAvailable: boolean;
  fallbackPhoto: string;
  cookingEffects: CookingEffect[];
  cookingLabel: string;
  accentColor: string;
  stageBackground: string;
  hasSteam?: boolean;
  servingVessel: FoodExperienceConfig['servingVessel'];
  layers: IngredientLayerSpec[];
  timelineSteps: string[];
  visualFlags?: Record<string, boolean | string | number>;
}): FoodExperienceConfig {
  const delta = params.variantDeltaInr ?? 0;
  return {
    id: `${params.templateId}__${params.slug}`,
    menuItemId: params.menuItemId,
    variantLabel: params.variantLabel,
    variantDeltaInr: delta,
    slug: params.slug,
    templateId: params.templateId,
    categoryDisplay: params.categoryDisplay,
    name: params.name,
    basePriceInr: params.basePriceInr,
    priceInr: params.basePriceInr + delta,
    prepMinutes: params.prepMinutes,
    jainAvailable: params.jainAvailable,
    recipeStatus: 'DRAFT',
    assetStatus: 'VECTOR_PROTOTYPE',
    cookingEffects: params.cookingEffects,
    cookingLabel: params.cookingLabel,
    accentColor: params.accentColor,
    stageBackground: params.stageBackground,
    hasSteam: params.hasSteam ?? false,
    servingVessel: params.servingVessel,
    layers: params.layers,
    timelineSteps: params.timelineSteps,
    assets: makeAssets(params.templateId, params.slug, params.fallbackPhoto),
    visualFlags: params.visualFlags ?? {},
  };
}

// ── 1. VADAPAV (4) ───────────────────────────────────────────────
const vadapavConfigs: FoodExperienceConfig[] = (
  [
    ['oil', 'Oil Vadapav', 'Oil', 0, false, false, false, 'Light oil-toasted finish'],
    ['butter', 'Butter Vadapav', 'Butter', 5, true, false, false, 'Butter melting on warm pav'],
    ['cheese', 'Cheese Vadapav', 'Cheese', 20, true, true, false, 'Butter & grated cheese melt'],
    ['mayo', 'Mayo Vadapav', 'Mayo', 20, false, false, true, 'Creamy mayo swirl layer'],
  ] as const
).map(([slug, name, variant, delta, butter, cheese, mayo, label]) => {
  const layers: IngredientLayerSpec[] = [
    l('pav_bot', 'Pav Base', 'pav_bottom', butter ? '#E3A44E' : '#D99B4E', 78, 32, 'rise', 0, '#FFF1D4'),
    l('chutney', 'Green & Garlic Chutney', 'chutney_spread', '#3D8C40', 38, 12, 'spread', 1, '#C73F2D'),
    l('vada', 'Golden Batata Vada', 'batata_vada', '#C67B28', 0, -4, 'drop', 2, '#E9B949'),
  ];
  if (butter) layers.push(l('butter', 'Warm Butter', 'butter_pat', '#F8D45C', -32, -16, 'spread', 3, '#FFF0A5'));
  if (cheese) layers.push(l('cheese', 'Grated Cheese', 'grated_cheese', '#FFD966', -56, -24, 'sprinkle', 4, '#FFF2B2'));
  if (mayo) layers.push(l('mayo', 'Creamy Mayo Swirl', 'mayo_swirl', '#FFFDF5', -46, -22, 'pour', 3, '#EEDEC0'));
  layers.push(
    l('pav_top', 'Pav Crown', 'pav_top', butter ? '#D48A2D' : '#C98439', -94, -40, 'press', layers.length, '#FFF0CC')
  );
  return buildExp({
    menuItemId: 'vd_01',
    templateId: 'vadapav',
    categoryDisplay: 'Vadapav',
    slug,
    name,
    variantLabel: variant,
    basePriceInr: 35,
    variantDeltaInr: delta,
    prepMinutes: 4,
    jainAvailable: false,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: cheese ? ['butter_melt', 'cheese_melt'] : butter ? ['butter_melt'] : ['steam'],
    cookingLabel: label,
    accentColor: '#FF6B35',
    stageBackground: '#FFF2E2',
    hasSteam: true,
    servingVessel: 'wrapper',
    layers,
    timelineSteps: ['Split pav', 'Apply chutney', 'Drop vada', butter ? 'Melt butter' : 'Prep layer', ...(cheese ? ['Layer cheese'] : mayo ? ['Swirl mayo'] : []), 'Close pav'],
    visualFlags: { butter, cheese, mayo },
  });
});

// ── 2. DABELI (3) ────────────────────────────────────────────────
const dabeliConfigs: FoodExperienceConfig[] = (
  [
    ['oil', 'Oil Dabeli', 'Oil', 0, false, false, 'Classic Kutchi oil toast'],
    ['butter', 'Butter Dabeli', 'Butter', 5, true, false, 'Golden butter coating'],
    ['cheese', 'Cheese Dabeli', 'Cheese', 20, true, true, 'Butter & melted cheese crown'],
  ] as const
).map(([slug, name, variant, delta, butter, cheese, label]) => {
  const layers: IngredientLayerSpec[] = [
    l('pav_bot', 'Pav Base', 'pav_bottom', butter ? '#E3A44E' : '#D99B4E', 82, 34, 'rise', 0, '#FFF1D4'),
    l('masala', 'Dabeli Masala Filling', 'dabeli_masala', '#9C3C24', 28, 6, 'spread', 1, '#D96A3A'),
    l('toppings', 'Peanuts & Pomegranate', 'dabeli_toppings', '#D13B47', -16, -6, 'sprinkle', 2, '#C88D48'),
    l('sev', 'Fine Crunchy Sev', 'sev_ring', '#EAB539', -38, -14, 'sprinkle', 3, '#F9DC75'),
  ];
  if (butter) layers.push(l('butter', 'Golden Butter', 'butter_pat', '#F8D45C', -58, -22, 'spread', 4));
  if (cheese) layers.push(l('cheese', 'Grated Cheese', 'grated_cheese', '#FFD966', -74, -26, 'sprinkle', 5));
  layers.push(l('pav_top', 'Pav Crown', 'pav_top', butter ? '#D48A2D' : '#C98439', -100, -42, 'press', layers.length));
  return buildExp({
    menuItemId: 'vd_02',
    templateId: 'dabeli',
    categoryDisplay: 'Dabeli',
    slug,
    name,
    variantLabel: variant,
    basePriceInr: 35,
    variantDeltaInr: delta,
    prepMinutes: 4,
    jainAvailable: true,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: cheese ? ['butter_melt', 'cheese_melt'] : butter ? ['butter_melt'] : ['tawa_sear'],
    cookingLabel: label,
    accentColor: '#C93C44',
    stageBackground: '#FFEDE6',
    hasSteam: true,
    servingVessel: 'wrapper',
    layers,
    timelineSteps: ['Open pav', 'Spread masala', 'Add peanuts & pomegranate', 'Sprinkle sev', ...(butter ? ['Coat butter'] : []), ...(cheese ? ['Melt cheese'] : []), 'Close pav'],
    visualFlags: { butter, cheese },
  });
});

// ── 3. SAMOSA PAV (3) ────────────────────────────────────────────
const samosaPavConfigs: FoodExperienceConfig[] = (
  [
    ['oil', 'Oil Samosa Pav', 'Oil', 0, false, false, 'Crisp classic oil finish'],
    ['butter', 'Butter Samosa Pav', 'Butter', 5, true, false, 'Warm buttered pav'],
    ['cheese', 'Cheese Samosa Pav', 'Cheese', 20, true, true, 'Loaded cheese blanket'],
  ] as const
).map(([slug, name, variant, delta, butter, cheese, label]) => {
  const layers: IngredientLayerSpec[] = [
    l('pav_bot', 'Pav Base', 'pav_bottom', butter ? '#E3A44E' : '#D99B4E', 78, 34, 'rise', 0),
    l('chutney', 'Green & Tamarind Chutney', 'chutney_spread', '#3D8C40', 34, 12, 'spread', 1, '#7A3519'),
    l('samosa', 'Crispy Samosa', 'samosa_cone', '#C9852E', -8, -4, 'drop', 2, '#9A5B14'),
  ];
  if (butter) layers.push(l('butter', 'Warm Butter', 'butter_pat', '#F8D45C', -40, -18, 'spread', 3));
  if (cheese) layers.push(l('cheese', 'Grated Cheese', 'grated_cheese', '#FFD966', -60, -24, 'sprinkle', 4));
  layers.push(l('pav_top', 'Pav Crown', 'pav_top', butter ? '#D48A2D' : '#C98439', -96, -42, 'press', layers.length));
  return buildExp({
    menuItemId: 'vd_03',
    templateId: 'samosa-pav',
    categoryDisplay: 'Samosa Pav',
    slug,
    name,
    variantLabel: variant,
    basePriceInr: 40,
    variantDeltaInr: delta,
    prepMinutes: 4,
    jainAvailable: false,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: cheese ? ['butter_melt', 'cheese_melt'] : butter ? ['butter_melt'] : ['steam'],
    cookingLabel: label,
    accentColor: '#D97B29',
    stageBackground: '#FFF3E1',
    hasSteam: true,
    servingVessel: 'wrapper',
    layers,
    timelineSteps: ['Separate pav', 'Layer chutneys', 'Place samosa', ...(butter ? ['Spread butter'] : []), ...(cheese ? ['Top with cheese'] : []), 'Close pav'],
    visualFlags: { butter, cheese },
  });
});

// ── 4. CHAAT (11) ────────────────────────────────────────────────
const chaatConfigs: FoodExperienceConfig[] = (
  [
    ['ch_01', 'bombay-bhel', 'Bombay Bhel', 60, 4, true, 'bhel', false, false, false],
    ['ch_02', 'papdi-chaat', 'Papdi Chaat', 60, 4, true, 'papdi', true, false, false],
    ['ch_03', 'dahi-puri', 'Dahi Puri', 60, 4, true, 'puri', true, false, false],
    ['ch_04', 'sev-puri', 'Sev Puri', 60, 4, true, 'papdi', false, false, false],
    ['ch_05', 'chutney-puri', 'Chutney Puri', 60, 3, true, 'puri', false, false, false],
    ['ch_06', 'basket-chaat', 'Basket Chaat', 60, 5, true, 'basket', true, false, false],
    ['ch_07', 'cheese-basket-chaat', 'Cheese Basket Chaat', 90, 6, true, 'basket', true, true, false],
    ['ch_08', 'cheese-bombay-bhel', 'Cheese Bombay Bhel', 90, 5, true, 'bhel', false, true, false],
    ['ch_09', 'cheese-papdi-chaat', 'Cheese Papdi Chaat', 90, 5, true, 'papdi', true, true, false],
    ['ch_10', 'samosa-chaat', 'Samosa Chaat', 50, 4, false, 'samosa', true, false, true],
    ['ch_11', 'kachori-chaat', 'Kachori Chaat', 50, 4, true, 'kachori', true, false, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, jain, base, curd, cheese, crushed]) => {
  const layers: IngredientLayerSpec[] = [
    l('base', base === 'basket' ? 'Crisp Potato Basket' : base === 'bhel' ? 'Puffed Rice Bhel' : base === 'puri' ? 'Crisp Puri Shells' : base === 'samosa' ? 'Crushed Samosa' : base === 'kachori' ? 'Flaky Kachori' : 'Crisp Flat Papdi', `chaat_${base}`, '#D49A42', 64, 18, 'drop', 0, '#9E6B24'),
    l('chutney', 'Sweet & Mint Chutneys', 'chutney_drizzle', '#3D8C40', 18, 0, 'pour', 1, '#7A3018'),
  ];
  if (curd) layers.push(l('curd', 'Chilled Sweet Curd', 'curd_dollop', '#FFFDF5', -18, -8, 'pour', 2, '#EFE9D9'));
  layers.push(l('sev', 'Golden Nylon Sev', 'sev_ring', '#F0B93A', -46, -16, 'sprinkle', 3, '#FCE07C'));
  if (cheese) layers.push(l('cheese', 'Grated Cheese Crown', 'grated_cheese', '#FFD966', -74, -26, 'sprinkle', 4, '#FFF2B2'));
  return buildExp({
    menuItemId,
    templateId: 'chaat',
    categoryDisplay: 'Chaat',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: jain,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: cheese ? ['cheese_melt', 'seasoning_drop'] : ['seasoning_drop'],
    cookingLabel: crushed ? 'Layered crushed base & fresh garnish' : cheese ? 'Finished with fresh grated cheese' : 'Chutneys drizzled & sev topped',
    accentColor: '#E07A22',
    stageBackground: '#FFF4DF',
    servingVessel: 'plate',
    layers,
    timelineSteps: ['Place crispy base', 'Pour chutneys', ...(curd ? ['Spoon chilled curd'] : []), 'Sprinkle sev', ...(cheese ? ['Add grated cheese'] : [])],
    visualFlags: { base, curd, cheese },
  });
});

// ── 5. CHINESE (8) ───────────────────────────────────────────────
const chineseConfigs: FoodExperienceConfig[] = (
  [
    ['cn_01', 'manchurian-dry', 'Manchurian Dry', 100, 9, false, 'manchurian', false, false],
    ['cn_02', 'manchurian-gravy', 'Manchurian Gravy', 110, 10, false, 'manchurian', true, false],
    ['cn_03', 'fried-rice', 'Fried Rice', 90, 9, false, 'rice', false, false],
    ['cn_04', 'veg-hakka-noodles', 'Veg Hakka Noodles', 90, 9, false, 'noodles', false, false],
    ['cn_05', 'pasta', 'Pasta', 90, 10, true, 'pasta', true, false],
    ['cn_06', 'manchurian-fried-rice', 'Manchurian Fried Rice', 130, 11, false, 'rice_manch', false, false],
    ['cn_07', 'manchurian-noodles', 'Manchurian Noodles', 130, 11, false, 'noodles_manch', false, false],
    ['cn_08', 'paneer-chilli-dry', 'Paneer Chilli Dry', 150, 11, false, 'paneer', false, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, jain, style, gravy, hasPaneer]) => {
  const layers: IngredientLayerSpec[] = [
    l('bowl', 'Serving Wok Bowl', 'wok_bowl', '#242320', 60, 22, 'rise', 0, '#44413B'),
  ];
  if (gravy) layers.push(l('gravy', style === 'pasta' ? 'Herb Tomato Cream' : 'Rich Soy Gravy', 'gravy_pool', style === 'pasta' ? '#D65A31' : '#5A2C16', 18, 6, 'pour', 1, '#9E4B23'));
  layers.push(
    l(
      'main',
      style.includes('rice') ? 'Wok Fried Rice' : style.includes('noodles') ? 'Hakka Noodles' : style === 'pasta' ? 'Penne Pasta' : hasPaneer ? 'Golden Paneer Cubes' : 'Veg Manchurian',
      `chinese_${style}`,
      style === 'pasta' ? '#EBA84A' : hasPaneer ? '#FFF1CF' : style.includes('rice') ? '#E3C37A' : style.includes('noodles') ? '#E9B95C' : '#7D3E1C',
      -10,
      -4,
      'toss',
      2,
      '#B85A26'
    ),
    l('veggies', 'Peppers & Spring Onion', 'wok_veggies', '#2E8B4A', -48, -18, 'sprinkle', 3, '#D94B38')
  );
  if (style.includes('manch')) {
    layers.push(l('manch_top', 'Crispy Manchurian Balls', 'manchurian_balls', '#703418', -74, -22, 'drop', 4, '#A8572A'));
  }
  return buildExp({
    menuItemId,
    templateId: 'chinese',
    categoryDisplay: 'Chinese',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: jain,
    fallbackPhoto: '/assets/food/meals.jpg',
    cookingEffects: ['wok_toss', 'steam'],
    cookingLabel: style === 'pasta' ? 'Herb sauce tossing & simmer' : 'High-flame wok tossing & glaze',
    accentColor: '#C4452B',
    stageBackground: '#FCECE4',
    hasSteam: true,
    servingVessel: 'bowl',
    layers,
    timelineSteps: ['Heat wok bowl', ...(gravy ? ['Simmer sauce'] : []), 'Toss main dish', 'Add crunchy veggies', ...(style.includes('manch') ? ['Top with manchurian'] : [])],
    visualFlags: { style, gravy, hasPaneer },
  });
});

// ── 6. BURGER (4) ────────────────────────────────────────────────
const burgerConfigs: FoodExperienceConfig[] = (
  [
    ['bg_01', 'aloo-tikki', 'Aloo Tikki Burger', 80, 7, false, false],
    ['bg_02', 'veg-aloo-tikki', 'Veg Aloo Tikki Burger', 90, 7, true, false],
    ['bg_03', 'cheese-aloo-tikki', 'Cheese Aloo Tikki Burger', 110, 8, false, true],
    ['bg_04', 'cheese-veg-aloo-tikki', 'Cheese Veg Aloo Tikki Burger', 130, 8, true, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, hasVeg, hasCheese]) => {
  const layers: IngredientLayerSpec[] = [
    l('bun_bot', 'Toasted Bun Base', 'bun_bottom', '#D99643', 92, 42, 'rise', 0, '#FBE6BE'),
    l('sauce', 'Creamy Burger Sauce', 'mayo_swirl', '#FFF5DE', 56, 24, 'spread', 1, '#F29F58'),
  ];
  if (hasVeg) layers.push(l('veg', 'Lettuce, Tomato & Cucumber', 'burger_veggies', '#3E9A48', 26, 12, 'drop', 2, '#D94338'));
  layers.push(l('patty', 'Herb Aloo Tikki Patty', 'aloo_patty', '#B86E22', -4, -2, 'drop', 3, '#E0A145'));
  if (hasCheese) layers.push(l('cheese', 'Melted Cheese Slice', 'cheese_slice', '#FFC93C', -36, -16, 'drop', 4, '#FFE58F'));
  layers.push(l('bun_top', 'Sesame Bun Crown', 'bun_top', '#CF842E', -94, -36, 'press', layers.length, '#FFF0CC'));
  return buildExp({
    menuItemId,
    templateId: 'burger',
    categoryDisplay: 'Burger',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: false,
    fallbackPhoto: '/assets/food/burger.jpg',
    cookingEffects: hasCheese ? ['cheese_melt', 'steam'] : ['tawa_sear'],
    cookingLabel: hasCheese ? 'Toasted bun & warm cheese melt' : 'Golden crisp patty stack',
    accentColor: '#D97B29',
    stageBackground: '#FFF0DF',
    hasSteam: true,
    servingVessel: 'plate',
    layers,
    timelineSteps: ['Set bottom bun', 'Spread sauce', ...(hasVeg ? ['Layer fresh veggies'] : []), 'Place aloo tikki', ...(hasCheese ? ['Melt cheese slice'] : []), 'Cap sesame bun'],
    visualFlags: { hasVeg, hasCheese },
  });
});

// ── 7. BREAKFAST (3) ─────────────────────────────────────────────
const breakfastConfigs: FoodExperienceConfig[] = (
  [
    ['bs_01', 'samosa', 'Samosa', 30, 3, false, 'samosa'],
    ['bs_02', 'kachori', 'Kachori', 30, 3, true, 'kachori'],
    ['bs_03', 'poha', 'Poha', 30, 4, false, 'poha'],
  ] as const
).map(([menuItemId, slug, name, price, prep, jain, kind]) => ({
  ...buildExp({
    menuItemId,
    templateId: 'breakfast',
    categoryDisplay: 'Breakfast',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: jain,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: kind === 'poha' ? ['seasoning_drop', 'steam'] : ['frying_finish', 'steam'],
    cookingLabel: kind === 'poha' ? 'Flattened rice tempering & garnish' : 'Flaky golden fry & chutney',
    accentColor: kind === 'poha' ? '#D69E2E' : '#C67B28',
    stageBackground: '#FFF7E0',
    hasSteam: true,
    servingVessel: 'plate',
    layers:
      kind === 'poha'
        ? [
            l('poha', 'Spiced Yellow Poha', 'poha_mound', '#F1C94A', 30, 10, 'drop', 0, '#D49E1D'),
            l('peanuts', 'Peanuts & Curry Leaves', 'curry_peanuts', '#8C5220', -16, -4, 'sprinkle', 1, '#2E7D32'),
            l('sev', 'Sev & Lemon Wedge', 'sev_ring', '#EAB539', -50, -14, 'sprinkle', 2, '#F7EA59'),
          ]
        : [
            l('main', kind === 'samosa' ? 'Flaky Samosa Shell' : 'Crispy Lentil Kachori', kind === 'samosa' ? 'samosa_cone' : 'kachori_disc', '#C9842E', 24, 6, 'drop', 0, '#9A5B14'),
            l('fill', kind === 'samosa' ? 'Peas & Potato Filling' : 'Spiced Dal Filling', 'filling_preview', kind === 'samosa' ? '#B9923C' : '#96561E', -12, -4, 'rise', 1, '#4C9A45'),
            l('chutney', 'Green & Tamarind Dip', 'chutney_cup', '#3D8C40', -44, -14, 'drop', 2, '#7A3519'),
          ],
    timelineSteps: kind === 'poha' ? ['Serve warm poha', 'Add peanuts & curry leaves', 'Finish with sev & lemon'] : ['Crisp golden shell', 'Preview spiced filling', 'Serve with fresh chutney'],
    visualFlags: { kind },
  }),
}));

// ── 8. PULAV (2) ─────────────────────────────────────────────────
const pulavConfigs: FoodExperienceConfig[] = (
  [
    ['pl_01', 'veg-pulav', 'Veg Pulav', 90, 8, false],
    ['pl_02', 'veg-paneer-pulav', 'Veg Paneer Pulav', 120, 9, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, hasPaneer]) => {
  const layers: IngredientLayerSpec[] = [
    l('bowl', 'Serving Bowl', 'wok_bowl', '#34302C', 60, 22, 'rise', 0, '#595149'),
    l('rice', 'Fragrant Basmati Rice', 'pulav_rice', '#F2E2B6', 16, 4, 'pour', 1, '#D9C082'),
    l('vegs', 'Garden Peas & Carrots', 'pulav_vegs', '#3B9444', -18, -6, 'sprinkle', 2, '#E66B2C'),
  ];
  if (hasPaneer) layers.push(l('paneer', 'Golden Paneer Cubes', 'paneer_cubes', '#FFF2D1', -54, -18, 'drop', 3, '#D2923E'));
  return buildExp({
    menuItemId,
    templateId: 'pulav',
    categoryDisplay: 'Pulav',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: true,
    fallbackPhoto: '/assets/food/meals.jpg',
    cookingEffects: ['steam', 'seasoning_drop'],
    cookingLabel: hasPaneer ? 'Steamed pulav topped with paneer' : 'Aromatic vegetable butter steam',
    accentColor: '#3E8E41',
    stageBackground: '#F4F7E6',
    hasSteam: true,
    servingVessel: 'bowl',
    layers,
    timelineSteps: ['Warm bowl', 'Pour basmati rice', 'Fold garden veggies', ...(hasPaneer ? ['Place golden paneer'] : [])],
    visualFlags: { hasPaneer },
  });
});

// ── 9. PARATHA (5) ───────────────────────────────────────────────
const parathaConfigs: FoodExperienceConfig[] = (
  [
    ['pr_01', 'aloo', 'Aloo Paratha', 90, 10, false, true, false, false],
    ['pr_02', 'cheese', 'Cheese Paratha', 110, 10, true, false, true, false],
    ['pr_03', 'paneer', 'Paneer Paratha', 110, 10, true, false, false, true],
    ['pr_04', 'cheese-aloo', 'Cheese Aloo Paratha', 130, 11, false, true, true, false],
    ['pr_05', 'cheese-paneer', 'Cheese Paneer Paratha', 150, 11, true, false, true, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, jain, aloo, cheese, paneer]) => {
  const layers: IngredientLayerSpec[] = [
    l('dough', 'Whole-Wheat Dough Base', 'paratha_disc', '#DDA85E', 52, 16, 'rise', 0, '#9E6123'),
    l('stuff', aloo && cheese ? 'Aloo & Cheese Stuffing' : paneer && cheese ? 'Paneer & Cheese Stuffing' : aloo ? 'Spiced Potato Stuffing' : paneer ? 'Herb Paneer Stuffing' : 'Melted Cheese Filling', 'stuffing_ring', paneer ? '#FFF2D0' : aloo ? '#C9892C' : '#FFD65C', 0, 2, 'spread', 1, cheese ? '#FFCF40' : '#4C9A45'),
    l('top', 'Flattened Tawa Layer', 'paratha_top', '#CF8D3D', -48, -10, 'press', 2, '#7E4512'),
    l('butter', 'Warm Butter Pat', 'butter_pat', '#F8D45C', -78, -22, 'drop', 3, '#FFF2B2'),
  ];
  return buildExp({
    menuItemId,
    templateId: 'paratha',
    categoryDisplay: 'Paratha',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: jain,
    fallbackPhoto: '/assets/food/meals.jpg',
    cookingEffects: cheese ? ['tawa_sear', 'cheese_melt', 'butter_melt'] : ['tawa_sear', 'butter_melt'],
    cookingLabel: 'Stuffed, rolled & seared golden on tawa',
    accentColor: '#C27428',
    stageBackground: '#FFF0DD',
    hasSteam: true,
    servingVessel: 'plate',
    layers,
    timelineSteps: ['Roll wheat dough', 'Pack rich stuffing', 'Seal & sear golden', 'Top with butter pat'],
    visualFlags: { aloo, cheese, paneer },
  });
});

// ── 10. BEVERAGES (2) ────────────────────────────────────────────
const beverageConfigs: FoodExperienceConfig[] = (
  [
    ['bv_01', 'tea', 'Tea', 10, 2, '#B66F39', '#E6B786', 'Masala Chai Brewing'],
    ['bv_02', 'coffee', 'Coffee', 20, 3, '#5C3A21', '#E8D5C2', 'Frothy Coffee Pouring'],
  ] as const
).map(([menuItemId, slug, name, price, prep, liquidColor, frothColor, label]) =>
  buildExp({
    menuItemId,
    templateId: 'beverages',
    categoryDisplay: 'Beverages',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: true,
    fallbackPhoto: '/assets/food/beverages.jpg',
    cookingEffects: ['liquid_pour', 'steam'],
    cookingLabel: label,
    accentColor: liquidColor,
    stageBackground: slug === 'tea' ? '#FFF1E3' : '#F3ECE5',
    hasSteam: true,
    servingVessel: 'cup',
    layers: [
      l('cup', 'Campus Hot Cup', 'cup_vessel', '#FFFDF8', 66, 20, 'rise', 0, '#D6C7B5'),
      l('liquid', slug === 'tea' ? 'Ginger Cardamom Chai' : 'Rich Brewed Coffee', 'cup_liquid', liquidColor, 4, -2, 'pour', 1, frothColor),
      l('froth', slug === 'tea' ? 'Warm Milk Crema' : 'Velvet Coffee Froth', 'cup_froth', frothColor, -42, -20, 'spread', 2, '#FFFFFF'),
      l('steam', 'Aromatic Steam', 'steam_wisps', '#D6CEC4', -80, -48, 'rise', 3),
    ],
    timelineSteps: ['Set warm cup', `Pour hot ${name.toLowerCase()}`, 'Settle crema/froth', 'Rising fresh steam'],
    visualFlags: { beverage: slug },
  })
);

// ── 11. MASKA BUN (3) ────────────────────────────────────────────
const maskaBunConfigs: FoodExperienceConfig[] = (
  [
    ['mb_01', 'butter', 'Butter Maska Bun', 35, false, false],
    ['mb_02', 'jam', 'Jam Maska Bun', 40, true, false],
    ['mb_03', 'chocolate', 'Chocolate Maska Bun', 50, false, true],
  ] as const
).map(([menuItemId, slug, name, price, jam, choco]) => {
  const layers: IngredientLayerSpec[] = [
    l('bun_bot', 'Soft Bakery Bun', 'maska_bottom', '#E5AD60', 68, 28, 'rise', 0, '#FFF1D6'),
    l('butter', 'Whipped Salted Butter', 'butter_spread', '#FBE07B', 20, 6, 'spread', 1, '#FFF6C8'),
  ];
  if (jam) layers.push(l('jam', 'Mixed-Fruit Jam', 'jam_spread', '#C82A4D', -16, -6, 'spread', 2, '#EE6078'));
  if (choco) layers.push(l('choco', 'Melted Chocolate Spread', 'choco_spread', '#4E2A1A', -16, -6, 'spread', 2, '#824D30'));
  layers.push(l('bun_top', 'Glazed Bun Top', 'maska_top', '#D8923A', -80, -32, 'press', layers.length, '#FDEAC4'));
  return buildExp({
    menuItemId,
    templateId: 'maska-bun',
    categoryDisplay: 'Maska Bun',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: 3,
    jainAvailable: true,
    fallbackPhoto: '/assets/food/beverages.jpg',
    cookingEffects: choco ? ['butter_melt', 'steam'] : ['butter_melt'],
    cookingLabel: choco ? 'Warm chocolate & butter melt' : jam ? 'Butter & sweet jam glaze' : 'Thick whipped maska spread',
    accentColor: choco ? '#5B311E' : jam ? '#C82A4D' : '#D99E26',
    stageBackground: choco ? '#F6EBE4' : jam ? '#FDEAEF' : '#FFF6DE',
    servingVessel: 'plate',
    layers,
    timelineSteps: ['Slice bakery bun', 'Spread whipped butter', ...(jam ? ['Layer fruit jam'] : choco ? ['Spread chocolate'] : []), 'Close bun'],
    visualFlags: { jam, choco },
  });
});

// ── 12. MAGGI (6) ────────────────────────────────────────────────
const maggiConfigs: FoodExperienceConfig[] = (
  [
    ['mg_01', 'plain', 'Plain Maggi', 50, 6, false, false, false, false],
    ['mg_02', 'butter', 'Butter Maggi', 60, 6, true, false, false, false],
    ['mg_03', 'veg', 'Veg Maggi', 60, 7, false, true, false, false],
    ['mg_04', 'double-masala', 'Double Masala Maggi', 60, 6, false, false, true, false],
    ['mg_05', 'cheese', 'Cheese Maggi', 70, 7, false, false, false, true],
    ['mg_06', 'veg-cheese', 'Veg Cheese Maggi', 90, 8, false, true, false, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, butter, veg, doubleMasala, cheese]) => {
  const layers: IngredientLayerSpec[] = [
    l('bowl', 'Steaming Bowl', 'maggi_bowl', '#1E2D24', 70, 26, 'rise', 0, '#E05A2B'),
    l('noodles', 'Springy Maggi Noodles', 'maggi_noodles', doubleMasala ? '#E39724' : '#F2C138', 18, 4, 'drop', 1, '#C97E12'),
    l('masala', doubleMasala ? 'Double Signature Masala' : 'Maggi Tastemaker Masala', 'masala_dust', doubleMasala ? '#8C3016' : '#B8551E', -18, -8, 'sprinkle', 2, '#E06824'),
  ];
  if (veg) layers.push(l('veg', 'Corn, Peas & Capsicum', 'maggi_vegs', '#2F9E44', -46, -16, 'sprinkle', 3, '#F2C94C'));
  if (butter) layers.push(l('butter', 'Melting Butter Dollop', 'butter_pat', '#FFE066', -54, -18, 'drop', 3, '#FFF5B8'));
  if (cheese) layers.push(l('cheese', 'Blanket of Grated Cheese', 'grated_cheese', '#FFD966', -74, -24, 'sprinkle', 4, '#FFF3B0'));
  return buildExp({
    menuItemId,
    templateId: 'maggi',
    categoryDisplay: 'Maggi',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: true,
    fallbackPhoto: '/assets/food/meals.jpg',
    cookingEffects: cheese ? ['cheese_melt', 'steam'] : butter ? ['butter_melt', 'steam'] : ['seasoning_drop', 'steam'],
    cookingLabel: veg && cheese ? 'Veggies tossed & cheese melted hot' : cheese ? 'Creamy cheese melting into noodles' : butter ? 'Golden butter melting over noodles' : doubleMasala ? 'Extra bold double masala dust' : 'Piping hot masala simmer',
    accentColor: '#E07A16',
    stageBackground: '#FFF4DC',
    hasSteam: true,
    servingVessel: 'bowl',
    layers,
    timelineSteps: ['Place bowl', 'Swirl noodles', doubleMasala ? 'Dust double masala' : 'Mix masala', ...(veg ? ['Toss veggies'] : []), ...(butter ? ['Melt butter'] : []), ...(cheese ? ['Blanket cheese'] : [])],
    visualFlags: { butter, veg, doubleMasala, cheese },
  });
});

// ── 13. PUFF (6) ─────────────────────────────────────────────────
const puffConfigs: FoodExperienceConfig[] = (
  [
    ['pf_01', 'regular', 'Regular Puff', 25, 2, false, false, false, false],
    ['pf_02', 'butter', 'Butter Puff', 30, 3, true, false, false, false],
    ['pf_03', 'masala-sev', 'Masala Sev Puff', 35, 3, false, true, false, false],
    ['pf_04', 'cheese', 'Cheese Puff', 50, 4, false, false, true, false],
    ['pf_05', 'mayo', 'Mayo Puff', 55, 4, false, false, false, true],
    ['pf_06', 'cheese-mayo', 'Cheese Mayo Puff', 70, 4, false, false, true, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, butter, sev, cheese, mayo]) => {
  const layers: IngredientLayerSpec[] = [
    l('p_bot', 'Flaky Pastry Base', 'puff_bottom', '#D99E4E', 76, 30, 'rise', 0, '#B8762C'),
    l('fill', 'Spiced Potato Masala', 'puff_filling', '#A96023', 16, 4, 'spread', 1, '#589C44'),
  ];
  if (butter) layers.push(l('butter', 'Warm Melted Butter', 'butter_pat', '#F8D45C', -18, -8, 'spread', 2));
  if (sev) layers.push(l('sev', 'Masala Chutney & Sev', 'sev_ring', '#EAB539', -26, -10, 'sprinkle', 2, '#C93C2B'));
  if (mayo) layers.push(l('mayo', 'Garlic Mayo Layer', 'mayo_swirl', '#FFFDF5', -36, -12, 'pour', 3));
  if (cheese) layers.push(l('cheese', 'Grated Cheese', 'grated_cheese', '#FFD966', -58, -20, 'sprinkle', 4));
  layers.push(l('p_top', 'Golden Pastry Lid', 'puff_top', '#CF8F3E', -90, -34, 'press', layers.length, '#F5D59B'));
  return buildExp({
    menuItemId,
    templateId: 'puff',
    categoryDisplay: 'Puff',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: false,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: cheese ? ['cheese_melt', 'steam'] : butter ? ['butter_melt', 'steam'] : ['steam'],
    cookingLabel: cheese && mayo ? 'Creamy mayo & melted cheese puff' : sev ? 'Split puff loaded with masala sev' : 'Crisp multi-layer baked pastry',
    accentColor: '#C97B22',
    stageBackground: '#FFF4E2',
    hasSteam: true,
    servingVessel: 'plate',
    layers,
    timelineSteps: ['Split crisp pastry', 'Reveal potato masala', ...(butter ? ['Brush butter'] : []), ...(sev ? ['Top masala sev'] : []), ...(mayo ? ['Swirl mayo'] : []), ...(cheese ? ['Layer cheese'] : []), 'Close puff'],
    visualFlags: { butter, sev, cheese, mayo },
  });
});

// ── 14. FRIES (4) ────────────────────────────────────────────────
const friesConfigs: FoodExperienceConfig[] = (
  [
    ['ff_01', 'french', 'French Fries', 90, 6, false, false],
    ['ff_02', 'peri-peri', 'Peri Peri French Fries', 100, 6, true, false],
    ['ff_03', 'cheese', 'Cheese French Fries', 120, 7, false, true],
    ['ff_04', 'cheese-peri-peri', 'Cheese Peri Peri Fries', 130, 7, true, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, peri, cheese]) => {
  const layers: IngredientLayerSpec[] = [
    l('box', 'Kraft Serving Carton', 'fries_box', '#C83E2B', 64, 24, 'rise', 0, '#FFF1D4'),
    l('sticks', 'Crispy Golden Batons', 'fries_sticks', '#F2B83B', -12, -2, 'drop', 1, '#C98A1C'),
  ];
  if (peri) layers.push(l('peri', 'Fiery Peri-Peri Dust', 'peri_peri_dust', '#D93B26', -48, -12, 'sprinkle', 2, '#FF8042'));
  if (cheese) layers.push(l('cheese', 'Silky Cheese Sauce', 'cheese_sauce_drip', '#FFCE44', -68, -20, 'pour', 3, '#FFF2B2'));
  return buildExp({
    menuItemId,
    templateId: 'fries',
    categoryDisplay: 'Fries',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: true,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: cheese ? ['cheese_melt', 'seasoning_drop'] : peri ? ['seasoning_drop'] : ['frying_finish'],
    cookingLabel: peri && cheese ? 'Peri-peri dust & warm cheese pour' : cheese ? 'Drizzling silky cheese sauce' : peri ? 'Shaking zesty peri-peri spice' : 'Fresh golden salted crunch',
    accentColor: peri ? '#D93B26' : '#E09F1F',
    stageBackground: peri ? '#FFECE6' : '#FFF7E0',
    hasSteam: true,
    servingVessel: 'carton',
    layers,
    timelineSteps: ['Position carton', 'Drop golden fries', ...(peri ? ['Dust peri-peri spice'] : []), ...(cheese ? ['Drizzle cheese sauce'] : [])],
    visualFlags: { peri, cheese },
  });
});

// ── 15. MOMOS (2) ────────────────────────────────────────────────
const momosConfigs: FoodExperienceConfig[] = (
  [
    ['mm_01', 'fried', 'Fried Momos', 90, 8, false],
    ['mm_02', 'fried-peri-peri', 'Fried Peri Peri Momos', 100, 8, true],
  ] as const
).map(([menuItemId, slug, name, price, prep, peri]) => {
  const layers: IngredientLayerSpec[] = [
    l('momos', 'Crisp Fried Dumplings', 'momo_dumplings', '#E3AA5C', 28, 8, 'drop', 0, '#B0702B'),
    l('dip', 'Fiery Garlic Red Dip', 'red_dip', '#C82F23', -16, 4, 'pour', 1, '#FF6B4A'),
  ];
  if (peri) layers.push(l('peri', 'Peri-Peri Seasoning', 'peri_peri_dust', '#D93B26', -56, -18, 'sprinkle', 2));
  return buildExp({
    menuItemId,
    templateId: 'momos',
    categoryDisplay: 'Momos',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: false,
    fallbackPhoto: '/assets/food/snacks.jpg',
    cookingEffects: peri ? ['frying_finish', 'seasoning_drop', 'steam'] : ['frying_finish', 'steam'],
    cookingLabel: peri ? 'Golden fried & tossed in peri-peri' : 'Crisp golden plating with red dip',
    accentColor: '#C82F23',
    stageBackground: '#FFEDE6',
    hasSteam: true,
    servingVessel: 'plate',
    layers,
    timelineSteps: ['Plate golden momos', 'Place fiery garlic dip', ...(peri ? ['Dust peri-peri spice'] : [])],
    visualFlags: { peri },
  });
});

// ── 16. SANDWICH (18) ────────────────────────────────────────────
const sandwichConfigs: FoodExperienceConfig[] = (
  [
    ['sw_01', 'bread-butter', 'Bread Butter', 35, 3, true, false, false, false, false, false, false, false, false, false],
    ['sw_02', 'jam-sandwich', 'Jam Sandwich', 35, 3, true, false, true, false, false, false, false, false, false, false],
    ['sw_03', 'chutney', 'Chutney Sandwich', 40, 3, true, false, false, true, false, false, false, false, false, false],
    ['sw_04', 'sing-sev', 'Sing Sev Sandwich', 40, 4, true, false, false, true, true, false, false, false, false, false],
    ['sw_05', 'butter-toast', 'Butter Toast', 40, 4, true, true, false, false, false, false, false, false, false, false],
    ['sw_06', 'jam-toast', 'Jam Toast', 40, 4, true, true, true, false, false, false, false, false, false, false],
    ['sw_07', 'chocolate', 'Chocolate Sandwich', 50, 5, true, true, false, false, false, false, false, false, false, true],
    ['sw_08', 'aloo-matar-grill', 'Aloo Matar Grill', 60, 7, false, true, false, true, false, true, false, false, false, false],
    ['sw_09', 'veg', 'Veg Sandwich', 60, 6, false, false, false, true, false, false, true, false, false, false],
    ['sw_10', 'aloo-matar-veg', 'Aloo Matar Veg', 70, 8, false, true, false, true, false, true, true, false, false, false],
    ['sw_11', 'cheese-grill', 'Cheese Grill', 80, 7, true, true, false, true, false, false, false, true, false, false],
    ['sw_12', 'club-grill', 'Club Grill', 100, 9, false, true, false, true, false, true, true, false, true, false],
    ['sw_13', 'cheese-aloo-matar', 'Cheese Aloo Matar', 90, 8, false, true, false, true, false, true, false, true, false, false],
    ['sw_14', 'cheese-veg', 'Cheese Veg', 100, 8, false, true, false, true, false, false, true, true, false, false],
    ['sw_15', 'cheese-chilli-toast', 'Cheese Chilli Toast', 110, 8, true, true, false, false, false, false, true, true, false, false],
    ['sw_16', '3-in-1-grill', '3-in-1 Grill', 130, 10, false, true, false, true, true, true, true, false, true, false],
    ['sw_17', 'cheese-club-grill', 'Cheese Club Grill', 130, 10, false, true, false, true, false, true, true, true, true, false],
    ['sw_18', 'cheese-3-in-1', 'Cheese 3-in-1', 160, 11, false, true, false, true, true, true, true, true, true, false],
  ] as const
).map(([menuItemId, slug, name, price, prep, jain, grilled, jam, chutney, sev, alooMatar, veg, cheese, triple, choco]) => {
  const breadCol = grilled ? '#CE9345' : '#F2DEC0';
  const layers: IngredientLayerSpec[] = [
    l('b_bot', grilled ? 'Grilled Bread Base' : 'Soft Bread Slice', 'bread_bottom', breadCol, 90, 38, 'rise', 0, '#FFF1D9'),
    l('spread', choco ? 'Rich Chocolate Spread' : jam ? 'Sweet Fruit Jam' : chutney ? 'Mint Green Chutney' : 'Creamy Butter Spread', 'bread_spread', choco ? '#4E2A1A' : jam ? '#C82A4D' : chutney ? '#3E8C40' : '#F8DC78', 46, 18, 'spread', 1),
  ];
  if (alooMatar) layers.push(l('aloo', 'Aloo Matar Masala', 'aloo_matar_fill', '#BA7B24', 18, 6, 'spread', 2, '#4C9A45'));
  if (veg) layers.push(l('veg', slug.includes('chilli') ? 'Chilli & Capsicum' : 'Fresh Veg Slices', 'sandwich_veggies', '#2E8B4A', -8, -4, 'drop', 3, '#D94338'));
  if (sev) layers.push(l('sev', 'Peanuts & Crunchy Sev', 'sev_ring', '#EAB539', -22, -8, 'sprinkle', 3, '#9E6123'));
  if (triple) layers.push(l('b_mid', 'Club Middle Bread', 'bread_mid', breadCol, -36, -14, 'slide_left', 4, '#FFF1D9'));
  if (cheese) layers.push(l('cheese', 'Melted Cheese Layer', 'cheese_slice', '#FFD24C', -58, -20, 'drop', 5, '#FFF0B2'));
  layers.push(l('b_top', grilled ? 'Golden Grill Top' : 'Top Bread Slice', 'bread_top', breadCol, -96, -34, 'press', layers.length, grilled ? '#754116' : '#FFF1D9'));
  return buildExp({
    menuItemId,
    templateId: 'sandwich',
    categoryDisplay: 'Sandwiches',
    slug,
    name,
    variantLabel: 'Regular',
    basePriceInr: price,
    prepMinutes: prep,
    jainAvailable: jain,
    fallbackPhoto: '/assets/food/hero.jpg',
    cookingEffects: grilled && cheese ? ['grill_press', 'cheese_melt', 'steam'] : grilled ? ['grill_press', 'steam'] : ['none'],
    cookingLabel: triple ? 'Triple-decker golden grill press' : grilled && cheese ? 'Grill marks & bubbling cheese' : grilled ? 'Crisp golden toast press' : 'Freshly assembled soft layers',
    accentColor: grilled ? '#C97B22' : '#27864A',
    stageBackground: grilled ? '#FFF2E0' : '#F2F7EB',
    hasSteam: grilled,
    servingVessel: 'board',
    layers,
    timelineSteps: ['Place base bread', 'Spread base layer', ...(alooMatar ? ['Pack aloo matar'] : []), ...(veg ? ['Layer veggies'] : []), ...(sev ? ['Sprinkle sing & sev'] : []), ...(triple ? ['Add club bread'] : []), ...(cheese ? ['Melt cheese'] : []), grilled ? 'Grill golden crisp' : 'Close sandwich'],
    visualFlags: { grilled, jam, chutney, sev, alooMatar, veg, cheese, triple, choco },
  });
});

export const FOOD_EXPERIENCES: FoodExperienceConfig[] = [
  ...vadapavConfigs,
  ...dabeliConfigs,
  ...samosaPavConfigs,
  ...chaatConfigs,
  ...chineseConfigs,
  ...burgerConfigs,
  ...breakfastConfigs,
  ...pulavConfigs,
  ...parathaConfigs,
  ...beverageConfigs,
  ...maskaBunConfigs,
  ...maggiConfigs,
  ...puffConfigs,
  ...friesConfigs,
  ...momosConfigs,
  ...sandwichConfigs,
];

export const CATEGORY_TEMPLATES: CategoryTemplateMeta[] = [
  { id: 'vadapav', label: 'Vadapav', phase: 1, phaseLabel: 'Layered', summary: 'Pav split, vada drop, chutney, butter/cheese/mayo.', count: vadapavConfigs.length },
  { id: 'dabeli', label: 'Dabeli', phase: 1, phaseLabel: 'Layered', summary: 'Kutchi masala, peanuts, pomegranate, sev, butter/cheese.', count: dabeliConfigs.length },
  { id: 'samosa-pav', label: 'Samosa Pav', phase: 1, phaseLabel: 'Layered', summary: 'Pav separation, crisp samosa, chutneys, variant finish.', count: samosaPavConfigs.length },
  { id: 'burger', label: 'Burger', phase: 1, phaseLabel: 'Layered', summary: 'Exploded bun stack, veggies, aloo tikki, melted cheese.', count: burgerConfigs.length },
  { id: 'sandwich', label: 'Sandwiches', phase: 1, phaseLabel: 'Layered', summary: 'Single to triple-decker club with spreads & grill marks.', count: sandwichConfigs.length },
  { id: 'maska-bun', label: 'Maska Bun', phase: 1, phaseLabel: 'Layered', summary: 'Bakery bun opening with butter, jam, or chocolate.', count: maskaBunConfigs.length },
  { id: 'maggi', label: 'Maggi', phase: 2, phaseLabel: 'Mixed', summary: 'Noodles, masala, veggies, melting butter & cheese.', count: maggiConfigs.length },
  { id: 'chinese', label: 'Chinese', phase: 2, phaseLabel: 'Mixed', summary: 'Wok tossing noodles, rice, gravy, paneer & manchurian.', count: chineseConfigs.length },
  { id: 'pulav', label: 'Pulav', phase: 2, phaseLabel: 'Mixed', summary: 'Steaming basmati rice, garden veggies & paneer.', count: pulavConfigs.length },
  { id: 'chaat', label: 'Chaat', phase: 2, phaseLabel: 'Mixed', summary: 'Bhel, papdi, puri, basket, curd, chutneys & sev.', count: chaatConfigs.length },
  { id: 'paratha', label: 'Paratha', phase: 3, phaseLabel: 'Stuffed & Fried', summary: 'Dough, stuffing preview, tawa sear & warm butter.', count: parathaConfigs.length },
  { id: 'puff', label: 'Puff', phase: 3, phaseLabel: 'Stuffed & Fried', summary: 'Flaky pastry split, masala, sev, mayo & cheese.', count: puffConfigs.length },
  { id: 'momos', label: 'Momos', phase: 3, phaseLabel: 'Stuffed & Fried', summary: 'Crispy dumplings, garlic dip & peri-peri dust.', count: momosConfigs.length },
  { id: 'fries', label: 'Fries', phase: 3, phaseLabel: 'Stuffed & Fried', summary: 'Carton drop, golden batons, peri-peri & cheese pour.', count: friesConfigs.length },
  { id: 'breakfast', label: 'Breakfast', phase: 3, phaseLabel: 'Stuffed & Fried', summary: 'Samosa, kachori filling previews & poha garnish.', count: breakfastConfigs.length },
  { id: 'beverages', label: 'Beverages', phase: 4, phaseLabel: 'Liquid', summary: 'Hot cup placement, chai/coffee pour, crema & steam.', count: beverageConfigs.length },
];

export function getExperiencesForMenuItem(menuItemId: string): FoodExperienceConfig[] {
  return FOOD_EXPERIENCES.filter((e) => e.menuItemId === menuItemId);
}

export function getExperienceSiblings(exp: FoodExperienceConfig): FoodExperienceConfig[] {
  // For multi-variant single items (Vadapav, Dabeli, Samosa Pav) return variants of same dish;
  // for categories like Maggi, Burger, Sandwiches, etc. return the category family so customers can compare visually!
  if (exp.templateId === 'vadapav' || exp.templateId === 'dabeli' || exp.templateId === 'samosa-pav') {
    return getExperiencesForMenuItem(exp.menuItemId);
  }
  return FOOD_EXPERIENCES.filter((e) => e.templateId === exp.templateId);
}

export function findExperienceByIdOrMenuItem(idOrMenuItemId: string, variantLabel?: string): FoodExperienceConfig | undefined {
  const byId = FOOD_EXPERIENCES.find((e) => e.id === idOrMenuItemId);
  if (byId) return byId;
  const byMenu = FOOD_EXPERIENCES.filter((e) => e.menuItemId === idOrMenuItemId);
  if (variantLabel) {
    const exact = byMenu.find((e) => e.variantLabel.toLowerCase() === variantLabel.toLowerCase());
    if (exact) return exact;
  }
  return byMenu[0];
}
