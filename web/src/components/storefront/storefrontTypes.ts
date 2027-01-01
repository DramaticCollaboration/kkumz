import {
  getContrastRatio,
  getContrastTextColor,
  getRelativeLuminance,
  parseHexColor,
} from '../../utils/colorContrast.ts';

export type ThemeArchetype =
  | 'EDITORIAL_BOTANICAL'
  | 'DARK_TECH_SHOWCASE'
  | 'MAGAZINE_HYBRID'
  | 'COMMUNITY_KINETIC'
  | 'SCENIC_HOSPITALITY'
  | 'CORPORATE_MINIMAL'
  | 'PLAYFUL_POP'
  | 'LUXURY_ATELIER';

export type SurfaceMode = 'LIGHT' | 'WARM' | 'DARK';
export type FontPreset = 'MODERN_SANS' | 'SERIF_EDITORIAL' | 'TECH_MONO' | 'BOLD_SANS';
export type HeroStyle =
  | 'EDITORIAL_STORY'
  | 'PROMO_COMMERCE'
  | 'SPLIT_VISUAL'
  | 'FULL_SCENIC'
  | 'CENTERED_SPOTLIGHT'
  | 'KINETIC_POSTER'
  | 'BENTO_COLLAGE'
  | 'ASYMMETRIC_GALLERY';

export type HeaderVariant =
  | 'CENTERED_EDITORIAL'
  | 'DARK_TECH'
  | 'KINETIC_BOLD'
  | 'SCENIC_CLEAN'
  | 'CORPORATE_STRUCTURED'
  | 'PILL_FLOATING'
  | 'LUXURY_MONOLITH';

export type CardVariant =
  | 'GALLERY_TALL'
  | 'TECH_SPEC'
  | 'MAGAZINE_LEAD'
  | 'KINETIC_BRUTAL'
  | 'SCENIC_ROUND'
  | 'CORPORATE_CLEAN'
  | 'POP_BUBBLE'
  | 'LUXURY_FRAME';

export type FooterVariant =
  | 'EDITORIAL_MINIMAL'
  | 'DARK_TERMINAL'
  | 'KINETIC_BOLD'
  | 'HOSPITALITY_AIRY'
  | 'CORPORATE_COLUMNS'
  | 'POP_PLAYFUL'
  | 'LUXURY_MONOLITH';

export type SectionKey =
  | 'CATALOG_GRID'
  | 'BRAND_STORY'
  | 'SPEC_COMPARISON'
  | 'SUBSCRIPTION_TIERS'
  | 'SESSION_TIMETABLE'
  | 'PRICING_MATRIX'
  | 'SPACE_TOUR_GALLERY'
  | 'STEP_GUIDE'
  | 'EDITORIAL_FEED'
  | 'REVIEWS_POLL'
  | 'FAQ_LOCATION'
  | 'DYNAMIC_FORM';

export interface StorefrontCartItem {
  productId: number | string;
  skuId?: number;
  name: string;
  pic: string;
  unitPrice: number;
  quantity: number;
  selectedOption?: string;
  unit?: string;
  stock?: number;
}

export interface StorefrontCopyOverrides {
  navCatalogLabel?: string;
  navBrandStoryLabel?: string;
  navSpecLabel?: string;
  navSubscriptionLabel?: string;
  navTimetableLabel?: string;
  navPricingLabel?: string;
  navGalleryLabel?: string;
  navEditorialLabel?: string;
  navFaqLabel?: string;
  navFormLabel?: string;
  catalogKicker?: string;
  catalogTitle?: string;
  catalogSubtitle?: string;
  productPriceLabel?: string;
  productCtaLabel?: string;
  specKicker?: string;
  specTitle?: string;
  specSubtitle?: string;
  subscriptionKicker?: string;
  subscriptionTitle?: string;
  subscriptionSubtitle?: string;
  timetableKicker?: string;
  timetableTitle?: string;
  timetableSubtitle?: string;
  pricingKicker?: string;
  pricingTitle?: string;
  pricingSubtitle?: string;
  stepKicker?: string;
  stepTitle?: string;
  stepSubtitle?: string;
  editorialKicker?: string;
  editorialTitle?: string;
  editorialSubtitle?: string;
  reviewKicker?: string;
  reviewTitle?: string;
  faqKicker?: string;
  faqTitle?: string;
  formKicker?: string;
  conciergeTitle?: string;
  conciergeSubtitle?: string;
  conciergePresets?: string[];
}

