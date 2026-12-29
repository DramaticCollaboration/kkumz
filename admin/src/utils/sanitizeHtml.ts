/**
 * SVG 및 HTML 마크업에서 XSS 위험 태그·이벤트 핸들러·자바스크립트 프로토콜을 제거합니다.
 */
export function sanitizeSvgMarkup(raw: string | null | undefined): string {
  if (!raw || typeof raw !== 'string') return '';
  let cleaned = raw
    .replace(/<script[\s\S]*?>[\s\S]*?<\/script>/gi, '')
    .replace(/<foreignObject[\s\S]*?>[\s\S]*?<\/foreignObject>/gi, '')
    .replace(/<(iframe|object|embed|link|meta|base)\b[^>]*>[\s\S]*?<\/\1>/gi, '')
    .replace(/<(iframe|object|embed|link|meta|base)\b[^>]*\/?>/gi, '')
    .replace(/\son[a-z]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi, '')
    .replace(/(href|xlink:href|src)\s*=\s*(['"])\s*(?:javascript|vbscript|data\s*:\s*text\/html)[^'"]*\2/gi, '$1=$2#$2');

  if (typeof DOMParser !== 'undefined') {
    try {
      const parser = new DOMParser();
      const doc = parser.parseFromString(cleaned, 'text/html');
      const blockedTags = doc.querySelectorAll('script, iframe, object, embed, foreignobject, link, meta, base');
      blockedTags.forEach((node) => node.remove());
      doc.querySelectorAll('*').forEach((el) => {
        for (const attr of Array.from(el.attributes)) {
          const name = attr.name.toLowerCase();
          const val = attr.value.trim().toLowerCase();
          if (name.startsWith('on')) {
            el.removeAttribute(attr.name);
          } else if ((name === 'href' || name === 'xlink:href' || name === 'src') && /^(javascript|vbscript|data\s*:\s*text\/html)/i.test(val)) {
            el.removeAttribute(attr.name);
          }
        }
      });
      cleaned = doc.body.innerHTML;
    } catch {
      // Fallback to regex-cleaned string
    }
  }
  return cleaned;
}

/**
 * SVG 내부 <text> fill이 밝은 색(흰색/아이보리 등)인지 판별하여
 * 밝은 테이블 셀에서 안 보이는 로고에 어두운 배경 칩을 자동 적용할 수 있도록 지원합니다.
 */
export function svgNeedsDarkBackdrop(raw: string | null | undefined): boolean {
  if (!raw || typeof raw !== 'string') return false;
  const textTags = raw.match(/<text\b[^>]*>/gi) || [];
  for (const tag of textTags) {
    const fill =
      tag.match(/\bfill\s*=\s*["']([^"']+)["']/i)?.[1]?.trim().toLowerCase() ||
      tag.match(/\bstyle\s*=\s*["'][^"']*fill\s*:\s*([^;"']+)/i)?.[1]?.trim().toLowerCase();
    if (!fill) continue;
    if (fill === 'white' || fill === '#fff' || fill === '#ffffff') return true;
    const hex = fill.replace(/^#/, '');
    let r = -1;
    let g = -1;
    let b = -1;
    if (/^[0-9a-f]{3}$/.test(hex)) {
      r = parseInt(hex[0] + hex[0], 16);
      g = parseInt(hex[1] + hex[1], 16);
      b = parseInt(hex[2] + hex[2], 16);
    } else if (/^[0-9a-f]{6}$/.test(hex)) {
      r = parseInt(hex.slice(0, 2), 16);
      g = parseInt(hex.slice(2, 4), 16);
      b = parseInt(hex.slice(4, 6), 16);
    }
    if (r >= 0) {
      const toLin = (c: number) => {
        const s = c / 255;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
      };
      const lum = 0.2126 * toLin(r) + 0.7152 * toLin(g) + 0.0722 * toLin(b);
      if (lum >= 0.58) return true;
    }
  }
  return false;
}
