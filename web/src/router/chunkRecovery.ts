const CHUNK_RECOVERY_STORAGE_KEY = 'kkumz_chunk_recovery_state';
const CHUNK_RECOVERY_COOLDOWN_MS = 15_000;

const CHUNK_ERROR_PATTERN =
  /failed to fetch dynamically imported module|importing a module script failed|error loading dynamically imported module|unable to preload css|loading (?:css )?chunk|chunkloaderror|expected a javascript-or-wasm module script/i;

export interface ChunkRecoveryStorage {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

export interface ChunkRecoveryOptions {
  targetPath?: string;
  currentPath?: string;
  storage?: ChunkRecoveryStorage | null;
  now?: () => number;
  navigate?: (url: string) => void;
  reload?: () => void;
}

let pendingRoutePath = '';

export function setPendingRoutePath(fullPath: string): void {
  pendingRoutePath = fullPath || '';
}

export function clearPendingRoutePath(): void {
  pendingRoutePath = '';
}

export function getPendingRoutePath(): string {
  return pendingRoutePath;
}

function extractErrorText(error: unknown): string {
  if (!error) return '';
  if (typeof error === 'string') return error;
  if (typeof error === 'object') {
    const record = error as {
      name?: unknown;
      message?: unknown;
      payload?: unknown;
      reason?: unknown;
    };
    const parts: string[] = [];
    if (typeof record.name === 'string') parts.push(record.name);
    if (typeof record.message === 'string') parts.push(record.message);
    if (record.payload) parts.push(extractErrorText(record.payload));
    if (record.reason) parts.push(extractErrorText(record.reason));
    return parts.join(' ').trim();
  }
  return '';
}

export function isChunkLoadError(error: unknown): boolean {
  const text = extractErrorText(error);
  return text.length > 0 && CHUNK_ERROR_PATTERN.test(text);
}

function getDefaultStorage(): ChunkRecoveryStorage | null {
  try {
    return typeof window !== 'undefined' && window.sessionStorage ? window.sessionStorage : null;
  } catch {
    return null;
  }
}

function getDefaultCurrentPath(): string {
  if (typeof window === 'undefined') return '/';
  return `${window.location.pathname}${window.location.search}${window.location.hash}`;
}

export function recoverFromChunkError(options: ChunkRecoveryOptions = {}): boolean {
  const now = options.now ? options.now() : Date.now();
  const currentPath = options.currentPath ?? getDefaultCurrentPath();
  const targetPath = (options.targetPath || pendingRoutePath || currentPath || '/').trim();
  const storage = options.storage !== undefined ? options.storage : getDefaultStorage();

  if (storage) {
    try {
      const raw = storage.getItem(CHUNK_RECOVERY_STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as { path?: string; at?: number };
        if (
          parsed.path === targetPath &&
          typeof parsed.at === 'number' &&
          now - parsed.at < CHUNK_RECOVERY_COOLDOWN_MS
        ) {
          return false;
        }
      }
      storage.setItem(CHUNK_RECOVERY_STORAGE_KEY, JSON.stringify({ path: targetPath, at: now }));
    } catch {
      // sessionStorage 접근 제한 시에도 1회 복구 시도 진행
    }
  }

  const navigate =
    options.navigate ??
    ((url: string) => {
      if (typeof window !== 'undefined') {
        window.location.assign(url);
      }
    });
  const reload =
    options.reload ??
    (() => {
      if (typeof window !== 'undefined') {
        window.location.reload();
      }
    });

  if (targetPath && targetPath !== currentPath) {
    navigate(targetPath);
  } else {
    reload();
  }
  return true;
}

const GLOBAL_RECOVERY_TOAST_ID = 'app-global-recovery-toast';

export function showGlobalRecoveryNotice(message: string): void {
  if (typeof document === 'undefined') return;
  if (document.getElementById(GLOBAL_RECOVERY_TOAST_ID)) return;
  const el = document.createElement('div');
  el.id = GLOBAL_RECOVERY_TOAST_ID;
  el.setAttribute('role', 'alert');
  el.style.cssText =
    'position:fixed;left:16px;right:16px;bottom:20px;max-width:460px;margin:0 auto;z-index:99999;background:#0f172a;color:#f8fafc;padding:12px 16px;border-radius:10px;font-size:13px;display:flex;align-items:center;justify-content:space-between;gap:12px;box-shadow:0 12px 32px rgba(15,23,42,0.28);';
  const span = document.createElement('span');
  span.textContent = message;
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.textContent = '새로고침';
  btn.style.cssText =
    'padding:5px 10px;border-radius:6px;border:1px solid #475569;background:#1e293b;color:#fff;font-size:12px;font-weight:700;cursor:pointer;white-space:nowrap;';
  btn.addEventListener('click', () => window.location.reload());
  el.appendChild(span);
  el.appendChild(btn);
  document.body.appendChild(el);
  window.setTimeout(() => el.remove(), 8000);
}