export interface ResolvedThemeSpec {
  archetype: ThemeArchetype;
  surfaceMode: SurfaceMode;
  fontPreset: FontPreset;
  heroStyle: HeroStyle;
  isDark: boolean;
  isWarm: boolean;
  headerVariant: HeaderVariant;
  cardVariant: CardVariant;
  footerVariant: FooterVariant;
  primaryColor: string;
  primaryInkColor: string;
  secondaryColor: string;
  accentColor: string;
  surfaceColor: string;
  radius: string;
  cssVars: Record<string, string>;
  rootClasses: string[];
}

const ARCHETYPE_SET = new Set<string>([
  'EDITORIAL_BOTANICAL',
  'DARK_TECH_SHOWCASE',
  'MAGAZINE_HYBRID',
  'COMMUNITY_KINETIC',
  'SCENIC_HOSPITALITY',
  'CORPORATE_MINIMAL',
  'PLAYFUL_POP',
  'LUXURY_ATELIER',
]);

const HERO_STYLE_SET = new Set<string>([
  'EDITORIAL_STORY',
  'PROMO_COMMERCE',
  'SPLIT_VISUAL',
  'FULL_SCENIC',
  'CENTERED_SPOTLIGHT',
  'KINETIC_POSTER',
  'BENTO_COLLAGE',
  'ASYMMETRIC_GALLERY',
]);

const DEFAULT_PALETTE_BY_ARCHETYPE: Record<
  ThemeArchetype,
  { primary: string; secondary: string; accent: string; surfaceDark: string; surfaceWarm: string; surfaceLight: string; radius: string }
> = {
  EDITORIAL_BOTANICAL: {
    primary: '#8C4A27',
    secondary: '#5C7457',
    accent: '#C98A3A',
    surfaceDark: '#12100E',
    surfaceWarm: '#FBF8F2',
    surfaceLight: '#FFFFFF',
    radius: '6px',
  },
  DARK_TECH_SHOWCASE: {
    primary: '#38BDF8',
    secondary: '#6366F1',
    accent: '#F59E0B',
    surfaceDark: '#090B10',
    surfaceWarm: '#F4F3F0',
    surfaceLight: '#F8FAFC',
    radius: '10px',
  },
  MAGAZINE_HYBRID: {
    primary: '#7C2D12',
    secondary: '#44403C',
    accent: '#B45309',
    surfaceDark: '#14110F',
    surfaceWarm: '#F6F1E7',
    surfaceLight: '#FFFFFF',
    radius: '4px',
  },
  COMMUNITY_KINETIC: {
    primary: '#E84A27',
    secondary: '#111827',
    accent: '#0EA5E9',
    surfaceDark: '#0B0E14',
    surfaceWarm: '#FBF9F5',
    surfaceLight: '#FFFFFF',
    radius: '12px',
  },
  SCENIC_HOSPITALITY: {
    primary: '#2D5A43',
    secondary: '#6B705C',
    accent: '#B08D57',
    surfaceDark: '#0F1512',
    surfaceWarm: '#F6F3EC',
    surfaceLight: '#FAFBF9',
    radius: '16px',
  },
  CORPORATE_MINIMAL: {
    primary: '#1D4ED8',
    secondary: '#0F172A',
    accent: '#0284C7',
    surfaceDark: '#0A1020',
    surfaceWarm: '#F8F7F4',
    surfaceLight: '#FFFFFF',
    radius: '8px',
  },
  PLAYFUL_POP: {
    primary: '#DB2777',
    secondary: '#7C3AED',
    accent: '#F59E0B',
    surfaceDark: '#140E1A',
    surfaceWarm: '#FFFBF5',
    surfaceLight: '#FFFDF9',
    radius: '22px',
  },
  LUXURY_ATELIER: {
    primary: '#6D28D9',
    secondary: '#1F2937',
    accent: '#B8924A',
    surfaceDark: '#0D0C0B',
    surfaceWarm: '#F8F6F1',
    surfaceLight: '#FAF9F7',
    radius: '2px',
  },
};

