import assert from 'node:assert/strict';
import test from 'node:test';
import {
  clearPendingRoutePath,
  getPendingRoutePath,
  isChunkLoadError,
  recoverFromChunkError,
  setPendingRoutePath,
  type ChunkRecoveryStorage,
} from '../src/router/chunkRecovery.ts';
import { isJwtTokenExpired } from '../src/api/jwtUtils.ts';

function createMemoryStorage(): ChunkRecoveryStorage {
  const map = new Map<string, string>();
  return {
    getItem: (key) => map.get(key) ?? null,
    setItem: (key, value) => {
      map.set(key, value);
    },
    removeItem: (key) => {
      map.delete(key);
    },
  };
}

function buildUnsignedJwt(payload: Record<string, unknown>): string {
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const body = Buffer.from(JSON.stringify(payload)).toString('base64url');
  return `${header}.${body}.sig`;
}

test('isChunkLoadError detects Vite dynamic import and CSS preload failures', () => {
  assert.equal(
    isChunkLoadError(new TypeError('Failed to fetch dynamically imported module: https://kkumz.example.com/assets/StudioView-BoKavZVL.js')),
    true,
  );
  assert.equal(
    isChunkLoadError(new Error('Unable to preload CSS for https://kkumz.example.com/assets/StudioView-DncaMnLZ.css')),
    true,
  );
  assert.equal(
    isChunkLoadError({ payload: new Error('Expected a JavaScript-or-Wasm module script') }),
    true,
  );
  assert.equal(isChunkLoadError(new Error('Network request timeout')), false);
});

test('recoverFromChunkError navigates directly to pending target route and prevents reload loops', () => {
  const storage = createMemoryStorage();
  const navigated: string[] = [];
  let reloaded = 0;

  setPendingRoutePath('/studio/idea-42?fastTrack=1');
  assert.equal(getPendingRoutePath(), '/studio/idea-42?fastTrack=1');

  const firstAttempt = recoverFromChunkError({
    currentPath: '/feed',
    storage,
    now: () => 10_000,
    navigate: (url) => navigated.push(url),
    reload: () => {
      reloaded += 1;
    },
  });

  assert.equal(firstAttempt, true);
  assert.deepEqual(navigated, ['/studio/idea-42?fastTrack=1']);
  assert.equal(reloaded, 0);

  const duplicateAttempt = recoverFromChunkError({
    currentPath: '/feed',
    storage,
    now: () => 20_000,
    navigate: (url) => navigated.push(url),
    reload: () => {
      reloaded += 1;
    },
  });

  assert.equal(duplicateAttempt, false);
  assert.deepEqual(navigated, ['/studio/idea-42?fastTrack=1']);

  const afterCooldown = recoverFromChunkError({
    currentPath: '/feed',
    storage,
    now: () => 30_000,
    navigate: (url) => navigated.push(url),
    reload: () => {
      reloaded += 1;
    },
  });

  assert.equal(afterCooldown, true);
  assert.deepEqual(navigated, ['/studio/idea-42?fastTrack=1', '/studio/idea-42?fastTrack=1']);

  clearPendingRoutePath();
  assert.equal(getPendingRoutePath(), '');
});

test('recoverFromChunkError reloads when target matches current path', () => {
  const storage = createMemoryStorage();
  let reloaded = 0;

  const recovered = recoverFromChunkError({
    targetPath: '/feed',
    currentPath: '/feed',
    storage,
    now: () => 50_000,
    navigate: () => {
      assert.fail('navigate should not be called when targetPath equals currentPath');
    },
    reload: () => {
      reloaded += 1;
    },
  });

  assert.equal(recovered, true);
  assert.equal(reloaded, 1);
});

test('isJwtTokenExpired accurately checks JWT exp claim without network calls', () => {
  const nowMs = 1_700_000_000_000;
  const expiredToken = buildUnsignedJwt({ exp: Math.floor(nowMs / 1000) - 60 });
  const activeToken = buildUnsignedJwt({ exp: Math.floor(nowMs / 1000) + 3600 });
  const noExpToken = buildUnsignedJwt({ sub: 'maker' });

  assert.equal(isJwtTokenExpired('', nowMs), true);
  assert.equal(isJwtTokenExpired(expiredToken, nowMs), true);
  assert.equal(isJwtTokenExpired(activeToken, nowMs), false);
  assert.equal(isJwtTokenExpired(noExpToken, nowMs), false);
});
