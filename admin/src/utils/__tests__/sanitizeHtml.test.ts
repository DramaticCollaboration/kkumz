import { describe, it, expect } from 'vitest';
import { sanitizeSvgMarkup, svgNeedsDarkBackdrop } from '../sanitizeHtml';

describe('sanitizeHtml utilities', () => {
  it('strips dangerous script tags and event handlers from SVG markup', () => {
    const dirty = '<svg onload="alert(1)"><script>alert(2)</script><text fill="#ffffff">Brand</text></svg>';
    const clean = sanitizeSvgMarkup(dirty);
    expect(clean).not.toContain('<script');
    expect(clean).not.toContain('onload');
    expect(clean).toContain('Brand');
  });

  it('detects light-colored SVG logo text that requires a dark backdrop', () => {
    expect(svgNeedsDarkBackdrop('<svg><text fill="#ffffff">그라비테크</text></svg>')).toBe(true);
    expect(svgNeedsDarkBackdrop('<svg><text fill="#f8fafc">우드웍스</text></svg>')).toBe(true);
    expect(svgNeedsDarkBackdrop('<svg><text fill="#0f172a">말차 아뜰리에</text></svg>')).toBe(false);
    expect(svgNeedsDarkBackdrop('<svg><text fill="#14532d">맑은물 민박</text></svg>')).toBe(false);
    expect(svgNeedsDarkBackdrop('')).toBe(false);
  });
});