function sanitizeHex(raw: unknown, fallback: string): string {
  const s = String(raw || '').trim();
  return parseHexColor(s) ? (s.startsWith('#') ? s : `#${s}`) : fallback;
}

function resolveCoherentSurfaceColor(
  rawSurface: unknown,
  surfaceMode: SurfaceMode,
  archetype: ThemeArchetype,
): string {
  const preset = DEFAULT_PALETTE_BY_ARCHETYPE[archetype];
  const fallback =
    surfaceMode === 'DARK'
      ? preset.surfaceDark
      : surfaceMode === 'WARM'
        ? preset.surfaceWarm
        : preset.surfaceLight;
  const candidate = sanitizeHex(rawSurface, '');
  if (!candidate) return fallback;
  const lum = getRelativeLuminance(candidate);
  if (lum === null) return fallback;
  if (surfaceMode === 'DARK') {
    return lum <= 0.14 ? candidate : fallback;
  }
  if (surfaceMode === 'WARM') {
    return lum >= 0.78 ? candidate : fallback;
  }
  return lum >= 0.85 ? candidate : fallback;
}

function adjustHuePreservingContrast(
  hex: string,
  surfaceColor: string,
  isDarkSurface: boolean,
  minRatio = 3.4,
): string | null {
  const rgb = parseHexColor(hex);
  if (!rgb) return null;
  const maxC = Math.max(rgb.r, rgb.g, rgb.b);
  const minC = Math.min(rgb.r, rgb.g, rgb.b);
  const chroma = (maxC - minC) / 255;
  if (chroma < 0.15) return null;

  const toHex = (r: number, g: number, b: number) =>
    `#${[r, g, b].map((c) => Math.max(0, Math.min(255, Math.round(c))).toString(16).padStart(2, '0')).join('')}`;

  for (let step = 1; step <= 14; step++) {
    const t = step * 0.06;
    const nr = isDarkSurface ? rgb.r + (255 - rgb.r) * t : rgb.r * (1 - t);
    const ng = isDarkSurface ? rgb.g + (255 - rgb.g) * t : rgb.g * (1 - t);
    const nb = isDarkSurface ? rgb.b + (255 - rgb.b) * t : rgb.b * (1 - t);
    const candidate = toHex(nr, ng, nb);
    if (getContrastRatio(candidate, surfaceColor) >= minRatio) {
      return candidate;
    }
  }
  return null;
}

function resolveAccessiblePrimaryColor(
  rawPrimary: string,
  accentCandidate: string,
  surfaceColor: string,
  surfaceMode: SurfaceMode,
  archetype: ThemeArchetype,
): string {
  if (getContrastRatio(rawPrimary, surfaceColor) >= 3.0) {
    return rawPrimary;
  }
  const adjustedHue = adjustHuePreservingContrast(rawPrimary, surfaceColor, surfaceMode === 'DARK', 3.4);
  if (adjustedHue) {
    return adjustedHue;
  }
  if (getContrastRatio(accentCandidate, surfaceColor) >= 3.2) {
    return accentCandidate;
  }
  const archetypeFallback = DEFAULT_PALETTE_BY_ARCHETYPE[archetype].primary;
  if (getContrastRatio(archetypeFallback, surfaceColor) >= 3.0) {
    return archetypeFallback;
  }
  return surfaceMode === 'DARK' ? '#38BDF8' : '#1D4ED8';
}

