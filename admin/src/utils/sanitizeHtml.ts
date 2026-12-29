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
