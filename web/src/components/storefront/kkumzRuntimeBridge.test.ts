import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { assembleSandboxedHtmlDocument, isBespokeRuntime } from './kkumzRuntimeBridge.ts';

describe('kkumzRuntimeBridge', () => {
  it('preserves $$ tokens in app.js without String.prototype.replace corruption', () => {
    const html = assembleSandboxedHtmlDocument(
      {
        siteSlug: 'aluwalnut',
        siteName: '알루월넛',
        deployMode: 'BESPOKE_CODE_RUNTIME',
        products: [{ id: 'p1', name: '스탠드' }],
      },
      [
        {
          path: 'index.html',
          language: 'html',
          content:
            '<!DOCTYPE html><html><head><link rel="stylesheet" href="styles.css"></head><body><main class="reveal"><h1>ALUWOLNUT</h1></main><script src="app.js" defer></script></body></html>',
        },
        {
          path: 'styles.css',
          language: 'css',
          content: '.reveal{opacity:0;}',
        },
        {
          path: 'app.js',
          language: 'javascript',
          content:
            'const $ = (s) => document.querySelector(s); const $$ = (s) => [...document.querySelectorAll(s)]; console.log($$.length);',
        },
      ],
      'https://kkumz.empasy.io',
      'nonce-fixed-001',
    );

    assert.ok(html.includes('const $ = (s) => document.querySelector(s);'));
    assert.ok(html.includes('const $$ = (s) => [...document.querySelectorAll(s)];'));
    assert.ok(html.includes('console.log($$.length);'));
  });

  it('strips gateway [REDACTED_SCRIPT] artifacts and injects [hidden] safety CSS after bespoke CSS', () => {
    const html = assembleSandboxedHtmlDocument(
      { siteSlug: 'aluwalnut', siteName: '알루월넛', deployMode: 'BESPOKE_CODE_RUNTIME' },
      [
        {
          path: 'index.html',
          language: 'html',
          content:
            '<!DOCTYPE html><html><head><link rel="stylesheet" href="styles.css"></head><body>[REDACTED_SCRIPT]<div class="modal" hidden></div>[redacted_script]</body></html>',
        },
        {
          path: 'styles.css',
          language: 'css',
          content: '.modal{display:flex;}',
        },
      ],
      'https://kkumz.empasy.io',
      'nonce-fixed-002',
    );

    assert.equal(/\[REDACTED_SCRIPT\]/i.test(html), false);
    const bespokeCssIdx = html.indexOf('.modal{display:flex;}');
    const safetyCssIdx = html.indexOf('[hidden]{display:none!important;}');
    assert.ok(bespokeCssIdx >= 0);
    assert.ok(safetyCssIdx > bespokeCssIdx);
    assert.ok(html.includes('data-kkumz-reveal-watchdog="true"'));
    assert.ok(html.includes("el.closest('[hidden], [aria-hidden=\"true\"], [role=\"dialog\"]')"));
    assert.ok(html.includes("cs.display === 'none'"));
  });

  it('strips [REDACTED_SCRIPT] in CSS/JS and escapes </style inside bespoke CSS', () => {
    const html = assembleSandboxedHtmlDocument(
      { siteSlug: 'aluwalnut', siteName: '알루월넛', deployMode: 'BESPOKE_CODE_RUNTIME' },
      [
        {
          path: 'index.html',
          language: 'html',
          content: '<!DOCTYPE html><html><head><link rel="stylesheet" href="styles.css"></head><body><main></main><script src="app.js"></script></body></html>',
        },
        {
          path: 'styles.css',
          language: 'css',
          content: '[REDACTED_SCRIPT]body{content:"</style>";}',
        },
        {
          path: 'app.js',
          language: 'javascript',
          content: '[REDACTED_SCRIPT]console.log("ok");',
        },
      ],
      'https://kkumz.empasy.io',
      'nonce-fixed-003',
    );

    assert.equal(/\[REDACTED_SCRIPT\]/i.test(html), false);
    assert.ok(html.includes('<\\/style'));
  });

  it('injects sandbox nav guard to scroll hash anchors smoothly without blanking srcdoc iframe', () => {
    const html = assembleSandboxedHtmlDocument(
      { siteSlug: 'aluwalnut', siteName: '알루월넛', deployMode: 'BESPOKE_CODE_RUNTIME' },
      [
        {
          path: 'index.html',
          language: 'html',
          content:
            '<!DOCTYPE html><html><head></head><body><nav><a href="#products">상품</a></nav><section id="products"></section></body></html>',
        },
      ],
      'https://kkumz.empasy.io',
      'nonce-fixed-004',
    );

    assert.ok(html.includes('data-kkumz-nav-guard="true"'));
    assert.ok(html.includes("link.getAttribute('href')"));
    assert.ok(html.includes("window.scrollTo({ top: topPos, behavior: 'smooth' })"));
  });

  it('distinguishes BESPOKE_CODE_RUNTIME from DYNAMIC_SDUI', () => {
    assert.equal(isBespokeRuntime({ deployMode: 'BESPOKE_CODE_RUNTIME' }), true);
    assert.equal(isBespokeRuntime({ deployMode: 'DYNAMIC_SDUI' }), false);
    assert.equal(
      isBespokeRuntime({
        files: [{ path: 'index.html', language: 'html', content: '<html></html>' }],
      }),
      true,
    );
    assert.equal(isBespokeRuntime(null), false);
  });

  it('wraps classic bespoke JS in an IIFE and enforces Korean keep-all heading typography', () => {
    const html = assembleSandboxedHtmlDocument(
      { siteSlug: 'desk-orbit', siteName: '데스크 오빗', deployMode: 'BESPOKE_CODE_RUNTIME' },
      [
        {
          path: 'index.html',
          language: 'html',
          content: '<!DOCTYPE html><html><head></head><body><h1>책상을 정리하고 몰입을 완성하는 기어</h1><script src="app.js"></script></body></html>',
        },
        {
          path: 'app.js',
          language: 'javascript',
          content: 'const localOnly = 42; window.__probe = localOnly;',
        },
      ],
      'https://kkumz.empasy.io',
      'nonce-fixed-005',
    );

    assert.ok(html.includes('h1,h2,h3,h4,p{word-break:keep-all;overflow-wrap:break-word;}'));
    assert.ok(html.includes('(function () {\n/* app.js */\nconst localOnly = 42;'));
  });

  it('strips external CDN links, scripts, and CSS @import rules for strict air-gap isolation', () => {
    const html = assembleSandboxedHtmlDocument(
      { siteSlug: 'yeobaek', siteName: '아틀리에 여백', deployMode: 'BESPOKE_CODE_RUNTIME' },
      [
        {
          path: 'index.html',
          language: 'html',
          content:
            '<!DOCTYPE html><html><head><link rel="preconnect" href="https://fonts.googleapis.com"><link rel="stylesheet" href="//fonts.googleapis.com/css2?family=Cormorant+Garamond"><script src="https://cdn.jsdelivr.net/npm/demo.js"></script><link rel="stylesheet" href="styles.css"></head><body><div style="background-image:url(\'/api/v1/kkumz/assets/files/inline-bg.png\')"></div><img loading="lazy" src="/api/v1/kkumz/assets/files/hero.png"><img id="lightbox-img" src=""></body></html>',
        },
        {
          path: 'styles.css',
          language: 'css',
          content:
            '@import url("https://fonts.googleapis.com/css2?family=Noto+Sans+KR");\n@font-face{src:url("https://fonts.gstatic.com/s/test.woff2");}\n.hero{background:url(\'/api/v1/kkumz/assets/files/bg.png\');}\n.same{background:url(\'https://kkumz.empasy.io/api/v1/kkumz/assets/files/same.png\');}\nbody{background:#F5F3EF;}',
        },
      ],
      'https://kkumz.empasy.io',
      'nonce-fixed-006',
    );

    assert.equal(html.includes('fonts.googleapis.com'), false);
    assert.equal(html.includes('fonts.gstatic.com'), false);
    assert.equal(html.includes('cdn.jsdelivr.net'), false);
    assert.equal(html.includes('loading="lazy"'), false);
    assert.ok(html.includes('loading="eager"'));
    assert.equal(html.includes('id="lightbox-img" src=""'), false);
    assert.ok(html.includes('data-empty-src="true"'));
    assert.ok(html.includes('html,body{max-width:100%;overflow-x:clip;}'));
    assert.ok(html.includes('https://kkumz.empasy.io/api/v1/kkumz/assets/files/hero.png'));
    assert.ok(html.includes("url('https://kkumz.empasy.io/api/v1/kkumz/assets/files/bg.png')"));
    assert.ok(html.includes("url('https://kkumz.empasy.io/api/v1/kkumz/assets/files/same.png')"));
    assert.ok(html.includes("url('https://kkumz.empasy.io/api/v1/kkumz/assets/files/inline-bg.png')"));
    assert.ok(html.includes('body{background:#F5F3EF;}'));
  });

  it('supports synchronous access, direct await, Promise.all, and .then() without microtask recursion', async () => {
    const vm = await import('node:vm');
    const html = assembleSandboxedHtmlDocument(
      {
        siteSlug: 'yeobaek',
        siteName: '아틀리에 여백',
        deployMode: 'BESPOKE_CODE_RUNTIME',
        products: [{ id: 1, name: '설계 자문 패키지' }],
        businessInfo: { companyName: '아틀리에 여백 건축사무소' },
      },
      [{ path: 'index.html', language: 'html', content: '<!DOCTYPE html><html><head></head><body>OK</body></html>' }],
      'https://kkumz.empasy.io',
      'nonce-fixed-007',
    );
    const match = html.match(/<script data-kkumz-runtime-bridge="true">([\s\S]*?)<\/script>/);
    assert.ok(match && match[1]);
    const sandboxWindow: Record<string, any> = {
      addEventListener: () => {},
      parent: { postMessage: () => {} },
    };
    vm.runInNewContext(match[1], { window: sandboxWindow, Promise, Object, Array, Date, setTimeout });
    const syncInfo = sandboxWindow.KkumzCommerce.legal.getBusinessInfo();
    assert.equal(syncInfo.companyName, '아틀리에 여백 건축사무소');
    const directAwaited = await sandboxWindow.KkumzCommerce.legal.getBusinessInfo();
    assert.equal(directAwaited.companyName, '아틀리에 여백 건축사무소');
    assert.equal(typeof directAwaited.then, 'undefined');
    const identityThen = await sandboxWindow.KkumzCommerce.legal.getBusinessInfo().then((info: any) => info);
    assert.equal(identityThen.companyName, '아틀리에 여백 건축사무소');
    const [products, legal] = await Promise.all([
      sandboxWindow.KkumzRuntime.getProducts(),
      sandboxWindow.KkumzCommerce.legal.getBusinessInfo(),
    ]);
    assert.equal(products.length, 1);
    assert.equal(products[0].name, '설계 자문 패키지');
    assert.equal(legal.companyName, '아틀리에 여백 건축사무소');
  });
});
