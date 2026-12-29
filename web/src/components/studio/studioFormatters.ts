import { formatDeployModeLabel, formatSiteTypeLabel } from '@/api/kkumzApi';
import type { KkumzEntity } from '@/types/kkumz';
import { sanitizeSvg } from '@/utils/sanitizeHtml';

export interface StudioStepMeta {
  no: number;
  displayNo: number;
  title: string;
  shortTitle: string;
  desc: string;
  optional: boolean;
}

export const easySteps: StudioStepMeta[] = [
  { no: 1, displayNo: 1, title: '1. 어떤 사이트를 만들까요?', shortTitle: '사이트 설명', desc: '아이디어 한 줄 입력 & AI 자동 구성', optional: false },
  { no: 2, displayNo: 2, title: '2. 이름 & 로고 고르기', shortTitle: '이름·로고', desc: 'AI 추천 브랜드명 · 고화질 로고 선택', optional: false },
  { no: 4, displayNo: 3, title: '3. 내 사이트 꾸미기 & 바로 오픈', shortTitle: '꾸미기·오픈', desc: '실시간 화면 수정 & 1초 즉시 오픈', optional: false },
];

export const steps: StudioStepMeta[] = [
  { no: 1, displayNo: 1, title: '1. 사이트 설명하기', shortTitle: '설명', desc: '원하는 사이트와 기능 입력', optional: false },
  { no: 2, displayNo: 2, title: '2. 이름 & 로고 고르기', shortTitle: '이름·로고', desc: '브랜드명 8종 & 로고 선택', optional: false },
  { no: 3, displayNo: 3, title: '3. 화면 구성 확인', shortTitle: '구성안', desc: '페이지 구성안 & 버전 관리', optional: false },
  { no: 4, displayNo: 4, title: '4. 화면 보며 바로 수정', shortTitle: '편집', desc: 'AI 대화·디자인·내용 편집', optional: false },
  { no: 5, displayNo: 5, title: '5. 맞춤 코드 편집', shortTitle: '코드', desc: '전문가용 세부 커스텀', optional: true },
  { no: 6, displayNo: 6, title: '6. 사이트 오픈 & 배포', shortTitle: '배포', desc: '라이브 발행 & 버전 복원', optional: false },
];

export function sanitizeBrandStoryText(raw: unknown): string {
  if (!raw) return '';
  return String(raw).trim();
}

