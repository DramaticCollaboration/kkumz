import type { KkumzEntity } from '@/types/kkumz';

export interface WebIdeSourceFile {
  path: string;
  language?: string;
  content: string;
}

export const KKUMZ_BRIDGE_CHANNEL = 'KKUMZ_RUNTIME_BRIDGE';
export const KKUMZ_BRIDGE_REPLY_CHANNEL = 'KKUMZ_RUNTIME_BRIDGE_REPLY';

/**
 * 샌드박스 iframe과 부모 창 간 postMessage 위조를 차단하기 위한 암호학적 세션 논스 생성기입니다.
 */
export function generateBridgeNonce(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.getRandomValues === 'function') {
    const bytes = new Uint8Array(16);
    crypto.getRandomValues(bytes);
    return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
  }
  return `${Date.now().toString(16)}-${Math.random().toString(16).slice(2, 18)}`;
}

/**
 * 런타임 페이로드가 맞춤형 HTML/CSS/JS 샌드박스 실행 트랙(BESPOKE_CODE_RUNTIME)인지 판별합니다.
 */
export function isBespokeRuntime(runtime: KkumzEntity | null | undefined): boolean {
  if (!runtime) return false;
  const deployMode = String(runtime.deployMode || '').toUpperCase();
  if (deployMode === 'BESPOKE_CODE_RUNTIME') {
    return true;
  }
  if (deployMode === 'DYNAMIC_SDUI') {
    return false;
  }
  const renderTrack = String(runtime.renderTrack || runtime.layoutSchema?.renderTrack || '').toUpperCase();
  if (renderTrack === 'BESPOKE_CODE_RUNTIME') {
    return true;
  }
  if (renderTrack === 'DYNAMIC_SDUI') {
    return false;
  }
  const files = extractWebIdeFiles(runtime);
  return files.some((f) => {
    const p = String(f.path || '').toLowerCase();
    return p.endsWith('.html') || p.endsWith('.htm');
  });
}

export function extractWebIdeFiles(runtime: KkumzEntity | null | undefined): WebIdeSourceFile[] {
  if (!runtime) return [];
  const raw = runtime.webideFiles || runtime.files;
  if (!Array.isArray(raw)) return [];
  return raw
    .filter((item): item is WebIdeSourceFile => Boolean(item && typeof item === 'object' && 'path' in item && 'content' in item))
    .map((item) => ({
      path: String(item.path || ''),
      language: item.language ? String(item.language) : undefined,
      content: String(item.content || ''),
    }));
}

function escapeJsonForInlineScript(value: unknown): string {
  return JSON.stringify(value)
    .replace(/</g, '\\u003c')
    .replace(/>/g, '\\u003e')
    .replace(/&/g, '\\u0026')
    .replace(/\u2028/g, '\\u2028')
    .replace(/\u2029/g, '\\u2029');
}

function resolveOriginPrefix(): string {
  if (typeof window !== 'undefined' && window.location?.origin) {
    return window.location.origin;
  }
  return '';
}

