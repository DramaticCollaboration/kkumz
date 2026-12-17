import assert from 'node:assert/strict';
import test from 'node:test';
import {
  KKUMZ_BRIDGE_CHANNEL,
  assembleSandboxedHtmlDocument,
  extractWebIdeFiles,
  isBespokeRuntime,
} from '../src/components/storefront/kkumzRuntimeBridge.ts';

test('isBespokeRuntime detects BESPOKE_CODE_RUNTIME and HTML bundle runtimes accurately', () => {
  assert.equal(
    isBespokeRuntime({
      deployMode: 'DYNAMIC_SDUI',
      webideFiles: [{ path: 'src/App.vue', content: '<template/>' }],
    }),
    false,
  );
  assert.equal(isBespokeRuntime({ renderTrack: 'BESPOKE_CODE_RUNTIME' }), true);
  assert.equal(isBespokeRuntime({ deployMode: 'BESPOKE_CODE_RUNTIME' }), true);
  assert.equal(
    isBespokeRuntime({
      deployMode: 'CUSTOM_BUNDLE',
      webideFiles: [{ path: 'index.html', language: 'html', content: '<!DOCTYPE html><html></html>' }],
    }),
    true,
  );
  assert.equal(isBespokeRuntime(null), false);
});

test('extractWebIdeFiles extracts valid file descriptors and filters malformed entries', () => {
  const files = extractWebIdeFiles({
    webideFiles: [
      { path: 'index.html', language: 'html', content: '<h1>Hello</h1>' },
      { invalid: true },
      null,
    ],
  });
  assert.equal(files.length, 1);
  assert.equal(files[0].path, 'index.html');
  assert.equal(files[0].content, '<h1>Hello</h1>');
});

test('assembleSandboxedHtmlDocument inlines CSS/JS, absolutizes snapshot asset URLs, and injects KkumzRuntime bridge', () => {
  const doc = assembleSandboxedHtmlDocument(
    {
      siteSlug: 'atelier-lumi',
      siteName: 'ATELIER LUMI',
      brandSlogan: '절제된 여백의 공간 스튜디오',
      products: [{ id: 1, name: '오브제 램프', pic: '/api/v1/kkumz/assets/files/lamp.jpg' }],
      galleryImages: [{ url: '/images/studio/gallery-1.jpg' }],
    },
    [
      {
        path: 'index.html',
        language: 'html',
        content:
          '<!DOCTYPE html><html><head><link rel="stylesheet" href="styles.css"></head><body><img src="/api/v1/kkumz/assets/files/hero.jpg"/><script src="app.js" defer></script></body></html>',
      },
      {
        path: 'styles.css',
        language: 'css',
        content: 'body { background: #F9F8F6; color: #1A1A1A; }',
      },
      {
        path: 'app.js',
        language: 'javascript',
        content: 'window.KkumzRuntime.submitForm({ applicantName: "김민수" });',
      },
    ],
    'https://kkumz.example.com',
  );

  assert.equal(doc.includes('data-kkumz-runtime-bridge="true"'), true);
  assert.equal(doc.includes(KKUMZ_BRIDGE_CHANNEL), true);
  assert.equal(doc.includes('background: #F9F8F6'), true);
  assert.equal(doc.includes('window.KkumzRuntime.submitForm'), true);
  assert.equal(doc.includes('https://kkumz.example.com/api/v1/kkumz/assets/files/hero.jpg'), true);
  assert.equal(doc.includes('https://kkumz.example.com/api/v1/kkumz/assets/files/lamp.jpg'), true);
  assert.equal(doc.includes('https://kkumz.example.com/images/studio/gallery-1.jpg'), true);
  assert.equal(doc.includes('href="styles.css"'), false);
  assert.equal(doc.includes('src="app.js"'), false);
  assert.equal(doc.includes('atelier-lumi'), true);
});
