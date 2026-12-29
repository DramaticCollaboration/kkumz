/**
 * HTML 및 SVG 마크업에서 스크립트 실행·이벤트 핸들러·위험 URI를 제거합니다.
 */
function sanitizeMarkupInternal(raw: string | null | undefined, allowSvgOnly: boolean): string {
  if (!raw || typeof raw !== 'string') return '';
  let cleaned = raw
    .replace(/<script[\s\S]*?>[\s\S]*?<\/script>/gi, '')
    .replace(/<foreignObject[\s\S]*?>[\s\S]*?<\/foreignObject>/gi, '')
    .replace(/<(iframe|object|embed|link|meta|base|form)\b[^>]*>[\s\S]*?<\/\1>/gi, '')
    .replace(/<(iframe|object|embed|link|meta|base|form)\b[^>]*\/?>/gi, '')
    .replace(/\son[a-z]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi, '')
    .replace(/(href|xlink:href|src)\s*=\s*(['"])\s*(?:javascript|vbscript|data\s*:\s*text\/html)[^'"]*\2/gi, '$1=$2#$2');

  if (typeof DOMParser !== 'undefined') {
    try {
      const parser = new DOMParser();
      const doc = parser.parseFromString(cleaned, 'text/html');
      const blockedSelector = allowSvgOnly
        ? 'script, iframe, object, embed, foreignobject, link, meta, base, form, style'
        : 'script, iframe, object, embed, foreignobject, link, meta, base, form';
      doc.querySelectorAll(blockedSelector).forEach((node) => node.remove());
      doc.querySelectorAll('*').forEach((el) => {
        for (const attr of Array.from(el.attributes)) {
          const name = attr.name.toLowerCase();
          const val = attr.value.trim().toLowerCase();
          if (name.startsWith('on')) {
            el.removeAttribute(attr.name);
          } else if (
            (name === 'href' || name === 'xlink:href' || name === 'src') &&
            /^(javascript|vbscript|data\s*:\s*text\/html)/i.test(val)
          ) {
            el.removeAttribute(attr.name);
          }
        }
      });
      cleaned = doc.body.innerHTML;
    } catch {
      // Fallback to regex-sanitized markup
    }
  }
  return cleaned;
}

export function sanitizeHtml(raw: string | null | undefined): string {
  return sanitizeMarkupInternal(raw, false);
}

export function sanitizeSvg(raw: string | null | undefined): string {
  return sanitizeMarkupInternal(raw, true);
}
