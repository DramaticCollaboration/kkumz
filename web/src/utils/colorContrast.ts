/**
 * WCAG 2.1 상대 휘도(Relative Luminance) 기반 브랜드 컬러 명암비 및 SVG 로고 배경 자동 보정 유틸리티
 */

export interface RgbColor {
  r: number;
  g: number;
  b: number;
}

export function parseHexColor(raw: unknown): RgbColor | null {
  if (!raw || typeof raw !== 'string') return null;
  const cleaned = raw.trim().replace(/^#/, '');
  if (/^[0-9a-fA-F]{3}$/.test(cleaned)) {
    return {
      r: parseInt(cleaned[0] + cleaned[0], 16),
      g: parseInt(cleaned[1] + cleaned[1], 16),
      b: parseInt(cleaned[2] + cleaned[2], 16),
    };
  }
  if (/^[0-9a-fA-F]{6}$/.test(cleaned)) {
    return {
      r: parseInt(cleaned.slice(0, 2), 16),
      g: parseInt(cleaned.slice(2, 4), 16),
      b: parseInt(cleaned.slice(4, 6), 16),
    };
  }
  return null;
}

function linearizeChannel(channel255: number): number {
  const srgb = channel255 / 255;
  return srgb <= 0.03928 ? srgb / 12.92 : Math.pow((srgb + 0.055) / 1.055, 2.4);
}

export function getRelativeLuminance(hex: unknown): number | null {
  const rgb = parseHexColor(hex);
  if (!rgb) return null;
  return (
    0.2126 * linearizeChannel(rgb.r) +
    0.7152 * linearizeChannel(rgb.g) +
    0.0722 * linearizeChannel(rgb.b)
  );
}

export function isDarkColor(hex: unknown): boolean {
  const lum = getRelativeLuminance(hex);
  return lum !== null && lum < 0.36;
}

export function getContrastRatio(hexA: unknown, hexB: unknown): number {
  const lumA = getRelativeLuminance(hexA);
  const lumB = getRelativeLuminance(hexB);
  if (lumA === null || lumB === null) return 1;
  const lighter = Math.max(lumA, lumB);
  const darker = Math.min(lumA, lumB);
  return (lighter + 0.05) / (darker + 0.05);
}

export function getContrastTextColor(bgHex: unknown): string {
  return isDarkColor(bgHex) ? '#f8fafc' : '#0f172a';
}

/**
 * SVG 내부의 <text> fill 색상(또는 white/light 색명)을 검사해
 * 밝은 글씨로 제작되어 어두운 배경이 필요한 로고인지 판별합니다.
 */
export function detectSvgTextIsLight(svgMarkup: unknown): boolean {
  if (!svgMarkup || typeof svgMarkup !== 'string') return false;
  const textTagMatches = svgMarkup.match(/<text\b[^>]*>/gi) || [];
  const fillValues: string[] = [];

  for (const tag of textTagMatches) {
    const attrFill = tag.match(/\bfill\s*=\s*["']([^"']+)["']/i)?.[1];
    if (attrFill) fillValues.push(attrFill.trim());
    const styleFill = tag.match(/\bstyle\s*=\s*["'][^"']*fill\s*:\s*([^;"']+)/i)?.[1];
    if (styleFill) fillValues.push(styleFill.trim());
  }

  for (const val of fillValues) {
    const lower = val.toLowerCase();
    if (lower === 'white' || lower === '#fff' || lower === '#ffffff') return true;
    const lum = getRelativeLuminance(lower);
    if (lum !== null && lum >= 0.58) return true;
    const rgbMatch = lower.match(/^rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)/);
    if (rgbMatch) {
      const r = Number(rgbMatch[1]);
      const g = Number(rgbMatch[2]);
      const b = Number(rgbMatch[3]);
      const lumRgb =
        0.2126 * linearizeChannel(r) +
        0.7152 * linearizeChannel(g) +
        0.0722 * linearizeChannel(b);
      if (lumRgb >= 0.58) return true;
    }
  }
  return false;
}

/**
 * SVG 로고의 텍스트 밝기에 맞춰 항상 선명한 배경 컨테이너 스타일을 반환합니다.
 * - 밝은 글씨 SVG: 어두운 배경(브랜드 surface가 어두우면 그대로, 아니면 #0f172a)
 * - 어두운 글씨 SVG: 밝은 배경(브랜드 surface가 밝으면 그대로, 아니면 #f8fafc)
 */
export function resolveLogoBackdropStyle(
  svgMarkup: unknown,
  preferredSurfaceHex?: unknown,
): Record<string, string> {
  const needsDark = detectSvgTextIsLight(svgMarkup);
  const prefStr = typeof preferredSurfaceHex === 'string' ? preferredSurfaceHex.trim() : '';
  const prefLum = getRelativeLuminance(prefStr);

  if (needsDark) {
    const bg = prefLum !== null && prefLum < 0.25 ? prefStr : '#0f172a';
    return {
      background: bg,
      borderColor: 'rgba(148, 163, 184, 0.28)',
    };
  }
  const bg = prefLum !== null && prefLum >= 0.5 ? prefStr : '#f8fafc';
  return {
    background: bg,
    borderColor: '#e2e8f0',
  };
}

/**
 * 다크/라이트 서피스 위에서 버튼 배경과 텍스트가 항상 WCAG AA 이상 대비를 유지하도록 보정합니다.
 */
export function resolveAccessibleButtonStyle(
  primaryHex: unknown,
  accentHex: unknown,
  surfaceHex: unknown,
  radius = '12px',
): Record<string, string> {
  const primary = typeof primaryHex === 'string' && parseHexColor(primaryHex) ? primaryHex : '#4f46e5';
  const accent = typeof accentHex === 'string' && parseHexColor(accentHex) ? accentHex : '';
  const surface = typeof surfaceHex === 'string' && parseHexColor(surfaceHex) ? surfaceHex : '#f8fafc';

  let chosenBg = primary;
  if (getContrastRatio(primary, surface) < 2.2) {
    if (accent && getContrastRatio(accent, surface) >= 2.6) {
      chosenBg = accent;
    } else {
      chosenBg = isDarkColor(surface) ? '#4f46e5' : '#0f172a';
    }
  }
  const textColor = getContrastTextColor(chosenBg);
  return {
    background: chosenBg,
    color: textColor,
    borderRadius: radius || '12px',
    border: isDarkColor(surface) ? '1px solid rgba(255, 255, 255, 0.22)' : '1px solid transparent',
  };
}
