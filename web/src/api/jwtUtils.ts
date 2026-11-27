/**
 * 클라이언트 측 JWT 만료(exp) 여부 경량 판별 유틸리티.
 * 서명 검증은 백엔드가 수행하며, 로컬 스토리지에 이미 만료된 토큰이 남아 있을 때
 * 불필요한 401 초기 요청을 방지하는 용도로만 사용합니다.
 */
export function isJwtTokenExpired(token: string, nowMs = Date.now()): boolean {
  if (!token) return true;
  const parts = token.split('.');
  if (parts.length !== 3 || !parts[1]) return false;
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    if (typeof globalThis.atob !== 'function') {
      return false;
    }
    const decoded = globalThis.atob(padded);
    const payload = JSON.parse(decoded) as { exp?: unknown };
    if (typeof payload.exp === 'number') {
      return payload.exp * 1000 <= nowMs;
    }
    return false;
  } catch {
    return false;
  }
}