function absolutizeKkumzAssetUrls(source: string, origin: string): string {
  if (!origin || !source) return source;
  return source
    .replace(/(["'(\s])(\/api\/v1\/kkumz\/assets\/files\/[^\s"'()<>]+)/g, `$1${origin}$2`)
    .replace(/(["'(\s])(\/images\/[^\s"'()<>]+)/g, `$1${origin}$2`)
    .replace(/(["'(\s])(\/media\/[^\s"'()<>]+)/g, `$1${origin}$2`);
}

function buildRuntimeBridgeScript(runtimeSnapshot: Record<string, unknown>, bridgeNonce: string): string {
  const serializedSnapshot = escapeJsonForInlineScript(runtimeSnapshot);
  const serializedNonce = escapeJsonForInlineScript(bridgeNonce);
  return `<script data-kkumz-runtime-bridge="true">
(function () {
  var SNAPSHOT = ${serializedSnapshot};
  var BRIDGE_NONCE = ${serializedNonce};
  var CHANNEL = '${KKUMZ_BRIDGE_CHANNEL}';
  var REPLY_CHANNEL = '${KKUMZ_BRIDGE_REPLY_CHANNEL}';
  var pending = {};
  var seq = 0;

  window.addEventListener('message', function (ev) {
    if (ev.source !== window.parent) return;
    var data = ev && ev.data;
    if (!data || data.channel !== REPLY_CHANNEL || !data.requestId) return;
    if (data.nonce !== BRIDGE_NONCE) return;
    var waiter = pending[data.requestId];
    if (!waiter) return;
    delete pending[data.requestId];
    if (data.ok) {
      waiter.resolve(data.data);
    } else {
      waiter.reject(new Error(data.error || '요청 처리 중 오류가 발생했습니다.'));
    }
  });

  function dispatch(action, payload) {
    return new Promise(function (resolve, reject) {
      var requestId = 'kb-' + (++seq) + '-' + Date.now();
      pending[requestId] = { resolve: resolve, reject: reject };
      window.parent.postMessage({
        channel: CHANNEL,
        nonce: BRIDGE_NONCE,
        requestId: requestId,
        action: action,
        payload: payload || {}
      }, '*');
      setTimeout(function () {
        if (pending[requestId]) {
          delete pending[requestId];
          reject(new Error('응답 대기 시간이 초과되었습니다.'));
        }
      }, 30000);
    });
  }

  function asSyncThenable(value) {
    if (!value || typeof value !== 'object') return value;
    var plain = Array.isArray(value) ? value.slice() : Object.assign({}, value);
    var clone = Array.isArray(value) ? value.slice() : Object.assign({}, value);
    var resolved = Promise.resolve(plain);
    Object.defineProperty(clone, 'then', {
      value: function (onFulfilled, onRejected) { return resolved.then(onFulfilled, onRejected); },
      enumerable: false,
      configurable: true
    });
    Object.defineProperty(clone, 'catch', {
      value: function (onRejected) { return resolved.catch(onRejected); },
      enumerable: false,
      configurable: true
    });
    return clone;
  }

  window.KkumzRuntime = {
    getRuntime: function () { return asSyncThenable(SNAPSHOT); },
    getProducts: function () { return asSyncThenable(SNAPSHOT.products || []); },
    getArticles: function () { return asSyncThenable(SNAPSHOT.articles || []); },
    getGalleryImages: function () { return asSyncThenable(SNAPSHOT.galleryImages || []); },
    getBusinessInfo: function () { return asSyncThenable(SNAPSHOT.businessInfo || {}); },
    getLegalDocs: function () { return asSyncThenable(SNAPSHOT.legalDocs || {}); },
    getShippingPolicy: function () { return asSyncThenable(SNAPSHOT.shippingPolicy || {}); },
    submitForm: function (payload) { return dispatch('SUBMIT_FORM', payload); },
    createOrder: function (payload) { return dispatch('CREATE_ORDER', payload); },
    confirmPayment: function (payload) { return dispatch('CONFIRM_PAYMENT', payload); },
    lookupOrder: function (payload) { return dispatch('LOOKUP_ORDER', payload); },
    searchProducts: function (params) { return dispatch('SEARCH_PRODUCTS', params); },
    votePoll: function (payload) { return dispatch('VOTE_POLL', payload); },
    askConcierge: function (question) { return dispatch('ASK_CONCIERGE', { question: question }); }
  };

  window.KkumzCommerce = {
    version: '2.0',
    cart: {
      get: function () { return dispatch('CART_GET', {}); },
      add: function (item) { return dispatch('CART_ADD', item || {}); },
      updateQuantity: function (productId, quantity, selectedOption) {
        return dispatch('CART_UPDATE', { productId: productId, quantity: quantity, selectedOption: selectedOption });
      },
      remove: function (productId, selectedOption) {
        return dispatch('CART_REMOVE', { productId: productId, selectedOption: selectedOption });
      },
      clear: function () { return dispatch('CART_CLEAR', {}); }
    },
    auth: {
      getProfile: function () { return dispatch('AUTH_GET_PROFILE', {}); },
      openLogin: function () { return dispatch('AUTH_OPEN_LOGIN', {}); },
      logout: function () { return dispatch('AUTH_LOGOUT', {}); }
    },
    checkout: {
      start: function (payload) { return dispatch('CREATE_ORDER', payload || {}); },
      confirm: function (payload) { return dispatch('CONFIRM_PAYMENT', payload || {}); }
    },
    orders: {
      lookup: function (payload) { return dispatch('LOOKUP_ORDER', payload || {}); },
      listMyOrders: function () { return dispatch('ORDERS_LIST_MINE', {}); }
    },
    products: {
      list: function () { return asSyncThenable(SNAPSHOT.products || []); },
      search: function (params) { return dispatch('SEARCH_PRODUCTS', params || {}); },
      getReviews: function (productId) { return dispatch('PRODUCT_REVIEWS', { productId: productId }); }
    },
    legal: {
      getBusinessInfo: function () { return asSyncThenable(SNAPSHOT.businessInfo || {}); },
      getDocs: function () { return asSyncThenable(SNAPSHOT.legalDocs || {}); },
      getShippingPolicy: function () { return asSyncThenable(SNAPSHOT.shippingPolicy || {}); }
    }
  };
})();
</script>`;
}

/**
 * WebIDE 멀티파일(index.html, styles.css, app.js)을 보안 샌드박스 iframe에서
 * 독립 실행 가능한 단일 HTML srcdoc 문서로 조립하고 KkumzRuntime/KkumzCommerce SDK v2 브릿지를 주입합니다.
 */
const RELATIVE_ASSET_PREFIXES = ['/api/v1/kkumz/assets/files/', '/images/', '/media/'] as const;

function absolutizeAssetUrlsDeep(value: unknown, origin: string): unknown {
  if (!origin || value == null) return value;
  if (typeof value === 'string') {
    if (RELATIVE_ASSET_PREFIXES.some((prefix) => value.startsWith(prefix))) {
      return `${origin}${value}`;
    }
    return absolutizeKkumzAssetUrls(value, origin);
  }
  if (Array.isArray(value)) {
    return value.map((item) => absolutizeAssetUrlsDeep(item, origin));
  }
  if (typeof value === 'object') {
    const out: Record<string, unknown> = {};
    for (const [k, v] of Object.entries(value as Record<string, unknown>)) {
      out[k] = absolutizeAssetUrlsDeep(v, origin);
    }
    return out;
  }
  return value;
}

function stripExternalCdnTags(source: string, allowedOrigin = ''): string {
  if (!source) return source;
  const normalizedOrigin = allowedOrigin ? allowedOrigin.replace(/\/+$/, '').toLowerCase() : '';
  const isSameOrigin = (url: string) => {
    const trimmed = url.trim().toLowerCase();
    return Boolean(normalizedOrigin) && (trimmed === normalizedOrigin || trimmed.startsWith(`${normalizedOrigin}/`));
  };

  return source
    .replace(/<link\b[^>]*href=["']((?:https?:)?\/\/[^"']+)["'][^>]*>/gi, (m, url) =>
      isSameOrigin(url) ? m : '',
    )
    .replace(/<script\b[^>]*src=["']((?:https?:)?\/\/[^"']+)["'][^>]*>\s*<\/script>/gi, (m, url) =>
      isSameOrigin(url) ? m : '',
    )
    .replace(/@import\s+(?:url\()?\s*["']?((?:https?:)?\/\/[^;"')]+)["']?\)?\s*;?/gi, (m, url) =>
      isSameOrigin(url) ? m : '',
    )
    .replace(/url\(\s*["']?((?:https?:)?\/\/[^"')]+)["']?\s*\)/gi, (m, url) =>
      isSameOrigin(url) ? m : 'none',
    );
}

export function assembleSandboxedHtmlDocument(
  runtime: KkumzEntity,
  files: WebIdeSourceFile[],
  originOverride?: string,
  bridgeNonceOverride?: string,
): string {
  const origin = originOverride !== undefined ? originOverride : resolveOriginPrefix();
  const bridgeNonce = bridgeNonceOverride || generateBridgeNonce();
  const htmlFile =
    files.find((f) => f.path.toLowerCase() === 'index.html') ||
    files.find((f) => f.path.toLowerCase().endsWith('.html') || f.path.toLowerCase().endsWith('.htm'));

  const cssFiles = files.filter((f) => f.path.toLowerCase().endsWith('.css'));
  const jsFiles = files.filter((f) => f.path.toLowerCase().endsWith('.js'));

  const combinedCss = cssFiles
    .map(
      (f) =>
        `/* ${f.path} */\n${absolutizeKkumzAssetUrls(stripExternalCdnTags(f.content, origin), origin)
          .replace(/\[REDACTED_SCRIPT\]/gi, '')
          .replace(/<\/style/gi, '<\\/style')}`,
    )
    .join('\n\n');
  const scriptBlocks = jsFiles
    .map((f) => {
      const safePath = f.path.replace(/"/g, '&quot;');
      const content = absolutizeKkumzAssetUrls(f.content, origin)
        .replace(/\[REDACTED_SCRIPT\]/gi, '')
        .replace(/<\/script/gi, '<\\/script');
      const isEsModule = /^\s*(?:import|export)\b/m.test(content);
      if (isEsModule) {
        return `<script type="module" data-kkumz-bespoke-js="${safePath}">\n/* ${f.path} */\n${content}\n</script>`;
      }
      return `<script data-kkumz-bespoke-js="${safePath}">\n(function () {\n/* ${f.path} */\n${content}\n})();\n</script>`;
    })
    .join('\n');

  const safeSnapshot = absolutizeAssetUrlsDeep(
    {
      siteSlug: runtime.siteSlug || '',
      siteName: runtime.siteName || runtime.brandName || '',
      brandName: runtime.brandName || runtime.siteName || '',
      brandSlogan: runtime.brandSlogan || runtime.tagline || '',
      logoSvg: runtime.logoSvg || '',
      designTokens: runtime.designTokens || {},
      products: runtime.products || [],
      articles: runtime.articles || [],
      galleryImages: runtime.galleryImages || [],
      businessInfo: runtime.businessInfo || {},
      legalDocs: runtime.legalDocs || {},
      shippingPolicy: runtime.shippingPolicy || {},
      cmsForm: runtime.cmsForm || runtime.layoutSchema?.customCmsForm || null,
    },
    origin,
  ) as Record<string, unknown>;
  const bridgeScript = buildRuntimeBridgeScript(safeSnapshot, bridgeNonce);

  let html = htmlFile?.content ? absolutizeKkumzAssetUrls(stripExternalCdnTags(htmlFile.content, origin), origin) : '';
  // AI 게이트웨이 응답 필터가 외부 script 태그를 마스킹한 잔여 토큰이 화면 상단에 노출되지 않도록 정리
  html = html.replace(/\[REDACTED_SCRIPT\]/gi, '');
  // Bespoke 샌드박스 내 로컬 MinIO 이미지가 스크롤 전 빈 박스로 남거나 빈 src=""로 self-URL 404/깨짐 판정되는 현상 차단
  html = html.replace(/(<img\b[^>]*?)\bloading\s*=\s*["']lazy["']/gi, '$1loading="eager"');
  html = html.replace(/(<img\b[^>]*?)\bsrc\s*=\s*["']\s*["']/gi, '$1data-empty-src="true"');
  if (!html.trim()) {
    return `<!DOCTYPE html><html lang="ko"><head><meta charset="UTF-8" />${bridgeScript}</head><body><main style="padding:32px;font-family:sans-serif;">맞춤형 HTML 진입 파일이 아직 준비되지 않았습니다.</main></body></html>`;
  }

  for (const css of cssFiles) {
    const base = css.path.split('/').pop() || css.path;
    const escaped = base.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    html = html.replace(
      new RegExp(`<link\\b[^>]*href=["'](?:\\.?\\/)?[^"']*${escaped}["'][^>]*>`, 'gi'),
      '',
    );
  }
  for (const js of jsFiles) {
    const base = js.path.split('/').pop() || js.path;
    const escaped = base.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    html = html.replace(
      new RegExp(`<script\\b[^>]*src=["'](?:\\.?\\/)?[^"']*${escaped}["'][^>]*>\\s*</script>`, 'gi'),
      '',
    );
  }

  const safetyCss = `<style data-kkumz-bespoke-safety="true">html,body{max-width:100%;overflow-x:clip;}img,svg,video,iframe{max-width:100%;}[hidden]{display:none!important;}h1,h2,h3,h4,p{word-break:keep-all;overflow-wrap:break-word;}</style>`;
  const styleBlock = combinedCss
    ? `<style data-kkumz-bespoke-css="true">\n${combinedCss}\n</style>\n${safetyCss}`
    : safetyCss;
  const headInjection = `${bridgeScript}\n${styleBlock}`;
  if (/<\/head>/i.test(html)) {
    html = html.replace(/<\/head>/i, () => `${headInjection}\n</head>`);
  } else if (/<html\b[^>]*>/i.test(html)) {
    html = html.replace(/<html\b[^>]*>/i, (m) => `${m}\n<head><meta charset="UTF-8" />${headInjection}</head>`);
  } else {
    html = `<!DOCTYPE html><html lang="ko"><head><meta charset="UTF-8" /><meta name="viewport" content="width=device-width, initial-scale=1.0" />${headInjection}</head><body>${html}</body></html>`;
  }

  const revealWatchdogScript = `<script data-kkumz-reveal-watchdog="true">
(function () {
  function revealVisibleElements() {
    var nodes = document.querySelectorAll('.reveal, [data-reveal], .fade-up');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      var cs = window.getComputedStyle(el);
      if (
        el.hidden ||
        (el.closest && el.closest('[hidden], [aria-hidden="true"], [role="dialog"]')) ||
        cs.display === 'none'
      ) {
        continue;
      }
      if (cs.opacity === '0') {
        el.classList.add('in', 'visible', 'active', 'show');
        el.style.opacity = '1';
        el.style.transform = 'none';
      }
    }
  }
  window.addEventListener('DOMContentLoaded', function () {
    setTimeout(revealVisibleElements, 450);
  });
  setTimeout(revealVisibleElements, 700);
})();
</script>`;

  const sandboxNavGuardScript = `<script data-kkumz-nav-guard="true">
(function () {
  function scrollToAnchorId(rawId) {
    if (!rawId || rawId === 'top') {
      window.scrollTo({ top: 0, behavior: 'smooth' });
      return true;
    }
    var decoded = rawId;
    try {
      decoded = decodeURIComponent(rawId);
    } catch (e) {}
    var targetEl = document.getElementById(decoded) || document.getElementsByName(decoded)[0];
    if (targetEl && typeof targetEl.getBoundingClientRect === 'function') {
      var header = document.querySelector('header, .site-header');
      var headerOffset = 12;
      if (header) {
        var hPos = window.getComputedStyle(header).position;
        if (hPos === 'fixed' || hPos === 'sticky') {
          headerOffset = (header.offsetHeight || 0) + 12;
        }
      }
      var topPos = Math.max(0, (window.scrollY || window.pageYOffset || 0) + targetEl.getBoundingClientRect().top - headerOffset);
      window.scrollTo({ top: topPos, behavior: 'smooth' });
      return true;
    }
    return false;
  }

  document.addEventListener('click', function (ev) {
    if (ev.defaultPrevented) return;
    var node = ev.target;
    var link = node && node.closest ? node.closest('a[href]') : null;
    if (!link) return;
    var rawHref = (link.getAttribute('href') || '').trim();
    if (!rawHref) return;

    if (rawHref === '#' || rawHref.charAt(0) === '#') {
      ev.preventDefault();
      scrollToAnchorId(rawHref.slice(1));
      return;
    }

    if (/^https?:\\/\\//i.test(rawHref)) {
      if (!link.getAttribute('target')) {
        link.setAttribute('target', '_blank');
        link.setAttribute('rel', 'noopener noreferrer');
      }
      return;
    }

    if (/^(mailto:|tel:|javascript:)/i.test(rawHref)) {
      return;
    }

    if (rawHref.charAt(0) === '/' || !/^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(rawHref)) {
      ev.preventDefault();
      var hashIdx = rawHref.indexOf('#');
      if (hashIdx >= 0 && scrollToAnchorId(rawHref.slice(hashIdx + 1))) {
        return;
      }
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  });

  document.addEventListener('submit', function (ev) {
    if (ev.defaultPrevented) return;
    var form = ev.target;
    if (!form || typeof form.getAttribute !== 'function') return;
    var action = (form.getAttribute('action') || '').trim();
    if (!action || action.charAt(0) === '#') {
      ev.preventDefault();
    }
  });
})();
</script>`;

  const trailingScripts = scriptBlocks
    ? `${scriptBlocks}\n${revealWatchdogScript}\n${sandboxNavGuardScript}`
    : `${revealWatchdogScript}\n${sandboxNavGuardScript}`;
  if (/<\/body>/i.test(html)) {
    html = html.replace(/<\/body>/i, () => `${trailingScripts}\n</body>`);
  } else {
    html = `${html}\n${trailingScripts}`;
  }

  return html;
}
