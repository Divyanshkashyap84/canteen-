export type FoodTemplateId =
  | 'vadapav'
  | 'dabeli'
  | 'samosa-pav'
  | 'chaat'
  | 'chinese'
  | 'burger'
  | 'breakfast'
  | 'pulav'
  | 'paratha'
  | 'beverages'
  | 'maska-bun'
  | 'maggi'
  | 'puff'
  | 'fries'
  | 'momos'
  | 'sandwich';

export type RecipeStatus = 'DRAFT' | 'UNDER_REVIEW' | 'APPROVED' | 'PUBLISHED';

export type CookingEffect =
  | 'none'
  | 'butter_melt'
  | 'cheese_melt'
  | 'tawa_sear'
  | 'grill_press'
  | 'wok_toss'
  | 'liquid_pour'
  | 'seasoning_drop'
  | 'steam'
  | 'frying_finish';

export type MotionStyle =
  | 'drop'
  | 'slide_left'
  | 'slide_right'
  | 'spread'
  | 'pour'
  | 'sprinkle'
  | 'rise'
  | 'toss'
  | 'press';

export interface IngredientLayerSpec {
  id: string;
  label: string;
  kind: string;
  color: string;
  accent?: string;
  offsetY: number; // Exploded vertical offset in SVG units
  assembledY: number; // Final vertical position in SVG units
  motion: MotionStyle;
  duration: number;
  order: number;
  note?: string;
}

export interface FoodAssetManifestPaths {
  dir: string;
  configJson: string;
  thumbnail: string;
  hero: string;
  assembled: string;
  exploded: string;
  modelGlb?: string;
  fallbackPhoto: string;
}

export interface FoodExperienceConfig {
  id: string; // unique across all 84 experiences, e.g. 'maggi__veg-cheese'
  menuItemId: string; // maps to referenceMenu / DB menu_items.id
  variantLabel: string; // maps to cartStore variantLabel
  variantDeltaInr: number; // delta over base menuItem priceInr
  slug: string; // directory slug under assets/food/<templateId>/<slug>
  templateId: FoodTemplateId;
  categoryDisplay: string;
  name: string;
  basePriceInr: number;
  priceInr: number; // authoritative reference price for this experience
  prepMinutes: number;
  jainAvailable: boolean;
  recipeStatus: RecipeStatus;
  assetStatus: 'VECTOR_PROTOTYPE' | 'PHOTO_VERIFIED';
  cookingEffects: CookingEffect[];
  cookingLabel: string;
  accentColor: string;
  stageBackground: string;
  hasSteam: boolean;
  servingVessel: 'plate' | 'bowl' | 'cup' | 'carton' | 'board' | 'wrapper';
  layers: IngredientLayerSpec[];
  timelineSteps: string[];
  assets: FoodAssetManifestPaths;
  visualFlags: Record<string, boolean | string | number>;
}

export interface CategoryTemplateMeta {
  id: FoodTemplateId;
  label: string;
  phase: 1 | 2 | 3 | 4;
  phaseLabel: string;
  summary: string;
  count: number;
}