export function resolveThemeSpec(runtime: Record<string, any> | null | undefined): ResolvedThemeSpec {
  const tokens = runtime?.designTokens || {};
  const layout = runtime?.layoutSchema || {};
  const rawArchetype = String(runtime?.themeArchetype || layout.themeArchetype || '').toUpperCase();
  const archetype: ThemeArchetype = ARCHETYPE_SET.has(rawArchetype)
    ? (rawArchetype as ThemeArchetype)
    : inferArchetypeFromRuntime(runtime);

  const rawHero = String(runtime?.heroStyle || layout.heroStyle || '').toUpperCase();
  const heroStyle: HeroStyle = HERO_STYLE_SET.has(rawHero)
    ? (rawHero as HeroStyle)
    : defaultHeroForArchetype(archetype);

  const rawSurfaceMode = String(runtime?.surfaceMode || tokens.surfaceMode || '').toUpperCase();
  const surfaceMode: SurfaceMode =
    rawSurfaceMode === 'DARK' || rawSurfaceMode === 'WARM' || rawSurfaceMode === 'LIGHT'
      ? (rawSurfaceMode as SurfaceMode)
      : defaultSurfaceForArchetype(archetype);

  const rawFont = String(runtime?.fontPreset || tokens.fontPreset || '').toUpperCase();
  const fontPreset: FontPreset =
    rawFont === 'SERIF_EDITORIAL' || rawFont === 'TECH_MONO' || rawFont === 'BOLD_SANS' || rawFont === 'MODERN_SANS'
      ? (rawFont as FontPreset)
      : defaultFontForArchetype(archetype);

  const isDark = surfaceMode === 'DARK';
  const isWarm = surfaceMode === 'WARM';
  const preset = DEFAULT_PALETTE_BY_ARCHETYPE[archetype];

  const surfaceColor = resolveCoherentSurfaceColor(
    tokens.surfaceColor || tokens.surface,
    surfaceMode,
    archetype,
  );
  const rawPrimary = sanitizeHex(tokens.primaryColor || tokens.primary, preset.primary);
  const rawSecondary = sanitizeHex(tokens.secondaryColor || tokens.secondary, preset.secondary);
  const accentColor = sanitizeHex(tokens.accentColor || tokens.accent, preset.accent);

  const primaryColor = resolveAccessiblePrimaryColor(
    rawPrimary,
    accentColor,
    surfaceColor,
    surfaceMode,
    archetype,
  );
  const secondaryColor =
    getContrastRatio(rawSecondary, surfaceColor) >= 2.2 ? rawSecondary : preset.secondary;
  const primaryInkColor = getContrastTextColor(primaryColor);

  const radius = String(tokens.radius || preset.radius);
  const numericRadius = parseInt(radius, 10) || 10;
  const radiusLg = `${Math.min(28, Math.max(6, numericRadius + 6))}px`;

  const headerVariant = resolveHeaderVariant(archetype);
  const cardVariant = resolveCardVariant(archetype);
  const footerVariant = resolveFooterVariant(archetype);

  const cssVars: Record<string, string> = {
    '--sf-primary': primaryColor,
    '--sf-primary-ink': primaryInkColor,
    '--sf-secondary': secondaryColor,
    '--sf-accent': accentColor,
    '--sf-bg': surfaceColor,
    '--sf-radius': radius,
    '--sf-radius-lg': radiusLg,
  };

  return {
    archetype,
    surfaceMode,
    fontPreset,
    heroStyle,
    isDark,
    isWarm,
    headerVariant,
    cardVariant,
    footerVariant,
    primaryColor,
    primaryInkColor,
    secondaryColor,
    accentColor,
    surfaceColor,
    radius,
    cssVars,
    rootClasses: [
      'sf-root',
      `sf-theme-${archetype.toLowerCase()}`,
      `sf-surface-${surfaceMode.toLowerCase()}`,
      `sf-font-${fontPreset.toLowerCase()}`,
    ],
  };
}

function resolveHeaderVariant(archetype: ThemeArchetype): HeaderVariant {
  switch (archetype) {
    case 'EDITORIAL_BOTANICAL':
    case 'MAGAZINE_HYBRID':
      return 'CENTERED_EDITORIAL';
    case 'DARK_TECH_SHOWCASE':
      return 'DARK_TECH';
    case 'COMMUNITY_KINETIC':
      return 'KINETIC_BOLD';
    case 'CORPORATE_MINIMAL':
      return 'CORPORATE_STRUCTURED';
    case 'PLAYFUL_POP':
      return 'PILL_FLOATING';
    case 'LUXURY_ATELIER':
      return 'LUXURY_MONOLITH';
    default:
      return 'SCENIC_CLEAN';
  }
}

