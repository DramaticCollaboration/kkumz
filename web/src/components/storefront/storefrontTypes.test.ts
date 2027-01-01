import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { resolveThemeSpec, type ThemeArchetype } from './storefrontTypes.ts';
import { getContrastRatio, getRelativeLuminance } from '../../utils/colorContrast.ts';

describe('storefrontTypes contrast guard & 7-archetype differentiation', () => {
  it('prevents black-on-black surface collision when WARM mode receives dark token surface (#14181F)', () => {
    const spec = resolveThemeSpec({
      themeArchetype: 'COMMUNITY_KINETIC',
      surfaceMode: 'WARM',
      designTokens: {
        primary: '#0E1116',
        surface: '#14181F',
        accent: '#C6FF3D',
      },
    });
    assert.equal(spec.surfaceMode, 'WARM');
    const lum = getRelativeLuminance(spec.surfaceColor);
    assert.ok(lum !== null && lum >= 0.78, `expected bright warm surface, got ${spec.surfaceColor} (lum=${lum})`);
    assert.ok(getContrastRatio(spec.primaryColor, spec.surfaceColor) >= 3.0);
  });

  it('elevates near-black primary button (#0E0F11) on dark canvas (#141619) to high-contrast accent', () => {
    const spec = resolveThemeSpec({
      themeArchetype: 'DARK_TECH_SHOWCASE',
      surfaceMode: 'DARK',
      designTokens: {
        primary: '#0E0F11',
        surface: '#141619',
        accent: '#C8A96A',
      },
    });
    assert.equal(spec.isDark, true);
    assert.ok(
      getContrastRatio(spec.primaryColor, spec.surfaceColor) >= 3.0,
      `expected accessible contrast on dark bg, got primary=${spec.primaryColor} on ${spec.surfaceColor}`,
    );
    assert.equal(spec.primaryInkColor, '#0f172a');
  });

  it('assigns distinct headerVariant, cardVariant, and footerVariant across all 8 archetypes', () => {
    const archetypes: ThemeArchetype[] = [
      'EDITORIAL_BOTANICAL',
      'DARK_TECH_SHOWCASE',
      'MAGAZINE_HYBRID',
      'COMMUNITY_KINETIC',
      'SCENIC_HOSPITALITY',
      'CORPORATE_MINIMAL',
      'PLAYFUL_POP',
      'LUXURY_ATELIER',
    ];
    const specs = archetypes.map((a) => resolveThemeSpec({ themeArchetype: a }));
    assert.equal(new Set(specs.map((s) => s.cardVariant)).size, 8);
    assert.equal(new Set(specs.map((s) => s.headerVariant)).size, 7);
    assert.equal(new Set(specs.map((s) => s.heroStyle)).size, 8);
    assert.equal(new Set(specs.map((s) => s.footerVariant)).size, 7);
    const playful = specs.find((s) => s.archetype === 'PLAYFUL_POP');
    const luxury = specs.find((s) => s.archetype === 'LUXURY_ATELIER');
    assert.equal(playful?.heroStyle, 'BENTO_COLLAGE');
    assert.equal(luxury?.heroStyle, 'ASYMMETRIC_GALLERY');
  });
});