export function escapeXmlText(str: string): string {
  return str
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

export function renderLogoWithBrand(
  svgCode: unknown,
  overrideBrandName?: string,
  fallbackBrandName?: string,
): string {
  const rawSvg = String(svgCode || '');
  if (!rawSvg) return '';
  const targetBrand = (overrideBrandName || fallbackBrandName || '').trim();
  if (!targetBrand) return sanitizeSvg(rawSvg);

  const escapedBrand = escapeXmlText(targetBrand);
  const firstChar = escapeXmlText(targetBrand.charAt(0));

  const replaced = rawSvg.replace(/(<text\b[^>]*>)([^<]+)(<\/text>)/gi, (full, openTag, innerText, closeTag) => {
    const trimmed = String(innerText || '').trim();
    if (!trimmed) return full;
    const upper = trimmed.toUpperCase();
    if (/\b(OFFICIAL|BRAND|ARCHIVE|STUDIO|COLLECTION|SINCE)\b|EST\./.test(upper)) {
      return full;
    }
    if (trimmed.length === 1) {
      return `${openTag}${firstChar}${closeTag}`;
    }
    return `${openTag}${escapedBrand}${closeTag}`;
  });
  return sanitizeSvg(replaced);
}

export function formatHeroStyleLabel(
  code: string,
  heroStyles: Array<{ code: string; label: string; desc?: string }> = [],
): string {
  const found = heroStyles.find((h) => h.code === code);
  if (found) return found.label;
  if (code === 'FULL_SCENIC') return '풀스크린 파노라마 배너';
  if (code === 'SPLIT_VISUAL') return '좌우 분할 시그니처 쇼케이스';
  if (code === 'EDITORIAL_STORY') return '매거진 에디토리얼 커버';
  if (code === 'PROMO_COMMERCE') return '커머스 프로모션 포커스';
  return code || '표준 히어로 배너';
}

export function parseHighlightsFromMarkdown(raw: string): string[] {
  const lines = (raw || '')
    .split('\n')
    .map((line) => line.trim())
    .filter((line) => line.length > 0 && !line.startsWith('#'))
    .map((line) => line.replace(/^[\-*\d.\s\u2713]+/, '').replace(/\*\*/g, '').trim())
    .filter((line) => line.length > 4);
  return lines.slice(0, 8);
}

export function isStandardLayoutType(code?: string): boolean {
  return /^(HERO_BANNER_GRID|PRODUCT_CATALOG_GRID|GALLERY_SHOWCASE|MAGAZINE_LIST|RESERVATION_FORM|FAQ_CONCIERGE)$/.test(
    String(code || ''),
  );
}

export function isImageAsset(asset: KkumzEntity): boolean {
  if (!asset) return false;
  const mime = String(asset.mimeType || '').toLowerCase();
  const ext = String(asset.fileExt || '').toLowerCase();
  return (
    mime.startsWith('image/') ||
    /^(jpg|jpeg|png|webp|gif|bmp|avif|svg)$/.test(ext)
  );
}

export function formatFileSize(bytes: unknown): string {
  const num = Number(bytes || 0);
  if (!num || num <= 0) return '0 KB';
  if (num < 1024) return `${num} B`;
  if (num < 1024 * 1024) return `${(num / 1024).toFixed(1)} KB`;
  return `${(num / (1024 * 1024)).toFixed(2)} MB`;
}

interface AxiosLikeError {
  code?: string;
  message?: string;
  config?: { method?: string; url?: string };
  response?: {
    status?: number;
    data?: { message?: string; msg?: string; error_description?: string };
  };
}

export function formatApiError(
  err: unknown,
  fallbackDetail: string,
): { detail: string; endpoint: string } {
  const e = (err || {}) as AxiosLikeError;
  const status = e.response?.status;
  const method = (e.config?.method || 'POST').toUpperCase();
  const rawUrl = e.config?.url || '';
  const fullPath = rawUrl
    ? rawUrl.startsWith('/api')
      ? rawUrl
      : `/api/v1/kkumz${rawUrl.startsWith('/') ? '' : '/'}${rawUrl}`
    : '';
  const endpoint = fullPath ? `${method} ${fullPath}${status ? ` (${status})` : ''}` : status ? `HTTP ${status}` : '';

  const serverData = e.response?.data;
  const serverMsg =
    (typeof serverData === 'object' &&
      (serverData?.message || serverData?.msg || serverData?.error_description)) ||
    '';
  const cleanServerMsg =
    serverMsg && serverMsg !== 'Internal Server Error' && serverMsg !== 'No message available'
      ? String(serverMsg)
      : '';

  let detail = fallbackDetail;
  if (status === 504 || e.code === 'ECONNABORTED') {
    detail = cleanServerMsg
      ? `${fallbackDetail} (${cleanServerMsg})`
      : `${fallbackDetail} — AI 생성 응답 대기 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요.`;
  } else if (status === 502 || status === 503) {
    detail = cleanServerMsg
      ? `${fallbackDetail} (${cleanServerMsg})`
      : `${fallbackDetail} — AI 생성 서버와 일시적으로 통신할 수 없습니다. 잠시 후 다시 시도해 주세요.`;
  } else if (status === 500) {
    detail = cleanServerMsg
      ? `${fallbackDetail} (서버 내부 오류 500: ${cleanServerMsg})`
      : `${fallbackDetail} — 서버 내부 오류가 발생하여 요청을 완료하지 못했습니다. 잠시 후 다시 시도를 누르거나 서버 상태를 확인해 주세요.`;
  } else if (!e.response) {
    detail = `${fallbackDetail} — 백엔드 서버와 통신할 수 없습니다. 서버 실행 상태를 확인해 주세요.`;
  } else if (cleanServerMsg) {
    detail = `${fallbackDetail} (${cleanServerMsg})`;
  } else if (status) {
    detail = `${fallbackDetail} (HTTP ${status} 오류)`;
  }

  return { detail, endpoint };
}

export function normalizeRuntime(raw: KkumzEntity | null | undefined): KkumzEntity | null {
  if (!raw) return null;
  const site = (raw.site || raw) as KkumzEntity;
  const rel = (raw.release || {}) as KkumzEntity;
  return {
    ...site,
    ...raw,
    layoutSchema: raw.layoutSchema || rel.layoutSchema || {},
    designTokens: raw.designTokens || rel.designTokens || {},
  };
}

export function formatCatalogHeadingLabel(siteType?: string): string {
  const normalized = String(siteType || '').toUpperCase();
  if (normalized === 'COMMERCE') return '진열 상품';
  if (normalized === 'CMS_SITE') return '프로그램·서비스';
  return '상품·예약 항목';
}

export function formatWorkVersionLabel(siteRuntime?: KkumzEntity | null): string {
  if (!siteRuntime) return 'v1 · 초안 편집 중';
  const ver = Number(siteRuntime.activeVersion || 1);
  if (!siteRuntime.isPublished) {
    return `v${ver} · 초안 편집 중`;
  }
  if (siteRuntime.hasUnpublishedChanges) {
    return `v${ver} · 미배포 수정본`;
  }
  return `v${ver} · ${formatDeployModeLabel(String(siteRuntime.deployMode || ''))}`;
}

export { formatDeployModeLabel, formatSiteTypeLabel };