function resolveCardVariant(archetype: ThemeArchetype): CardVariant {
  switch (archetype) {
    case 'EDITORIAL_BOTANICAL':
      return 'GALLERY_TALL';
    case 'DARK_TECH_SHOWCASE':
      return 'TECH_SPEC';
    case 'MAGAZINE_HYBRID':
      return 'MAGAZINE_LEAD';
    case 'COMMUNITY_KINETIC':
      return 'KINETIC_BRUTAL';
    case 'CORPORATE_MINIMAL':
      return 'CORPORATE_CLEAN';
    case 'PLAYFUL_POP':
      return 'POP_BUBBLE';
    case 'LUXURY_ATELIER':
      return 'LUXURY_FRAME';
    default:
      return 'SCENIC_ROUND';
  }
}

function resolveFooterVariant(archetype: ThemeArchetype): FooterVariant {
  switch (archetype) {
    case 'EDITORIAL_BOTANICAL':
    case 'MAGAZINE_HYBRID':
      return 'EDITORIAL_MINIMAL';
    case 'DARK_TECH_SHOWCASE':
      return 'DARK_TERMINAL';
    case 'COMMUNITY_KINETIC':
      return 'KINETIC_BOLD';
    case 'CORPORATE_MINIMAL':
      return 'CORPORATE_COLUMNS';
    case 'PLAYFUL_POP':
      return 'POP_PLAYFUL';
    case 'LUXURY_ATELIER':
      return 'LUXURY_MONOLITH';
    default:
      return 'HOSPITALITY_AIRY';
  }
}

const DEFAULT_ARCHETYPE_BY_SITE_TYPE: Record<string, ThemeArchetype> = {
  CMS_SITE: 'COMMUNITY_KINETIC',
  COMMERCE: 'EDITORIAL_BOTANICAL',
};

function inferArchetypeFromRuntime(runtime: Record<string, any> | null | undefined): ThemeArchetype {
  const siteType = String(runtime?.siteType || '').toUpperCase();
  return DEFAULT_ARCHETYPE_BY_SITE_TYPE[siteType] ?? 'MAGAZINE_HYBRID';
}

function defaultHeroForArchetype(archetype: ThemeArchetype): HeroStyle {
  switch (archetype) {
    case 'DARK_TECH_SHOWCASE':
      return 'PROMO_COMMERCE';
    case 'EDITORIAL_BOTANICAL':
      return 'EDITORIAL_STORY';
    case 'MAGAZINE_HYBRID':
      return 'SPLIT_VISUAL';
    case 'COMMUNITY_KINETIC':
      return 'KINETIC_POSTER';
    case 'CORPORATE_MINIMAL':
      return 'CENTERED_SPOTLIGHT';
    case 'PLAYFUL_POP':
      return 'BENTO_COLLAGE';
    case 'LUXURY_ATELIER':
      return 'ASYMMETRIC_GALLERY';
    default:
      return 'FULL_SCENIC';
  }
}

function defaultSurfaceForArchetype(archetype: ThemeArchetype): SurfaceMode {
  if (archetype === 'DARK_TECH_SHOWCASE') return 'DARK';
  if (archetype === 'COMMUNITY_KINETIC' || archetype === 'CORPORATE_MINIMAL' || archetype === 'PLAYFUL_POP') {
    return 'LIGHT';
  }
  return 'WARM';
}

function defaultFontForArchetype(archetype: ThemeArchetype): FontPreset {
  if (archetype === 'DARK_TECH_SHOWCASE') return 'TECH_MONO';
  if (archetype === 'COMMUNITY_KINETIC' || archetype === 'PLAYFUL_POP') return 'BOLD_SANS';
  if (archetype === 'CORPORATE_MINIMAL') return 'MODERN_SANS';
  return 'SERIF_EDITORIAL';
}

export function resolveGridColumnsClass(count: number, maxCols: 2 | 3 | 4 = 4): string {
  if (count <= 1) return 'grid-cols-1';
  if (count === 2 || maxCols === 2) return 'grid-cols-1 md:grid-cols-2';
  if (count === 3 || maxCols === 3) return 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-3';
  return 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-4';
}

export function displayProductPrice(prod: Record<string, any> | null | undefined): number {
  const promo = Number(prod?.promotionPrice || 0);
  if (promo > 0) return promo;
  const price = Number(prod?.price || 0);
  return price > 0 ? price : 0;
}

export function formatKrw(value: number | string | null | undefined): string {
  const n = Number(value || 0);
  return Number.isFinite(n) ? `${n.toLocaleString('ko-KR')}원` : '0원';
}

