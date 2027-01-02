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

function escapeHtmlText(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function formatInlineMarkdown(escapedLine: string): string {
  return escapedLine
    .replace(/\*\*([^*]+)\*\*/g, '<strong class="font-bold text-slate-900">$1</strong>')
    .replace(/`([^`]+)`/g, '<code class="px-1 py-0.5 rounded bg-slate-200/70 text-[11px] font-mono">$1</code>');
}

/**
 * 간단한 마크다운(헤딩, 불릿 목록, 볼드, 인라인 코드)을 안전하게 새니타이징된 HTML로 변환합니다.
 */
export function renderMarkdownToSafeHtml(raw: string | null | undefined): string {
  if (!raw || typeof raw !== 'string') return '';
  const lines = raw.replace(/\\r\\n/g, '\n').replace(/\\n/g, '\n').replace(/\r\n/g, '\n').split('\n');
  const blocks: string[] = [];
  let inList = false;

  for (const line of lines) {
    const trimmed = line.trim();
    if (!trimmed) {
      if (inList) {
        blocks.push('</ul>');
        inList = false;
      }
      continue;
    }
    const h3 = trimmed.match(/^###\s+(.+)$/);
    const h2 = trimmed.match(/^##\s+(.+)$/);
    const h1 = trimmed.match(/^#\s+(.+)$/);
    const li = trimmed.match(/^[-*]\s+(.+)$/);

    if (h1 || h2 || h3) {
      if (inList) {
        blocks.push('</ul>');
        inList = false;
      }
      const headingText = formatInlineMarkdown(escapeHtmlText((h1 || h2 || h3)![1]));
      if (h1) {
        blocks.push(`<h3 class="text-sm font-extrabold text-slate-900 dark:text-slate-100 mt-1 mb-1.5">${headingText}</h3>`);
      } else if (h2) {
        blocks.push(`<h4 class="text-xs font-extrabold text-indigo-900 dark:text-indigo-200 mt-3 mb-1">${headingText}</h4>`);
      } else {
        blocks.push(`<h5 class="text-xs font-bold text-slate-800 dark:text-slate-200 mt-2 mb-1">${headingText}</h5>`);
      }
    } else if (li) {
      if (!inList) {
        blocks.push('<ul class="list-disc pl-4 space-y-1 my-1">');
        inList = true;
      }
      blocks.push(`<li>${formatInlineMarkdown(escapeHtmlText(li[1]))}</li>`);
    } else {
      if (inList) {
        blocks.push('</ul>');
        inList = false;
      }
      blocks.push(`<p class="my-1">${formatInlineMarkdown(escapeHtmlText(trimmed))}</p>`);
    }
  }
  if (inList) {
    blocks.push('</ul>');
  }
  return sanitizeHtml(blocks.join('\n'));
}