const DEFAULT_SECTION_ORDER_BY_ARCHETYPE: Record<ThemeArchetype, SectionKey[]> = {
  EDITORIAL_BOTANICAL: [
    'CATALOG_GRID',
    'BRAND_STORY',
    'STEP_GUIDE',
    'EDITORIAL_FEED',
    'REVIEWS_POLL',
    'FAQ_LOCATION',
    'DYNAMIC_FORM',
  ],
  DARK_TECH_SHOWCASE: [
    'CATALOG_GRID',
    'SPEC_COMPARISON',
    'BRAND_STORY',
    'EDITORIAL_FEED',
    'REVIEWS_POLL',
    'FAQ_LOCATION',
    'DYNAMIC_FORM',
  ],
  MAGAZINE_HYBRID: [
    'EDITORIAL_FEED',
    'CATALOG_GRID',
    'BRAND_STORY',
    'SUBSCRIPTION_TIERS',
    'STEP_GUIDE',
    'REVIEWS_POLL',
    'FAQ_LOCATION',
    'DYNAMIC_FORM',
  ],
  COMMUNITY_KINETIC: [
    'SESSION_TIMETABLE',
    'REVIEWS_POLL',
    'SPACE_TOUR_GALLERY',
    'BRAND_STORY',
    'STEP_GUIDE',
    'DYNAMIC_FORM',
    'FAQ_LOCATION',
  ],
  SCENIC_HOSPITALITY: [
    'PRICING_MATRIX',
    'SPACE_TOUR_GALLERY',
    'BRAND_STORY',
    'STEP_GUIDE',
    'CATALOG_GRID',
    'REVIEWS_POLL',
    'FAQ_LOCATION',
    'DYNAMIC_FORM',
  ],
  CORPORATE_MINIMAL: [
    'BRAND_STORY',
    'SUBSCRIPTION_TIERS',
    'EDITORIAL_FEED',
    'STEP_GUIDE',
    'CATALOG_GRID',
    'FAQ_LOCATION',
    'DYNAMIC_FORM',
  ],
  PLAYFUL_POP: [
    'CATALOG_GRID',
    'REVIEWS_POLL',
    'SPACE_TOUR_GALLERY',
    'BRAND_STORY',
    'STEP_GUIDE',
    'DYNAMIC_FORM',
    'FAQ_LOCATION',
  ],
  LUXURY_ATELIER: [
    'BRAND_STORY',
    'CATALOG_GRID',
    'SPACE_TOUR_GALLERY',
    'PRICING_MATRIX',
    'EDITORIAL_FEED',
    'FAQ_LOCATION',
    'DYNAMIC_FORM',
  ],
};

export function resolveOrderedSections(
  archetype: ThemeArchetype,
  explicitOrder: unknown,
  availability: Record<SectionKey, boolean>,
): SectionKey[] {
  const validKeys = new Set<SectionKey>([
    'CATALOG_GRID',
    'BRAND_STORY',
    'SPEC_COMPARISON',
    'SUBSCRIPTION_TIERS',
    'SESSION_TIMETABLE',
    'PRICING_MATRIX',
    'SPACE_TOUR_GALLERY',
    'STEP_GUIDE',
    'EDITORIAL_FEED',
    'REVIEWS_POLL',
    'FAQ_LOCATION',
    'DYNAMIC_FORM',
  ]);
  const ordered: SectionKey[] = [];
  if (Array.isArray(explicitOrder)) {
    for (const raw of explicitOrder) {
      const k = String(raw || '').toUpperCase() as SectionKey;
      if (validKeys.has(k) && availability[k] && !ordered.includes(k)) {
        ordered.push(k);
      }
    }
  }
  const defaults = DEFAULT_SECTION_ORDER_BY_ARCHETYPE[archetype] || DEFAULT_SECTION_ORDER_BY_ARCHETYPE.MAGAZINE_HYBRID;
  for (const k of defaults) {
    if (availability[k] && !ordered.includes(k)) {
      ordered.push(k);
    }
  }
  for (const k of validKeys) {
    if (availability[k] && !ordered.includes(k)) {
      ordered.push(k);
    }
  }
  return ordered;
}
